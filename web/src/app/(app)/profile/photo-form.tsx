'use client';

import { useId, useState, useTransition } from 'react';
import { FormMessage } from '@/components/form-parts';
import type { FormState } from '@/lib/form-state';
import { shrinkPhoto } from '@/lib/shrink-photo';
import { savePhoto } from '../actions';

type Props = { hasPhoto: boolean; initials: string };

export function PhotoForm({ hasPhoto, initials }: Props) {
  const id = useId();
  const [state, setState] = useState<FormState>({});
  const [isSaving, startSaving] = useTransition();
  /** Part of the address, so the browser asks for the new photo after each change. */
  const [version, setVersion] = useState(0);

  const save = (file: File | undefined) => {
    if (!file) {
      return;
    }
    startSaving(async () => {
      const photo = await shrinkPhoto(file);
      if (!photo) {
        setState({ problem: { status: 400, detail: 'Use a JPEG or PNG photo.' } });
        return;
      }
      const form = new FormData();
      form.set('photo', photo, 'photo.jpg');
      setState(await savePhoto(form));
      setVersion((current) => current + 1);
    });
  };

  return (
    <div className="photo">
      <div className="photo-circle">
        {hasPhoto ? (
          // Private and already small, so the image optimizer must not fetch or keep it.
          // eslint-disable-next-line @next/next/no-img-element
          <img src={`/api/photo?version=${version}`} alt="Your profile photo" />
        ) : (
          <span aria-hidden="true">{initials}</span>
        )}
      </div>
      <div className="field">
        <label htmlFor={id}>{hasPhoto ? 'Change the photo' : 'Add a photo'}</label>
        <input
          id={id}
          type="file"
          accept="image/jpeg,image/png"
          disabled={isSaving}
          onChange={(event) => save(event.target.files?.[0])}
        />
        <FormMessage state={isSaving ? { message: 'Saving...' } : state} />
      </div>
    </div>
  );
}
