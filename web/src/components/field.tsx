'use client';

import { useId, type ComponentProps, type ReactNode } from 'react';
import type { FormState } from '@/lib/form-state';

type Common = { label: string; name: string; state: FormState; hint?: string };

export function TextField({
  label,
  name,
  state,
  hint,
  ...input
}: Common & ComponentProps<'input'>) {
  return (
    <Labelled {...{ label, name, state, hint }}>
      {(shared) => <input {...input} {...shared} defaultValue={startValue(state, input, name)} />}
    </Labelled>
  );
}

export function SelectField({
  label,
  name,
  state,
  hint,
  ...select
}: Common & ComponentProps<'select'>) {
  const value = startValue(state, select, name);
  return (
    <Labelled {...{ label, name, state, hint }}>
      {/* After a form is sent, React resets a select to its first option. A new key prevents it. */}
      {(shared) => <select key={value} {...select} {...shared} defaultValue={value} />}
    </Labelled>
  );
}

function startValue(
  state: FormState,
  { defaultValue }: { defaultValue?: ComponentProps<'input'>['defaultValue'] },
  name: string,
) {
  return state.values?.[name] ?? (defaultValue as string | undefined);
}

/** A label, the control, a hint, and what was wrong with it. A screen reader reads them together. */
function Labelled({
  label,
  name,
  state,
  hint,
  children,
}: Common & {
  children: (shared: {
    id: string;
    name: string;
    'aria-describedby': string | undefined;
    'aria-invalid': boolean;
  }) => ReactNode;
}) {
  const id = useId();
  const error = state.problem?.fields?.[name];
  const note = error ?? hint;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {children({
        id,
        name,
        'aria-describedby': note ? `${id}-note` : undefined,
        'aria-invalid': error !== undefined,
      })}
      {note && (
        <p id={`${id}-note`} className={error ? 'field-error' : 'field-hint'}>
          {note}
        </p>
      )}
    </div>
  );
}
