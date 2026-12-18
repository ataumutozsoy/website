import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Index from './index.astro';

const healthReport = (db: 'UP' | 'DOWN') => ({
  status: db,
  components: {
    app: { status: 'UP', details: { version: '0.1.0', schemaVersion: db === 'UP' ? '1' : null } },
    db: { status: db },
  },
});

async function render() {
  const container = await AstroContainer.create();
  const response = await container.renderToResponse(Index);
  return { status: response.status, html: await response.text() };
}

const count = (html: string, re: RegExp) => (html.match(re) ?? []).length;

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('home page', () => {
  it('renders name, tagline and live status on the server (AC-1)', async () => {
    vi.stubGlobal('fetch', async () => Response.json(healthReport('UP')));
    const { status, html } = await render();
    expect(status).toBe(200);
    expect(html).toMatch(/<html[^>]*lang="en"/);
    expect(count(html, /<h1[\s>]/g)).toBe(1);
    expect(html).toMatch(/<h1[^>]*>\s*Ata Umut Özsoy/);
    expect(html).toContain('Software engineer · Portfolio and blog coming soon.');
    expect(html).toContain('API 0.1.0');
    expect(html).toContain('database up');
    expect(html).toContain('schema 1');
  });

  it('still renders, showing database down, when the API reports it (AC-2)', async () => {
    vi.stubGlobal('fetch', async () => Response.json(healthReport('DOWN'), { status: 503 }));
    const { status, html } = await render();
    expect(status).toBe(200);
    expect(html).toContain('database down');
  });

  it('answers 503 with a temporarily-unavailable page and no internals (AC-3)', async () => {
    vi.stubGlobal('fetch', async () => {
      throw new TypeError('fetch failed: connect ECONNREFUSED api:8081 at Socket.connect');
    });
    const { status, html } = await render();
    expect(status).toBe(503);
    expect(html).toContain('temporarily unavailable');
    expect(count(html, /<h1[\s>]/g)).toBe(1);
    for (const internal of ['ECONNREFUSED', 'api:8081', 'TypeError', 'Socket', 'at ', 'Error']) {
      expect(html).not.toContain(internal);
    }
  });
});
