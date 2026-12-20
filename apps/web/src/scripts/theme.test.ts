import { readFileSync } from 'node:fs';
import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { JSDOM } from 'jsdom';
import { describe, expect, it, vi } from 'vitest';
import ThemeToggle from '../components/ThemeToggle.astro';

// The theme scripts of public/ (spec 0006, R-3), run in a jsdom window the way a browser runs them.
const read = (name: string) =>
  readFileSync(new URL(`../../public/${name}`, import.meta.url), 'utf8');
const INIT = read('theme-init.js');
const TOGGLE = read('theme-toggle.js');

// The button as ThemeToggle.astro renders it, so the scripts run against the markup that ships
// (review round 1, L-3).
const BUTTON = await (await AstroContainer.create()).renderToString(ThemeToggle);

interface Setup {
  stored?: string | undefined;
  systemLight?: boolean;
  brokenStorage?: boolean;
}

function page({ stored, systemLight = false, brokenStorage = false }: Setup = {}) {
  const dom = new JSDOM(`<!doctype html><html><head></head><body>${BUTTON}</body></html>`, {
    url: 'https://ataumutozsoy.com/',
    runScripts: 'outside-only',
  });
  const { window } = dom;
  if (stored !== undefined) window.localStorage.setItem('theme', stored);
  if (brokenStorage) {
    Object.defineProperty(window, 'localStorage', {
      get() {
        throw new Error('SecurityError');
      },
    });
  }
  // One live query object per media query, so a test can change the system theme and fire
  // its change listeners (review round 1, L-1).
  let light = systemLight;
  const listeners: (() => void)[] = [];
  window.matchMedia = ((query: string) => ({
    get matches() {
      return query === '(prefers-color-scheme: light)' && light;
    },
    media: query,
    addEventListener: (type: string, listener: () => void) => {
      if (type === 'change' && query === '(prefers-color-scheme: light)') listeners.push(listener);
    },
  })) as unknown as typeof window.matchMedia;
  const setSystemLight = (value: boolean) => {
    light = value;
    listeners.forEach((listener) => listener());
  };
  const fetch = vi.fn();
  window.fetch = fetch;
  const run = (code: string) => window.eval(code);
  const html = window.document.documentElement;
  const button = () => {
    const el = window.document.querySelector('button');
    if (!el) throw new Error('no toggle button in the fixture');
    return el;
  };
  // The accessible name from content: the text that is not aria-hidden.
  const name = () => {
    const copy = button().cloneNode(true) as Element;
    copy.querySelectorAll('[aria-hidden="true"]').forEach((el) => el.remove());
    return copy.textContent?.replace(/\s+/g, ' ').trim();
  };
  return { window, run, html, button, name, fetch, setSystemLight };
}

describe('theme-init.js sets the chosen theme before first paint (spec 0006, AC-11, AC-2)', () => {
  it('a stored light choice sets data-theme="light" synchronously', () => {
    const p = page({ stored: 'light' });
    p.run(INIT);
    expect(p.html.getAttribute('data-theme')).toBe('light');
  });

  it('a stored dark choice sets data-theme="dark"', () => {
    const p = page({ stored: 'dark', systemLight: true });
    p.run(INIT);
    expect(p.html.getAttribute('data-theme')).toBe('dark');
  });

  it('nothing stored, or an unknown value, leaves the system preference in charge', () => {
    for (const stored of [undefined, 'sepia', '']) {
      const p = page({ stored });
      p.run(INIT);
      expect(p.html.hasAttribute('data-theme')).toBe(false);
    }
  });

  it('unavailable storage does not throw and sets nothing', () => {
    const p = page({ brokenStorage: true });
    expect(() => p.run(INIT)).not.toThrow();
    expect(p.html.hasAttribute('data-theme')).toBe(false);
  });
});

describe('the toggle (spec 0006, AC-3)', () => {
  it('ships unpressed and hidden, named "Light theme" by its visible label (UX-18)', () => {
    const p = page();
    expect(p.button().getAttribute('type')).toBe('button');
    expect(p.button().getAttribute('aria-pressed')).toBe('false');
    expect(p.button().hidden).toBe(true);
    expect(p.name()).toBe('Light theme');
  });

  it('is shown once its script runs', () => {
    const p = page();
    expect(p.button().hidden).toBe(true);
    p.run(TOGGLE);
    expect(p.button().hidden).toBe(false);
  });

  it('starts unpressed under a dark system preference and turns light on a click', () => {
    const p = page();
    p.run(INIT);
    p.run(TOGGLE);
    expect(p.button().getAttribute('aria-pressed')).toBe('false');
    const before = p.name();
    p.button().click();
    expect(p.html.getAttribute('data-theme')).toBe('light');
    expect(p.button().getAttribute('aria-pressed')).toBe('true');
    expect(p.window.localStorage.getItem('theme')).toBe('light');
    expect(p.name()).toBe(before);
    expect(p.name()).toBe('Light theme');
  });

  it('starts pressed under a light system preference, and the first click turns dark', () => {
    const p = page({ systemLight: true });
    p.run(INIT);
    p.run(TOGGLE);
    expect(p.button().getAttribute('aria-pressed')).toBe('true');
    p.button().click();
    expect(p.html.getAttribute('data-theme')).toBe('dark');
    expect(p.button().getAttribute('aria-pressed')).toBe('false');
    expect(p.window.localStorage.getItem('theme')).toBe('dark');
  });

  it('follows a system theme change while nothing is chosen (review round 1, L-1)', () => {
    const p = page();
    p.run(INIT);
    p.run(TOGGLE);
    expect(p.button().getAttribute('aria-pressed')).toBe('false');
    p.setSystemLight(true);
    expect(p.button().getAttribute('aria-pressed')).toBe('true');
    p.setSystemLight(false);
    expect(p.button().getAttribute('aria-pressed')).toBe('false');
  });

  it('keeps showing a stored choice when the system theme changes', () => {
    const p = page({ stored: 'dark' });
    p.run(INIT);
    p.run(TOGGLE);
    p.setSystemLight(true);
    expect(p.button().getAttribute('aria-pressed')).toBe('false');
  });

  it('the choice survives a reload on the same device', () => {
    const first = page();
    first.run(TOGGLE);
    first.button().click();
    const stored = first.window.localStorage.getItem('theme') ?? undefined;
    const reload = page({ stored });
    reload.run(INIT);
    reload.run(TOGGLE);
    expect(reload.html.getAttribute('data-theme')).toBe('light');
    expect(reload.button().getAttribute('aria-pressed')).toBe('true');
  });

  it('sets no cookie and sends no request', () => {
    const p = page();
    p.run(INIT);
    p.run(TOGGLE);
    p.button().click();
    p.button().click();
    expect(p.window.document.cookie).toBe('');
    expect(p.fetch).not.toHaveBeenCalled();
  });

  it('still switches the page when storage is unavailable', () => {
    const p = page({ brokenStorage: true });
    p.run(TOGGLE);
    expect(() => p.button().click()).not.toThrow();
    expect(p.html.getAttribute('data-theme')).toBe('light');
  });
});
