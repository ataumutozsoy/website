// The scan registry (spec 0003, Requirement 2): every routed page and every state its spec lists.
// A page under src/pages that is missing here turns the a11y test red.
import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import type { AstroComponentFactory } from 'astro/runtime/server/index.js';
import AdminHome from '../pages/admin/index.astro';
import AdminLogin from '../pages/admin/login.astro';
import Index from '../pages/index.astro';
import Status from '../pages/status.astro';
import { FAKE_TOKEN, fakeApi, formPost, type FakeApiOptions } from '../lib/fake-admin-api';

export interface PageState {
  /** The state's name, as the page's spec lists it. */
  name: string;
  /** The fetch the page sees in this state; the test installs it. */
  fetch: typeof globalThis.fetch;
  /** The request the page receives (method, query, cookies); a GET of the route by default. */
  request?: () => Request;
}

export interface ScannedPage {
  /** The route, as the file path under src/pages without its extension. */
  route: string;
  component: AstroComponentFactory;
  states: PageState[];
}

const statusStates = (): PageState[] => [
  { name: 'status shown', fetch: async () => Response.json(health('UP')) },
  { name: 'database down', fetch: async () => Response.json(health('DOWN'), { status: 503 }) },
  {
    name: 'temporarily unavailable',
    fetch: async () => {
      throw new TypeError('fetch failed');
    },
  },
];

const health = (db: 'UP' | 'DOWN') => ({
  status: db,
  components: {
    app: { status: 'UP', details: { version: '0.1.0', schemaVersion: db === 'UP' ? '1' : null } },
    db: { status: db },
  },
});

const SITE = 'https://ataumutozsoy.com';

/** A sign-in page state: the request the visitor sends and what the API answers (spec 0007). */
const login = (name: string, request: () => Request, api: FakeApiOptions = {}): PageState => ({
  name,
  request,
  fetch: fakeApi(api).fetch,
});

const signInPost = (username: string, password: string) => () =>
  formPost(`${SITE}/admin/login`, { username, password, _csrf: FAKE_TOKEN });

const loginStates = (): PageState[] => [
  login('form', () => new Request(`${SITE}/admin/login`)),
  login('session ended', () => new Request(`${SITE}/admin/login?ended`)),
  login('signed out', () => new Request(`${SITE}/admin/login?signed-out`)),
  login('field errors', signInPost('', '')),
  login('wrong credentials', signInPost('owner', 'wrong-password'), { signIn: 'rejected' }),
  login('too many attempts', signInPost('owner', 'wrong-password'), { signIn: 'rateLimited' }),
  login('temporarily unavailable', () => new Request(`${SITE}/admin/login`), { api: 'down' }),
];

export const PAGES: ScannedPage[] = [
  { route: 'admin/login', component: AdminLogin, states: loginStates() },
  {
    route: 'admin/index',
    component: AdminHome,
    states: [
      {
        name: 'signed in',
        request: () => new Request(`${SITE}/admin`, { headers: { cookie: 'SESSION=live' } }),
        fetch: fakeApi({ session: 'signedIn' }).fetch,
      },
    ],
  },
  { route: 'status', component: Status, states: statusStates() },
  {
    route: 'index',
    component: Index,
    // The home page calls no API (spec 0006, R-6): one state, with a fetch that would fail.
    states: [
      {
        name: 'home',
        fetch: async () => {
          throw new TypeError('the home page must not call the API');
        },
      },
    ],
  },
];

/** Renders a page on the server, as a visitor would receive it. */
export async function renderPage(
  component: AstroComponentFactory,
  request?: Request,
): Promise<string> {
  const container = await AstroContainer.create();
  const response = await container.renderToResponse(component, request ? { request } : {});
  return response.text();
}
