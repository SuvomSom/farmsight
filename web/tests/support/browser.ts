import type { SignInAnswer } from '@/lib/session';

type Cookie = { name: string; value: string };

/** The cookies and headers that the next request brings. */
export const browser = {
  cookies: new Map() as unknown as CookieJar,
  headers: new Headers(),
  pathname: '/',
  reset() {
    this.cookies = new CookieJar();
    this.headers = new Headers({ 'x-request-id': 'request-1', 'x-forwarded-for': '203.0.113.7' });
    this.pathname = '/';
  },
};

class CookieJar {
  private readonly saved = new Map<string, Cookie>();

  get(name: string) {
    return this.saved.get(name);
  }

  set(cookie: Cookie) {
    this.saved.set(cookie.name, cookie);
  }

  delete(name: string) {
    this.saved.delete(name);
  }
}

/** A token that ends after this many minutes. The signature is not real. */
export function tokenFor(minutes: number): string {
  const claims = { exp: Math.floor(Date.now() / 1000) + minutes * 60 };
  return `header.${Buffer.from(JSON.stringify(claims)).toString('base64url')}.signature`;
}

export function signInAnswer(minutes = 15): SignInAnswer {
  return {
    token: tokenFor(minutes),
    expiresAt: new Date(Date.now() + minutes * 60_000).toISOString(),
  };
}

export function signedIn(): string {
  const token = tokenFor(15);
  browser.cookies.set({ name: 'session', value: token });
  return token;
}
