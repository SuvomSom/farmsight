import type { Metadata } from 'next';
import { notFound } from 'next/navigation';
import { currentUser, load } from '@/lib/api';
import type { User } from '@/lib/users';
import { UserList } from './user-list';

export const metadata: Metadata = { title: 'Users and roles' };

export default async function UsersPage() {
  if ((await currentUser()).role !== 'SUPER_ADMIN') {
    notFound();
  }
  return (
    <>
      <header>
        <h1>Users and roles</h1>
        <p className="lead">The Super Admin decides who can sign in and what they can do.</p>
      </header>
      <UserList users={await load<User[]>('/users')} />
    </>
  );
}
