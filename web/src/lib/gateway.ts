import 'server-only';

/** An error from a service, as all of them send it. The screens react to the code. */
export type Problem = {
  status: number;
  code?: string;
  detail: string;
  fields?: Record<string, string>;
};

export type GatewayRequest = {
  method?: 'GET' | 'POST' | 'PUT';
  /** An object is sent as JSON, a form as a file upload. */
  body?: object | FormData;
  token?: string;
};

export const REQUEST_ID = 'x-request-id';
const VISITOR = 'x-forwarded-for';

/**
 * Sends a request to the gateway.
 *
 * @param incoming the headers of the browser's request. Its ID is passed on, so one request can be
 *   followed through every service, and so is the visitor's address, which the gateway counts
 */
export async function sendToGateway(
  path: string,
  { method = 'GET', body, token }: GatewayRequest,
  incoming: Headers,
): Promise<Response> {
  const headers = new Headers();
  for (const name of [REQUEST_ID, VISITOR]) {
    const value = incoming.get(name);
    if (value) {
      headers.set(name, value);
    }
  }
  if (token) {
    headers.set('authorization', `Bearer ${token}`);
  }
  const isForm = body instanceof FormData;
  if (body && !isForm) {
    headers.set('content-type', 'application/json');
  }
  try {
    return await fetch((process.env.GATEWAY_URL ?? 'http://localhost:8080') + path, {
      method,
      headers,
      body: isForm ? body : body && JSON.stringify(body),
      cache: 'no-store',
      signal: AbortSignal.timeout(15_000),
    });
  } catch (failure) {
    console.error(`The gateway does not answer (request ${incoming.get(REQUEST_ID)})`, failure);
    return Response.json(
      {
        code: 'SERVICE_UNAVAILABLE',
        detail: 'FarmSight is not available right now. Please try again soon.',
      },
      { status: 503 },
    );
  }
}

export async function readProblem(response: Response): Promise<Problem> {
  const problem = await response.json().catch(() => null);
  return {
    status: response.status,
    code: problem?.code,
    detail: problem?.detail ?? 'Something went wrong. Please try again.',
    fields: problem?.fields,
  };
}
