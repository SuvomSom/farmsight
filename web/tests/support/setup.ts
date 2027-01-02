import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach, beforeEach, vi } from 'vitest';
import { browser } from './browser';

// What Next.js provides while it answers a request.
vi.mock('next/headers', () => ({
  cookies: async () => browser.cookies,
  headers: async () => browser.headers,
}));
vi.mock('next/cache', () => ({ revalidatePath: vi.fn() }));
vi.mock('next/navigation', () => ({
  redirect: (address: string) => {
    throw new Error(`redirect to ${address}`);
  },
  notFound: () => {
    throw new Error('not found');
  },
  usePathname: () => browser.pathname,
}));

beforeEach(() => browser.reset());
afterEach(cleanup);
