import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { decideAboutUser } from '@/app/(app)/actions';
import { SampleData } from '@/app/(app)/users/sample-data';
import { UserList } from '@/app/(app)/users/user-list';
import UsersPage from '@/app/(app)/users/page';
import { signedIn } from './support/browser';
import { gatewayAnswers, problem } from './support/gateway';
import { ADMIN, KARIM, RAHIM, SALMA } from './support/people';

const PEOPLE = [SALMA, KARIM, RAHIM];

/** What the services say when demo mode is off. */
const NO_DEMO = problem('', 'Not found');

function names() {
  return screen
    .getAllByRole('listitem')
    .map((row) => within(row).getByText(/ /, { selector: '.user-name' }).textContent);
}

test('the page loads every user for a Super Admin', async () => {
  signedIn();
  const sent = gatewayAnswers([200, ADMIN], [200, PEOPLE], [404, NO_DEMO]);

  render(await UsersPage());

  expect(sent.map(({ path }) => path)).toEqual(['/users/me', '/users', '/demo']);
  expect(screen.getAllByRole('listitem')).toHaveLength(3);
  expect(screen.queryByRole('button', { name: 'Reset sample data' })).not.toBeInTheDocument();
});

test('for every other role the page does not exist', async () => {
  signedIn();
  const sent = gatewayAnswers([200, SALMA]);

  await expect(UsersPage()).rejects.toThrow('not found');
  expect(sent).toHaveLength(1);
});

test('in demo mode a Super Admin can reset the sample data, after a question', async () => {
  signedIn();
  const sent = gatewayAnswers([200, ADMIN], [200, PEOPLE], [204], [204]);
  const ask = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
  render(await UsersPage());
  const reset = screen.getByRole('button', { name: 'Reset sample data' });

  await userEvent.click(reset);
  expect(ask).toHaveBeenCalledWith(
    "Delete every account that is not a sample? This can't be undone.",
  );
  expect(sent).toHaveLength(3);

  await userEvent.click(reset);
  expect(await screen.findByText('The sample data is back.')).toBeVisible();
  expect(sent[3]).toMatchObject({ path: '/demo/reset', method: 'POST' });
});

test('after a reset, the result of an earlier decision is gone', async () => {
  signedIn();
  gatewayAnswers([200, ADMIN], [200, PEOPLE], [204], [200, { ...SALMA, status: 'BLOCKED' }], [204]);
  vi.spyOn(window, 'confirm').mockReturnValueOnce(true);
  render(await UsersPage());
  await userEvent.click(screen.getByRole('button', { name: 'Block Salma Begum' }));
  expect(await screen.findByText('Salma Begum can no longer sign in.')).toBeVisible();

  await userEvent.click(screen.getByRole('button', { name: 'Reset sample data' }));

  expect(await screen.findByText('The sample data is back.')).toBeVisible();
  expect(screen.queryByText('Salma Begum can no longer sign in.')).not.toBeInTheDocument();
});

test('a reset that fails is not reported as done', async () => {
  signedIn();
  gatewayAnswers([503, problem('SERVICE_UNAVAILABLE', 'Please try again in a minute.')]);
  vi.spyOn(window, 'confirm').mockReturnValueOnce(true);
  render(<SampleData onReset={vi.fn()} />);

  await userEvent.click(screen.getByRole('button', { name: 'Reset sample data' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('Please try again in a minute.');
  expect(screen.queryByText('The sample data is back.')).not.toBeInTheDocument();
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
