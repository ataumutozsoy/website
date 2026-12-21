import { JSDOM } from 'jsdom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { PAGES, renderPage } from '../a11y/pages';

// Skip link (spec 0003, AC-8; docs/design.md UX-10, UX-23). Visibility on focus is CSS, which jsdom
// does not apply: VERIFY's screenshot of the focused state proves that part.
const TABBABLE = [
  'a[href]',
  'area[href]',
  'button',
  'input:not([type="hidden"])',
  'select',
  'textarea',
  'summary',
  'iframe',
  'audio[controls]',
  'video[controls]',
  '[contenteditable]',
  '[tabindex]:not([tabindex="-1"])',
].join(', ');

/** Problems with the skip link in a document; empty when it is right. */
export function skipLinkProblems(html: string): string[] {
  const { document } = new JSDOM(html).window;
  const problems: string[] = [];
  const positive = [...document.querySelectorAll('[tabindex]')].filter(
    (el) => Number(el.getAttribute('tabindex')) > 0,
  );
  if (positive.length > 0) problems.push(`tabindex > 0 on ${positive.length} element(s)`);
  const first = [...document.body.querySelectorAll(TABBABLE)].find(
    (el) => !(el as HTMLButtonElement).disabled,
  );
  if (!first || !first.classList.contains('skip-link')) {
    problems.push(
      `first focusable element is ${first ? `<${first.tagName.toLowerCase()}>` : 'missing'}, not the skip link`,
    );
    return problems;
  }
  if (first.textContent?.trim() !== 'Skip to content')
    problems.push('skip link text is not "Skip to content"');
  const main = document.querySelector('main');
  if (!main?.id || first.getAttribute('href') !== `#${main.id}`)
    problems.push('skip link does not target main');
  if (main?.getAttribute('tabindex') !== '-1')
    problems.push('main cannot take focus (tabindex="-1")');
  return problems;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('every page starts with a skip link to the main content (spec 0003, AC-8)', () => {
  for (const page of PAGES) {
    for (const state of page.states) {
      it(`${page.route} · ${state.name}`, async () => {
        vi.stubGlobal('fetch', state.fetch);
        expect(skipLinkProblems(await renderPage(page.component, state.request?.()))).toEqual([]);
      });
    }
  }
});

describe('the skip-link check fails when it should (spec 0003, AC-8)', () => {
  const doc = (before: string) =>
    `<!doctype html><html lang="en"><body>${before}<a class="skip-link" href="#main">Skip to content</a><main id="main" tabindex="-1"></main></body></html>`;

  it('passes a correct document', () => {
    expect(skipLinkProblems(doc(''))).toEqual([]);
  });

  it('fails when a button comes before the skip link', () => {
    expect(skipLinkProblems(doc('<button>x</button>'))).toContain(
      'first focusable element is <button>, not the skip link',
    );
  });

  it('fails on a positive tabindex', () => {
    expect(skipLinkProblems(doc('<span tabindex="1">x</span>'))[0]).toMatch(/tabindex > 0/);
  });
});
