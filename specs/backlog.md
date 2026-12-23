# Backlog — deferred findings

Findings triaged as **defer**: real, but fixed later by decision (`workflows/feature-development.md`,
step 7) — a human's, or `auto` by the Approvals rule (a Low/Info finding still reported after
fix-2 lands here with `Deferred by: auto`). Nothing lands here without that decision; noise is rejected in the triage record, not parked here.

- A criterion moved out at the ship gate (R-08, `→ moved to B-<n>`) lands here too, by the
  human's ship decision; the entry names the spec and criterion.
- One entry per finding, newest last. Delete the entry in the commit of the work that closes it.
- An entry that grows into new behavior becomes a spec (`specs/active/`), not a fix.

<!-- Format (labels stay English):
- **B-<n>** — <finding, one line> — Source: spec <NNNN>, review round <n> (<file:line>) — Severity: <…>
  — Recommendation: <the reviewer's action> — Deferred by: <name, or auto>, <YYYY-MM-DD>, <why>
  A decision deferred at bootstrap (its REPORT) uses Source: bootstrap <YYYY-MM-DD>.
-->

- **B-1** — Two-factor admin login (TOTP) — Source: bootstrap 2026-12-17 — Severity: Low
  — Recommendation: add after the admin panel ships; Argon2id + rate limit cover v1 — Deferred by: owner, 2026-12-17, not needed for v1
  — Now spec 0008 (owner, 2026-12-20, spec 0007 clarify): TOTP ships before any editing feature
- **B-3** — Move the front end to TypeScript 7 — Source: spec 0001, build step 2 (R-07, A-1) — Severity: Low
  — Recommendation: upgrade when `@astrojs/check` and `typescript-eslint` accept TypeScript 7 (Dependabot PR) — Deferred by: Ata Umut ÖZSOY, 2026-12-17, tooling does not support TS 7 yet
- **B-2** — OWASP Dependency-Check for the API (`dependencyCheckAnalyze`, High/Critical fail) — Source: spec 0001 clarify Q4 — Severity: Medium
  — Recommendation: add with an NVD API key as a CI secret and a cached NVD database; until then Dependabot alerts cover the API — Deferred by: Ata Umut ÖZSOY, 2026-12-17, first NVD download takes minutes and needs an API key
- **B-4** — Measure the residue test on Linux (CI) — Source: spec 0001, build step 8 — Severity: Low
  — Recommendation: on macOS `scripts/residue` counts launchd-started system services as survivors (upstream #30); run both profiles in a Linux CI job, or adopt the upstream fix — Deferred by: Ata Umut ÖZSOY, 2026-12-17, no check-started survivor found on macOS
- **B-5** — `stack-smoke` and the documented local stack both bind host port 4321, so check goes red while the local stack runs — Source: spec 0001, review round 1 (L-4, `infra/docker-compose.yml:40`) — Severity: Low
  — Recommendation: `'127.0.0.1:${WEB_PORT:-4321}:4321'` and a separate fixed port in `infra/smoke.sh` — Deferred by: Ata Umut ÖZSOY, 2026-12-17, no criterion affected; CI unaffected
- **B-6** — Supply-chain pinning and container hardening for production — Source: spec 0001, review round 1 (I-1, I-2) — Severity: Info
  — Recommendation: in the deploy spec, pin base images by digest and GitHub Actions by SHA, add `gradle/actions/wrapper-validation`, and set `cap_drop: [ALL]`, `no-new-privileges`, `read_only` and resource limits on the compose services — Deferred by: Ata Umut ÖZSOY, 2026-12-17, production deploy is out of scope of spec 0001
- **B-7** — Pool-wide Hikari timeouts are tuned for the health check (`connection-timeout: 500`, `validation-timeout: 250`) — Source: spec 0001, review round 2 (L-2, `apps/api/src/main/resources/application.yml`) — Severity: Low
  — Recommendation: in the first spec with real database load (admin panel, blog) or the deploy spec, bound the db health check by itself (own timeout or a small separate DataSource) and restore normal pool timeouts — Deferred by: Ata Umut ÖZSOY, 2026-12-18, no effect on spec 0001's behavior
- **B-9** — The "crashed axe rule becomes a violation" branch has no test of its own — Source: spec 0003, review round 2 (L-1, `apps/web/src/a11y/scan.ts`) — Severity: Low
  — Recommendation: add a fixture that forces a rule error (a custom axe rule whose evaluate throws) and assert the "axe error: the rule did not run" line; re-check on the next axe-core upgrade — Deferred by: auto, 2026-12-18, branch verified correct for axe 4.14.1; the clean-fixture guard catches the likely regression
- **B-10** — UX-24 values in Sass at-rules are not linted: `@return`, `@mixin` parameter defaults, `@include` arguments and `@each` lists can carry raw colours or lengths outside the token file — Source: spec 0004, review round 1 (L-3, `apps/web/.stylelintrc.json`) — Severity: Low
  — Recommendation: a small stylelint rule or plugin that applies the UX-24 value checks to those at-rule params outside `_tokens.scss` — Deferred by: auto, 2026-12-18, outside R-3's wording, pre-dates spec 0004, unused in the repo
- **B-12** — The home page ships draft text and an empty numbers band — Source: spec 0006, R-5 (`apps/web/src/data/home.ts`) — Severity: Low
  — Recommendation: before launch, replace the DRAFT hero, services and about text and add the numbers, or move the text to the admin panel (spec 0009) — Deferred by: auto, 2026-12-19, the owner supplies the final text; spec 0006 ships the layout
- **B-13** — At 320 CSS px combined with 200 % text zoom the home page's display headline and service cards overflow (scrollWidth 406 at 320) — Source: spec 0006, VERIFY round 1 (I-1, `apps/web/src/components/home/Hero.astro`, `Services.astro`) — Severity: Info
  — Recommendation: cap the display size with a viewport-relative clamp and allow `overflow-wrap` on h1/h3 — Deferred by: auto, 2026-12-20, beyond WCAG 1.4.10 and 1.4.4 and AC-8 as written (each condition alone passes)
- **B-14** — Behind a reverse proxy the web's client address and origin check change: the admin rate limit (spec 0007) keys on the web's socket peer, which becomes Caddy; Astro trusts `X-Forwarded-For` only once `security.allowedDomains` is set, and `checkOrigin` compares an https Origin with an http URL behind TLS — Source: spec 0007, plan check round 1 (I-3, `apps/web/src/lib/admin-api.ts`) — Severity: Info
  — Recommendation: in the deploy spec, set `security.allowedDomains`, have Caddy set `X-Forwarded-For`/`X-Forwarded-Proto`, and prove the counted address is the visitor's; consider counting IPv6 per /64 (spec 0007, review round 1, I-4); Caddy never proxies `/api/auth/**` or `/api/admin/**` to the API, or always strips `X-Client-Address` (plan check round 2, M-1) — Deferred by: Ata Umut ÖZSOY, 2026-12-21, no reverse proxy until the deploy spec
- **B-15** — Spring Session JDBC stores the security context with JDK serialization; after a Spring Security upgrade, stored sessions may not deserialize and the admin sees an error instead of "Your session has ended" — Source: spec 0007, plan check round 2 (I-1) — Severity: Info
  — Recommendation: treat a deserialization failure as no session (or end all sessions on deploy) and keep the principal a plain String — Deferred by: Ata Umut ÖZSOY, 2026-12-21, only bites on an upgrade during a live session
- **B-16** — The login rate limit's in-memory map keeps an address that failed once and never returns until the API restarts, so it grows without bound on a long-running API — Source: spec 0007, review round 1 (L-2, `apps/api/src/main/java/com/ataumutozsoy/website/auth/domain/FailedAttempts.java:113`) — Severity: Low
  — Recommendation: a periodic sweep of entries with no failure inside the window and no pending slot (or a size bound), tested with the injected clock — Deferred by: Ata Umut ÖZSOY, 2026-12-21, no criterion affected; the deploy spec (B-14) changes the address model
- **B-17** — Argon2id parameters are Spring's v5.8 defaults (16 MiB, 2 iterations), a little below OWASP's 19 MiB minimum — Source: spec 0007, review round 1 (I-2, `apps/api/src/main/java/com/ataumutozsoy/website/auth/application/AuthBeans.java:18`) — Severity: Info
  — Recommendation: an explicit `Argon2PasswordEncoder(16, 32, 1, 19456, 2)`; stored hashes keep their own parameters and the next rotation re-hashes — Deferred by: Ata Umut ÖZSOY, 2026-12-21, docs/security.md asks only for Argon2id
- **B-18** — After a username rotation no test signs in with the old or the new username; AdminBootstrapIT asserts only the stored username and the ended sessions — Source: spec 0007, VERIFY round 1 (L-3, `apps/api/src/test/java/com/ataumutozsoy/website/auth/application/AdminBootstrapIT.java`) — Severity: Low
  — Recommendation: one AuthIT-style sign-in after a username rotation (old refused, new accepted) — Deferred by: Ata Umut ÖZSOY, 2026-12-21, the single-admin store makes the old username unmatchable by construction (`findByUsername`)
- **B-19** — No test pins the filter-chain error filter's order outside the session repository filter; an order between the session filter and the security chain would pass every test while a failing session commit escaped to Tomcat's HTML page again — Source: spec 0007, review round 5 (L-1, `apps/api/src/main/java/com/ataumutozsoy/website/shared/web/FilterChainErrors.java:25`) — Severity: Low
  — Recommendation: a context test asserting the error filter registration's order is lower than the session filter registration's order from the running context; also correct the `requestRejectedHandler()` javadoc (review round 5, I-1) — Deferred by: Ata Umut ÖZSOY, 2026-12-21, the order is correct today and AC-9 is met
- **B-20** — Two references still give "spec 0008" to work that is not spec 0008, which now is the design system artifact: the comment in `apps/web/src/data/home.ts` (home text moving to the database) and B-1's "Now spec 0008" (two-factor login) — Source: spec 0008 self-critique (G7) — Severity: Info
  — Recommendation: in the next spec that touches `apps/web/src/data/home.ts`, drop the number from the comment; give two-factor login the number `./scripts/number spec` prints when its spec opens, and correct B-1 then — Deferred by: Ata Umut OZSOY, 2026-12-23, spec 0008 changes no file under `apps/`
- **B-21** — The hero call to action (`.hero__cta`) still moves 2px on hover with reduced motion on: the site's reduced-motion rule removes the transition but keeps `transform: translateY(-2px)`, so the offset is applied instantly — Source: spec 0010, plan check round 1 (M-1, L-3), R-08 (owner, 2026-12-23) — Severity: Info
  — Recommendation: ask the owner whether the site should drop the offset under reduced motion (`transform: none` in the reduced-motion block); UX-35 allows instant changes, so it is a question, not a failure; if changed, specs 0008 AC-7 and 0010 AC-9 (shipped) stay as written and the design system's Hero and Button notes get a re-sync — Deferred by: auto, 2026-12-23, spec 0010 changes no file under `apps/`
- **B-22** — Token proposal: `target-size` (44px), a minimum pointer-target size; the spec 0011 proposed components reach it with `space-4` + `space-2` (48px) because no size token exists — Source: spec 0011, plan check round 1 (L-5), R-3 — Severity: Info
  — Recommendation: add `$target-size: 2.75rem` to `apps/web/src/styles/_tokens.scss` in the first page spec that builds a proposed component, then re-sync the design system — Deferred by: auto, 2026-12-23, spec 0011 adds no token and changes no file under `apps/`
