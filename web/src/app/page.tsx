import { redirect } from 'next/navigation';
import { currentUser } from '@/lib/api';

/** Each role starts at the screen it needs first. The farm's dashboard takes this place later. */
export default async function StartPage() {
  const user = await currentUser();
  redirect(user.role === 'SUPER_ADMIN' ? '/users' : '/profile');
}
