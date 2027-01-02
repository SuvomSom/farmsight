'use client';

import Link from 'next/link';
import { useActionState } from 'react';
import { TextField } from '@/components/field';
import { FormMessage, SubmitButton } from '@/components/form-parts';
import { askForResetCode, setNewPassword } from '../actions';

/** First the email address, then the code that was sent to it. */
export function ForgotPasswordForms() {
  const [asked, ask] = useActionState(askForResetCode, {});
  const email = asked.values?.email;

  if (email && !asked.problem) {
    return <NewPasswordForm email={email} />;
  }
  return (
    <>
      <h1>Reset your password</h1>
      <form action={ask} className="form">
        <TextField
          label="Email"
          name="email"
          state={asked}
          type="email"
          required
          autoComplete="email"
        />
        <FormMessage state={asked} />
        <SubmitButton>Send code</SubmitButton>
        <p>
          <Link href="/sign-in">Back to sign in</Link>
        </p>
      </form>
    </>
  );
}

function NewPasswordForm({ email }: { email: string }) {
  const [state, send] = useActionState(setNewPassword, {});
  return (
    <>
      <h1>Enter the code</h1>
      <p className="lead">
        If {email} has an account, an email with an 8-digit code is on its way. The code works for
        10 minutes.
      </p>
      <form action={send} className="form">
        <input type="hidden" name="email" value={email} />
        <TextField
          label="8-digit code"
          name="resetCode"
          state={state}
          required
          inputMode="numeric"
          autoComplete="one-time-code"
          className="code"
        />
        <TextField
          label="New password"
          name="newPassword"
          state={state}
          type="password"
          required
          autoComplete="new-password"
          hint="At least 10 characters, without your username."
        />
        <FormMessage state={state} />
        <SubmitButton>Save new password</SubmitButton>
        <p>
          <Link href="/sign-in">Back to sign in</Link>
        </p>
      </form>
    </>
  );
}
