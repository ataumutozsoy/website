# Spec 0004 — Close the UX-24 token-lint loopholes

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0004-plan.md`
- Self-critique: done

## Intent
Spec 0003 made `scripts/check` refuse raw colours, font families and spacing values in `.scss` files
outside the token file (UX-24). Three ways around it are still open (backlog B-8):
- styles written inside `.astro` components;
- local SCSS variables that hold a raw value;
- colours derived with colour functions outside the token file, which the contrast test never sees.

None of them is used today. The owner wants them closed before the real home page, blog and admin
panel add components, so that every colour, font family and spacing step keeps coming from the
token file and every colour stays visible to the contrast test.

Success means each loophole turns `scripts/check` red with a message that names UX-24. The existing
code still passes, and the guide's UX-24 line names only what is still left to review.

Deliberately not done here:
- layout widths (`width`, `max-width` and the like) stay a review item;
- the axe crashed-rule test (B-9);
- styles in Markdown pages.

## Requirements
- **R-1 — `.astro` style blocks.** A `<style>` block in an `.astro` file is held to the same UX-24
  rules as an `.scss` file outside the token file. Every form is covered: scoped, `is:global`, and
  SCSS. A block that uses only tokens passes.
- **R-2 — `style` attributes in `.astro` files.** A `style` attribute that sets a colour, a font
  family or a spacing property is refused, whatever its value. Token values cannot reach an
  attribute, so any such value is raw. This includes an attribute whose value is an expression.
  A `style` attribute that sets only other properties is allowed.
- **R-3 — local variables.** Outside the token file, a SCSS variable may only be built from tokens,
  for example `$gap: $space-2 * 2`. A variable whose value contains a raw colour, a raw font family
  or a raw length is refused.
- **R-4 — colour derivation.** Outside the token file, any function that builds a colour is refused.
  That covers Sass `color.*` and the legacy `lighten`, `darken`, `mix`, `rgba` and similar, plus CSS
  `color-mix()` and relative colour syntax. A derived colour is added to the token file first,
  where it is allowed, and then declared in the contrast pairs if text or a control uses it.
- **R-5 — messages.** Every refusal names UX-24 and `docs/design.md`, the file and the line, as
  spec 0003's messages do.
- **R-6 — existing code.** All existing `.scss` and `.astro` files pass without changes.
- **R-7 — guide.** UX-24 in `docs/design.md` says what tooling now covers. Only layout widths stay
  under review, and B-8 is removed from `specs/backlog.md`.

## User experience
none — no user interface. The people affected are the developers and agents writing styles; what
they see is `scripts/check` (step `web-lint`) output.

## Constraints & out of scope
- **Speed.** The fast profile of `scripts/check` grows by no more than about 10 s (median of 3
  runs, before and after), as in spec 0003.
- **Out of scope:**
  - layout widths;
  - B-9;
  - `<style>` in `.md` or `.mdx` pages;
  - CSS custom properties as a second token channel;
  - restyling or new components.
- **Sensitive area:** none.
- **Split:** not needed; one capability (the lint), 9 criteria.

## Acceptance criteria
- [ ] AC-1 — A `<style>` block in an `.astro` file with a raw colour, a raw font family or a raw spacing value makes `web-lint` fail. Each of the three is shown, and both the scoped and the `is:global` forms are covered.
- [ ] AC-2 — A `<style lang="scss">` block in an `.astro` file that uses only tokens passes `web-lint`.
- [ ] AC-3 — A `style` attribute that sets a colour, a font family or a spacing property makes `web-lint` fail. This holds for a literal value and for an expression value. A `style` attribute that sets only another property, for example `display`, passes.
- [ ] AC-4 — Outside the token file, a local variable with a raw colour, a raw font family or a raw length makes `web-lint` fail. A local variable built only from tokens passes.
- [ ] AC-5 — Outside the token file, a colour function makes `web-lint` fail. Each of these is shown: `color.adjust`, `color.mix`, `lighten`, `rgba($token, …)`, `color-mix()` and relative colour syntax. The same functions inside the token file pass.
- [ ] AC-6 — Every refusal in AC-1, AC-3, AC-4 and AC-5 names UX-24 and `docs/design.md`, the file and the line.
- [ ] AC-7 — The existing `.scss` and `.astro` files pass `web-lint` with no change to them.
- [ ] AC-8 — UX-24 in `docs/design.md` names `.astro` style blocks and attributes, local variables and colour functions as covered by `web-lint`. Only layout widths stay under review. B-8 is gone from `specs/backlog.md`.
- [ ] AC-9 — The fast-profile median grows by no more than about 10 s, measured as in spec 0003.

## Definition of Done
- [ ] Every acceptance criterion mapped to proof (test or reproducible observation)
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Docs / ADRs updated if behavior or architecture changed
- [ ] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 0 after approval (self-critique gaps folded before approval) |
| Fix rounds | 1 (fix-1, review round 1) |
| Review findings: real / noise / deferred | 3 / 6 / 2 (review round 1: 3 / 3 / 1; review round 2: 0 / 1 / 0, investigate → R-05, no repro; VERIFY round 1: 0 / 2 / 1; plan checks: 9 / 2 / 0, as plan fixes and A-1…A-4) |
| Regressions introduced | 0 |
| Bugs escaped to production | — (not deployed yet) |
