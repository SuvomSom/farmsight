import Link from 'next/link';

export default function NotFound() {
  return (
    <main className="notice">
      <h1>There is no such screen</h1>
      <p>The address may be wrong, or your role can&apos;t open it.</p>
      <Link href="/" className="button">
        Go to the start
      </Link>
    </main>
  );
}
