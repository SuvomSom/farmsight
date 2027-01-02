'use server';

import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { callAsVisitor } from '@/lib/api';
import { textOf, textsOf, type FormState } from '@/lib/form-state';
import { sessionCookie } from '@/lib/session';

export async function signIn(_: FormState, form: FormData): Promise<FormState> {
  const values = textsOf(form, ['username']);
  const answer = await callAsVisitor('/auth/sign-in', {
    method: 'POST',
    body: { ...values, password: textOf(form, 'password') },
  });
  if (answer.problem?.code === 'ACCOUNT_PENDING') {
    redirect('/pending');
  }
  if (answer.problem) {
    return { problem: answer.problem, values };
  }
  (await cookies()).set(sessionCookie(await answer.response.json()));
  redirect('/');
}

export async function signUp(_: FormState, form: FormData): Promise<FormState> {
  const values = textsOf(form, ['username', 'fullName', 'email', 'phone', 'requestedRole']);
  const { problem } = await callAsVisitor('/auth/sign-up', {
    method: 'POST',
    body: { ...values, password: textOf(form, 'password') },
  });
  if (problem) {
    return { problem, values };
  }
  redirect('/pending');
}

/** The answer is the same for every address, so nobody learns who has an account. */
export async function askForResetCode(_: FormState, form: FormData): Promise<FormState> {
  const values = textsOf(form, ['email']);
  const { problem } = await callAsVisitor('/auth/password-reset', { method: 'POST', body: values });
  return { problem, values };
}

export async function setNewPassword(_: FormState, form: FormData): Promise<FormState> {
  const values = textsOf(form, ['email', 'resetCode']);
  const { problem } = await callAsVisitor('/auth/password-reset/confirm', {
    method: 'POST',
    body: { ...values, newPassword: textOf(form, 'newPassword') },
  });
  if (problem) {
    return { problem, values };
  }
  redirect('/sign-in?message=password-changed');
}
