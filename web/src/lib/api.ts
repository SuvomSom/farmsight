import 'server-only';

import { cookies, headers } from 'next/headers';
import { redirect } from 'next/navigation';
import { cache } from 'react';
import { readProblem, sendToGateway, type GatewayRequest, type Problem } from './gateway';
import { SESSION_COOKIE } from './session';
import type { User } from './users';

export type Answer = { response: Response; problem?: undefined } | { problem: Problem };

/** For the forms that work without signing in. An old token would only get them refused. */
export async function callAsVisitor(path: string, request: GatewayRequest): Promise<Answer> {
  return toAnswer(await sendToGateway(path, request, await headers()));
}

/** For everyone who is signed in. If the session has ended, they go to the sign-in screen. */
export async function callAsUser(path: string, request: GatewayRequest = {}): Promise<Answer> {
  const token = (await cookies()).get(SESSION_COOKIE)?.value;
  const response = await sendToGateway(path, { ...request, token }, await headers());
  if (response.status === 401) {
    redirect('/sign-in?message=session-ended');
  }
  return toAnswer(response);
}

/** For a screen that can't be shown without this data. A problem opens the error screen. */
export async function load<T>(path: string): Promise<T> {
  const answer = await callAsUser(path);
  if (answer.problem) {
    throw new Error(`${path} answered ${answer.problem.status}: ${answer.problem.detail}`);
  }
  return answer.response.json();
}

/** The layout and the page both need the user. "cache" makes that one request. */
export const currentUser = cache(() => load<User>('/users/me'));

async function toAnswer(response: Response): Promise<Answer> {
  return response.ok ? { response } : { problem: await readProblem(response) };
}
