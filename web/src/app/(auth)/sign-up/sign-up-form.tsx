'use client';

import Link from 'next/link';
import { useActionState } from 'react';
import { SelectField, TextField } from '@/components/field';
import { FormMessage, SubmitButton } from '@/components/form-parts';
import { ROLE_NAMES, ROLES_TO_APPLY_FOR } from '@/lib/users';
import { signUp } from '../actions';

export function SignUpForm() {
  const [state, send] = useActionState(signUp, {});
  return (
    <form action={send} className="form">
      <TextField label="Full name" name="fullName" state={state} required autoComplete="name" />
      <TextField
        label="Email"
        name="email"
        state={state}
        type="email"
        required
        autoComplete="email"
        hint="A code is sent here if you forget your password."
      />
      <TextField label="Phone" name="phone" state={state} type="tel" required autoComplete="tel" />
      <SelectField label="Role" name="requestedRole" state={state} defaultValue="" required>
        <option value="" disabled>
          Choose a role
        </option>
        {ROLES_TO_APPLY_FOR.map((role) => (
          <option key={role} value={role}>
            {ROLE_NAMES[role]}
          </option>
        ))}
      </SelectField>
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
        autoComplete="new-password"
        hint="At least 10 characters, without your username."
      />
      <FormMessage state={state} />
      <SubmitButton>Send request</SubmitButton>
      <p>
        Already have an account? <Link href="/sign-in">Sign in</Link>
      </p>
    </form>
  );
}
