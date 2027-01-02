import type { NextConfig } from 'next';

const nextConfig: NextConfig = {
  poweredByHeader: false,
  // Otherwise "next dev" writes a file with instructions for AI tools, AGENTS.md, into this folder.
  agentRules: false,
  experimental: { agentUpgrade: false },
  async headers() {
    return [
      {
        source: '/:path*',
        headers: [
          // No other website may show these screens inside its own page.
          {
            key: 'Content-Security-Policy',
            value: "frame-ancestors 'none'; form-action 'self'; base-uri 'self'; object-src 'none'",
          },
          { key: 'X-Content-Type-Options', value: 'nosniff' },
          { key: 'Referrer-Policy', value: 'same-origin' },
        ],
      },
    ];
  },
};

export default nextConfig;
