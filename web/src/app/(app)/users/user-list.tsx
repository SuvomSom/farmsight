'use client';

import { useActionState, useState, type FormEvent } from 'react';
import { FormMessage, SubmitButton } from '@/components/form-parts';
import { initials, ROLE_NAMES, STATUS_NAMES, type User, type UserStatus } from '@/lib/users';
import { decideAboutUser } from '../actions';

/** People who wait come first, because they need a decision. */
const ORDER: UserStatus[] = ['PENDING', 'ACTIVE', 'BLOCKED', 'REJECTED'];

export function UserList({ users }: { users: User[] }) {
  const [state, decide] = useActionState(decideAboutUser, {});
  const [filter, setFilter] = useState<UserStatus | null>(null);
  const shown = ORDER.filter((status) => filter === null || filter === status).flatMap((status) =>
    users.filter((user) => user.status === status),
  );

  return (
    <section className="card" aria-label="Users">
      <div className="filters" role="group" aria-label="Show">
        {[null, ...ORDER].map((status) => (
          <button
            key={status ?? 'ALL'}
            type="button"
            aria-pressed={filter === status}
            onClick={() => setFilter(status)}
          >
            {status ? STATUS_NAMES[status] : 'All'} (
            {status ? users.filter((user) => user.status === status).length : users.length})
          </button>
        ))}
      </div>
      <FormMessage state={state} />
      {shown.length === 0 ? (
        <p className="lead">Nobody here.</p>
      ) : (
        <ul className="users">
          {shown.map((user) => (
            <UserRow key={user.id} user={user} decide={decide} />
          ))}
        </ul>
      )}
    </section>
  );
}

function UserRow({ user, decide }: { user: User; decide: (form: FormData) => void }) {
  return (
    <li>
      <span aria-hidden="true" className="initials">
        {initials(user.fullName)}
      </span>
      <div className="user-about">
        <p className="user-name">{user.fullName}</p>
        <p>{[user.username, user.email, user.phone].filter(Boolean).join(', ')}</p>
      </div>
      <p className={`user-status user-status-${user.status.toLowerCase()}`}>
        {STATUS_NAMES[user.status]}
        {user.status === 'PENDING' && ` to be ${ROLE_NAMES[user.requestedRole!]}`}
      </p>
      <div className="user-actions">
        {user.status === 'PENDING' && (
          <>
            <Decision {...{ user, decide }} decision="approve" label="Approve" />
            <Decision
              {...{ user, decide }}
              decision="reject"
              label="Reject"
              secondary
              question={`Reject ${user.fullName}? This can't be undone.`}
            />
          </>
        )}
        {user.status === 'ACTIVE' && (
          <>
            <RoleForm {...{ user, decide }} />
            <Decision {...{ user, decide }} decision="block" label="Block" secondary />
          </>
        )}
        {user.status === 'BLOCKED' && (
          <Decision {...{ user, decide }} decision="unblock" label="Unblock" secondary />
        )}
      </div>
    </li>
  );
}

type DecisionProps = {
  user: User;
  decide: (form: FormData) => void;
  decision: string;
  label: string;
  secondary?: boolean;
  /** Asked first when the decision is final. */
  question?: string;
};

function Decision({ user, decide, decision, label, secondary, question }: DecisionProps) {
  const ask = (event: FormEvent) => {
    if (question && !window.confirm(question)) {
      event.preventDefault();
    }
  };
  return (
    <form action={decide} onSubmit={ask}>
      <input type="hidden" name="id" value={user.id} />
      <input type="hidden" name="decision" value={decision} />
      <SubmitButton
        className={secondary ? 'button-secondary' : ''}
        aria-label={`${label} ${user.fullName}`}
      >
        {label}
      </SubmitButton>
    </form>
  );
}

function RoleForm({ user, decide }: { user: User; decide: (form: FormData) => void }) {
  return (
    <form action={decide} className="role-form">
      <input type="hidden" name="id" value={user.id} />
      <input type="hidden" name="decision" value="role" />
      <select
        key={user.role}
        name="role"
        defaultValue={user.role!}
        aria-label={`Role of ${user.fullName}`}
      >
        {Object.entries(ROLE_NAMES).map(([role, name]) => (
          <option key={role} value={role}>
            {name}
          </option>
        ))}
      </select>
      <SubmitButton className="button-secondary" aria-label={`Save the role of ${user.fullName}`}>
        Save role
      </SubmitButton>
    </form>
  );
}
