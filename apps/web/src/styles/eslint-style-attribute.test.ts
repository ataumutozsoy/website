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
