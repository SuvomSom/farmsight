import { Navigation } from '@/components/navigation';
import { currentUser } from '@/lib/api';
import { ROLE_NAMES } from '@/lib/users';
import { signOut } from './actions';

export default async function AppLayout({ children }: LayoutProps<'/'>) {
  const user = await currentUser();
  return (
    <div className="app">
      <div className="side">
        <p className="side-brand">FarmSight</p>
        <Navigation isSuperAdmin={user.role === 'SUPER_ADMIN'} />
        <form action={signOut} className="side-user">
          <p>
            Signed in as {user.fullName}, {ROLE_NAMES[user.role!]}
          </p>
          <button type="submit" className="link-button">
            Sign out
          </button>
        </form>
      </div>
      <main className="app-main">{children}</main>
    </div>
  );
}
