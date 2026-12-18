import { fileURLToPath } from 'node:url';
import { ESLint } from 'eslint';
import { describe, expect, it } from 'vitest';

// The style-attribute half of UX-24 (spec 0004, R-2), run with the project's ESLint config.
const cwd = fileURLToPath(new URL('../../', import.meta.url));
const eslint = new ESLint({ cwd });
const file = fileURLToPath(new URL('../components/Fixture.astro', import.meta.url));

async function ux24(markup: string): Promise<string[]> {
  const [result] = await eslint.lintText(
    `---\nconst x = {};\nconst s = {};\nconst style = '';\n---\n${markup}\n`,
    {
      filePath: file,
    },
  );
  return (result?.messages ?? [])
    .filter((m) => m.message.includes('UX-24'))
    .map((m) => {
      expect(m.message).toContain('docs/design.md');
      expect(result?.filePath).toBe(file);
      expect(m.line).toBeGreaterThan(0);
      return `${m.line}: ${m.message}`;
    });
}

describe('a style attribute that sets a UX-24 property is refused (spec 0004, AC-3, AC-6)', () => {
  it.each([
    ['a string colour', '<div style="color: red"></div>'],
    ['an upper-case property', '<div style="COLOR: red"></div>'],
    ['a string padding', '<div style="display: block; padding: 4px"></div>'],
    ['a string border colour', '<div style="border-color: red"></div>'],
    ['an object font family', "<div style={{ fontFamily: 'Arial' }}></div>"],
    ['an object kebab key', "<div style={{ 'background-color': x }}></div>"],
    ['an object spread', '<div style={{ ...s }}></div>'],
    ['an identifier', '<div style={x}></div>'],
    ['a template literal', '<div style=`padding: 4px`></div>'],
    ['the shorthand', '<div {style}></div>'],
    ['an upper-case attribute name', '<div STYLE={x}></div>'],
  ])('%s', async (_name, markup) => {
    expect(await ux24(markup)).not.toEqual([]);
  });
});

describe('a style attribute that sets only other properties passes (spec 0004, AC-3)', () => {
  it.each([
    ['display', '<div style="display: block"></div>'],
    ['border-radius', '<div style="border-radius: 0"></div>'],
    ['an object with a plain key', "<div style={{ display: 'block' }}></div>"],
  ])('%s', async (_name, markup) => {
    expect(await ux24(markup)).toEqual([]);
  });
});

// Spec 0005: image and filter properties can carry a colour (a gradient, a drop-shadow), so they are
// refused by key, whatever the value.
const camel = (p: string) =>
  p.replace(/^-/, '').replace(/-([a-z])/g, (_m, c: string) => c.toUpperCase());
const imageAndFilter = [
  'background-image',
  'border-image',
  'border-image-source',
  'border-image-width',
  'mask',
  'mask-image',
  'mask-size',
  'mask-border',
  'filter',
  'backdrop-filter',
  'list-style',
  'list-style-image',
  '-webkit-mask-image',
  '-webkit-backdrop-filter',
];

describe('image and filter properties are refused (spec 0005, AC-1, AC-4)', () => {
  it.each(
    imageAndFilter.flatMap((p) => [
      [`${p} as a camelCase key`, `<div style={{ ${camel(p)}: x }}></div>`],
      [`${p} as a kebab-case key`, `<div style={{ '${p}': x }}></div>`],
      [`${p} as a string`, `<div style="${p}: none"></div>`],
    ]),
  )('%s', async (_name, markup) => {
    expect(await ux24(markup)).not.toEqual([]);
  });
});

describe('image and filter properties are refused whatever the value (spec 0005, AC-2)', () => {
  it.each([
    ['a string blur filter', '<div style="filter: blur(2px)"></div>'],
    ['an object blur filter', "<div style={{ filter: 'blur(2px)' }}></div>"],
    ['a string url background image', '<div style="background-image: url(/a.png)"></div>'],
    ['an object url background image', "<div style={{ backgroundImage: 'url(/a.png)' }}></div>"],
  ])('%s', async (_name, markup) => {
    expect(await ux24(markup)).not.toEqual([]);
  });
});

describe('a style attribute with only properties outside UX-24 passes (spec 0005, AC-3)', () => {
  it.each([
    ['display', "<div style={{ display: 'block' }}></div>"],
    ['opacity', '<div style="opacity: 0.5"></div>'],
    ['border-radius', "<div style={{ borderRadius: '0' }}></div>"],
    ['list-style-type', '<div style="list-style-type: none"></div>'],
  ])('%s', async (_name, markup) => {
    expect(await ux24(markup)).toEqual([]);
  });
});

describe('a style block the token lint cannot read is refused (spec 0004, R-1)', () => {
  it.each([
    ['lang="sass"', '<style lang="sass">\n.a\n  color: #fff\n</style>'],
    ['lang="less"', '<style lang="less">\n.a { padding: 4px; }\n</style>'],
  ])('%s', async (_name, markup) => {
    expect(await ux24(markup)).not.toEqual([]);
  });

  it.each([
    ['lang="scss"', '<style lang="scss">\n.a { padding: $space-1; }\n</style>'],
    ['no lang', '<style>\n.a { display: block; }\n</style>'],
  ])('%s passes', async (_name, markup) => {
    expect(await ux24(markup)).toEqual([]);
  });
});
