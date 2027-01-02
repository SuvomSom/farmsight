import type { Metadata } from 'next';
import { ForgotPasswordForms } from './forgot-password-forms';

export const metadata: Metadata = { title: 'Reset your password' };

export default function ForgotPasswordPage() {
  return <ForgotPasswordForms />;
}
