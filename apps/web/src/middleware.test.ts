import { describe, expect, it } from 'vitest';
import { isAdminPath, onRequest } from './middleware';

// Admin responses carry noindex and no-store (spec 0007, AC-8, AC-9; plan A-9).
async function headersFor(path: string) {
  const context = { url: new URL(`https://ataumutozsoy.com${path}`) } as Parameters<
    typeof onRequest
  >[0];
  const response = (await onRequest(context, async () => new Response('page'))) as Response;
  return response.headers;
}

describe('admin response headers', () => {
  for (const path of ['/admin', '/admin/login', '/admin/logout']) {
    it(`${path} is noindex and never stored`, async () => {
      const headers = await headersFor(path);
      expect(headers.get('x-robots-tag')).toBe('noindex');
      expect(headers.get('cache-control')).toBe('no-store');
    });
  }

  for (const path of ['/', '/administrator', '/status']) {
    it(`${path} is left alone`, async () => {
      const headers = await headersFor(path);
      expect(headers.has('x-robots-tag')).toBe(false);
      expect(headers.has('cache-control')).toBe(false);
    });
  }

  it('matches /admin and what is under it, nothing else', () => {
    expect(isAdminPath('/admin')).toBe(true);
    expect(isAdminPath('/admin/')).toBe(true);
    expect(isAdminPath('/administrator')).toBe(false);
  });
});
