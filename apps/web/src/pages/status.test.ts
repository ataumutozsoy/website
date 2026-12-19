import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Status from './status.astro';

// Spec 0001's AC-1…AC-3, moved from the home page to /status by spec 0006 (R-6, AC-10).
const healthReport = (db: 'UP' | 'DOWN') => ({
  status: db,
  components: {
    app: { status: 'UP', details: { version: '0.1.0', schemaVersion: db === 'UP' ? '1' : null } },
    db: { status: db },
  },
});

async function render() {
  const container = await AstroContainer.create();
  const response = await container.renderToResponse(Status, {
    request: new Request('https://ataumutozsoy.com/status'),
  });
  return { status: response.status, html: await response.text() };
}

const count = (html: string, re: RegExp) => (html.match(re) ?? []).length;

function expectPageMeta(html: string) {
  expect(html).toMatch(/<html[^>]*lang="en"/);
  expect(html).toContain('<meta name="robots" content="noindex">');
  expect(html).toMatch(/<title>Site status<\/title>/);
  expect(count(html, /<h1[\s>]/g)).toBe(1);
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('status page', () => {
  it('renders the live status on the server (spec 0001 AC-1; spec 0006 AC-10)', async () => {
    vi.stubGlobal('fetch', async () => Response.json(healthReport('UP')));
    const { status, html } = await render();
    expect(status).toBe(200);
    expectPageMeta(html);
    expect(html).toMatch(/<h1[^>]*>\s*Site status\s*<\/h1>/);
    expect(html).toContain('API 0.1.0');
    expect(html).toContain('database up');
    expect(html).toContain('schema 1');
    expect(html).toMatch(/<a[^>]*href="\/status"[^>]*aria-current="page"/);
  });

  it('still renders, showing database down, when the API reports it (spec 0001 AC-2)', async () => {
    vi.stubGlobal('fetch', async () => Response.json(healthReport('DOWN'), { status: 503 }));
    const { status, html } = await render();
    expect(status).toBe(200);
    expectPageMeta(html);
    expect(html).toMatch(/<h1[^>]*>\s*Site status\s*<\/h1>/);
    expect(html).toContain('database down');
  });

  it('answers 503 with a temporarily-unavailable page and no internals (spec 0001 AC-3)', async () => {
    vi.stubGlobal('fetch', async () => {
      throw new TypeError('fetch failed: connect ECONNREFUSED api:8081 at Socket.connect');
    });
    const { status, html } = await render();
    expect(status).toBe(503);
    expectPageMeta(html);
    expect(html).toContain('temporarily unavailable');
    for (const internal of ['ECONNREFUSED', 'api:8081', 'TypeError', 'Socket', 'at ', 'Error']) {
      expect(html).not.toContain(internal);
    }
  });
});
