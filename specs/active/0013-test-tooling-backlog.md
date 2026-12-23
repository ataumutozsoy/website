# Spec 0013 — Test and tooling backlog (mini)

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0013-plan.md`
- Self-critique: done
- Sensitive area: none
- Source: backlog B-4, B-5, B-9, B-10 (`specs/backlog.md`)
- Design: none — no user interface
- Supersedes: none

## Intent
Four gaps in the project's own safety nets: the accessibility scan's "a crashed rule counts as a
failure" branch has no test; the token lint does not look inside Sass at-rules, so a raw colour or
length can hide in `@include`, `@return`, `@mixin` defaults or `@each` lists; the stack smoke test
and the documented local stack fight over port 4321; and the residue test has never been measured
on Linux, where CI runs. Closing them makes the checks trustworthy without changing the site.

## Changed behavior
- [ ] CB-1 — When an axe rule crashes during a scan, the scan reports it as a violation line ending
  "axe error: the rule did not run", proven by a test that runs a deliberately crashing rule (B-9).
- [ ] CB-2 — Outside the token file, the token lint refuses a raw colour (hex, colour function or
  named colour) or a raw length (a number with a unit) in the parameters of `@include`, `@return`,
  `@mixin`/`@function` parameter defaults and `@each` lists, in `.scss` files and `.astro` style
  blocks, with a UX-24 message that names `docs/design.md`; tokens (`$name`), unitless numbers, `0`
  and keywords stay allowed (B-10).
- [ ] CB-3 — The local stack's web port is set by `WEB_PORT` (default 4321, still loopback only),
  and the stack smoke test uses its own port, so `./scripts/check` passes while the local stack runs
  (B-5).
- [ ] CB-4 — The residue test runs on Linux in CI, both profiles, whenever `scripts/check.conf`,
  `scripts/residue` or its workflow changes, and on demand; its first result is recorded in the plan
  (B-4).

## Preserved behavior
- [ ] PB-1 — Every refusal and every allowed case the token lint has today keeps its result, and the
  repository's own styles still pass.
- [ ] PB-2 — The accessibility scan of every page and state gives the same results as today.
- [ ] PB-3 — The stack smoke test still proves all of its criteria, and still leaves no container,
  network or volume behind.
- [ ] PB-4 — With no `WEB_PORT` set, the local stack still serves the site at
  http://127.0.0.1:4321/, as the README says.

## Out of scope
New lint rules beyond UX-24's values in at-rules; any change to the site's pages or styles; the
residue test's own logic (`scripts/residue` is measured, not changed); macOS behaviour.

## Definition of Done
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Criterion ↔ evidence table complete for CB-* **and** PB-*
- [ ] Spec moved to `specs/done/` (immutable there)
