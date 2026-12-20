import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import type { AstroComponentFactory } from 'astro/runtime/server/index.js';
import { JSDOM } from 'jsdom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Index from './index.astro';
import { home } from '../data/home';

// The home page (spec 0006, R-4, R-5, R-6): static content, header, footer, theme scripts.
async function render(component: AstroComponentFactory = Index) {
  const container = await AstroContainer.create();
  const response = await container.renderToResponse(component, {
    request: new Request('https://ataumutozsoy.com/'),
  });
  const html = await response.text();
  return { status: response.status, html, document: new JSDOM(html).window.document };
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.doUnmock('../data/home');
  vi.resetModules();
});

describe('home page (spec 0006)', () => {
  it('renders without calling the API, and holds no status line (AC-10)', async () => {
    const fetch = vi.fn(async () => {
      throw new TypeError('fetch failed');
    });
    vi.stubGlobal('fetch', fetch);
    const { status, html } = await render();
    expect(status).toBe(200);
    expect(fetch).not.toHaveBeenCalled();
    expect(html).not.toContain('data-testid="status-line"');
  });

  it('section order: header, hero, services, about, footer (AC-5)', async () => {
    const { document } = await render();
    const order = [
      'header.site-header',
      '[data-testid="hero"]',
      '[data-testid="services"]',
      '[data-testid="about"]',
      'footer.site-footer',
    ].map((sel) => {
      const el = document.querySelector(sel);
      expect(el, sel).not.toBeNull();
      return el as Element;
    });
    for (let i = 1; i < order.length; i++) {
      const prev = order[i - 1] as Element;
      expect(prev.compareDocumentPosition(order[i] as Element) & 4, `${i}`).toBe(4);
    }
    expect(document.querySelectorAll('h1')).toHaveLength(1);
    expect(document.querySelector('h1')?.textContent).toBe(home.hero.headline);
  });

  it('the text comes from the content file, with one primary call to action (AC-5, UX-6)', async () => {
    const { document } = await render();
    expect(document.querySelector('[data-testid="hero"] p')?.textContent).toBe(home.hero.lead);
    const ctas = document.querySelectorAll('[data-testid="primary-cta"]');
    expect(ctas).toHaveLength(1);
    expect(ctas[0]?.textContent).toBe(home.hero.cta.label);
    expect(ctas[0]?.getAttribute('href')).toBe(home.hero.cta.href);
    const cards = [...document.querySelectorAll('.services__card h3')].map((h) => h.textContent);
    expect(cards).toEqual(home.services.items.map((s) => s.title));
    expect(document.querySelector('#about')?.textContent).toContain(home.about.paragraphs[0]);
  });

  it('no numbers band while the content file holds no numbers (AC-5)', async () => {
    expect(home.numbers).toEqual([]);
    const { html } = await render();
    expect(html).not.toContain('data-testid="numbers"');
  });

  it('numbers band position: between the hero and services when it has entries (A-2)', async () => {
    vi.doMock('../data/home', async (importOriginal) => {
      const real = await importOriginal<typeof import('../data/home')>();
      return {
        home: {
          ...real.home,
          numbers: [
            { value: '10+', label: 'years' },
            { value: '30', label: 'projects' },
          ],
        },
      };
    });
    const Page = (await import('./index.astro')).default;
    const { document } = await render(Page);
    const [hero, numbers, services] = ['hero', 'numbers', 'services'].map((id) =>
      document.querySelector(`[data-testid="${id}"]`),
    );
    expect(numbers?.textContent).toContain('10+');
    expect(hero?.compareDocumentPosition(numbers as Element) ?? 0).toBe(4);
    expect(numbers?.compareDocumentPosition(services as Element) ?? 0).toBe(4);
  });

  it('navigation: existing destinations only, the current page marked (AC-6)', async () => {
    const { document } = await render();
    const main = [...document.querySelectorAll('nav[aria-label="Main"] a')].map((a) => [
      a.textContent?.trim(),
      a.getAttribute('href'),
    ]);
    expect(main).toEqual([
      ['Services', '/#services'],
      ['About', '/#about'],
    ]);
    expect(document.querySelector('#services')).not.toBeNull();
    expect(document.querySelector('#about')).not.toBeNull();
    const home = document.querySelector('.site-header__home');
    expect(home?.getAttribute('href')).toBe('/');
    expect(home?.getAttribute('aria-current')).toBe('page');
    const footer = [...document.querySelectorAll('nav[aria-label="Footer"] a')];
    expect(footer.map((a) => a.getAttribute('href'))).toContain('/status');
    expect(footer.every((a) => !a.hasAttribute('aria-current'))).toBe(true);
  });

  it('without JavaScript: all content and navigation in the HTML, the theme switch hidden (AC-4)', async () => {
    const { document } = await render();
    const toggle = document.querySelector('[data-theme-toggle]');
    expect(toggle?.hasAttribute('hidden')).toBe(true);
    expect(toggle?.getAttribute('type')).toBe('button');
    for (const id of ['hero', 'services', 'about']) {
      expect(document.querySelector(`[data-testid="${id}"]`)?.textContent?.trim()).not.toBe('');
    }
  });

  it('head order: the theme init script is a classic script in <head> (AC-11, M-1)', async () => {
    const { html, document } = await render();
    const init = document.head.querySelector('script[src="/theme-init.js"]');
    expect(init).not.toBeNull();
    for (const attr of ['type', 'defer', 'async'])
      expect(init?.hasAttribute(attr), attr).toBe(false);
    expect(html.indexOf('/theme-init.js')).toBeLessThan(html.indexOf('<body'));
    const toggle = document.head.querySelector('script[src="/theme-toggle.js"]');
    expect(toggle?.hasAttribute('defer')).toBe(true);
    expect(document.querySelectorAll('script:not([src])')).toHaveLength(0);
  });
});
