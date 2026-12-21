import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { JSDOM } from 'jsdom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  FAKE_TOKEN,
  SESSION_COOKIE,
  XSRF_COOKIE,
  fakeApi,
  formPost,
  type FakeApiOptions,
} from '../../lib/fake-admin-api';
import { must } from '../../lib/must';
import { MESSAGES } from '../../lib/admin-messages';
import Login from './login.astro';

// Spec 0007: the sign-in page (AC-3, AC-4, AC-5, AC-10, AC-11, AC-12).
const SITE = 'https://ataumutozsoy.com';
const GOOD = { username: 'owner', password: 'correct-horse-battery', _csrf: FAKE_TOKEN };

async function render(request: Request, api: FakeApiOptions = {}) {
  const fake = fakeApi(api);
  vi.stubGlobal('fetch', fake.fetch);
  const container = await AstroContainer.create();
  const response = await container.renderToResponse(Login, { request });
  const html = await response.text();
  return {
    response,
    html,
    document: new JSDOM(html).window.document,
    calls: fake.calls,
    signInCalls: fake.calls.filter((c) => c.method === 'POST'),
  };
}

const get = (query = '', headers: Record<string, string> = {}) =>
  new Request(`${SITE}/admin/login${query}`, { headers });
const post = (fields: Record<string, string>, headers: Record<string, string> = {}) =>
  formPost(`${SITE}/admin/login`, fields, headers);

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('sign-in page, GET', () => {
  it('shows the form with a fresh token and relays the CSRF cookie (A-2)', async () => {
    const { response, document } = await render(get());
    expect(response.status).toBe(200);
    expect(response.headers.getSetCookie()).toContain(XSRF_COOKIE);
    const form = must(document.querySelector('form'));
    expect(form.getAttribute('method')).toBe('post');
    expect(form.getAttribute('action')).toBe('/admin/login');
    expect(must(document.querySelector<HTMLInputElement>('input[name="_csrf"]')).value).toBe(
      FAKE_TOKEN,
    );
    const username = must(document.querySelector('#username'));
    const password = must(document.querySelector('#password'));
    expect(username.getAttribute('autocomplete')).toBe('username');
    expect(password.getAttribute('autocomplete')).toBe('current-password');
    expect(password.getAttribute('type')).toBe('password');
    for (const input of [username, password]) {
      expect(input.hasAttribute('required')).toBe(true);
      expect(must(document.querySelector(`label[for="${input.id}"]`)).textContent).toContain(
        '(required)',
      );
    }
  });

  it('is kept out of search engines and shows no public navigation (R-7)', async () => {
    const { html, document } = await render(get());
    expect(html).toContain('<meta name="robots" content="noindex">');
    expect(document.querySelectorAll('h1')).toHaveLength(1);
    expect(document.querySelector('header nav')).toBeNull();
  });

  it.each([
    ['?ended', MESSAGES.ended],
    ['?signed-out', MESSAGES.signedOut],
  ])('%s shows its notice and moves focus to it', async (query, text) => {
    const { document } = await render(get(query));
    const message = must(document.querySelector('[data-testid="form-message"]'));
    expect(message.textContent?.trim()).toBe(text);
    expect(message.hasAttribute('autofocus')).toBe(true);
    expect(message.getAttribute('tabindex')).toBe('-1');
  });

  it('sends a signed-in visitor straight to the admin home (AC-12)', async () => {
    const { response, calls } = await render(get('', { cookie: 'SESSION=live' }), {
      session: 'signedIn',
    });
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin');
    expect(must(calls[0]).headers.get('cookie')).toBe('SESSION=live');
  });

  it('shows the form when the session cookie is no longer valid', async () => {
    const { response, document } = await render(get('', { cookie: 'SESSION=old' }));
    expect(response.status).toBe(200);
    expect(document.querySelector('form')).not.toBeNull();
  });

  it('says sign-in is unavailable when the API cannot be reached (AC-10)', async () => {
    const { response, document } = await render(get(), { api: 'down' });
    expect(response.status).toBe(503);
    expect(must(document.querySelector('[data-testid="form-message"]')).textContent?.trim()).toBe(
      MESSAGES.unavailable,
    );
    expect(document.querySelector('form')).toBeNull();
  });
});

describe('sign-in page, POST', () => {
  it('signs in with a 303 to /admin that carries the session cookie (AC-3, L-2)', async () => {
    const { response, signInCalls } = await render(post(GOOD, { cookie: 'XSRF-TOKEN=x' }));
    expect(response.status).toBe(303);
    expect(response.headers.get('location')).toBe('/admin');
    expect(response.headers.getSetCookie()).toContain(SESSION_COOKIE);
    expect(signInCalls).toHaveLength(1);
    const call = must(signInCalls[0]);
    expect(call.headers.get('x-xsrf-token')).toBe(FAKE_TOKEN);
    expect(call.headers.get('cookie')).toBe('XSRF-TOKEN=x');
    expect(JSON.parse(must(call.body))).toEqual({ username: 'owner', password: GOOD.password });
  });

  it('ignores a "return to" address: the admin home always opens (AC-4)', async () => {
    const request = formPost(`${SITE}/admin/login?returnTo=https://evil.example/`, {
      ...GOOD,
      returnTo: '//evil.example',
    });
    const { response } = await render(request);
    expect(response.headers.get('location')).toBe('/admin');
  });

  it('forwards only the session and CSRF cookies, and no client address header (R-3)', async () => {
    const { signInCalls } = await render(
      post(GOOD, {
        cookie: 'theme=dark; SESSION=s; tracking=1; XSRF-TOKEN=x',
        'x-forwarded-for': '203.0.113.9',
        'x-client-address': '203.0.113.9',
      }),
    );
    const headers = must(signInCalls[0]).headers;
    expect(headers.get('cookie')).toBe('SESSION=s; XSRF-TOKEN=x');
    expect(headers.get('x-forwarded-for')).toBeNull();
    expect(headers.get('x-client-address')).not.toBe('203.0.113.9');
  });

  it('refuses empty fields on each field, without calling the API (AC-4, UX-45, UX-46)', async () => {
    const { response, document, signInCalls } = await render(
      post({ username: '  ', password: '', _csrf: FAKE_TOKEN }),
    );
    expect(response.status).toBe(400);
    expect(signInCalls).toHaveLength(0);
    const summary = must(document.querySelector('[data-testid="error-summary"]'));
    expect(summary.getAttribute('role')).toBe('alert');
    expect(summary.hasAttribute('autofocus')).toBe(true);
    const links = [...summary.querySelectorAll('a')].map((a) => [
      a.getAttribute('href'),
      a.textContent,
    ]);
    expect(links).toEqual([
      ['#username', MESSAGES.usernameMissing],
      ['#password', MESSAGES.passwordMissing],
    ]);
    for (const field of ['username', 'password']) {
      const input = must(document.querySelector(`#${field}`));
      expect(input.getAttribute('aria-invalid')).toBe('true');
      expect(input.getAttribute('aria-describedby')).toBe(`${field}-error`);
      expect(document.querySelector(`#${field}-error`)).not.toBeNull();
    }
  });

  it('refuses over-long fields without calling the API (AC-4)', async () => {
    const { document, signInCalls } = await render(
      post({ username: 'u'.repeat(65), password: 'p'.repeat(129), _csrf: FAKE_TOKEN }),
    );
    expect(signInCalls).toHaveLength(0);
    expect(must(document.querySelector('#username-error')).textContent?.trim()).toBe(
      MESSAGES.usernameTooLong,
    );
    expect(must(document.querySelector('#password-error')).textContent?.trim()).toBe(
      MESSAGES.passwordTooLong,
    );
  });

  it('answers wrong credentials with the generic message, keeping the username (UX-47)', async () => {
    const { response, document, html } = await render(post(GOOD), { signIn: 'rejected' });
    expect(response.status).toBe(401);
    expect(must(document.querySelector('[data-testid="form-message"]')).textContent?.trim()).toBe(
      MESSAGES.rejected,
    );
    expect(must(document.querySelector<HTMLInputElement>('#username')).value).toBe('owner');
    expect(must(document.querySelector('#password')).hasAttribute('value')).toBe(false);
    expect(html).not.toContain(GOOD.password);
  });

  it('shows the field errors the API names', async () => {
    const { response, document } = await render(post(GOOD), { signIn: 'invalid' });
    expect(response.status).toBe(400);
    expect(must(document.querySelector('#username-error')).textContent?.trim()).toBe(
      'Enter your username',
    );
  });

  it('answers a refused CSRF token with the generic message and a fresh form (I-2)', async () => {
    const { response, document } = await render(post(GOOD), { signIn: 'forbidden' });
    expect(response.status).toBe(403);
    expect(must(document.querySelector('[data-testid="form-message"]')).textContent?.trim()).toBe(
      MESSAGES.rejected,
    );
    expect(must(document.querySelector<HTMLInputElement>('input[name="_csrf"]')).value).toBe(
      FAKE_TOKEN,
    );
    expect(response.headers.getSetCookie()).toContain(XSRF_COOKIE);
  });

  it.each([
    [900, 'Too many attempts. Try again in 15 minutes.'],
    [61, 'Too many attempts. Try again in 2 minutes.'],
    [30, 'Too many attempts. Try again in 1 minute.'],
  ])('a block of %i s says "%s" (AC-5)', async (retryAfter, text) => {
    const { response, document } = await render(post(GOOD), {
      signIn: 'rateLimited',
      retryAfter,
    });
    expect(response.status).toBe(429);
    expect(must(document.querySelector('[data-testid="form-message"]')).textContent?.trim()).toBe(
      text,
    );
  });

  it('answers a post that is not a form with the form again, not a 500 (review round 1, L-1)', async () => {
    const request = new Request(`${SITE}/admin/login`, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify(GOOD),
    });
    const { response, document, signInCalls } = await render(request);
    expect(response.status).toBe(400);
    expect(signInCalls).toHaveLength(0);
    expect(document.querySelector('[data-testid="error-summary"]')).not.toBeNull();
    expect(must(document.querySelector<HTMLInputElement>('input[name="_csrf"]')).value).toBe(
      FAKE_TOKEN,
    );
  });

  it('says sign-in is unavailable when the API cannot be reached (AC-10)', async () => {
    const { response, document } = await render(post(GOOD), { api: 'down' });
    expect(response.status).toBe(503);
    expect(must(document.querySelector('[data-testid="form-message"]')).textContent?.trim()).toBe(
      MESSAGES.unavailable,
    );
  });
});
