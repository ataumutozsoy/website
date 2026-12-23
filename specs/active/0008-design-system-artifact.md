# Spec 0008 — Design system artifact

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0008-plan.md`
- Self-critique: done

## Intent
The owner wants the site's current visual system — the one shipped in spec 0006 — written out as a
browsable design system on claude.ai (an artifact of the "Design System" type), so that later
designs, decks and conversations with agents can start from the real palette, type, spacing and
components instead of re-reading the code. Success is a design system whose every value matches the
token file and the shipped components exactly, in both themes, and that a reader can trust as a
picture of the live site on the day it was made. The token file stays the one source of truth
(`docs/design.md`, Design source); the artifact is a dated mirror, never an input that changes the
site. Deliberately not done: no change to the site's look, no new tokens or components, and no
design proposals inside the artifact.

## Requirements
- **R-1 — Built from the code.** Every colour, font, type size, weight, line height, spacing step,
  radius and layout width in the system comes from `apps/web/src/styles/_tokens.scss`, with the
  exact value and the role name it has there. Nothing is invented, rounded or renamed.
- **R-2 — Both themes.** Each colour role shows its dark value (the site's default theme, listed
  first) and its light value.
- **R-3 — Every token has a usage note** saying where the site uses it, in the visitor's or the
  designer's words.
- **R-4 — Contrast stated.** For each pair declared in `apps/web/src/styles/contrast-pairs.ts`
  (17 pairs), the system states the ratio in each theme, to two decimals, computed with the same
  WCAG formula as `contrastRatio` in `contrast.test.ts`, and names the pair's kind and threshold
  (text 4.5:1; large text and non-text 3:1).
- **R-5 — The real font.** The system carries the self-hosted Inter file the site serves (with its
  licence noted), not a substitute.
- **R-6 — Components.** Every component under `apps/web/src/components/` has a guideline (what it
  is, when it is used, its states) and a live preview, in both themes. A preview is static HTML
  styled by the CSS the site's build produces, never hand-rewritten styles, and uses real copy from
  the site.
  - A **state** is each distinct visible variant the component's props or conditions produce (for
    example the status line's up and down, the sign-in form's empty and error states, the theme
    switch in dark and light). The plan lists every state from the component source; each gets a
    preview.
  - **Exception — Numbers.** The site has no figures yet (`home.ts`: `numbers: []`), so the band is
    hidden. Its guideline describes that hidden state; its preview uses placeholder figures, each
    visibly labelled "Example, not shown on the site". This is the only copy in the system that the
    site does not show.
- **R-7 — A brand book.** The system's README describes the voice (from `docs/design.md` area (f)),
  the visual foundations, the motion rule (short feedback transitions only, none with reduced
  motion), iconography and images as they are on the site, and names its source: the commit it was
  built from and the date.
- **R-8 — Where it lives.** The owner's existing Design System artifact "Ata Umut Özsoy" (claude.ai,
  created 2026-12-15) is updated in place: same link, same name. Its earlier content ("Pastel D",
  indigo accent, square corners, from a `src/styles/tokens.css` that no longer exists) describes a
  design that spec 0006 replaced and is not kept there (owner's decision, 2026-12-23). Components
  that do not exist on the site (Button, PostList, ProjectCard, Prose, TopBand), the old README's
  "Inspiration" section and the old font files are removed, using the artifact type's own way of
  moving files aside, so the system shows only what the site has.

## User experience
- Flow: the owner opens the design system on claude.ai → reads the README → browses colours, type,
  spacing and radii → opens each component's preview, switching between dark and light.
- States: the design system has one state — complete at rest. No empty, loading or error state is
  designed here; those belong to the artifact type, not to this work.
- Design reference: none — the shipped site at the source commit is the design.
- Accessibility: the previews keep the site's own WCAG 2.2 AA properties (text 4.5:1, focus
  visible, reduced motion honoured — `docs/design.md` UX-11, UX-14, UX-35). The site itself does
  not change, so its own UX rules are not re-checked by this work.

## Constraints & out of scope
- No change to the website: no file under `apps/` changes. The repository gains only this spec and
  its plan (and, at ship, the spec's move to `specs/done/`).
- The artifact link is not written into `docs/` or `apps/`: the artifact is private, and
  `docs/design.md` keeps the token file as the design source. The process files (`specs/`,
  `specs/plans/`) may carry it, since BUILD needs it.
- The code comment in `apps/web/src/data/home.ts` that names "spec 0008" for a future database
  move, and backlog B-1's "Now spec 0008" for two-factor login, became stale when 0008 was reserved
  for this work. They are not fixed here (no `apps/` change); `specs/backlog.md` records them.
- Not a sensitive area (`docs/domain.md`): the previews show only copy the public site already
  shows; no contact data, secrets or admin credentials go into the artifact, and the sign-in form
  preview shows empty fields or obviously fake example input.
- Language: the artifact's text is English (docs language).
- Out of scope: keeping the artifact in sync automatically; a sync from the artifact back to the
  code; new design decisions.

## Acceptance criteria
- [ ] AC-1 — Every colour role in both palette maps of `_tokens.scss` appears in the system with
  the same name and the same dark and light values; no colour appears that is not in the file.
- [ ] AC-2 — Every type, spacing, radius and layout token in `_tokens.scss` appears with its exact
  value; none is missing and none is added.
- [ ] AC-3 — Every token in the system has a non-empty usage note.
- [ ] AC-4 — For each pair in `contrast-pairs.ts`, the stated ratio in each theme equals the
  contrast test's value to two decimals.
- [ ] AC-5 — The system's font is the same file as `apps/web/public/fonts/Inter-latin-var.woff2`
  (identical checksum), and the README names its licence (SIL OFL 1.1).
- [ ] AC-6 — Every component file under `apps/web/src/components/` has a guideline and a preview
  in the system; every state the plan lists from the component source (R-6) has a preview; the
  Numbers preview labels each placeholder figure "Example, not shown on the site"; and the system
  holds no component the site does not have (R-8).
- [ ] AC-7 — In each preview, dark and light both render with the theme's values from AC-1, and
  with reduced motion on no transition or animation runs; the site's own instant 2px hover offset on
  `.hero__cta` is shown as it is and named in the Hero guideline (R-08, owner, 2026-12-23).
- [ ] AC-8 — The README states the source commit and the date, the voice, the visual foundations,
  the motion rule and the iconography, and says the token file is the source of truth.
- [ ] AC-9 — No file under `apps/` changes in the branch, and the artifact link appears nowhere
  under `docs/` or `apps/`.
- [ ] AC-10 — The artifact contains no contact data, secret or credential (a search of its files
  finds none).

## Definition of Done
- [ ] Every acceptance criterion mapped to proof (test or reproducible observation)
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Docs / ADRs updated if behavior or architecture changed
- [ ] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 2 (self-critique folded; R-08 AC-7 wording) |
| Fix rounds | 2 |
| Review findings: real / noise / deferred | 6 / 1 / 0 (plan check: 14 real, 1 noise) |
| Regressions introduced | 0 |
| Bugs escaped to production | 0 so far |
