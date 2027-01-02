import type { Metadata } from 'next';
import { notFound } from 'next/navigation';
import { callAsUser, currentUser, load } from '@/lib/api';
import type { User } from '@/lib/users';
import { UsersScreen } from './users-screen';

export const metadata: Metadata = { title: 'Users and roles' };

export default async function UsersPage() {
  if ((await currentUser()).role !== 'SUPER_ADMIN') {
    notFound();
  }
  const [users, demo] = await Promise.all([load<User[]>('/users'), callAsUser('/demo')]);
  return (
    <>
      <header>
        <h1>Users and roles</h1>
        <p className="lead">The Super Admin decides who can sign in and what they can do.</p>
      </header>
      {/* The address exists only in demo mode. */}
      <UsersScreen users={users} demoMode={!demo.problem} />
    </>
  );
}
