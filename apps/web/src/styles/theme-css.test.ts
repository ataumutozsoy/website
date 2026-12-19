import { fileURLToPath } from 'node:url';
import { compile } from 'sass';
import { describe, expect, it } from 'vitest';

// Which palette applies when (spec 0006, R-3, R-7), read from the compiled stylesheet: jsdom applies
// no CSS, so the themes are proven on the CSS itself. Sass prints attribute values unquoted.
const css = compile(fileURLToPath(new URL('./main.scss', import.meta.url)), {
  style: 'expanded',
}).css;

/** The declarations of the first rule whose selector is exactly `selector`, optionally in `media`. */
function block(selector: string, media?: string): string {
  const scope = media ? (css.split(`@media ${media} {`)[1] ?? '') : css;
  const start = scope.indexOf(`${selector} {`);
  if (start < 0) return '';
  return scope.slice(start, scope.indexOf('}', start));
}

describe('themes in the compiled CSS (spec 0006, AC-2)', () => {
  it('the dark palette is the default on :root', () => {
    const root = block(':root');
    expect(root).toContain('color-scheme: dark');
    expect(root).toContain('--color-bg: #0b0d12');
  });

  it('a light system preference applies the light palette unless dark was chosen', () => {
    const rule = block(':root:not([data-theme=dark])', '(prefers-color-scheme: light)');
    expect(rule).toContain('color-scheme: light');
    expect(rule).toContain('--color-bg: #fff');
  });

  it('a chosen light theme applies the light palette whatever the system says', () => {
    const rule = block(':root[data-theme=light]');
    expect(rule).toContain('color-scheme: light');
    expect(rule).toContain('--color-bg: #fff');
  });

  it('every role of both palettes becomes a custom property', () => {
    for (const role of ['bg', 'surface', 'raised', 'border', 'text', 'muted', 'accent']) {
      expect(block(':root')).toContain(`--color-${role}:`);
      expect(block(':root[data-theme=light]')).toContain(`--color-${role}:`);
    }
    expect(block(':root')).toContain('--color-on-accent:');
  });
});

describe('global rules (spec 0006, plan check round 1, L-5)', () => {
  it('hidden always hides, whatever a component sets (AC-4)', () => {
    expect(block('[hidden]')).toContain('display: none !important');
  });

  it('reduced motion turns every transition and animation off (AC-9, UX-35)', () => {
    const rule = block('*,\n  *::before,\n  *::after', '(prefers-reduced-motion: reduce)');
    expect(rule).toContain('transition: none !important');
    expect(rule).toContain('animation: none !important');
  });
});
