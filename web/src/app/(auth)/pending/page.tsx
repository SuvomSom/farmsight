import type { Metadata } from 'next';
import Link from 'next/link';

export const metadata: Metadata = { title: 'Waiting for approval' };

export default function PendingPage() {
  return (
    <>
      <h1>Your account is waiting for approval</h1>
      <p className="lead">
        The Super Admin has your request. You can sign in with your username and password as soon as
        it is approved.
      </p>
      <Link href="/sign-in" className="button">
        Back to sign in
      </Link>
    </>
  );
}
