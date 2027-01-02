'use client';

import Link from 'next/link';
import { useActionState } from 'react';
import { TextField } from '@/components/field';
import { FormMessage, SubmitButton } from '@/components/form-parts';
import { signIn } from '../actions';

export function SignInForm() {
  const [state, send] = useActionState(signIn, {});
  return (
    <form action={send} className="form">
      <TextField
        label="Username"
        name="username"
        state={state}
        required
        autoComplete="username"
        autoCapitalize="none"
      />
      <TextField
        label="Password"
        name="password"
        state={state}
        type="password"
        required
        autoComplete="current-password"
      />
      <FormMessage state={state} />
      <SubmitButton>Sign in</SubmitButton>
      <p>
        <Link href="/forgot-password">Forgot password?</Link>
      </p>
      <p>
        New here? <Link href="/sign-up">Ask for an account</Link>
      </p>
    </form>
  );
}
