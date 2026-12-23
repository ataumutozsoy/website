# Spec 0009 — Lift domutils past the High advisories (mini)

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0009-plan.md`
- Self-critique: done
- Sensitive area: none
- Source: GHSA-42h4-gpjh-8xhf, GHSA-67qx-9g9r-35qr — CI run https://github.com/ataumutozsoy/website/actions/runs/51281535216 (`deps-audit` red on `main` 1af59a5)
- Design: — (no UI change)
- Supersedes: —

## Intent
Two High advisories for `domutils` (excessive CPU in `removeSubsets()`, media objects multiplied in
`getFeed()`; patched in 4.1.0) were published after `main`'s last green, so the full check now
fails at `deps-audit` on `main` and on every branch. The site's tooling pulls `domutils` 3.2.2 in
through `astro>svgo>css-select` and `postcss-html>htmlparser2`. No newer release of those parents
depends on `domutils` 4 (svgo 4.1.0 and postcss-html 2.0.1 are the latest, both still on the 3.x
line, which has no backport), so the fix is a pnpm override, and the check returns to green
without lowering the audit level.

## Changed behavior
- [ ] CB-1 — `pnpm audit --audit-level high` at the repository root reports no High or Critical
  advisory, so the `deps-audit` step of `./scripts/check` (full) passes.
- [ ] CB-2 — Every `domutils` entry in `pnpm-lock.yaml` resolves to a version >= 4.1.0, and the
  lockfile records the override that forces it (`overrides: domutils: '>=4.1.0'`).
- [ ] CB-3 — The override lives in `pnpm-workspace.yaml` (the file pnpm reads its workspace
  settings from, next to `allowBuilds`), with a comment naming the two advisories and the
  condition for removing it (a release of svgo/css-select and postcss-html/htmlparser2 that
  depends on `domutils` >= 4.1.0).

## Preserved behavior
- [ ] PB-1 — `scripts/check.conf` keeps `deps-audit: pnpm audit --audit-level high` unchanged;
  no step is skipped, removed or weakened (`docs/security.md`: High/Critical fail the check).
- [ ] PB-2 — `web-lint` (stylelint over `.astro` files through postcss-html → htmlparser2 →
  domutils) passes with the same configuration and no new suppressions.
- [ ] PB-3 — `web-build` (`astro build`, which carries svgo → css-select → domutils) passes, and
  the other steps of the full profile stay green: `./scripts/check` full green in CI on HEAD.
- [ ] PB-4 — No direct dependency of `apps/web` changes version (`apps/web/package.json` and the
  root `package.json` are untouched); only the `domutils` subtree (`domutils`, `domhandler`,
  `domelementtype`, `dom-serializer`, `entities` under it) moves in the lockfile.

## Out of scope
- Bumping astro, svgo, postcss-html or any other direct dependency (no release fixes this; a
  routine bump is Dependabot's job).
- The 3 remaining Moderate advisories: below the audit level, not changed here.
- OWASP Dependency-Check for the API (deferred, B-2).

## Definition of Done
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Criterion ↔ evidence table complete for CB-* **and** PB-* (UI: before/after screenshots, agent-captured, judged at SHIP)
- [ ] Spec moved to `specs/done/` (immutable there)
