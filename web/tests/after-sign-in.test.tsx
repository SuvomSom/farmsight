import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { signOut } from '@/app/(app)/actions';
import AppLayout from '@/app/(app)/layout';
import ProfilePage from '@/app/(app)/profile/page';
import ErrorScreen from '@/app/error';
import StartPage from '@/app/page';
import { browser, signedIn } from './support/browser';
import { gatewayAnswers, problem } from './support/gateway';
import { ADMIN, SALMA } from './support/people';

async function openProfile(user = SALMA) {
  signedIn();
  gatewayAnswers([200, user]);
  render(await ProfilePage());
}

test.each([
  ['a Super Admin starts at the users', ADMIN, '/users'],
  ['everyone else starts at their profile', SALMA, '/profile'],
])('%s', async (_, user, address) => {
  signedIn();
  gatewayAnswers([200, user]);

  await expect(StartPage()).rejects.toThrow(`redirect to ${address}`);
});

test.each([
  [ADMIN, ['Users and roles', 'My profile'], 'Signed in as Nusrat Jahan, Super Admin'],
  [SALMA, ['My profile'], 'Signed in as Salma Begum, Owner'],
])('the menu shows only what the role can open', async (user, links, signedInAs) => {
  signedIn();
  browser.pathname = '/profile';
  gatewayAnswers([200, user]);

  render(await AppLayout({ children: <p>Screen</p>, params: Promise.resolve({}) }));

  expect(screen.getAllByRole('link').map((link) => link.textContent)).toEqual(links);
  expect(screen.getByRole('link', { current: 'page' })).toHaveTextContent('My profile');
  expect(screen.getByText(signedInAs)).toBeVisible();
});

test('signing out removes the cookie', async () => {
  signedIn();

  await expect(signOut()).rejects.toThrow('redirect to /sign-in');

  expect(browser.cookies.get('session')).toBeUndefined();
});

test('details are saved without a password when the email stays the same', async () => {
  await openProfile();
  expect(screen.queryByLabelText('Current password')).toBeNull();
  const sent = gatewayAnswers([200, SALMA]);

  const phone = screen.getByLabelText('Phone');
  await userEvent.clear(phone);
  await userEvent.type(phone, '01800000000');
  await userEvent.click(screen.getByRole('button', { name: 'Save details' }));

  expect(await screen.findByText('Details saved.')).toBeVisible();
  expect(sent[0]).toMatchObject({
    path: '/users/me',
    method: 'PUT',
    body: {
      fullName: 'Salma Begum',
      email: 'salma@example.com',
      phone: '01800000000',
      currentPassword: null,
    },
  });
});

test('a new email asks for the password, and a wrong one keeps what was typed', async () => {
  await openProfile();
  const sent = gatewayAnswers([
    403,
    problem('PASSWORD_NEEDED', 'Enter your password to change the email.'),
  ]);

  const email = screen.getByLabelText('Email');
  await userEvent.clear(email);
  await userEvent.type(email, 'new@example.com');
  await userEvent.type(screen.getByLabelText('Current password'), 'wrong');
  await userEvent.click(screen.getByRole('button', { name: 'Save details' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('Enter your password');
  expect(email).toHaveValue('new@example.com');
  expect(screen.getByLabelText('Current password')).toHaveValue('');
  expect(sent[0].body).toMatchObject({ email: 'new@example.com', currentPassword: 'wrong' });
});

test('a large photo is made small before it is sent', async () => {
  vi.stubGlobal('createImageBitmap', async () => ({ width: 4000, height: 3000 }));
  const drawn = vi.fn();
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue({
    fillRect: vi.fn(),
    drawImage: drawn,
  } as unknown as CanvasRenderingContext2D & ImageBitmapRenderingContext & WebGLRenderingContext);
  vi.spyOn(HTMLCanvasElement.prototype, 'toBlob').mockImplementation((done) =>
    done(new Blob(['small'], { type: 'image/jpeg' })),
  );
  await openProfile({ ...SALMA, hasPhoto: true });
  const before = screen.getByRole('img').getAttribute('src');
  const sent = gatewayAnswers([204]);

  await userEvent.upload(
    screen.getByLabelText('Change the photo'),
    new File(['large'], 'me.jpg', { type: 'image/jpeg' }),
  );

  expect(await screen.findByText('Photo saved.')).toBeVisible();
  expect(drawn).toHaveBeenCalledWith(expect.anything(), 0, 0, 512, 384);
  expect(sent[0]).toMatchObject({ path: '/users/me/photo', method: 'PUT' });
  expect((sent[0].body as FormData).get('photo')).toMatchObject({ type: 'image/jpeg', size: 5 });
  await waitFor(() => expect(screen.getByRole('img').getAttribute('src')).not.toBe(before));
});

test('a file that is not a picture is not sent', async () => {
  vi.stubGlobal('createImageBitmap', async () => {
    throw new Error('not an image');
  });
  await openProfile();
  const sent = gatewayAnswers();

  await userEvent.upload(
    screen.getByLabelText('Add a photo'),
    new File(['text'], 'me.png', { type: 'image/png' }),
  );

  expect(await screen.findByRole('alert')).toHaveTextContent('Use a JPEG or PNG photo.');
  expect(sent).toHaveLength(0);
});

test('the error screen offers another try', async () => {
  const reset = vi.fn();
  render(<ErrorScreen error={new Error('secret detail')} reset={reset} />);

  await userEvent.click(screen.getByRole('button', { name: 'Try again' }));

  expect(reset).toHaveBeenCalled();
  expect(screen.queryByText(/secret detail/)).toBeNull();
});
