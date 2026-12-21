// A stand-in for the API's sign-in endpoints, for the admin page tests and the a11y registry
// (spec 0007). It answers like the real API and records every call the web makes.

export interface ApiCall {
  method: string;
  path: string;
  headers: Headers;
  body: string | null;
}

export interface FakeApiOptions {
  /** `down`: every call fails as if the API were unreachable. */
  api?: 'up' | 'down';
  /** What `GET /api/auth/session` answers. */
  session?: 'signedIn' | 'signedOut';
  /** What `POST /api/auth/session` answers. */
  signIn?: 'ok' | 'rejected' | 'forbidden' | 'invalid' | 'rateLimited';
  /** What `DELETE /api/auth/session` answers. */
  signOut?: 'ok' | 'ended' | 'forbidden';
  /** `Retry-After` seconds on a 429. */
  retryAfter?: number;
}

export const FAKE_TOKEN = 'masked-csrf-token-1';
export const FAKE_USERNAME = 'owner';
export const XSRF_COOKIE = 'XSRF-TOKEN=fresh-xsrf; Path=/; Secure; HttpOnly; SameSite=Strict';
export const SESSION_COOKIE = 'SESSION=new-session; Path=/; Secure; HttpOnly; SameSite=Strict';
export const SESSION_GONE = 'SESSION=; Max-Age=0; Path=/; Secure; HttpOnly; SameSite=Strict';

function problem(status: number, extra: Record<string, unknown> = {}, headers?: HeadersInit) {
  const response = Response.json(
    { type: 'about:blank', status, ...extra },
    { status, headers: { 'content-type': 'application/problem+json' } },
  );
  if (headers) for (const [k, v] of new Headers(headers)) response.headers.set(k, v);
  return response;
}

function withCookies(response: Response, ...cookies: string[]): Response {
  for (const cookie of cookies) response.headers.append('set-cookie', cookie);
  return response;
}

export function fakeApi(options: FakeApiOptions = {}) {
  const calls: ApiCall[] = [];
  const fetch: typeof globalThis.fetch = async (input, init) => {
    const url = new URL(typeof input === 'string' || input instanceof URL ? input : input.url);
    const method = (init?.method ?? 'GET').toUpperCase();
    calls.push({
      method,
      path: url.pathname,
      headers: new Headers(init?.headers),
      body: typeof init?.body === 'string' ? init.body : null,
    });
    if (options.api === 'down') throw new TypeError('fetch failed');

    if (url.pathname === '/api/auth/csrf' && method === 'GET') {
      return withCookies(Response.json({ token: FAKE_TOKEN }), XSRF_COOKIE);
    }
    if (url.pathname === '/api/auth/session' && method === 'GET') {
      return options.session === 'signedIn'
        ? Response.json({ username: FAKE_USERNAME })
        : problem(401);
    }
    if (url.pathname === '/api/auth/session' && method === 'POST') {
      switch (options.signIn ?? 'ok') {
        case 'ok':
          return withCookies(
            Response.json({ username: FAKE_USERNAME }),
            SESSION_COOKIE,
            'XSRF-TOKEN=; Max-Age=0; Path=/; Secure; HttpOnly; SameSite=Strict',
          );
        case 'rejected':
          return problem(401);
        case 'forbidden':
          return problem(403);
        case 'invalid':
          return problem(400, {
            errors: [{ field: 'username', message: 'Enter your username' }],
          });
        case 'rateLimited':
          return problem(429, {}, { 'retry-after': String(options.retryAfter ?? 900) });
      }
    }
    if (url.pathname === '/api/auth/session' && method === 'DELETE') {
      switch (options.signOut ?? 'ok') {
        case 'ok':
          return withCookies(new Response(null, { status: 204 }), SESSION_GONE);
        case 'ended':
          return problem(401);
        case 'forbidden':
          return problem(403);
      }
    }
    return problem(404);
  };
  return { fetch, calls };
}

/** A browser's sign-in form post. */
export function formPost(
  url: string,
  fields: Record<string, string>,
  headers: Record<string, string> = {},
): Request {
  return new Request(url, {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded', ...headers },
    body: new URLSearchParams(fields).toString(),
  });
}
