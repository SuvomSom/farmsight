import type { Metadata } from 'next';
import { currentUser } from '@/lib/api';
import { initials, ROLE_NAMES } from '@/lib/users';
import { PhotoForm } from './photo-form';
import { ProfileForm } from './profile-form';

export const metadata: Metadata = { title: 'My profile' };

export default async function ProfilePage() {
  const user = await currentUser();
  return (
    <>
      <header>
        <h1>My profile</h1>
        <p className="lead">
          Your username is {user.username} and your role is {ROLE_NAMES[user.role!]}.
        </p>
      </header>
      <section className="card card-narrow">
        <h2>Photo</h2>
        <PhotoForm hasPhoto={user.hasPhoto} initials={initials(user.fullName)} />
      </section>
      <section className="card card-narrow">
        <h2>Personal details</h2>
        <ProfileForm fullName={user.fullName} email={user.email} phone={user.phone} />
      </section>
    </>
  );
}
