import type { User } from '@/lib/users';

export const SALMA: User = {
  id: '11111111-1111-4111-8111-111111111111',
  username: 'salma',
  fullName: 'Salma Begum',
  email: 'salma@example.com',
  phone: '01700000000',
  requestedRole: 'OWNER',
  role: 'OWNER',
  status: 'ACTIVE',
  hasPhoto: false,
};

export const RAHIM: User = {
  ...SALMA,
  id: '22222222-2222-4222-8222-222222222222',
  username: 'rahim',
  fullName: 'Rahim Uddin',
  email: 'rahim@example.com',
  requestedRole: 'INVESTOR',
  role: null,
  status: 'PENDING',
};

export const KARIM: User = {
  ...SALMA,
  id: '33333333-3333-4333-8333-333333333333',
  username: 'karim',
  fullName: 'Karim Hossain',
  email: 'karim@example.com',
  role: 'STAFF',
  status: 'BLOCKED',
};

export const ADMIN: User = {
  ...SALMA,
  id: '44444444-4444-4444-8444-444444444444',
  username: 'superadmin',
  fullName: 'Nusrat Jahan',
  requestedRole: null,
  role: 'SUPER_ADMIN',
};
