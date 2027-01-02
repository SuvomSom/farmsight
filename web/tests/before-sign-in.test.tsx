import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { askForResetCode, setNewPassword, signIn, signUp } from '@/app/(auth)/actions';
import { ForgotPasswordForms } from '@/app/(auth)/forgot-password/forgot-password-forms';
import PendingPage from '@/app/(auth)/pending/page';
import SignInPage from '@/app/(auth)/sign-in/page';
import SignUpPage from '@/app/(auth)/sign-up/page';
import { browser, signInAnswer } from './support/browser';
import { gatewayAnswers, problem } from './support/gateway';

function formOf(values: Record<string, string>) {
  const form = new FormData();
  Object.entries(values).forEach(([name, value]) => form.set(name, value));
  return form;
}

function signInPage(message?: string) {
  return SignInPage({
    params: Promise.resolve({}),
    searchParams: Promise.resolve({ message }),
  });
}

test('signing in saves the token in a cookie that scripts can not read', async () => {
  const answer = signInAnswer();
  const sent = gatewayAnswers([200, answer]);

  await expect(
    signIn({}, formOf({ username: 'salma', password: 'correct horse battery' })),
  ).rejects.toThrow('redirect to /');

  expect(sent[0]).toMatchObject({
    path: '/auth/sign-in',
    method: 'POST',
    body: { username: 'salma', password: 'correct horse battery' },
  });
  expect(browser.cookies.get('session')).toMatchObject({
    value: answer.token,
    httpOnly: true,
    sameSite: 'lax',
  });
});

test('a wrong password is explained, and the username stays in the form', async () => {
  gatewayAnswers([401, problem('SIGN_IN_FAILED', 'The username or password is wrong.')]);
  render(await signInPage());

  await userEvent.type(screen.getByLabelText('Username'), 'salma');
  await userEvent.type(screen.getByLabelText('Password'), 'wrong');
  await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('The username or password is wrong.');
  expect(screen.getByLabelText('Username')).toHaveValue('salma');
  expect(screen.getByLabelText('Password')).toHaveValue('');
});

test('someone who waits for approval sees the waiting screen', async () => {
  gatewayAnswers([403, problem('ACCOUNT_PENDING', 'This account is waiting for approval.')]);

  await expect(signIn({}, formOf({ username: 'rahim', password: 'x' }))).rejects.toThrow(
    'redirect to /pending',
  );
  render(<PendingPage />);
  expect(screen.getByRole('heading')).toHaveTextContent('waiting for approval');
});

test('the sign-in screen explains why someone is back, but shows no text from the address', async () => {
  const { unmount } = render(await signInPage('session-ended'));
  expect(screen.getByText('Your session has ended. Please sign in again.')).toBeVisible();
  unmount();

  render(await signInPage('Call this number'));
  expect(screen.queryByText('Call this number')).toBeNull();
});

test('a mistake in the sign-up form is shown at its field and nothing has to be typed again', async () => {
  const sent = gatewayAnswers([
    400,
    problem('INVALID_FIELDS', 'Some fields are not valid.', {
      phone: 'Use 10 to 15 digits, with or without a + in front.',
    }),
  ]);
  render(<SignUpPage />);

  await userEvent.type(screen.getByLabelText('Full name'), 'Rahim Uddin');
  await userEvent.type(screen.getByLabelText('Email'), 'rahim@example.com');
  await userEvent.type(screen.getByLabelText('Phone'), '017');
  await userEvent.selectOptions(screen.getByLabelText('Role'), 'Investor');
  await userEvent.type(screen.getByLabelText('Username'), 'rahim');
  await userEvent.type(screen.getByLabelText('Password'), 'correct horse battery');
  await userEvent.click(screen.getByRole('button', { name: 'Send request' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('Some fields are not valid.');
  const phone = screen.getByLabelText('Phone');
  expect(phone).toBeInvalid();
  expect(phone).toHaveAccessibleDescription('Use 10 to 15 digits, with or without a + in front.');
  expect(phone).toHaveValue('017');
  expect(screen.getByLabelText('Full name')).toHaveValue('Rahim Uddin');
  expect(screen.getByLabelText('Role')).toHaveValue('INVESTOR');
  expect(screen.getByLabelText('Password')).toHaveValue('');
  expect(sent[0].body).toEqual({
    fullName: 'Rahim Uddin',
    email: 'rahim@example.com',
    phone: '017',
    requestedRole: 'INVESTOR',
    username: 'rahim',
    password: 'correct horse battery',
  });
});

test('Super Admin is not among the roles to apply for', () => {
  render(<SignUpPage />);

  expect(screen.queryByRole('option', { name: 'Super Admin' })).toBeNull();
});

test('after signing up, the waiting screen follows', async () => {
  gatewayAnswers([201, {}]);

  await expect(signUp({}, formOf({ username: 'rahim' }))).rejects.toThrow('redirect to /pending');
});

test('a forgotten password: first the email, then the code', async () => {
  const sent = gatewayAnswers(
    [202],
    [400, problem('RESET_CODE_INVALID', 'This code is wrong, used or too old.')],
  );
  render(<ForgotPasswordForms />);

  await userEvent.type(screen.getByLabelText('Email'), 'salma@example.com');
  await userEvent.click(screen.getByRole('button', { name: 'Send code' }));
  await userEvent.type(await screen.findByLabelText('8-digit code'), '12345678');
  await userEvent.type(screen.getByLabelText('New password'), 'another long password');
  await userEvent.click(screen.getByRole('button', { name: 'Save new password' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('This code is wrong');
  expect(screen.getByLabelText('8-digit code')).toHaveValue('12345678');
  expect(sent.map(({ path, body }) => ({ path, body }))).toEqual([
    { path: '/auth/password-reset', body: { email: 'salma@example.com' } },
    {
      path: '/auth/password-reset/confirm',
      body: {
        email: 'salma@example.com',
        resetCode: '12345678',
        newPassword: 'another long password',
      },
    },
  ]);
});

test('after a new password, the sign-in screen follows', async () => {
  gatewayAnswers([204]);

  await expect(setNewPassword({}, formOf({}))).rejects.toThrow(
    'redirect to /sign-in?message=password-changed',
  );
});

test('when no code can be sent, the email form stays and says so', async () => {
  gatewayAnswers([503, problem('TOO_BUSY', 'Please try again in a minute.')]);

  const state = await askForResetCode({}, formOf({ email: 'salma@example.com' }));

  expect(state.problem?.detail).toBe('Please try again in a minute.');
});
