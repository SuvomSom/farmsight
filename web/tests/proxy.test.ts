// @vitest-environment node
import { NextRequest } from 'next/server';
import { expect, test } from 'vitest';
import { proxy } from '@/proxy';
import { signInAnswer, tokenFor } from './support/browser';
import { gatewayAnswers, problem } from './support/gateway';

function open(path: string, token?: string, method = 'GET') {
  const headers = new Headers({ 'x-request-id': 'invented', 'x-forwarded-for': '203.0.113.7' });
  if (token) {
    headers.set('cookie', `session=${token}`);
  }
  return proxy(new NextRequest(`http://farm.test${path}`, { method, headers }));
}

/** What the screen behind the proxy receives. */
function passedOn(response: Response, header: string) {
  return response.headers.get(`x-middleware-request-${header}`);
}

test('without a session, a screen leads to sign-in', async () => {
  const sent = gatewayAnswers();

  for (const token of [undefined, tokenFor(-1), 'nonsense']) {
    const response = await open('/users', token);
    expect(response.headers.get('location')).toBe('http://farm.test/sign-in');
  }
  expect(sent).toHaveLength(0);
});

test('the screens before sign-in are open', async () => {
  for (const path of ['/sign-in', '/sign-up', '/pending', '/forgot-password']) {
    expect((await open(path)).headers.get('location')).toBeNull();
  }
});

test('a form sent without a session reaches its action, which can answer it properly', async () => {
  expect((await open('/profile', undefined, 'POST')).headers.get('location')).toBeNull();
});

test('every request gets its own ID, and one from outside is not used', async () => {
  const first = passedOn(await open('/sign-in'), 'x-request-id');
  const second = passedOn(await open('/sign-in'), 'x-request-id');

  expect(first).toHaveLength(36);
  expect(second).not.toBe(first);
});

test('a new token is left alone', async () => {
  const sent = gatewayAnswers();

  const response = await open('/users', tokenFor(14));

  expect(sent).toHaveLength(0);
  expect(response.headers.get('set-cookie')).toBeNull();
});

test('a token with less than 10 minutes left is renewed for the screen and the browser', async () => {
  const old = tokenFor(9);
  const renewed = signInAnswer();
  const sent = gatewayAnswers([200, renewed]);

  const response = await open('/users', old);

  expect(sent[0]).toMatchObject({ path: '/auth/renew', method: 'POST' });
  expect(sent[0].headers.get('authorization')).toBe(`Bearer ${old}`);
  expect(passedOn(response, 'cookie')).toBe(`session=${renewed.token}`);
  const cookie = response.headers.get('set-cookie');
  expect(cookie).toContain(`session=${renewed.token}`);
  expect(cookie).toContain('HttpOnly');
  expect(cookie).toContain('SameSite=lax');
});

test('when renewing fails, the old token is still tried', async () => {
  const old = tokenFor(3);
  gatewayAnswers([503, problem('SERVICE_UNAVAILABLE', 'Not now.')]);

  const response = await open('/users', old);

  expect(response.headers.get('location')).toBeNull();
  expect(passedOn(response, 'cookie')).toBe(`session=${old}`);
});
