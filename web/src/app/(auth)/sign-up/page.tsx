import type { Metadata } from 'next';
import { SignUpForm } from './sign-up-form';

export const metadata: Metadata = { title: 'Ask for an account' };

export default function SignUpPage() {
  return (
    <>
      <h1>Ask for an account</h1>
      <p className="lead">The Super Admin checks every request before the account works.</p>
      <SignUpForm />
    </>
  );
}
