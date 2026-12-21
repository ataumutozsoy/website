import { describe, expect, it, vi } from 'vitest';
import {
  currentAdmin,
  forwardedCookies,
  getCsrf,
  hasSessionCookie,
  signIn,
  signOut,
  type Visitor,
} from './admin-api';

// The admin pages' API client (spec 0007). Each fetch below stands in for the API.
const visitor = (over: Partial<Visitor> = {}): Visitor => ({
  cookie: 'SESSION=s1; XSRF-TOKEN=x1; theme=dark; _ga=tracker',
  clientAddress: '203.0.113.7',
  ...over,
});

const answer = (status: number, body?: unknown, headers: [string, string][] = []) => {
  const h = new Headers(body === undefined ? {} : { 'content-type': 'application/json' });
  for (const [name, value] of headers) h.append(name, value);
  return new Response(body === undefined ? null : JSON.stringify(body), { status, headers: h });
};

function spy(response: Response | Error) {
  return vi.fn<typeof fetch>(async () => {
    if (response instanceof Error) throw response;
    return response;
  });
}

const sent = (fetchImpl: ReturnType<typeof spy>) => {
  const [url, init] = fetchImpl.mock.calls[0] ?? [];
  return { url: String(url), init: init ?? {}, headers: new Headers(init?.headers) };
};

const form = { username: 'owner', password: 'correct horse battery', csrf: 'tok' };

describe('what reaches the API', () => {
  it('forwards only the session and CSRF cookies (plan check round 1, I-2)', () => {
    expect(forwardedCookies('theme=dark; SESSION=a; _ga=b; XSRF-TOKEN=c')).toBe(
      'SESSION=a; XSRF-TOKEN=c',
    );
    expect(forwardedCookies('theme=dark')).toBeNull();
    expect(forwardedCookies(null)).toBeNull();
  });

  it('knows whether the browser sent a session cookie', () => {
    expect(hasSessionCookie('theme=dark; SESSION=a')).toBe(true);
    expect(hasSessionCookie('SESSIONX=a; XSRF-TOKEN=c')).toBe(false);
    expect(hasSessionCookie(null)).toBe(false);
  });

  it('sends the address of the socket peer, never one the visitor sent (AC-5, R-3)', async () => {
    const fetchImpl = spy(answer(200, { username: 'owner' }));
    // The visitor's own forwarding headers never reach this client: only the peer address does.
    await signIn(visitor({ clientAddress: '203.0.113.7' }), form, { fetchImpl });
    const { headers } = sent(fetchImpl);
    expect(headers.get('x-client-address')).toBe('203.0.113.7');
    expect(headers.get('x-forwarded-for')).toBeNull();
  });

  it('sends no address when it is unknown (plan A-10)', async () => {
    const fetchImpl = spy(answer(401));
    await signIn(visitor({ clientAddress: '' }), form, { fetchImpl });
    expect(sent(fetchImpl).headers.has('x-client-address')).toBe(false);
  });

  it('posts the credentials as JSON with the CSRF token in its header', async () => {
    const fetchImpl = spy(answer(200, { username: 'owner' }));
    await signIn(visitor(), form, { fetchImpl, baseUrl: 'http://api.test' });
    const { url, init, headers } = sent(fetchImpl);
    expect(url).toBe('http://api.test/api/auth/session');
    expect(init.method).toBe('POST');
    expect(headers.get('x-xsrf-token')).toBe('tok');
    expect(headers.get('cookie')).toBe('SESSION=s1; XSRF-TOKEN=x1');
    expect(JSON.parse(String(init.body))).toEqual({
      username: 'owner',
      password: 'correct horse battery',
    });
  });
});

describe('sign-in outcomes', () => {
  it('relays every Set-Cookie of a success, one by one (plan check round 1, I-2)', async () => {
    const fetchImpl = spy(
      answer(200, { username: 'owner' }, [
        ['set-cookie', 'SESSION=new; Path=/; HttpOnly; Secure; SameSite=Strict'],
        ['set-cookie', 'XSRF-TOKEN=; Max-Age=0; Path=/'],
      ]),
    );
    expect(await signIn(visitor(), form, { fetchImpl })).toEqual({
      kind: 'ok',
      relay: [
        'SESSION=new; Path=/; HttpOnly; Secure; SameSite=Strict',
        'XSRF-TOKEN=; Max-Age=0; Path=/',
      ],
    });
  });

  it('maps field errors, a refusal, a block, a CSRF refusal and an outage', async () => {
    const invalid = answer(400, {
      errors: [{ field: 'username', message: 'Enter your username' }],
    });
    expect(await signIn(visitor(), form, { fetchImpl: spy(invalid) })).toEqual({
      kind: 'invalid',
      fields: { username: 'Enter your username' },
    });
    expect(await signIn(visitor(), form, { fetchImpl: spy(answer(401)) })).toEqual({
      kind: 'rejected',
    });
    const blocked = answer(429, {}, [['retry-after', '601']]);
    expect(await signIn(visitor(), form, { fetchImpl: spy(blocked) })).toEqual({
      kind: 'rateLimited',
      minutes: 11,
    });
    expect(await signIn(visitor(), form, { fetchImpl: spy(answer(403)) })).toEqual({
      kind: 'forbidden',
    });
    expect(await signIn(visitor(), form, { fetchImpl: spy(answer(500)) })).toEqual({
      kind: 'unavailable',
    });
    expect(await signIn(visitor(), form, { fetchImpl: spy(new TypeError('refused')) })).toEqual({
      kind: 'unavailable',
    });
  });
});

describe('the CSRF token, the current admin and sign-out', () => {
  it('reads a token and relays its cookie', async () => {
    const fetchImpl = spy(answer(200, { token: 'masked' }, [['set-cookie', 'XSRF-TOKEN=raw']]));
    expect(await getCsrf(visitor(), { fetchImpl })).toEqual({
      kind: 'ok',
      token: 'masked',
      relay: ['XSRF-TOKEN=raw'],
    });
    expect(await getCsrf(visitor(), { fetchImpl: spy(new TypeError('down')) })).toEqual({
      kind: 'unavailable',
    });
  });

  it('names the signed-in admin, or says there is none', async () => {
    expect(
      await currentAdmin(visitor(), { fetchImpl: spy(answer(200, { username: 'owner' })) }),
    ).toEqual({ kind: 'ok', username: 'owner', relay: [] });
    expect(await currentAdmin(visitor(), { fetchImpl: spy(answer(401)) })).toEqual({
      kind: 'signedOut',
    });
    expect(await currentAdmin(visitor(), { fetchImpl: spy(answer(503)) })).toEqual({
      kind: 'unavailable',
    });
  });

  it('signs out with DELETE and the token; an ended session still counts as signed out', async () => {
    const fetchImpl = spy(answer(204, undefined, [['set-cookie', 'SESSION=; Max-Age=0']]));
    expect(await signOut(visitor(), 'tok', { fetchImpl })).toEqual({
      kind: 'ok',
      relay: ['SESSION=; Max-Age=0'],
    });
    expect(sent(fetchImpl).init.method).toBe('DELETE');
    expect(sent(fetchImpl).headers.get('x-xsrf-token')).toBe('tok');
    expect(await signOut(visitor(), 'tok', { fetchImpl: spy(answer(401)) })).toEqual({
      kind: 'ended',
      relay: [],
    });
    expect(await signOut(visitor(), 'tok', { fetchImpl: spy(answer(403)) })).toEqual({
      kind: 'forbidden',
    });
  });
});
