'use client';

import { useState } from 'react';
import type { User } from '@/lib/users';
import { SampleData } from './sample-data';
import { UserList } from './user-list';

export function UsersScreen({ users, demoMode }: { users: User[]; demoMode: boolean }) {
  const [resets, setResets] = useState(0);
  return (
    <>
      {/* A new key starts the list again. Otherwise it still shows the result of a decision that
          the reset has undone. */}
      <UserList key={resets} users={users} />
      {demoMode && <SampleData onReset={() => setResets((count) => count + 1)} />}
    </>
  );
}
