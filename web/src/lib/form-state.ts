import type { Problem } from './gateway';

/** What a form shows after it was sent. */
export type FormState = {
  problem?: Problem;
  /** What the user typed, so a mistake doesn't empty the form. Never contains a password. */
  values?: Record<string, string>;
  message?: string;
};

export function textOf(form: FormData, name: string): string {
  const value = form.get(name);
  return typeof value === 'string' ? value : '';
}

export function textsOf<Name extends string>(
  form: FormData,
  names: readonly Name[],
): Record<Name, string> {
  return Object.fromEntries(names.map((name) => [name, textOf(form, name)])) as Record<
    Name,
    string
  >;
}
