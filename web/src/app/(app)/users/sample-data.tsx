'use client';

import { useActionState } from 'react';
import { askFirst, FormMessage, SubmitButton } from '@/components/form-parts';
import type { FormState } from '@/lib/form-state';
import { resetSampleData } from '../actions';

/** Shown only in demo mode. */
export function SampleData({ onReset }: { onReset: () => void }) {
  const [state, reset] = useActionState(async (): Promise<FormState> => {
    const result = await resetSampleData();
    if (!result.problem) {
      onReset();
    }
    return result;
  }, {});
  return (
    <section className="card" aria-labelledby="sample-data">
      <div>
        <h2 id="sample-data">Sample data</h2>
        <p className="lead">
          FarmSight is in demo mode. A reset brings back the sample users and deletes every other
          account, except the first Super Admin.
        </p>
      </div>
      <FormMessage state={state} />
      <form
        action={reset}
        onSubmit={askFirst("Delete every account that is not a sample? This can't be undone.")}
      >
        <SubmitButton className="button-secondary">Reset sample data</SubmitButton>
      </form>
    </section>
  );
}
