import { vi } from 'vitest';

export type Sent = { path: string; method: string; headers: Headers; body: unknown };

/** Stands in for the gateway. It answers in this order and keeps what was sent. */
export function gatewayAnswers(...answers: [status: number, body?: unknown][]): Sent[] {
  const sent: Sent[] = [];
  vi.stubGlobal('fetch', async (address: string, request: RequestInit) => {
    sent.push({
      path: address.replace('http://localhost:8080', ''),
      method: request.method!,
      headers: request.headers as Headers,
      body: typeof request.body === 'string' ? JSON.parse(request.body) : request.body,
    });
    const answer = answers.shift();
    if (!answer) {
      throw new Error(`No answer was prepared for ${address}`);
    }
    const [status, body] = answer;
    return body === undefined ? new Response(null, { status }) : Response.json(body, { status });
  });
  return sent;
}

export function problem(code: string, detail: string, fields?: Record<string, string>) {
  return { code, detail, fields };
}
