import type { Metadata } from 'next';
import { SignInForm } from './sign-in-form';

export const metadata: Metadata = { title: 'Sign in' };

const MESSAGES: Record<string, string> = {
  'session-ended': 'Your session has ended. Please sign in again.',
  'password-changed': 'Your password has been changed. Sign in with the new one.',
};

export default async function SignInPage({ searchParams }: PageProps<'/sign-in'>) {
  const { message } = await searchParams;
  return (
    <>
      <h1>Sign in</h1>
      {typeof message === 'string' && MESSAGES[message] && (
        <p className="note">{MESSAGES[message]}</p>
      )}
      <SignInForm />
    </>
  );
}
