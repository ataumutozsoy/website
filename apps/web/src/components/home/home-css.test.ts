import { readFileSync } from 'node:fs';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { compileString } from 'sass';
import { describe, expect, it } from 'vitest';

// Spec 0012: the home page's wrap, reduced-motion and token rules, read from the compiled component styles.
// jsdom applies no CSS, so the rules are proven on the CSS itself (as theme-css.test.ts does for main.scss).

/** The compiled `<style lang="scss">` block of a component next to this file. */
function componentCss(name: string): string {
  const file = fileURLToPath(new URL(`./${name}.astro`, import.meta.url));
  const match = /<style lang="scss">([\s\S]*?)<\/style>/.exec(readFileSync(file, 'utf8'));
  if (!match?.[1]) throw new Error(`${name}.astro has no <style lang="scss"> block`);
  return compileString(match[1], { style: 'expanded', url: pathToFileURL(file) }).css;
}

/** A token's compiled value, read through the token file as the components use it. */
function token(name: string): string {
  const url = new URL('./Hero.astro', import.meta.url);
  const css = compileString(`@use '../../styles/tokens' as t;\na { b: t.$${name}; }`, {
    style: 'expanded',
    url,
  }).css;
  return /b: (.*);/.exec(css)?.[1] ?? '';
}

/** The declarations of the first rule whose selector is exactly `selector`, optionally in `media`. */
function block(css: string, selector: string, media?: string): string {
  const scope = media ? (css.split(`@media ${media} {`)[1] ?? '') : css;
  const start = scope.indexOf(`${selector} {`);
  if (start < 0) return '';
  return scope.slice(start, scope.indexOf('}', start));
}

const hero = componentCss('Hero');
const services = componentCss('Services');

describe('320 CSS px with 200 % text: nothing overflows (spec 0012, CB-1)', () => {
  it('the display size never exceeds 14vw at its lower bound', () => {
    expect(token('font-size-display')).toBe('clamp(min(2.75rem, 14vw), 9vw, 6rem)');
  });

  it('the hero headline wraps a word that does not fit', () => {
    expect(block(hero, '.hero__title')).toContain('overflow-wrap: break-word');
  });

  it('a service card may shrink below its longest word, which then wraps', () => {
    const card = block(services, '.services__card');
    expect(card).toContain('min-width: 0');
    expect(card).toContain('overflow-wrap: anywhere');
  });
});

describe('the hero call to action under reduced motion (spec 0012, CB-2)', () => {
  it('still lifts 2px on hover without a reduced-motion preference', () => {
    expect(block(hero, '.hero__cta:hover')).toContain('transform: translateY(-2px)');
  });

  it('does not move on hover with reduced motion on', () => {
    expect(block(hero, '.hero__cta:hover', '(prefers-reduced-motion: reduce)')).toContain(
      'transform: none',
    );
  });
});

describe('minimum pointer-target size (spec 0012, CB-3)', () => {
  it('the token file defines $target-size as 2.75rem (44px)', () => {
    expect(token('target-size')).toBe('2.75rem');
  });
});
