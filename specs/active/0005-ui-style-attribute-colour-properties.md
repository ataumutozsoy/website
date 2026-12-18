# Spec 0005 — Style attributes: colour-carrying image and filter properties

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0005-plan.md`
- Self-critique: done

## Intent
Spec 0004 made `web-lint` refuse a `style` attribute in an `.astro` file that sets a colour, a font
family or a spacing property (UX-24). VERIFY of spec 0004 found that a few other properties can
still carry a raw colour through a `style` attribute, for example a gradient in `backgroundImage`
or a `drop-shadow()` in `filter` (backlog B-11). None of them is used today. The owner wants this
gap closed before real components arrive, so that every colour keeps coming from the token file.

Success means a `style` attribute that sets one of these image or filter properties turns
`scripts/check` red with a message that names UX-24, whatever its value, and the existing code
still passes. Such a style is written as a class instead.

Deliberately not done here:
- other rarely used colour properties (`scrollbar-color`, `text-emphasis-color`, the SVG
  `stop-color`, `flood-color` and `lighting-color`, `-webkit-text-stroke`);
- `scroll-margin` and `scroll-padding`;
- Sass at-rules (B-10) and layout widths.

## Requirements
- **R-1 — image and filter properties.** A `style` attribute in an `.astro` file may not set
  `background-image`, `filter`, `backdrop-filter`, `list-style` or `list-style-image`, nor any
  property of the `border-image` and `mask` families (`border-image`, `border-image-source`,
  `border-image-width`…, `mask`, `mask-image`, `mask-border`, `mask-size`…). The `-webkit-`
  spellings of these properties are refused too (`-webkit-mask-image`, `WebkitMaskImage`). The
  rule covers every form spec 0004 covers: a string value, an object with camelCase or kebab-case
  keys, and an expression value.
- **R-2 — by key, not by value.** These properties are refused whatever their value, also a value
  with no colour such as `blur(2px)` or `url(…)`. Values in an attribute cannot use the tokens, and
  a class can.
- **R-3 — other properties.** A `style` attribute that sets only properties outside UX-24 and R-1,
  for example `display` or `opacity`, still passes.
- **R-4 — messages.** Every refusal names UX-24 and `docs/design.md`, the file and the line, as
  spec 0004's do.
- **R-5 — existing code.** All existing `.astro` and `.scss` files pass without changes.
- **R-6 — guide.** UX-24 in `docs/design.md` says that `style` attributes may not set image or
  filter properties either, and B-11 is removed from `specs/backlog.md`.

## User experience
none — no user interface. The people affected are the developers and agents writing styles; what
they see is `scripts/check` (step `web-lint`) output.

## Constraints & out of scope
- **Speed.** One change to an existing lint rule; no new step, so no speed criterion.
- **Out of scope:** the properties listed under Intent as not done; `.scss` files and `.astro`
  `<style>` blocks, which stylelint already reads value by value; restyling or new components.
- **Sensitive area:** none.
- **Split:** not needed; one capability (the lint), 6 criteria.

## Acceptance criteria
- [ ] AC-1 — A `style` attribute that sets any R-1 property makes `web-lint` fail. Each named property, one longhand of each family (`border-image-width`, `mask-size`) and one `-webkit-` spelling (`-webkit-mask-image` / `WebkitMaskImage`) are shown, as an object with a camelCase key, as an object with a kebab-case key and as a string value.
- [ ] AC-2 — An R-1 property with a value that holds no colour, such as `filter: blur(2px)` or `background-image: url(/a.png)`, makes `web-lint` fail too.
- [ ] AC-3 — A `style` attribute that sets only `display`, `opacity` or `border-radius` passes `web-lint`.
- [ ] AC-4 — Every refusal in AC-1 and AC-2 names UX-24 and `docs/design.md`, the file and the line.
- [ ] AC-5 — The existing `.astro` and `.scss` files pass `web-lint` with no change to them.
- [ ] AC-6 — UX-24 in `docs/design.md` names image and filter properties among what `style` attributes may not set, and B-11 is gone from `specs/backlog.md`.

## Definition of Done
- [ ] Every acceptance criterion mapped to proof (test or reproducible observation)
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Docs / ADRs updated if behavior or architecture changed
- [ ] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 0 after approval (one self-critique gap folded before approval) |
| Fix rounds | 0 |
| Review findings: real / noise / deferred | 0 / 0 / 0 (review round 1 and VERIFY round 1 clean, one-pass; plan check round 1: 1 / 1 / 0, as A-1) |
| Regressions introduced | 0 |
| Bugs escaped to production | — (not deployed yet) |
