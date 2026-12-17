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
- **B-3** — Move the front end to TypeScript 7 — Source: spec 0001, build step 2 (R-07, A-1) — Severity: Low
  — Recommendation: upgrade when `@astrojs/check` and `typescript-eslint` accept TypeScript 7 (Dependabot PR) — Deferred by: Ata Umut ÖZSOY, 2026-12-17, tooling does not support TS 7 yet
- **B-2** — OWASP Dependency-Check for the API (`dependencyCheckAnalyze`, High/Critical fail) — Source: spec 0001 clarify Q4 — Severity: Medium
  — Recommendation: add with an NVD API key as a CI secret and a cached NVD database; until then Dependabot alerts cover the API — Deferred by: Ata Umut ÖZSOY, 2026-12-17, first NVD download takes minutes and needs an API key
- **B-4** — Measure the residue test on Linux (CI) — Source: spec 0001, build step 8 — Severity: Low
  — Recommendation: on macOS `scripts/residue` counts launchd-started system services as survivors (upstream #30); run both profiles in a Linux CI job, or adopt the upstream fix — Deferred by: Ata Umut ÖZSOY, 2026-12-17, no check-started survivor found on macOS
