import { defineMiddleware } from 'astro:middleware';

/**
 * Admin pages are kept out of search engines and out of every cache (spec 0007, R-6, R-7):
 * after sign-out, the back button must not show admin content.
 */
export function isAdminPath(pathname: string): boolean {
  return pathname === '/admin' || pathname.startsWith('/admin/');
}

export const onRequest = defineMiddleware(async (context, next) => {
  const response = await next();
  if (isAdminPath(context.url.pathname)) {
    response.headers.set('X-Robots-Tag', 'noindex');
    response.headers.set('Cache-Control', 'no-store');
  }
  return response;
});
