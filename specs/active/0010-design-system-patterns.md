# Spec 0010 — Design system patterns

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0010-plan.md`
- Self-critique: done

## Intent
Spec 0008 put the site's eleven Astro components into the owner's claude.ai design system. Inside
those components sit smaller building blocks that recur across the site (a pill button, a text
field, a message panel, a card) but exist nowhere as a unit of their own. The owner wants each of
them written out as a pattern in the same design system, so that later pages, designs and agents
reuse what the site already does instead of inventing a new button or field. Success is a
"Patterns" group whose every value, state and piece of markup comes from the shipped code, and
which says plainly where the site's instances of a pattern differ. Deliberately not done: no new
pattern the site does not have, no change to the site's code (turning patterns into shared code
is a refactor for another spec), and no redesign.

## Requirements
- **R-1 — The inventory.** The design system gains one pattern for each building block below, each
  taken from where the site uses it today. Entry names are `Button`, `TextField`, `Message` (the
  Error summary is one of its states), `Card`, `StatusPill`, `Link`, `SkipLink`, `FocusRing` and
  `PageLayout`:
  - Button: primary (the hero call to action, Sign in) and secondary (Sign out)
  - Text field: label, "(required)", error text, invalid state
  - Message: notice and error panels; Error summary
  - Card: the service card
  - Status pill: up and down
  - Link: text link, header nav link, footer link (with current page)
  - Skip link
  - Focus ring
  - Page layout: header, page column and footer
- **R-2 — From the code only.** Every value in a pattern (colour role, size, spacing, radius,
  weight, transition) is the one the site's built CSS applies, named by its token where one exists.
  Nothing is invented, rounded or renamed. A value with no token of its own (for example `.25rem` or
  `.75rem 2rem`) is written as it is, marked "not a token".
- **R-3 — Where it lives on the site.** Each pattern names the components that use it.
- **R-4 — States.** Each pattern shows every state the site gives it (rest, hover, keyboard focus,
  disabled where the site has one, invalid, current page) in a live preview, in both themes. Rest,
  invalid and current-page states are shown statically; hover and keyboard focus work live in the
  preview, with a caption saying how to see them, because the site has no class that forces them.
- **R-5 — Real markup.** A preview uses the site's own markup and classes for that pattern (from the
  served HTML where a page shows it, otherwise from the component source), styled only by the
  system's existing stylesheet.
- **R-6 — Observed differences.** A difference is a CSS property whose value differs between two
  instances of the same pattern. Where instances of one pattern differ on the site (for example one
  primary button lifts on hover and the other does not), the pattern lists each difference with
  the files it comes from, as an observation. The site is not changed and no difference is "fixed"
  in the system.
- **R-7 — Guidance.** Each pattern's guideline says when to use it, what the consumer provides, and
  the accessibility rules from `docs/design.md` it carries (by `UX-<n>`).
- **R-8 — Kept apart from components.** The patterns form their own group (`Patterns`), and the eleven component
  entries from spec 0008 stay as they are.

## User experience
- Flow: the owner opens the design system → Components → the "Patterns" group → opens a pattern,
  reads its guideline and differences, and switches dark and light.
- States: the system has one state, complete at rest; each pattern's own states are listed in R-4.
- Design reference: none — the shipped site is the design.
- Accessibility: previews keep the site's WCAG 2.2 AA properties (UX-11, UX-14, UX-15, UX-35);
  keyboard focus is visible in each interactive preview.

## Constraints & out of scope
- **Depends on spec 0008:** spec approval and PLAN may run now; BUILD starts only after 0008 has
  shipped, so the two never write to the artifact at the same time. The plan records this wait as
  a risk.
- No file under `apps/` or `docs/` changes; the artifact link is not written there.
- Not a sensitive area (`docs/domain.md`): previews show only public copy and the example values
  spec 0008 uses (`example`, `example-csrf`).
- The artifact's text is English.
- Out of scope: new patterns (for example a future blog post card), shared code for the patterns
  on the site, fixing the observed differences.

## Acceptance criteria
- [ ] AC-1 — Each of the nine patterns in R-1 has a guideline and a preview in a "Patterns" group.
- [ ] AC-2 — Every value a pattern states matches the site's built CSS for that pattern; where a
  token exists, the pattern names it.
- [ ] AC-3 — Each pattern names the site components that use it, and the names match the code.
- [ ] AC-4 — Each state the site gives a pattern has a preview, in dark and in light; hover and focus
  states are checked live in VERIFY with the pseudo-state forced (screenshots outside the repo).
- [ ] AC-5 — Every preview element carries the class and scoped attribute it has on the site, the
  previews load no stylesheet other than the system's own, and no class used in a preview collides
  with a type-style class in `tokens.css`.
- [ ] AC-6 — Each pattern with instances that differ on the site lists every difference with its
  source files; a pattern with none says so.
- [ ] AC-7 — Each guideline says when to use the pattern, what the consumer provides, and the
  `UX-<n>` rules it carries.
- [ ] AC-8 — The eleven component entries and their files are unchanged.
- [ ] AC-9 — Keyboard focus is visible on every interactive preview, and with reduced motion on no
  transition or animation runs; the site's own instant 2px hover offset on `.hero__cta` is shown as
  it is and named as an observed difference (R-08, owner, 2026-12-23).
- [ ] AC-10 — No file under `apps/` or `docs/` changes, and the artifact holds no contact data,
  secret or credential.

## Definition of Done
- [ ] Every acceptance criterion mapped to proof (test or reproducible observation)
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Docs / ADRs updated if behavior or architecture changed
- [ ] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 2 (self-critique folded; R-08 AC-9 wording) |
| Fix rounds | 1 |
| Review findings: real / noise / deferred | 3 / 2 / 0 (plan check: 10 real) |
| Regressions introduced | 0 |
| Bugs escaped to production | 0 so far |
