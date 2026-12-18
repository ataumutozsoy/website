// Accessibility scan of server-rendered HTML (spec 0003, Requirement 1; docs/design.md UX-9).
// axe-core runs inside a jsdom window: no browser, no layout, no loaded stylesheets.
import axe from 'axe-core';
import { JSDOM } from 'jsdom';

/** WCAG 2.2 Level A and AA, as axe tags them. */
export const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22a', 'wcag22aa'];

/** Best-practice rules UX-20 relies on; enabled on top of the WCAG tags. */
export const EXTRA_RULES = [
  'page-has-heading-one',
  'heading-order',
  'landmark-one-main',
  'landmark-no-duplicate-main',
  'region',
];

/**
 * Rules that need a browser's layout or loaded CSS, which jsdom does not have. Each is covered
 * elsewhere (plan 0003): colour-contrast by the token contrast test (UX-14) and review;
 * target-size (UX-19), link-in-text-block (UX-16) and scrollable-region-focusable (UX-10) by
 * review and QA's keyboard-only check.
 */
export const LAYOUT_RULES = [
  'color-contrast',
  'target-size',
  'link-in-text-block',
  'scrollable-region-focusable',
];

export interface ScanResult {
  /** One line per offending element: `page · state · rule · selector`. */
  violations: string[];
  /** Results axe could not decide, for information only. */
  incomplete: string[];
}

function lines(label: string, results: axe.Result[]): string[] {
  return results.flatMap((r) => r.nodes.map((n) => `${label} · ${r.id} · ${n.target.join(' ')}`));
}

/** Scans one document. `label` names the page and state, e.g. `index · status shown`. */
export async function scanHtml(html: string, label: string): Promise<ScanResult> {
  const dom = new JSDOM(html, { runScripts: 'outside-only' });
  try {
    const win = dom.window as unknown as Window & { axe: typeof axe; eval(src: string): void };
    win.eval(axe.source);
    const rules: Record<string, { enabled: boolean }> = {};
    for (const id of EXTRA_RULES) rules[id] = { enabled: true };
    for (const id of LAYOUT_RULES) rules[id] = { enabled: false };
    const results = await win.axe.run(win.document, {
      runOnly: { type: 'tag', values: WCAG_TAGS },
      rules,
      resultTypes: ['violations', 'incomplete'],
    });
    return {
      violations: lines(label, results.violations),
      incomplete: lines(label, results.incomplete),
    };
  } finally {
    dom.window.close();
  }
}

/** Routed pages under src/pages that are not in the scan registry (spec 0003, Requirement 2). */
export function unscannedPages(pagePaths: string[], registered: string[]): string[] {
  const known = new Set(registered);
  return pagePaths
    .map((p) => p.replace(/^.*?\/pages\//, ''))
    .filter((p) => !p.split('/').some((segment) => segment.startsWith('_')))
    .map((p) => p.replace(/\.(astro|md|mdx|html)$/, ''))
    .filter((route) => !known.has(route));
}
