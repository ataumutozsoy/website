import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { JSDOM } from 'jsdom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { FAKE_TOKEN, XSRF_COOKIE, fakeApi, type FakeApiOptions } from '../../lib/fake-admin-api';
import { must } from '../../lib/must';
import AdminIndex from './index.astro';

// Spec 0007: the admin home (AC-3, AC-6, AC-7, AC-10).
async function render(cookie: string | null, api: FakeApiOptions = {}) {
  vi.stubGlobal('fetch', fakeApi(api).fetch);
  const container = await AstroContainer.create();
  const headers: Record<string, string> = cookie ? { cookie } : {};
  const response = await container.renderToResponse(AdminIndex, {
    request: new Request('https://ataumutozsoy.com/admin', { headers }),
  });
  const html = await response.text();
  return { response, html, document: new JSDOM(html).window.document };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('admin home', () => {
  it('shows who is signed in and a Sign out form with a fresh token (AC-3, A-2)', async () => {
    const { response, html, document } = await render('SESSION=live', { session: 'signedIn' });
    expect(response.status).toBe(200);
    expect(must(document.querySelector('[data-testid="signed-in-as"]')).textContent?.trim()).toBe(
      'Signed in as owner',
    );
    expect(html).toContain('Editing features are coming.');
    const form = must(document.querySelector('form[action="/admin/logout"]'));
    expect(form.getAttribute('method')).toBe('post');
    expect(must(form.querySelector<HTMLInputElement>('input[name="_csrf"]')).value).toBe(
      FAKE_TOKEN,
    );
    expect(must(form.querySelector('button')).textContent?.trim()).toBe('Sign out');
    expect(response.headers.getSetCookie()).toContain(XSRF_COOKIE);
    expect(html).toContain('<meta name="robots" content="noindex">');
  });

  it('without a session cookie, goes to the sign-in page with no admin content (AC-6)', async () => {
    const { response, html } = await render(null);
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin/login');
    expect(html).toBe('');
  });

  it('with an ended session, says so on the sign-in page (AC-7)', async () => {
    const { response, html } = await render('SESSION=old');
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin/login?ended');
    expect(html).not.toContain('Signed in as');
  });

  it('does not show the admin home when the API cannot be reached (AC-10)', async () => {
    const { response, html } = await render('SESSION=live', { api: 'down' });
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin/login');
    expect(html).not.toContain('Signed in as');
  });
});
