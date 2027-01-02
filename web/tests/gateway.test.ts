// @vitest-environment node
import { expect, test, vi } from 'vitest';
import { GET as getPhoto } from '@/app/api/photo/route';
import { callAsUser, callAsVisitor, load } from '@/lib/api';
import { browser, signedIn } from './support/browser';
import { gatewayAnswers, problem } from './support/gateway';

test('the token, the request ID and the address of the visitor go along', async () => {
  const token = signedIn();
  const sent = gatewayAnswers([200, {}]);

  await callAsUser('/users/me');

  expect(sent[0].headers.get('authorization')).toBe(`Bearer ${token}`);
  expect(sent[0].headers.get('x-request-id')).toBe('request-1');
  expect(sent[0].headers.get('x-forwarded-for')).toBe('203.0.113.7');
});

test('nothing else from the browser goes along', async () => {
  browser.headers.set('cookie', 'session=secret');
  const sent = gatewayAnswers([200, {}]);

  await callAsVisitor('/auth/sign-in', { method: 'POST', body: {} });

  expect([...sent[0].headers.keys()].sort()).toEqual([
    'content-type',
    'x-forwarded-for',
    'x-request-id',
  ]);
});

test('an old token is not sent with a form for visitors, or it would be refused', async () => {
  signedIn();
  const sent = gatewayAnswers([200, {}]);

  await callAsVisitor('/auth/sign-in', { method: 'POST', body: {} });

  expect(sent[0].headers.has('authorization')).toBe(false);
});

test('a session that has ended leads to sign-in, with or without a code in the answer', async () => {
  signedIn();
  gatewayAnswers([401, problem('SIGN_IN_NEEDED', 'Please sign in.')], [401]);

  const expected = 'redirect to /sign-in?message=session-ended';
  await expect(callAsUser('/users/me')).rejects.toThrow(expected);
  await expect(callAsUser('/users/me')).rejects.toThrow(expected);
});

test('a gateway that does not answer is a problem the screens can show', async () => {
  const log = vi.spyOn(console, 'error').mockImplementation(() => {});
  vi.stubGlobal('fetch', async () => {
    throw new TypeError('fetch failed');
  });

  const answer = await callAsVisitor('/auth/sign-in', { method: 'POST', body: {} });

  expect(answer.problem).toMatchObject({ status: 503, code: 'SERVICE_UNAVAILABLE' });
  expect(log.mock.calls[0][0]).toContain('request-1');
});

test('an answer without an explanation still gives the user a sentence', async () => {
  gatewayAnswers([500]);

  const answer = await callAsVisitor('/auth/sign-in', { method: 'POST', body: {} });

  expect(answer.problem?.detail).toBe('Something went wrong. Please try again.');
});

test('a screen that can not load its data fails, so the error screen opens', async () => {
  signedIn();
  gatewayAnswers([503, problem('SERVICE_UNAVAILABLE', 'Not now.')]);

  await expect(load('/users')).rejects.toThrow('/users answered 503: Not now.');
});

test('the photo is passed on and never kept by the browser', async () => {
  signedIn();
  vi.stubGlobal(
    'fetch',
    async () => new Response('picture', { headers: { 'content-type': 'image/png' } }),
  );

  const response = await getPhoto();

  expect(await response.text()).toBe('picture');
  expect(response.headers.get('content-type')).toBe('image/png');
  expect(response.headers.get('cache-control')).toBe('private, no-store');
});

test('without a photo the answer is "not found"', async () => {
  signedIn();
  gatewayAnswers([404, problem('NO_PHOTO', 'There is no photo yet.')]);

  expect((await getPhoto()).status).toBe(404);
});
