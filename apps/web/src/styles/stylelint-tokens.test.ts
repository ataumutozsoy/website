import { fileURLToPath } from 'node:url';
import stylelint from 'stylelint';
import { describe, expect, it } from 'vitest';

// The token lint (spec 0003, Requirement 4; docs/design.md UX-24), run with the project config.
const configFile = fileURLToPath(new URL('../../.stylelintrc.json', import.meta.url));
const stylesDir = fileURLToPath(new URL('./', import.meta.url));

async function lint(code: string, file = 'main.scss'): Promise<string[]> {
  const { results } = await stylelint.lint({
    code,
    codeFilename: `${stylesDir}${file}`,
    configFile,
  });
  return results.flatMap((r) => r.warnings.map((w) => w.text));
}

const ux24 = (warnings: string[]) => warnings.filter((w) => w.includes('UX-24'));

// A refusal must name UX-24 and the guide, and point at a file and a line (spec 0004, AC-6).
async function refusals(code: string, file: string): Promise<string[]> {
  const { results } = await stylelint.lint({
    code,
    codeFilename: `${stylesDir}${file}`,
    configFile,
  });
  return results.flatMap((r) =>
    r.warnings
      .filter((w) => w.text.includes('UX-24'))
      .map((w) => {
        expect(w.text).toContain('docs/design.md');
        expect(r.source).toContain(file);
        expect(w.line).toBeGreaterThan(0);
        return `${file}:${w.line} ${w.text}`;
      }),
  );
}

describe('raw values outside the token file are refused, citing UX-24 (spec 0003, AC-6)', () => {
  it.each([
    ['a hex colour', '.a {\n  color: #fff;\n}\n'],
    ['an rgb() colour', '.a {\n  color: rgb(0 0 0);\n}\n'],
    ['a named colour', '.a {\n  color: red;\n}\n'],
    ['a raw font family', '.a {\n  font-family: Arial;\n}\n'],
    ['the font shorthand', '.a {\n  font: 1rem $font-sans;\n}\n'],
    ['raw padding', '.a {\n  padding: 4px;\n}\n'],
    ['raw margin', '.a {\n  margin: 1rem;\n}\n'],
    ['a raw gap', '.a {\n  gap: 3px;\n}\n'],
    ['a raw offset', '.a {\n  top: 50%;\n}\n'],
    ['a mixed value', '.a {\n  margin: 0 4px;\n}\n'],
  ])('%s', async (_name, code) => {
    expect(ux24(await lint(code))).not.toEqual([]);
  });
});

describe('tokens, keywords and the token file stay green (spec 0003, AC-6)', () => {
  it.each([
    ['a spacing token', '.a {\n  padding: $space-1;\n}\n'],
    ['zero and auto', '.a {\n  margin: 0 auto;\n}\n'],
    ['a negative token', '.a {\n  margin-top: -$space-1;\n}\n'],
    ['token arithmetic', '.a {\n  padding: $space-1 * 0.5 $space-1 * 1.5;\n}\n'],
    ['calc of tokens', '.a {\n  gap: calc($space-1 * 1.5);\n}\n'],
    ['a font token', '.a {\n  font-family: $font-sans;\n}\n'],
    [
      'currentcolor and transparent',
      '.a {\n  border-color: currentcolor;\n  background: transparent;\n}\n',
    ],
    ['CSS-wide keywords', '.a {\n  margin: inherit;\n}\n'],
  ])('%s', async (_name, code) => {
    expect(await lint(code)).toEqual([]);
  });

  it('allows raw values in _tokens.scss', async () => {
    expect(ux24(await lint('$color-x: #fff;\n$space-x: 4px;\n', '_tokens.scss'))).toEqual([]);
  });
});

describe('raw values in .astro style blocks are refused (spec 0004, AC-1, AC-6)', () => {
  it.each([
    ['a scoped hex colour', '<style>\n  .a {\n    color: #fff;\n  }\n</style>\n'],
    ['a scoped raw font family', '<style>\n  .a {\n    font-family: Arial;\n  }\n</style>\n'],
    ['scoped raw padding', '<style>\n  .a {\n    padding: 4px;\n  }\n</style>\n'],
    ['a global hex colour', '<style is:global>\n  .a {\n    color: #fff;\n  }\n</style>\n'],
    [
      'a global raw font family',
      '<style is:global>\n  .a {\n    font-family: Arial;\n  }\n</style>\n',
    ],
    ['global raw padding', '<style is:global>\n  .a {\n    padding: 4px;\n  }\n</style>\n'],
    [
      'raw padding in an SCSS block',
      '<style lang="scss">\n  .a {\n    padding: 4px;\n  }\n</style>\n',
    ],
  ])('%s', async (_name, code) => {
    expect(await refusals(`<div class="a"></div>\n${code}`, 'Component.astro')).not.toEqual([]);
  });
});

describe('token-only .astro style blocks pass (spec 0004, AC-2)', () => {
  it('an SCSS block that uses tokens', async () => {
    const code =
      '<div class="a"></div>\n<style lang="scss">\n  @use \'../styles/tokens\' as *;\n\n' +
      '  .a {\n    padding: $space-1;\n    color: $color-text;\n  }\n</style>\n';
    expect(await lint(code, 'Component.astro')).toEqual([]);
  });
});

describe('a plain style attribute passes stylelint (spec 0004, AC-3, M-3)', () => {
  it('style="display: block"', async () => {
    expect(await lint('<div style="display: block"></div>\n', 'Component.astro')).toEqual([]);
  });
});

describe('local variables outside the token file (spec 0004, AC-4, AC-6)', () => {
  it.each([
    ['a raw colour', '$c: #fff;\n'],
    ['a raw font family', "$f: 'Arial';\n"],
    ['a raw length', '$g: 3px;\n'],
    ['a raw percentage', '$g: 50%;\n'],
  ])('refuses %s', async (_name, code) => {
    expect(await refusals(code, 'main.scss')).not.toEqual([]);
  });

  it.each([
    ['token arithmetic', '$g: $space-2 * 2;\n'],
    ['math.div of tokens', '$g: math.div($space-2, 2);\n'],
  ])('allows %s', async (_name, code) => {
    expect(ux24(await lint(code))).toEqual([]);
  });
});

const colourFunctions: [string, string][] = [
  ['color.adjust', '.a {\n  color: color.adjust($color-accent, $lightness: 10%);\n}\n'],
  ['color.mix', '.a {\n  color: color.mix($color-accent, $color-bg);\n}\n'],
  ['color.scale', '.a {\n  color: color.scale($color-accent, $lightness: 10%);\n}\n'],
  ['lighten', '.a {\n  color: lighten($color-accent, 10%);\n}\n'],
  ['rgba of a token', '.a {\n  color: rgba($color-accent, 0.5);\n}\n'],
  ['color-mix()', '.a {\n  color: color-mix(in srgb, $color-accent, $color-bg);\n}\n'],
  ['an underscore spelling (fade_out)', '.a {\n  color: fade_out($color-accent, 0.1);\n}\n'],
  ['an underscore spelling (adjust_hue)', '.a {\n  color: adjust_hue($color-accent, 10deg);\n}\n'],
  [
    'an underscore module member (color.to_space)',
    '.a {\n  color: color.to_space($color-accent, hsl);\n}\n',
  ],
  ['color.hwb', '.a {\n  color: color.hwb(10, 20%, 30%);\n}\n'],
  ['relative colour syntax', '.a {\n  color: rgb(from $color-accent r g b / 50%);\n}\n'],
];

describe('colour functions outside the token file are refused (spec 0004, AC-5, AC-6)', () => {
  it.each(colourFunctions)('%s', async (_name, code) => {
    expect(await refusals(code, 'main.scss')).not.toEqual([]);
  });
});

describe('colour functions inside the token file raise no UX-24 warning (spec 0004, AC-5)', () => {
  it.each(colourFunctions)('%s', async (_name, code) => {
    expect(ux24(await lint(code, '_tokens.scss'))).toEqual([]);
  });

  it('keeps native transforms and filters green', async () => {
    const code = '.a {\n  transform: scale(1.1);\n  filter: invert(1) grayscale(1);\n}\n';
    expect(await lint(code)).toEqual([]);
  });
});

describe('raw values in Sass at-rule parameters are refused (spec 0013, CB-2)', () => {
  it.each([
    ['a hex colour in @include', '@include x(#fff);\n'],
    ['a named colour in @include', '@include x(red);\n'],
    ['a raw length in @include', '@include x(4px);\n'],
    ['a CSS colour function in @include', '@include x(rgb(0 0 0));\n'],
    ['a Sass colour function in @include', '@include x(color.mix($a, $b));\n'],
    ['a legacy Sass colour function in @include', '@include x(lighten($a, 10));\n'],
    ['a unit outside the common list (dvh)', '@include x(1dvh);\n'],
    ['a raw value inside interpolation', '@include x(#{#fff});\n'],
    ['a raw length in @return', '@function f() {\n  @return 4px;\n}\n'],
    ['a Sass colour function in @return', '@function f() {\n  @return color.complement($c);\n}\n'],
    ['a raw length as a @mixin default', '@mixin m($p: 4px) {\n  margin: $p;\n}\n'],
    ['a hex colour as a @function default', '@function f($c: #fff) {\n  @return $c;\n}\n'],
    ['raw lengths in an @each list', '@each $s in 1rem, 2rem {\n  .a {\n    margin: $s;\n  }\n}\n'],
    ['a percentage in @include', '@include x(50%);\n'],
    ['a percentage in @return', '@function f() {\n  @return 100%;\n}\n'],
    ['percentages in an @each list', '@each $s in 10%, 20% {\n  .a {\n    top: $s;\n  }\n}\n'],
    [
      'a named colour inside a nested default',
      '@mixin m($c: map.get($m, red)) {\n  color: $c;\n}\n',
    ],
    ['named colours in an @each list', '@each $c in red, blue {\n  .a {\n    color: $c;\n  }\n}\n'],
  ])('%s', async (_name, code) => {
    expect(await refusals(code, 'main.scss')).not.toEqual([]);
  });

  it('refuses a raw length in an @include inside an .astro SCSS block', async () => {
    const code =
      '<div class="a"></div>\n<style lang="scss">\n  .a {\n    @include x(4px);\n  }\n</style>\n';
    expect(await refusals(code, 'Component.astro')).not.toEqual([]);
  });
});

describe('tokens, unitless numbers and keywords in at-rules stay green (spec 0013, CB-2, PB-1)', () => {
  it.each([
    [
      'tokens whose names contain a colour word',
      '@include theme-properties($palette-red-ish, dark);\n',
    ],
    ['tokens, unitless numbers and zero', '@include x($space-1, 2, 0);\n'],
    ['a keyword argument with a token', '@include x($name: $space-1);\n'],
    ['token and unitless defaults', '@mixin m($p: $space-1, $n: 2) {\n  margin: $p;\n}\n'],
    [
      'an @each over a token map',
      '@each $role, $value in $palette {\n  .a {\n    color: $value;\n  }\n}\n',
    ],
    ['token arithmetic in @return', '@function f($a) {\n  @return $a * 2;\n}\n'],
    ['a quoted string', '@include x("4px red");\n'],
    ['transparent and currentcolor', '@include x(transparent, currentcolor);\n'],
    ['a mixin whose name holds a colour word', '@include red-box($space-1);\n'],
    ['a native transform function', '@include x(scale(1.1));\n'],
  ])('%s', async (_name, code) => {
    expect(ux24(await lint(code))).toEqual([]);
  });

  it('allows raw values in at-rules in _tokens.scss', async () => {
    const code = '@mixin m($p: 4px, $c: #fff) {\n  margin: $p;\n}\n@include m(red);\n';
    expect(ux24(await lint(code, '_tokens.scss'))).toEqual([]);
  });
});
