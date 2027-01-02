export type Role = 'SUPER_ADMIN' | 'OWNER' | 'MANAGER' | 'INVESTOR' | 'STAFF';
export type UserStatus = 'PENDING' | 'ACTIVE' | 'REJECTED' | 'BLOCKED';

export type User = {
  id: string;
  username: string;
  fullName: string;
  email: string;
  phone: string;
  requestedRole: Role | null;
  role: Role | null;
  status: UserStatus;
  hasPhoto: boolean;
};

export const ROLE_NAMES: Record<Role, string> = {
  SUPER_ADMIN: 'Super Admin',
  OWNER: 'Owner',
  MANAGER: 'Manager',
  INVESTOR: 'Investor',
  STAFF: 'Staff',
};

/** Nobody can apply to be a Super Admin. */
export const ROLES_TO_APPLY_FOR: Role[] = ['OWNER', 'MANAGER', 'INVESTOR', 'STAFF'];

export const STATUS_NAMES: Record<UserStatus, string> = {
  PENDING: 'Waiting',
  ACTIVE: 'Active',
  BLOCKED: 'Blocked',
  REJECTED: 'Rejected',
};

export function initials(fullName: string): string {
  const words = fullName.trim().split(/\s+/);
  return words
    .slice(0, 2)
    .map((word) => word.charAt(0).toUpperCase())
    .join('');
}
