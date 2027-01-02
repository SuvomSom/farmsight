'use server';

import { revalidatePath } from 'next/cache';
import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { callAsUser } from '@/lib/api';
import { textOf, textsOf, type FormState } from '@/lib/form-state';
import { SESSION_COOKIE } from '@/lib/session';
import { ROLE_NAMES, type User } from '@/lib/users';

export async function signOut() {
  (await cookies()).delete(SESSION_COOKIE);
  redirect('/sign-in');
}

export async function saveProfile(_: FormState, form: FormData): Promise<FormState> {
  const values = textsOf(form, ['fullName', 'email', 'phone']);
  const { problem } = await callAsUser('/users/me', {
    method: 'PUT',
    body: { ...values, currentPassword: textOf(form, 'currentPassword') || null },
  });
  if (problem) {
    return { problem, values };
  }
  revalidatePath('/', 'layout');
  return { message: 'Details saved.' };
}

export async function savePhoto(form: FormData): Promise<FormState> {
  const { problem } = await callAsUser('/users/me/photo', { method: 'PUT', body: form });
  if (problem) {
    return { problem };
  }
  revalidatePath('/profile');
  return { message: 'Photo saved.' };
}

export async function resetSampleData(): Promise<FormState> {
  const { problem } = await callAsUser('/demo/reset', { method: 'POST' });
  if (problem) {
    return { problem };
  }
  revalidatePath('/users');
  return { message: 'The sample data is back.' };
}

/** What a Super Admin can decide about an account, and what the screen says afterwards. */
const DECISIONS = {
  approve: (user: User) => `${user.fullName} can sign in now as ${ROLE_NAMES[user.role!]}.`,
  reject: (user: User) => `${user.fullName} was rejected.`,
  block: (user: User) => `${user.fullName} can no longer sign in.`,
  unblock: (user: User) => `${user.fullName} can sign in again.`,
  role: (user: User) => `${user.fullName} is now ${ROLE_NAMES[user.role!]}.`,
};

export async function decideAboutUser(_: FormState, form: FormData): Promise<FormState> {
  const { id, decision, role } = textsOf(form, ['id', 'decision', 'role']);
  // Both become part of an address, and anyone can send a form with other values.
  if (!/^[0-9a-f-]{36}$/.test(id) || !Object.hasOwn(DECISIONS, decision)) {
    return { problem: { status: 400, detail: 'This request is not valid.' } };
  }
  const answer = await callAsUser(
    `/users/${id}/${decision}`,
    decision === 'role' ? { method: 'PUT', body: { role } } : { method: 'POST' },
  );
  if (answer.problem) {
    return { problem: answer.problem };
  }
  revalidatePath('/users');
  const user: User = await answer.response.json();
  return { message: DECISIONS[decision as keyof typeof DECISIONS](user) };
}
