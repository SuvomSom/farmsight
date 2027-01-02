'use client';

import { useActionState, useState } from 'react';
import { TextField } from '@/components/field';
import { FormMessage, SubmitButton } from '@/components/form-parts';
import type { User } from '@/lib/users';
import { saveProfile } from '../actions';

export function ProfileForm({
  fullName,
  email,
  phone,
}: Pick<User, 'fullName' | 'email' | 'phone'>) {
  const [state, send] = useActionState(saveProfile, {});
  const [typedEmail, setTypedEmail] = useState(email);
  const newEmail = typedEmail.trim().toLowerCase() !== email;
  return (
    <form action={send} className="form">
      <TextField
        label="Full name"
        name="fullName"
        state={state}
        defaultValue={fullName}
        required
        autoComplete="name"
      />
      <TextField
        label="Email"
        name="email"
        state={state}
        defaultValue={email}
        onChange={(event) => setTypedEmail(event.target.value)}
        type="email"
        required
        autoComplete="email"
      />
      {newEmail && (
        <TextField
          label="Current password"
          name="currentPassword"
          state={state}
          type="password"
          required
          autoComplete="current-password"
          hint="Needed to change the email, because reset codes are sent there."
        />
      )}
      <TextField
        label="Phone"
        name="phone"
        state={state}
        defaultValue={phone}
        type="tel"
        required
        autoComplete="tel"
      />
      <FormMessage state={state} />
      <SubmitButton>Save details</SubmitButton>
    </form>
  );
}
