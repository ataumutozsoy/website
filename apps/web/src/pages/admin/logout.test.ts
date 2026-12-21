import type { APIContext } from 'astro';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  FAKE_TOKEN,
  SESSION_GONE,
  fakeApi,
  formPost,
  type FakeApiOptions,
} from '../../lib/fake-admin-api';
import { must } from '../../lib/must';
import { POST } from './logout';

// Spec 0007: sign-out (AC-6, AC-8; plan A-2).
async function signOut(api: FakeApiOptions = {}) {
  const fake = fakeApi(api);
  vi.stubGlobal('fetch', fake.fetch);
  const request = formPost(
    'https://ataumutozsoy.com/admin/logout',
    { _csrf: FAKE_TOKEN },
    { cookie: 'SESSION=live; XSRF-TOKEN=x; theme=dark' },
  );
  const context = {
    request,
    get clientAddress(): string {
      return '192.0.2.4';
    },
  } as unknown as APIContext;
  const response = await POST(context);
  return { response, calls: fake.calls };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('sign out', () => {
  it('ends the session on the API and confirms it on the sign-in page (AC-8, L-2)', async () => {
    const { response, calls } = await signOut();
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin/login?signed-out');
    expect(response.headers.getSetCookie()).toContain(SESSION_GONE);
    expect(calls).toHaveLength(1);
    expect(must(calls[0]).method).toBe('DELETE');
    expect(must(calls[0]).headers.get('x-xsrf-token')).toBe(FAKE_TOKEN);
    expect(must(calls[0]).headers.get('cookie')).toBe('SESSION=live; XSRF-TOKEN=x');
  });

  it('treats an already ended session as signed out (A-2)', async () => {
    const { response } = await signOut({ signOut: 'ended' });
    expect(response.headers.get('location')).toBe('/admin/login?signed-out');
  });

  it.each([
    ['a refused CSRF token', { signOut: 'forbidden' } as FakeApiOptions],
    ['an unreachable API', { api: 'down' } as FakeApiOptions],
  ])('goes back to the admin home after %s (A-2)', async (_, api) => {
    const { response } = await signOut(api);
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin');
  });
});
