import { callAsUser } from '@/lib/api';

/** One's own photo. The browser can't ask the gateway itself, because it never sees the token. */
export async function GET() {
  const answer = await callAsUser('/users/me/photo');
  if (answer.problem) {
    return new Response(null, { status: answer.problem.status });
  }
  return new Response(answer.response.body, {
    headers: {
      'Content-Type': answer.response.headers.get('content-type') ?? 'application/octet-stream',
      'Cache-Control': 'private, no-store',
    },
  });
}
