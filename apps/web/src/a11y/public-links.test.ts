import { JSDOM } from 'jsdom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { must } from '../lib/must';
import { PAGES, renderPage } from './pages';

// Spec 0007, R-7 and AC-9: no public page links to the admin area (plan check round 1, I-5).

/** The links in a document that lead into the admin area. */
export function adminLinks(html: string): string[] {
  const { document } = new JSDOM(html, { url: 'https://ataumutozsoy.com/' }).window;
  return [...document.querySelectorAll<HTMLAnchorElement | HTMLAreaElement>('a[href], area[href]')]
    .map((link) => new URL(must(link.getAttribute('href')), 'https://ataumutozsoy.com/'))
    .filter((url) => url.pathname === '/admin' || url.pathname.startsWith('/admin/'))
    .map((url) => url.pathname);
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('no public page links to /admin (spec 0007, AC-9)', () => {
  const publicPages = PAGES.filter((page) => !page.route.startsWith('admin/'));

  it('covers every public page in the registry', () => {
    expect(publicPages.map((p) => p.route).sort()).toEqual(['index', 'status']);
  });

  for (const page of publicPages) {
    for (const state of page.states) {
      it(`${page.route} · ${state.name}`, async () => {
        vi.stubGlobal('fetch', state.fetch);
        expect(adminLinks(await renderPage(page.component, state.request?.()))).toEqual([]);
      });
    }
  }

  it('finds a planted admin link, absolute or relative, and ignores look-alikes', () => {
    const html = `<a href="/admin">a</a><a href="https://ataumutozsoy.com/admin/login">b</a>
      <a href="admin/x">c</a><a href="/administrator">d</a><a href="/status">e</a>`;
    expect(adminLinks(html)).toEqual(['/admin', '/admin/login', '/admin/x']);
  });
});
