# Architecture

> Decided at bootstrap (2026-12-17). Agents read this file before planning.

## System overview
ataumutozsoy.com is a personal portfolio and blog with a private admin panel. It is a **monorepo
with two applications**: an Astro SSR front end (`apps/web`) that renders the public site and the
`/admin` UI on the server, and a Spring Boot REST API (`apps/api`) that owns all data in
PostgreSQL. The API is a **modular monolith**: one deployable, with module boundaries enforced by
architecture tests. Reason: one developer, one small VPS — microservices would add operational
cost without benefit, while tested boundaries keep the code from turning into a ball of mud.
Everything runs as Docker Compose services behind Caddy on a Turhost VPS Plus 2 (Ubuntu 24.04).

```
website/
├── apps/web/   Astro SSR — public site + /admin UI (vanilla TS, GSAP, Splide, Lottie, SCSS)
├── apps/api/   Spring Boot — REST API (package root com.ataumutozsoy.website)
├── infra/      docker-compose.yml, Caddyfile, backup scripts
└── docs/ specs/ workflows/ prompts/ scripts/ adapters/   ANEW
```

```
Browser → Caddy (HTTPS, ataumutozsoy.com) ─┬─ /*      → web (Astro SSR) ──server-side──→ api
                                           └─ /api/public/* → api (Spring Boot) → PostgreSQL
```

## Modules / components and ownership

| Module | Single responsibility | Owns |
|---|---|---|
| `apps/web` (public) | Render published content as HTML; progressive enhancement (animations, carousels) | No data — reads only through `/api/public/**` |
| `apps/web` (`/admin`) | Admin UI: login form, post/project/tag editing, publish/unpublish | No data — writes only through `/api/admin/**` with the admin's session |
| `api` › `content` | Posts, projects and tags; publication rules (draft, slug, ordering); Markdown → sanitized HTML | `posts`, `projects`, `tags` and their join tables |
| `api` › `auth` | Admin login, session, CSRF, login rate limit, password hashing | `admin_users`, session store |
| `api` › `shared` | Error model (Problem Details), correlation IDs, clock, small utilities — no business rules | nothing |
| `infra` | Compose services (`proxy`, `web`, `api`, `db`), TLS, backups | backup files (encrypted, off-repo) |

Inside each API module the layers are: `web` (controllers, DTOs) → `application` (services,
transactions) → `domain` (entities, rules) → `persistence` (repositories). Calls go only downward.

## Communication rules
- Browser ↔ web: HTML over HTTPS. The browser calls the API directly only from `/admin` forms
  where noted in a spec; the public site never needs browser-side API calls.
- web ↔ api: synchronous HTTP/JSON on the internal Docker network. Public pages call
  `/api/public/**`; admin pages call `/api/auth/**` and `/api/admin/**` on the server, forwarding
  only the `SESSION` and `XSRF-TOKEN` cookies, the CSRF token and `X-Client-Address` (the web's
  socket peer), and relay each `Set-Cookie` back (spec 0007).
- `/api/public/**`: read-only, unauthenticated, returns **published content only**.
- Health: Spring Boot Actuator on a separate **management port (8081)** that the stack never
  publishes; the web reads `http://api:8081/actuator/health` on the server. Only the web publishes
  a port (spec 0001, AC-11).
- **Routing rule (spec 0007):** Caddy never proxies `/api/auth/**` or `/api/admin/**` to the API;
  admin traffic reaches the API only through the web. If that ever changes, Caddy must strip
  `X-Client-Address` from every request, or a visitor could choose the address the login rate
  limit counts (B-14). Other production routing to the API targets port 8080 only.
- `/api/admin/**`: requires an authenticated admin session and a valid CSRF token for every
  state-changing request.
- Inside the API, modules talk through public application services, never through another
  module's repositories or entities. No events/message broker in this version.

## Forbidden dependencies (make them testable)
Enforced by ArchUnit tests in `apps/api` (and a Vitest test in `apps/web`, `src/no-db-driver.test.ts`, for rule 1):
1. `apps/web` never connects to the database directly — no DB driver dependency; it reads only through the API.
2. Controllers (`..web..`) never depend on repositories (`..persistence..`); a service is always in between.
3. `..domain..` never depends on `..web..`, DTOs, or Spring Web types.
4. `content` never depends on `auth` internals; identity is read only through Spring Security (`SecurityContext`).
5. `/api/public/**` never returns draft content — the filter is applied in the query (repository
   method/specification), not in the controller, and is covered by an integration test.

## Deliberately out of scope
- Multi-language content (English only), comments, contact form, newsletter, visitor accounts.
- More than one admin user; roles/permissions beyond "admin".
- Full-text search engine (database `ILIKE`/simple search is enough if needed).
- Microservices, message brokers, Kubernetes, external CDN for scripts.
- Two-factor login (TOTP) — spec 0008, before any editing feature ships.
