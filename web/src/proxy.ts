import { NextResponse, type NextRequest } from 'next/server';
import { REQUEST_ID, sendToGateway } from '@/lib/gateway';
import { SESSION_COOKIE, sessionCookie, sessionState } from '@/lib/session';

const WITHOUT_SIGN_IN = ['/sign-in', '/sign-up', '/pending', '/forgot-password'];

/**
 * Runs before every screen. It gives the request its ID, sends visitors without a session to the
 * sign-in screen, and keeps the session of an active user alive. It protects nothing by itself: the
 * gateway and the services check every request.
 */
export async function proxy(request: NextRequest) {
  request.headers.set(REQUEST_ID, crypto.randomUUID());
  if (WITHOUT_SIGN_IN.includes(request.nextUrl.pathname)) {
    return next(request);
  }

  const token = request.cookies.get(SESSION_COOKIE)?.value;
  const state = sessionState(token);
  if (state === 'none') {
    // A form that was open for too long is answered by its own action, which can redirect it.
    return request.method === 'GET' ? toSignIn(request) : next(request);
  }
  return state === 'renew' ? renew(request, token) : next(request);
}

async function renew(request: NextRequest, token: string | undefined) {
  const answer = await sendToGateway('/auth/renew', { method: 'POST', token }, request.headers);
  if (!answer.ok) {
    // The old token still works for a few minutes, or the screen finds out that it does not.
    return next(request);
  }
  const cookie = sessionCookie(await answer.json());
  // The screen that is about to be made needs the new token, and so does the browser.
  request.cookies.set(cookie.name, cookie.value);
  const response = next(request);
  response.cookies.set(cookie);
  return response;
}

function next(request: NextRequest) {
  return NextResponse.next({ request: { headers: request.headers } });
}

function toSignIn(request: NextRequest) {
  return NextResponse.redirect(new URL('/sign-in', request.url));
}

export const config = {
  matcher: ['/((?!_next/static|_next/image|favicon.ico|icon.svg).*)'],
};
