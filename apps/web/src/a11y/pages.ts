// The scan registry (spec 0003, Requirement 2): every routed page and every state its spec lists.
// A page under src/pages that is missing here turns the a11y test red.
import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import type { AstroComponentFactory } from 'astro/runtime/server/index.js';
import Index from '../pages/index.astro';
import Status from '../pages/status.astro';

export interface PageState {
  /** The state's name, as the page's spec lists it. */
  name: string;
  /** The fetch the page sees in this state; the test installs it. */
  fetch: typeof globalThis.fetch;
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

export const PAGES: ScannedPage[] = [
  { route: 'status', component: Status, states: statusStates() },
  {
    route: 'index',
    component: Index,
    states: [
      { name: 'status shown', fetch: async () => Response.json(health('UP')) },
      {
        name: 'database down',
        fetch: async () => Response.json(health('DOWN'), { status: 503 }),
      },
      {
        name: 'temporarily unavailable',
        fetch: async () => {
          throw new TypeError('fetch failed');
        },
      },
    ],
  },
];

/** Renders a page on the server, as a visitor would receive it. */
export async function renderPage(component: AstroComponentFactory): Promise<string> {
  const container = await AstroContainer.create();
  const response = await container.renderToResponse(component);
  return response.text();
}
