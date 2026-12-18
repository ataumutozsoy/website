import { describe, expect, it } from 'vitest';
import { API_TIMEOUT_MS, getSiteStatus } from './api-status';

const report = (dbStatus: string, schemaVersion: string | null = '1') => ({
  status: dbStatus === 'UP' ? 'UP' : 'DOWN',
  components: {
    app: { status: 'UP', details: { version: '0.1.0', schemaVersion } },
    db: { status: dbStatus },
  },
});

const respond =
  (status: number, body: unknown): typeof fetch =>
  async () =>
    new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json' } });

describe('getSiteStatus', () => {
  it('maps a healthy report to API version, database up and schema version (AC-1)', async () => {
    const status = await getSiteStatus({ fetchImpl: respond(200, report('UP')) });
    expect(status).toEqual({ kind: 'ok', apiVersion: '0.1.0', database: 'up', schemaVersion: '1' });
  });

  it('maps the API 503 "database down" report to database down (AC-2)', async () => {
    const status = await getSiteStatus({ fetchImpl: respond(503, report('DOWN', null)) });
    expect(status).toEqual({
      kind: 'ok',
      apiVersion: '0.1.0',
      database: 'down',
      schemaVersion: null,
    });
  });

  it('is unavailable when the connection is refused (AC-3)', async () => {
    const refused: typeof fetch = async () => {
      throw new TypeError('fetch failed: connect ECONNREFUSED 10.0.0.2:8081');
    };
    expect(await getSiteStatus({ fetchImpl: refused })).toEqual({ kind: 'unavailable' });
  });

  it('is unavailable when the API does not answer before the timeout (AC-3)', async () => {
    const hanging: typeof fetch = (_url, init) =>
      new Promise((_resolve, reject) => {
        init?.signal?.addEventListener('abort', () => reject(init.signal?.reason));
      });
    const started = Date.now();
    expect(await getSiteStatus({ fetchImpl: hanging, timeoutMs: 50 })).toEqual({
      kind: 'unavailable',
    });
    expect(Date.now() - started).toBeLessThan(1000);
  });

  it('waits at most 2 seconds by default (Requirement 3)', () => {
    expect(API_TIMEOUT_MS).toBe(2000);
  });

  it('is unavailable on an unexpected status or a body that is not a report', async () => {
    expect(await getSiteStatus({ fetchImpl: respond(500, {}) })).toEqual({ kind: 'unavailable' });
    expect(await getSiteStatus({ fetchImpl: respond(200, { status: 'UP' }) })).toEqual({
      kind: 'unavailable',
    });
    const notJson: typeof fetch = async () => new Response('<html>', { status: 200 });
    expect(await getSiteStatus({ fetchImpl: notJson })).toEqual({ kind: 'unavailable' });
  });
});
