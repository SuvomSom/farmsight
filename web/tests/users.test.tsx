import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { decideAboutUser } from '@/app/(app)/actions';
import { UserList } from '@/app/(app)/users/user-list';
import UsersPage from '@/app/(app)/users/page';
import { signedIn } from './support/browser';
import { gatewayAnswers, problem } from './support/gateway';
import { ADMIN, KARIM, RAHIM, SALMA } from './support/people';

const PEOPLE = [SALMA, KARIM, RAHIM];

function names() {
  return screen
    .getAllByRole('listitem')
    .map((row) => within(row).getByText(/ /, { selector: '.user-name' }).textContent);
}

test('the page loads every user for a Super Admin', async () => {
  signedIn();
  const sent = gatewayAnswers([200, ADMIN], [200, PEOPLE]);

  render(await UsersPage());

  expect(sent.map(({ path }) => path)).toEqual(['/users/me', '/users']);
  expect(screen.getAllByRole('listitem')).toHaveLength(3);
});

test('for every other role the page does not exist', async () => {
  signedIn();
  const sent = gatewayAnswers([200, SALMA]);

  await expect(UsersPage()).rejects.toThrow('not found');
  expect(sent).toHaveLength(1);
});

test('people who wait come first, and the list can be filtered', async () => {
  render(<UserList users={PEOPLE} />);
  expect(names()).toEqual(['Rahim Uddin', 'Salma Begum', 'Karim Hossain']);

  await userEvent.click(screen.getByRole('button', { name: 'Blocked (1)' }));
  expect(names()).toEqual(['Karim Hossain']);

  await userEvent.click(screen.getByRole('button', { name: 'Rejected (0)' }));
  expect(screen.getByText('Nobody here.')).toBeVisible();
});

test.each([
  [
    'Approve Rahim Uddin',
    RAHIM,
    'approve',
    { role: 'INVESTOR' },
    'Rahim Uddin can sign in now as Investor.',
  ],
  ['Block Salma Begum', SALMA, 'block', {}, 'Salma Begum can no longer sign in.'],
  ['Unblock Karim Hossain', KARIM, 'unblock', {}, 'Karim Hossain can sign in again.'],
])('%s', async (button, user, address, change, message) => {
  signedIn();
  const sent = gatewayAnswers([200, { ...user, ...change }]);
  render(<UserList users={PEOPLE} />);

  await userEvent.click(screen.getByRole('button', { name: button }));

  expect(await screen.findByText(message)).toBeVisible();
  expect(sent[0]).toMatchObject({ path: `/users/${user.id}/${address}`, method: 'POST' });
});

test('another role is saved only with the button', async () => {
  signedIn();
  const sent = gatewayAnswers([200, { ...SALMA, role: 'MANAGER' }]);
  render(<UserList users={PEOPLE} />);

  await userEvent.selectOptions(screen.getByLabelText('Role of Salma Begum'), 'Manager');
  expect(sent).toHaveLength(0);
  await userEvent.click(screen.getByRole('button', { name: 'Save the role of Salma Begum' }));

  expect(await screen.findByText('Salma Begum is now Manager.')).toBeVisible();
  expect(sent[0]).toMatchObject({
    path: `/users/${SALMA.id}/role`,
    method: 'PUT',
    body: { role: 'MANAGER' },
  });
});

test('rejecting is final, so it is asked first', async () => {
  signedIn();
  const sent = gatewayAnswers([200, { ...RAHIM, status: 'REJECTED' }]);
  const ask = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
  render(<UserList users={PEOPLE} />);
  const reject = screen.getByRole('button', { name: 'Reject Rahim Uddin' });

  await userEvent.click(reject);
  expect(ask).toHaveBeenCalledWith("Reject Rahim Uddin? This can't be undone.");
  expect(sent).toHaveLength(0);

  await userEvent.click(reject);
  expect(await screen.findByText('Rahim Uddin was rejected.')).toBeVisible();
});

test('an account without a phone number shows no empty place', () => {
  render(<UserList users={[{ ...ADMIN, phone: '' }]} />);

  expect(screen.getByText('superadmin, salma@example.com')).toBeVisible();
});

test('a refusal is shown', async () => {
  signedIn();
  gatewayAnswers([409, problem('LAST_SUPER_ADMIN', 'This is the last active Super Admin.')]);
  render(<UserList users={[ADMIN]} />);

  await userEvent.click(screen.getByRole('button', { name: 'Block Nusrat Jahan' }));

  expect(await screen.findByRole('alert')).toHaveTextContent(
    'This is the last active Super Admin.',
  );
});

test.each([
  ['../me', 'approve'],
  [SALMA.id, '../../auth/renew'],
  [SALMA.id, 'constructor'],
])('an invented request never reaches the gateway: %s %s', async (id, decision) => {
  signedIn();
  const sent = gatewayAnswers();
  const form = new FormData();
  form.set('id', id);
  form.set('decision', decision);

  expect((await decideAboutUser({}, form)).problem?.status).toBe(400);
  expect(sent).toHaveLength(0);
});
