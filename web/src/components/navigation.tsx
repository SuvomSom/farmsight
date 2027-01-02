'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';

/** Shows each role only the screens it can open. The services refuse the others in any case. */
export function Navigation({ isSuperAdmin }: { isSuperAdmin: boolean }) {
  const pathname = usePathname();
  const links = [
    ...(isSuperAdmin ? [{ href: '/users', label: 'Users and roles' }] : []),
    { href: '/profile', label: 'My profile' },
  ];
  return (
    <nav aria-label="Main">
      {links.map(({ href, label }) => (
        <Link key={href} href={href} aria-current={pathname === href ? 'page' : undefined}>
          {label}
        </Link>
      ))}
    </nav>
  );
}
