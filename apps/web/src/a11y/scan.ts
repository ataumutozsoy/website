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
 * review and QA's keyboard-only check; label-content-name-mismatch (UX-18) needs a canvas to
 * measure text and is covered by review.
 */
export const LAYOUT_RULES = [
  'color-contrast',
  'target-size',
  'link-in-text-block',
  'scrollable-region-focusable',
  'label-content-name-mismatch',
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

export interface ScanOptions {
  /** Extra axe configuration applied before the run; a test seam only (spec 0013, CB-1). */
  configure?: axe.Spec;
}

/** Scans one document. `label` names the page and state, e.g. `index · status shown`. */
export async function scanHtml(
  html: string,
  label: string,
  options: ScanOptions = {},
): Promise<ScanResult> {
  const dom = new JSDOM(html, { runScripts: 'outside-only' });
  try {
    const win = dom.window as unknown as Window & { axe: typeof axe; eval(src: string): void };
    // jsdom has no layout, so it lacks elementFromPoint; page-level axe rules (page-has-heading-one,
    // landmark-one-main) call it and would error into `incomplete` instead of running
    // (docs/conventions.md, Known traps). With no layout, nothing is "at" any point.
    win.document.elementFromPoint = () => null;
    win.document.elementsFromPoint = () => [];
    win.eval(axe.source);
    if (options.configure) win.axe.configure(options.configure);
    const rules: Record<string, { enabled: boolean }> = {};
    for (const id of EXTRA_RULES) rules[id] = { enabled: true };
    for (const id of LAYOUT_RULES) rules[id] = { enabled: false };
    const results = await win.axe.run(win.document, {
      runOnly: { type: 'tag', values: WCAG_TAGS },
      rules,
      resultTypes: ['violations', 'incomplete'],
    });
    // A rule that crashed never ran: report it as a failure, never as information.
    const crashed = results.incomplete
      .filter((r) => (r as axe.Result & { error?: unknown }).error !== undefined)
      .map((r) => `${label} · ${r.id} · axe error: the rule did not run`);
    return {
      violations: [...lines(label, results.violations), ...crashed],
      incomplete: lines(label, results.incomplete),
    };
  } finally {
    dom.window.close();
  }
}

/** File types Astro routes as pages (astro/dist/core/constants.js); endpoints (.ts/.js) are not pages. */
export const PAGE_EXTENSION = /\.(astro|md|mdx|markdown|mdown|mkdn|mkd|mdwn|html)$/;

/** Routed pages under src/pages that are not in the scan registry (spec 0003, Requirement 2). */
export function unscannedPages(pagePaths: string[], registered: string[]): string[] {
  const known = new Set(registered);
  return pagePaths
    .map((p) => p.replace(/^.*?\/pages\//, ''))
    .filter((p) => !p.split('/').some((segment) => segment.startsWith('_')))
    .map((p) => p.replace(PAGE_EXTENSION, ''))
    .filter((route) => !known.has(route));
}
