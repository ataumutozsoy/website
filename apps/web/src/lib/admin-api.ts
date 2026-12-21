/**
 * The admin pages' calls to the API's sign-in endpoints (spec 0007), made on the server only.
 *
 * The browser talks to the web; the web talks to the API on the internal network
 * (docs/architecture.md). Only the session and CSRF cookies are forwarded (plan check round 1,
 * I-2), the visitor's address comes from the web's own socket peer and never from a header the
 * visitor sent (R-3), and every `Set-Cookie` the API answers with is passed back one by one.
 */

export const API_TIMEOUT_MS = 2000;
export const DEFAULT_API_URL = 'http://api:8080';

/** The cookies the API reads; nothing else the browser holds is sent to it. */
export const FORWARDED_COOKIES = ['SESSION', 'XSRF-TOKEN'] as const;

/** What the admin pages know about the visitor's request. */
export interface Visitor {
  /** The browser's `Cookie` header, as received. */
  cookie: string | null;
  /** `Astro.clientAddress`: the web's socket peer. Empty means unknown (plan A-10). */
  clientAddress: string | undefined;
}

export interface CallOptions {
  baseUrl?: string;
  timeoutMs?: number;
  fetchImpl?: typeof fetch;
}

/** `Set-Cookie` values to pass back to the browser unchanged. */
export type Relay = string[];

export type CsrfResult = { kind: 'ok'; token: string; relay: Relay } | { kind: 'unavailable' };

export type FieldErrors = Partial<Record<'username' | 'password', string>>;

export type SignInResult =
  | { kind: 'ok'; relay: Relay }
  | { kind: 'invalid'; fields: FieldErrors }
  | { kind: 'rejected' }
  | { kind: 'rateLimited'; minutes: number }
  | { kind: 'forbidden' }
  | { kind: 'unavailable' };

export type AdminResult =
  { kind: 'ok'; username: string; relay: Relay } | { kind: 'signedOut' } | { kind: 'unavailable' };

export type SignOutResult =
  | { kind: 'ok'; relay: Relay }
  | { kind: 'ended'; relay: Relay }
  | { kind: 'forbidden' }
  | { kind: 'unavailable' };

const CSRF_HEADER = 'X-XSRF-TOKEN';
const CLIENT_ADDRESS_HEADER = 'X-Client-Address';

function apiUrl(options: CallOptions): string {
  return options.baseUrl ?? process.env['API_URL'] ?? DEFAULT_API_URL;
}

/** The browser's cookies reduced to the ones the API reads, or null when none is present. */
export function forwardedCookies(cookieHeader: string | null): string | null {
  if (!cookieHeader) return null;
  const kept = cookieHeader
    .split(';')
    .map((part) => part.trim())
    .filter((part) => {
      const name = part.slice(0, part.indexOf('=') === -1 ? part.length : part.indexOf('='));
      return (FORWARDED_COOKIES as readonly string[]).includes(name);
    });
  return kept.length > 0 ? kept.join('; ') : null;
}

/** True when the browser sent a session cookie: a refused session then means it has ended. */
export function hasSessionCookie(cookieHeader: string | null): boolean {
  return (
    forwardedCookies(cookieHeader)
      ?.split('; ')
      .some((c) => c.startsWith('SESSION=')) ?? false
  );
}

function requestHeaders(visitor: Visitor, extra: Record<string, string> = {}): Headers {
  const headers = new Headers({ accept: 'application/json', ...extra });
  const cookies = forwardedCookies(visitor.cookie);
  if (cookies) headers.set('cookie', cookies);
  // An empty address is unknown, not an address (plan A-10): the API then refuses a sign-in.
  if (visitor.clientAddress) headers.set(CLIENT_ADDRESS_HEADER, visitor.clientAddress);
  return headers;
}

function relayOf(response: Response): Relay {
  return response.headers.getSetCookie();
}

async function call(
  path: string,
  init: RequestInit,
  options: CallOptions,
): Promise<Response | null> {
  const { timeoutMs = API_TIMEOUT_MS, fetchImpl = fetch } = options;
  try {
    return await fetchImpl(`${apiUrl(options)}${path}`, {
      ...init,
      redirect: 'manual',
      signal: AbortSignal.timeout(timeoutMs),
    });
  } catch {
    return null;
  }
}

async function json(response: Response): Promise<Record<string, unknown> | null> {
  try {
    const body: unknown = await response.json();
    return body !== null && typeof body === 'object' ? (body as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

/** A fresh CSRF token for a form, with the cookie that carries its other half. */
export async function getCsrf(visitor: Visitor, options: CallOptions = {}): Promise<CsrfResult> {
  const response = await call('/api/auth/csrf', { headers: requestHeaders(visitor) }, options);
  if (response?.status !== 200) return { kind: 'unavailable' };
  const token = (await json(response))?.['token'];
  return typeof token === 'string' && token !== ''
    ? { kind: 'ok', token, relay: relayOf(response) }
    : { kind: 'unavailable' };
}

function fieldErrors(body: Record<string, unknown> | null): FieldErrors {
  const fields: FieldErrors = {};
  const errors = body?.['errors'];
  if (Array.isArray(errors)) {
    for (const error of errors as unknown[]) {
      if (error === null || typeof error !== 'object') continue;
      const { field, message } = error as Record<string, unknown>;
      if ((field === 'username' || field === 'password') && typeof message === 'string') {
        fields[field] = message;
      }
    }
  }
  return fields;
}

export async function signIn(
  visitor: Visitor,
  form: { username: string; password: string; csrf: string },
  options: CallOptions = {},
): Promise<SignInResult> {
  const response = await call(
    '/api/auth/session',
    {
      method: 'POST',
      headers: requestHeaders(visitor, {
        'content-type': 'application/json',
        [CSRF_HEADER]: form.csrf,
      }),
      body: JSON.stringify({ username: form.username, password: form.password }),
    },
    options,
  );
  switch (response?.status) {
    case 200:
    case 204:
      return { kind: 'ok', relay: relayOf(response) };
    case 400: {
      const fields = fieldErrors(await json(response));
      return Object.keys(fields).length > 0 ? { kind: 'invalid', fields } : { kind: 'unavailable' };
    }
    case 401:
      return { kind: 'rejected' };
    case 403:
      return { kind: 'forbidden' };
    case 429: {
      const seconds = Number(response.headers.get('retry-after'));
      const minutes = Number.isFinite(seconds) && seconds > 0 ? Math.ceil(seconds / 60) : 15;
      return { kind: 'rateLimited', minutes };
    }
    default:
      return { kind: 'unavailable' };
  }
}

/** The signed-in admin, or why there is none. */
export async function currentAdmin(
  visitor: Visitor,
  options: CallOptions = {},
): Promise<AdminResult> {
  const response = await call('/api/auth/session', { headers: requestHeaders(visitor) }, options);
  if (response?.status === 401) return { kind: 'signedOut' };
  if (response?.status !== 200) return { kind: 'unavailable' };
  const username = (await json(response))?.['username'];
  return typeof username === 'string'
    ? { kind: 'ok', username, relay: relayOf(response) }
    : { kind: 'unavailable' };
}

export async function signOut(
  visitor: Visitor,
  csrf: string,
  options: CallOptions = {},
): Promise<SignOutResult> {
  const response = await call(
    '/api/auth/session',
    { method: 'DELETE', headers: requestHeaders(visitor, { [CSRF_HEADER]: csrf }) },
    options,
  );
  switch (response?.status) {
    case 200:
    case 204:
      return { kind: 'ok', relay: relayOf(response) };
    case 401:
      return { kind: 'ended', relay: relayOf(response) };
    case 403:
      return { kind: 'forbidden' };
    default:
      return { kind: 'unavailable' };
  }
}
