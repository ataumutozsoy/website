# Conventions

> Decided at bootstrap (2026-12-17). Every rule here is enforced by tooling (preferred) or checked in review.

## Language
- Chat language (interviews, sessions): Turkish
- Document language (docs/, specs, plans, ADRs, review and verify reports): English
- Always English (protocol, not prose): ANEW core files, template headings and field labels,
  `Status:` values (Draft / Approved / In progress / Shipped), `Approved by / on:`, `Source:`.
- Code identifiers, comments, branch names, commit messages: English.
- Site content: English (single language).
- Agent messages (handoff summaries, refusals, `Next:` lines): chat language; command names, file
  paths and protocol fields verbatim.

## Language & framework versions
| Area | Choice | Pinned by |
|---|---|---|
| Runtime (web) | Node 24 LTS | `.nvmrc`, `engines` |
| Package manager | pnpm 12 | `packageManager` in `package.json` |
| Front end | Astro 7.5 (SSR, `@astrojs/node`), TypeScript 6.0 strict (7.0 once `@astrojs/check` and `typescript-eslint` support it — B-3) | `pnpm-lock.yaml` |
| UI libraries | GSAP + ScrollTrigger, Splide, lottie-web, Shiki, SCSS (Sass) | lockfile; bundled from npm, no CDN |
| Font | An open-licensed grotesk (Inter or Manrope), self-hosted | decided in the walking skeleton |
| API | Java 25 LTS, Spring Boot 4.2 (Web, Security, Data JPA, Validation), Flyway | Gradle toolchain + version catalog |
| Build (api) | Gradle (Kotlin DSL) via wrapper | `gradle-wrapper.properties` |
| Database | PostgreSQL 17 | compose image tag |
| Runtime infra | Docker Compose, Caddy, Ubuntu 24.04 | compose / image tags |

Exact versions are fixed in the walking skeleton; upgrades go through Dependabot PRs.

## Naming
- Java: packages `com.ataumutozsoy.website.<module>.<layer>` (`content`, `auth`, `shared`;
  `web`, `application`, `domain`, `persistence`); classes `PascalCase`; DTOs end in `Request` / `Response`.
- TypeScript: files `kebab-case.ts`; Astro components `PascalCase.astro`.
- Database: `snake_case`, plural table names (`posts`, `projects`); Flyway files `V<n>__<description>.sql`.
- REST: plural nouns, kebab-case paths (`/api/admin/posts/{id}`); JSON fields `camelCase`.
- SCSS: BEM (`.post-card__title--featured`), one partial per component.
- Tests: Java `*Test` (unit), `*IT` (integration); web `*.test.ts`; e2e `e2e/*.spec.ts`.

## Error handling
- The API answers errors as **RFC 9457 Problem Details** (`application/problem+json`), from one
  `@RestControllerAdvice` in `shared`. Never a stack trace, SQL or internal class name to the client.
- Validation → `400` with per-field messages; not found → `404`; slug or state conflict → `409`;
  unauthenticated → `401`; missing/invalid CSRF or forbidden → `403`.
- Unexpected errors are logged with a correlation ID; the client sees only that ID.
- Errors raised in the filter chain, before any controller, are Problem Details too: `shared/web` `FilterChainErrors` catches what escapes the chain (a database failure → `503`, anything else → `500`, with a correlation ID) and answers firewall rejections with a `400`.
- In `apps/web`, an unreachable API renders a meaningful error page (500/503), never a blank page.

## Data rules
- IDs are **UUID v7**.
- Timestamps are `timestamptz` in **UTC**; Java uses `Instant`; displayed in `Europe/Istanbul`.
  Time comes from an injected `Clock`, never `Instant.now()` directly.
- Slugs: see BR-3 (`docs/domain.md`), `UNIQUE` in the database.
- Text is UTF-8. Markdown bodies are stored raw; HTML is produced (and sanitized) when rendering.
- Schema changes only through Flyway migrations; an applied migration is never edited.

## Known traps
- GSAP ScrollTrigger with Astro View Transitions — kill old triggers on page swap (`ScrollTrigger.getAll().forEach(t => t.kill())`) — from bootstrap.
- Motion and accessibility — GSAP/Lottie/Splide autoplay honor `prefers-reduced-motion`; content stays visible without JavaScript — from bootstrap.
- Spring `open-in-view` — set `spring.jpa.open-in-view=false` (hidden N+1 queries otherwise) — from bootstrap.
- Hibernate `ddl-auto` — always `validate`; Flyway alone owns the schema, never `update` — from bootstrap.
- CSRF with SSR — Astro server-side calls to `/api/admin/**` must forward the session cookie and CSRF token, or they get `403` — from bootstrap.
- Markdown → HTML XSS — sanitize rendered HTML (or disable raw HTML); admin input is untrusted too — from bootstrap.
- Testcontainers on macOS with Colima/OrbStack — set `DOCKER_HOST` / `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE` — from bootstrap.
- Spring test contexts are cached by configuration — a test that needs a cold context must have a unique context key (e.g. a marker property); `@DirtiesContext(AFTER_CLASS)` alone does not stop it reusing another class's context — from spec 0001, review round 2.
- axe-core in jsdom — page-level rules (`page-has-heading-one`, `landmark-one-main`) call `document.elementFromPoint`, which jsdom lacks; without a stub they error into `incomplete` and never fail. Stub it, and fail the scan on an errored result. `label-content-name-mismatch` needs a canvas jsdom lacks: keep it disabled — from spec 0003, review round 1 and VERIFY round 1.
- UX-24 in `.astro` files — a `style` attribute cannot reach the SCSS tokens, so ESLint refuses one that sets a colour, a font family or spacing, and any whose properties it cannot read; use a class. The bare Sass `invert()` and `grayscale()` pass as CSS filter functions: derive colours with `color.*` in the token file. Sass treats `_` and `-` in function names as one name, but `scss/function-disallowed-list` matches them literally: list both spellings — from spec 0004, review round 1.
- Astro reserves `src/content/` for content collections — plain data modules (such as the home-page text) live in `src/data/` — from spec 0006, build step 4.
- Scripts in Astro — a plain `<script src>` is bundled into a deferred module (the theme script would run after first paint), and a small bundled module is inlined (refused by the CSP rule in `docs/security.md`). Theme scripts are same-origin files in `public/`, written with `is:inline src` (`defer` where first paint does not depend on them) — from spec 0006, plan check round 1.
- Spring Security 7 sign-in in a controller — nothing happens by itself: call `ChangeSessionIdAuthenticationStrategy` and `CsrfAuthenticationStrategy`, save the context with the `SecurityContextRepository`, and use a `NullRequestCache`, or the pre-login session id stays valid and anonymous 401s store sessions — from spec 0007, plan check round 1.
- Spring Boot's generated in-memory user — any Spring Security app without a `UserDetailsService` logs a "generated security password"; exclude `UserDetailsServiceAutoConfiguration` and disable `logout()` (it adds `POST /logout`) — from spec 0007, plan check round 2.
- CSRF is checked before authorization — a state-changing request without a token gets `403` even with no session; only a request with a valid token reaches the `401` — from spec 0007, plan check round 3.
- Spring Session JDBC expiry — it decides with its own clock from `last_access_time`, not `expiry_time`; a test moves `last_access_time` back for the idle limit and calls `cleanUpExpiredSessions()` for the cleanup. The cookie carries the session id Base64-encoded — from spec 0007, plan check round 2.
- Spring Session cookie flags — set them on a `DefaultCookieSerializer` bean; Boot maps `server.servlet.session.cookie.*` only with an embedded server, so MockMvc and war deployments see container defaults — from spec 0007, build step 3.
- `Set-Cookie` relay in Astro — read each with `headers.getSetCookie()` and `append` it (a comma-joined `get` breaks `Expires`); `Astro.redirect` drops cookies set on `Astro.response`, so a redirect that must carry them is a hand-built `Response` — from spec 0007, plan check round 2.
- `Astro.clientAddress` — it throws where the adapter has no socket (the test container) and is `""` in some containers; treat both as no address — from spec 0007, plan check round 3.
- Astro forbids exporting values from a `.astro` component (`astro/no-exports-from-components`) — shared texts live in a module under `src/lib/` — from spec 0007, build step 4.
- gitleaks scans all history — a test marker it flags in a pushed commit needs that commit's fingerprint in `.gitleaksignore` and an inline `gitleaks:allow` from then on — from spec 0007, build step 3.
- Filter-chain errors and MockMvc — MockMvc does no ERROR dispatch, so an exception raised in a filter (a session-store lookup with the database down, a firewall rejection) never shows what the client gets: Tomcat forwards to `/error`, the session lookup fails again there, and Tomcat writes its own HTML page without the security headers. Test these on a real server (`SessionStoreIT`-style or RANDOM_PORT) — from spec 0007, review round 4.
- System Java is 1.8 on the owner's machine — pin Java 25 via the Gradle toolchain; never rely on the system JDK — from bootstrap.

## Enforced by tooling
- Java formatting: Spotless + google-java-format. Architecture: ArchUnit (`docs/architecture.md`).
- TypeScript: `tsc --noEmit` (strict), ESLint, Prettier; SCSS: Stylelint.
- Secrets: gitleaks. Dependencies: `pnpm audit`, OWASP Dependency-Check (High/Critical fail).
- All wired into `scripts/check` by the walking skeleton.
