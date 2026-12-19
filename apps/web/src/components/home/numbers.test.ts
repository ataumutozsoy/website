import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { describe, expect, it } from 'vitest';
import Numbers from './Numbers.astro';

// The numbers band (spec 0006, R-5.2, AC-5): renders the entries, or nothing at all.
async function render(numbers: { value: string; label: string }[]) {
  const container = await AstroContainer.create();
  return container.renderToString(Numbers, { props: { numbers } });
}

describe('numbers band', () => {
  it('renders each entry as a value and a label', async () => {
    const html = await render([
      { value: '10+', label: 'years' },
      { value: '30', label: 'projects' },
    ]);
    expect(html).toContain('data-testid="numbers"');
    expect(html.match(/class="numbers__item[^"]*"/g)).toHaveLength(2);
    expect(html).toContain('10+');
    expect(html).toContain('projects');
  });

  it('renders nothing for an empty list, so no number is invented', async () => {
    expect((await render([])).trim()).toBe('');
  });
});
