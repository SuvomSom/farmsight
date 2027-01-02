'use client';

import { useFormStatus } from 'react-dom';
import type { ComponentProps, FormEvent } from 'react';
import type { FormState } from '@/lib/form-state';

/** Can't be pressed twice while the form is being sent. */
export function SubmitButton({ className = '', ...button }: ComponentProps<'button'>) {
  const { pending } = useFormStatus();
  return <button type="submit" {...button} className={`button ${className}`} disabled={pending} />;
}

/** For "onSubmit" of a form that can't be undone: it is sent only if the user agrees. */
export function askFirst(question: string) {
  return (event: FormEvent) => {
    if (!window.confirm(question)) {
      event.preventDefault();
    }
  };
}

/** The result of a form. A screen reader announces it. */
export function FormMessage({ state }: { state: FormState }) {
  if (state.problem) {
    return (
      <p role="alert" className="message message-bad">
        {state.problem.detail}
      </p>
    );
  }
  return (
    <p role="status" className="message message-good">
      {state.message}
    </p>
  );
}
