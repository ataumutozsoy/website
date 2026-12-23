import { describe, expect, it } from 'vitest';
import { scanHtml } from './scan';

// A rule that crashes never ran, so the scan counts it as a failure (spec 0003; spec 0013, CB-1).
const page =
  '<!doctype html><html lang="en"><head><title>Fixture</title></head>' +
  '<body><main><h1>Fixture</h1><p>Text.</p></main></body></html>';

/** One custom WCAG A rule whose single check passes, or throws when `crash` is set. */
function rule(crash: boolean) {
  return {
    checks: [
      {
        id: 'fixture-check',
        evaluate: crash
          ? () => {
              throw new Error('fixture rule crashed on purpose');
            }
          : () => true,
      },
    ],
    rules: [
      {
        id: 'fixture-rule',
        selector: 'p',
        tags: ['wcag2a'],
        any: ['fixture-check'],
        all: [],
        none: [],
      },
    ],
  };
}

describe('a crashed axe rule is a violation (spec 0013, CB-1)', () => {
  it('reports "axe error: the rule did not run" for a rule that throws', async () => {
    const { violations } = await scanHtml(page, 'fixture', { configure: rule(true) });
    expect(violations).toContain('fixture · fixture-rule · axe error: the rule did not run');
  });

  it('reports nothing for the same rule when it does not throw', async () => {
    const { violations } = await scanHtml(page, 'fixture', { configure: rule(false) });
    expect(violations.filter((v) => v.includes('fixture-rule'))).toEqual([]);
  });
});
