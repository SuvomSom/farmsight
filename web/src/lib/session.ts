/** The sign-in token. Only the server reads it: scripts in the browser can't see the cookie. */
export const SESSION_COOKIE = 'session';

/** With less time left than this, the token is exchanged for a new one. */
const RENEW_BEFORE_MS = 10 * 60 * 1000;

/** What identity-service answers to a sign-in or a renewal. */
export type SignInAnswer = { token: string; expiresAt: string };

export function sessionCookie({ token, expiresAt }: SignInAnswer) {
  return {
    name: SESSION_COOKIE,
    value: token,
    httpOnly: true,
    // Another website can't make the browser send the cookie with a form.
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    path: '/',
    expires: new Date(expiresAt),
  } as const;
}

/**
 * Reads the time in the token without checking the signature. That is enough to decide when to
 * renew. Whether the token is real is decided by the gateway, on every request.
 */
export function sessionState(token: string | undefined): 'none' | 'fresh' | 'renew' {
  const left = expiryOf(token) - Date.now();
  if (left <= 0) {
    return 'none';
  }
  return left < RENEW_BEFORE_MS ? 'renew' : 'fresh';
}

function expiryOf(token: string | undefined): number {
  try {
    const claims = JSON.parse(Buffer.from(token!.split('.')[1], 'base64url').toString());
    return typeof claims.exp === 'number' ? claims.exp * 1000 : 0;
  } catch {
    return 0;
  }
}
