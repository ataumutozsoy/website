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
  — Owner, 2026-12-20 (spec 0007 clarify): TOTP ships before any editing feature; it gets its spec number when its spec opens
- **B-3** — Move the front end to TypeScript 7 — Source: spec 0001, build step 2 (R-07, A-1) — Severity: Low
  — Recommendation: upgrade when `@astrojs/check` and `typescript-eslint` accept TypeScript 7 (Dependabot PR) — Deferred by: Ata Umut ÖZSOY, 2026-12-17, tooling does not support TS 7 yet
- **B-2** — OWASP Dependency-Check for the API (`dependencyCheckAnalyze`, High/Critical fail) — Source: spec 0001 clarify Q4 — Severity: Medium
  — Recommendation: add with an NVD API key as a CI secret and a cached NVD database; until then Dependabot alerts cover the API — Deferred by: Ata Umut ÖZSOY, 2026-12-17, first NVD download takes minutes and needs an API key
- **B-6** — Supply-chain pinning and container hardening for production — Source: spec 0001, review round 1 (I-1, I-2) — Severity: Info
  — Recommendation: in the deploy spec, pin base images by digest and GitHub Actions by SHA, add `gradle/actions/wrapper-validation`, and set `cap_drop: [ALL]`, `no-new-privileges`, `read_only` and resource limits on the compose services — Deferred by: Ata Umut ÖZSOY, 2026-12-17, production deploy is out of scope of spec 0001
- **B-12** — The home page ships draft text and an empty numbers band — Source: spec 0006, R-5 (`apps/web/src/data/home.ts`) — Severity: Low
  — Recommendation: before launch, replace the DRAFT hero, services and about text and add the numbers, or move the text to the admin panel (spec 0009) — Deferred by: auto, 2026-12-19, the owner supplies the final text; spec 0006 ships the layout
- **B-14** — Behind a reverse proxy the web's client address and origin check change: the admin rate limit (spec 0007) keys on the web's socket peer, which becomes Caddy; Astro trusts `X-Forwarded-For` only once `security.allowedDomains` is set, and `checkOrigin` compares an https Origin with an http URL behind TLS — Source: spec 0007, plan check round 1 (I-3, `apps/web/src/lib/admin-api.ts`) — Severity: Info
  — Recommendation: in the deploy spec, set `security.allowedDomains`, have Caddy set `X-Forwarded-For`/`X-Forwarded-Proto`, and prove the counted address is the visitor's; consider counting IPv6 per /64 (spec 0007, review round 1, I-4); Caddy never proxies `/api/auth/**` or `/api/admin/**` to the API, or always strips `X-Client-Address` (plan check round 2, M-1) — Deferred by: Ata Umut ÖZSOY, 2026-12-21, no reverse proxy until the deploy spec
- **B-23** — UX-24 values in `@use … with (…)` and `@forward … with (…)` configuration maps are not checked: `@use 'x' with ($c: red);` passes the token lint — Source: spec 0013, review round 1 (I-1, `apps/web/stylelint/ux24-at-rules.mjs`) — Severity: Info
  — Recommendation: add `use` and `forward` to the rule's at-rules, checking only the map after `with` — Deferred by: auto, 2026-12-23, outside CB-2's at-rule list and unused in the repository
