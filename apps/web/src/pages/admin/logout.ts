import type { APIRoute } from 'astro';
import { signOut, type Relay } from '../../lib/admin-api';

// Sign out (spec 0007, R-6): ends the session on the API, then the sign-in page confirms it. An
// already ended session still counts as signed out; a CSRF refusal or an outage goes back to the
// admin home (plan A-2). Hand-built 303s carry the relayed cookies (plan check round 2, L-2).
function redirect(location: string, relay: Relay = []): Response {
  const headers = new Headers({ location });
  for (const cookie of relay) headers.append('set-cookie', cookie);
  return new Response(null, { status: 303, headers });
}

function address(clientAddress: () => string): string | undefined {
  try {
    return clientAddress();
  } catch {
    return undefined;
  }
}

export const POST: APIRoute = async (context) => {
  // A post that is not a form never reaches the API (review round 1, L-1).
  const form = await context.request.formData().catch(() => null);
  if (form === null) return redirect('/admin');
  const csrf = form.get('_csrf');
  const result = await signOut(
    {
      cookie: context.request.headers.get('cookie'),
      clientAddress: address(() => context.clientAddress),
    },
    typeof csrf === 'string' ? csrf : '',
  );
  switch (result.kind) {
    case 'ok':
    case 'ended':
      return redirect('/admin/login?signed-out', result.relay);
    default:
      return redirect('/admin');
  }
};
