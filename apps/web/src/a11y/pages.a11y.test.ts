import { afterEach, describe, expect, it, vi } from 'vitest';
import { PAGES, renderPage } from './pages';
import { scanHtml, unscannedPages } from './scan';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('accessibility scan of every page and state (spec 0003, AC-1)', () => {
  for (const page of PAGES) {
    for (const state of page.states) {
      it(`${page.route} · ${state.name} has no WCAG 2.2 A/AA violation`, async () => {
        vi.stubGlobal('fetch', state.fetch);
        const html = await renderPage(page.component, state.request?.());
        const { violations, incomplete } = await scanHtml(html, `${page.route} · ${state.name}`);
        if (incomplete.length > 0)
          console.info(`axe incomplete (info only):\n${incomplete.join('\n')}`);
        expect(violations).toEqual([]);
      });
    }
  }
});

describe('no page escapes the scan (spec 0003, AC-3)', () => {
  it('every routed page under src/pages is in the scan registry', () => {
    // Endpoints (.ts/.js) return no HTML document, so they are not pages and are not globbed.
    const pages = Object.keys(
      import.meta.glob([
        '../pages/**/*.{astro,md,mdx,markdown,mdown,mkdn,mkd,mdwn,html}',
        '!**/_*',
        '!**/_*/**',
      ]),
    );
    const missing = unscannedPages(
      pages,
      PAGES.map((p) => p.route),
    );
    expect(missing, `pages with no accessibility scan: ${missing.join(', ')}`).toEqual([]);
  });

  it('names a missing .astro or .md page and ignores _ files and folders', () => {
    const pages = [
      '../pages/index.astro',
      '../pages/about.astro',
      '../pages/blog/first-post.md',
      '../pages/notes/old.markdown',
      '../pages/_partial.astro',
      '../pages/_parts/x.astro',
    ];
    expect(unscannedPages(pages, ['index'])).toEqual(['about', 'blog/first-post', 'notes/old']);
  });
});

describe('the scan reports what it finds (spec 0003, AC-2)', () => {
  const page = (body: string, lang = ' lang="en"') =>
    `<!doctype html><html${lang}><head><title>t</title></head><body><main><h1>t</h1>${body}</main></body></html>`;

  it('names page, state, rule and element for an image without alternative text', async () => {
    const { violations } = await scanHtml(page('<img src="a.png">'), 'fixture · planted');
    expect(violations).toContain('fixture · planted · image-alt · img');
  });

  it('names the rule and element for a page without a language', async () => {
    const { violations } = await scanHtml(page('<p>x</p>', ''), 'fixture · no lang');
    expect(violations).toContain('fixture · no lang · html-has-lang · html');
  });

  it('fails a page without an h1 (UX-20)', async () => {
    const html =
      '<!doctype html><html lang="en"><head><title>t</title></head><body><main><p>x</p></main></body></html>';
    const { violations } = await scanHtml(html, 'fixture · no h1');
    expect(violations).toContain('fixture · no h1 · page-has-heading-one · html');
  });

  it('fails a page without a main landmark (UX-20)', async () => {
    const html =
      '<!doctype html><html lang="en"><head><title>t</title></head><body><h1>t</h1><p>x</p></body></html>';
    const { violations } = await scanHtml(html, 'fixture · no main');
    expect(violations).toContain('fixture · no main · landmark-one-main · html');
  });

  it('passes a control whose accessible name matches its label (no canvas-dependent rule errors)', async () => {
    const { violations } = await scanHtml(
      page('<button aria-label="Open menu">Open menu</button>'),
      'fixture · labelled button',
    );
    expect(violations).toEqual([]);
  });

  it('runs every rule: nothing is left incomplete by an axe error', async () => {
    const { violations, incomplete } = await scanHtml(page('<p>x</p>'), 'fixture · clean');
    expect(violations.filter((v) => v.includes('axe error'))).toEqual([]);
    expect(incomplete).toEqual([]);
  });

  it('passes a clean fixture', async () => {
    const { violations } = await scanHtml(page('<p>x</p>'), 'fixture · clean');
    expect(violations).toEqual([]);
  });
});
