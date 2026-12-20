import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { CONTRAST_PAIRS, type ContrastPair, type PairKind } from './contrast-pairs';

// WCAG 2.2 AA thresholds (spec 0003, Requirement 3; docs/design.md UX-14, UX-15).
const THRESHOLD: Record<PairKind, number> = { text: 4.5, 'large-text': 3, 'non-text': 3 };

/**
 * The theme palettes of the token file (spec 0006, R-1): `$palette-<theme>: (role: #hex, …);`.
 * Each role is returned as `color-<role>`; an entry whose value is not a 3- or 6-digit hex is left
 * out, so a pair that uses it fails as "not found" and never passes.
 */
export function readPalettes(scss: string): Record<string, Record<string, string>> {
  const palettes: Record<string, Record<string, string>> = {};
  for (const block of scss.matchAll(/^\$palette-([a-z0-9-]+):\s*\(([^)]*)\);/gm)) {
    const [, theme, body] = block;
    if (!theme || body === undefined) continue;
    const tokens: Record<string, string> = {};
    for (const m of body.matchAll(
      /^\s*([a-z0-9-]+):\s*(#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{3}))\s*,?\s*$/gm,
    )) {
      const [, role, value] = m;
      if (role && value) tokens[`color-${role}`] = value;
    }
    palettes[theme] = tokens;
  }
  return palettes;
}

/** Roles that one palette has and another lacks: both themes must define every role. */
export function missingRoles(palettes: Record<string, Record<string, string>>): string[] {
  const all = new Set(Object.values(palettes).flatMap((p) => Object.keys(p)));
  return Object.entries(palettes).flatMap(([theme, p]) =>
    [...all].filter((role) => !(role in p)).map((role) => `${theme}: ${role} is missing`),
  );
}

function luminance(hex: string): number {
  const h = hex.length === 4 ? hex.replace(/^#(.)(.)(.)$/, '#$1$1$2$2$3$3') : hex;
  const channel = (i: number): number => {
    const c = parseInt(h.slice(i, i + 2), 16) / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  };
  return 0.2126 * channel(1) + 0.7152 * channel(3) + 0.0722 * channel(5);
}

export function contrastRatio(a: string, b: string): number {
  const la = luminance(a);
  const lb = luminance(b);
  return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
}

/** Failure lines for pairs below their threshold, naming both tokens and the ratio. */
export function contrastFailures(pairs: ContrastPair[], tokens: Record<string, string>): string[] {
  return pairs.flatMap((p) => {
    const fg = tokens[p.fg];
    const bg = tokens[p.bg];
    if (!fg || !bg) return [`${p.fg} on ${p.bg}: token not found in _tokens.scss`];
    const ratio = contrastRatio(fg, bg);
    if (!Number.isFinite(ratio)) return [`${p.fg} on ${p.bg}: ratio could not be computed (UX-14)`];
    const min = THRESHOLD[p.kind];
    return ratio < min
      ? [`${p.fg} on ${p.bg} (${p.kind}, ${p.use}): ${ratio.toFixed(2)}:1 < ${min}:1 (UX-14)`]
      : [];
  });
}

const palettes = readPalettes(readFileSync(new URL('./_tokens.scss', import.meta.url), 'utf8'));
const tokens = palettes['dark'] ?? {};

describe('declared colour pairings meet WCAG 2.2 AA in both themes (spec 0003 AC-4; spec 0006 AC-1)', () => {
  it('the token file defines a dark and a light palette with the same roles', () => {
    expect(Object.keys(palettes).sort()).toEqual(['dark', 'light']);
    expect(missingRoles(palettes)).toEqual([]);
  });

  for (const theme of ['dark', 'light']) {
    it(`every pairing meets its threshold in the ${theme} theme`, () => {
      expect(contrastFailures(CONTRAST_PAIRS, palettes[theme] ?? {})).toEqual([]);
    });
  }
});

describe('the contrast check (spec 0003, AC-5)', () => {
  it('computes the WCAG ratio', () => {
    expect(contrastRatio('#000000', '#ffffff')).toBeCloseTo(21, 5);
    expect(contrastRatio('#fff', '#fff')).toBeCloseTo(1, 5);
    expect(contrastRatio('#767676', '#ffffff')).toBeCloseTo(4.54, 2);
  });

  it('fails a pairing below its threshold, naming both tokens and the ratio', () => {
    const dark = { ...tokens, 'color-muted': '#3a3f4b' };
    const failures = contrastFailures(
      [{ fg: 'color-muted', bg: 'color-surface', kind: 'text', use: 'status items' }],
      dark,
    );
    expect(failures).toHaveLength(1);
    expect(failures[0]).toMatch(
      /^color-muted on color-surface \(text, status items\): \d+\.\d\d:1 < 4\.5:1 \(UX-14\)$/,
    );
  });

  it('fails a pairing whose colour cannot be measured, never passes it', () => {
    const t = { 'color-a': '#abcd', 'color-b': '#ffffff' };
    expect(contrastFailures([{ fg: 'color-a', bg: 'color-b', kind: 'text', use: 'x' }], t)).toEqual(
      ['color-a on color-b: ratio could not be computed (UX-14)'],
    );
    expect(readPalettes('$palette-dark: (\n  a: #abcd,\n  b: #abcdef,\n);\n')).toEqual({
      dark: { 'color-b': '#abcdef' },
    });
  });

  it('fails a role that one theme lacks (spec 0006, plan check round 2, L-2)', () => {
    const p = {
      dark: { 'color-a': '#000000', 'color-b': '#ffffff' },
      light: { 'color-a': '#000000' },
    };
    expect(missingRoles(p)).toEqual(['light: color-b is missing']);
    expect(
      contrastFailures([{ fg: 'color-a', bg: 'color-b', kind: 'text', use: 'x' }], p.light),
    ).toEqual(['color-a on color-b: token not found in _tokens.scss']);
  });

  it('applies 3:1 to large text and non-text', () => {
    const t = { 'color-a': '#949494', 'color-b': '#ffffff' }; // about 3.03:1
    expect(
      contrastFailures([{ fg: 'color-a', bg: 'color-b', kind: 'non-text', use: 'x' }], t),
    ).toEqual([]);
    expect(
      contrastFailures([{ fg: 'color-a', bg: 'color-b', kind: 'text', use: 'x' }], t),
    ).toHaveLength(1);
  });
});
