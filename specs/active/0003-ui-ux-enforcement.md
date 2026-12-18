# Spec 0003 — Automated UI/UX enforcement

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0003-plan.md`
- Self-critique: done

## Intent
Spec 0002 gave the site a UI/UX guide (`docs/design.md`), but almost every rule in it is checked
only by a reviewer's attention. The owner wants the rules a machine can check to be checked on
every run of `scripts/check`, so that a page that breaks them cannot merge, and wants the pages
that exist today to conform before the real home page, blog and admin panel are built on them.
Success means:
- an accessibility violation a scanner can detect, a text colour below the contrast threshold, or
  a raw colour, font or spacing value outside the token file turns `scripts/check` red, with a
  message that names the rule;
- the existing pages pass all of these;
- the guide says which rules are now enforced by tooling.

Deliberately not done here:
- a real browser run (Playwright) or an e2e journey;
- visual regression testing;
- new pages, content or redesign — only what conformance requires.

## Requirements
1. **Accessibility scan.** Every page of the site is scanned in every state its spec lists, from
   its server-rendered HTML, against the automatically detectable WCAG 2.2 Level A and AA rules.
   - Any violation fails `scripts/check`.
   - The failure names the page, the state, the rule and the offending element.
   - Today that means the home page in its "status shown" and "database down" states, and the
     "temporarily unavailable" page.
   - Scanner rules that need a browser's layout (e.g. colour contrast) are left out of this scan.
     The plan lists each such rule with its reason, and Requirement 3 or review covers it.
2. **No page escapes the scan.** A page that exists in the site but has no scan fails
   `scripts/check`, with a message that names the page.
3. **Contrast.** The text/background colour pairings the site uses are declared next to the
   tokens.
   - Every declared pairing must meet WCAG 2.2 AA contrast: 4.5:1 for normal text, 3:1 for large
     text and for non-text elements. Each pairing declares which of the three it is. Large text
     is the WCAG definition: at least 24 px, or at least 18.66 px bold.
   - A pairing below its threshold fails `scripts/check`, naming both tokens and the ratio.
4. **Tokens only.** Outside the token file, stylesheets may not use:
   - raw colour values (hex, `rgb()`/`hsl()` and similar functions, named colours);
   - raw font families;
   - raw spacing values in the `margin*`, `padding*`, `gap`, `row-gap`, `column-gap`, `inset*`,
     `top`, `right`, `bottom` and `left` properties.
   Each breach fails `scripts/check` with a message that cites `UX-24`. Allowed values: tokens,
   `0`, `auto`, `inherit`, `initial`, `unset`, `currentcolor`, `transparent`, and expressions
   built only from tokens and unitless numbers (e.g. `-$space-1`, `calc($space-1 * 1.5)`).
5. **Existing pages conform.** The existing pages pass Requirements 1–4. Each page also gets a
   "Skip to content" link (UX-23): it is the first focusable element, it is hidden until it
   receives keyboard focus, and activating it moves focus to the main content. Otherwise the
   pages look and behave as before.
6. **The guide tells the truth.** In `docs/design.md`, each rule that a check from this spec now
   enforces moves to Level: tooling and names its check step, and its "tooling: spec 0003" note
   is removed. A rule that is only partly enforced keeps review for the rest and says what the
   tooling covers.
7. **Fast feedback.** The new checks run in the fast profile of `scripts/check`.

## User experience
- **Flow.**
  1. A keyboard user opens any page; the first Tab press shows a "Skip to content" link at the
     top-left.
  2. Enter moves focus to the main content.
  3. The link is hidden again when focus leaves it.
- **States** (as in spec 0001; only the skip link is new):
  - home, status shown;
  - home, database down;
  - temporarily unavailable (503);
  - skip link focused, on each of these.
- **Design reference:** none — the flow above is the design. Visual values come from
  `apps/web/src/styles/_tokens.scss` (ADR 0001).
- **Accessibility:**
  - WCAG 2.2 AA (`docs/design.md`).
  - The skip link has a visible focus indicator (UX-11) and contrast at least 4.5:1 (UX-14).
  - With reduced motion it appears without animation (UX-35).
  - The pages work without JavaScript, as before (UX-33).

## Constraints & out of scope
- Sensitive area: none (`docs/domain.md`).
- No browser download and no compose stack for these checks. They run on server-rendered HTML
  and on the stylesheets.
- A scanner cannot judge contrast without a browser's layout, so contrast is proven from the
  declared token pairings. A colour use that is not declared is caught in review (UX-14 stays
  partly review).
- The fast profile on the owner's machine may grow by at most about 15 seconds; the plan
  measures it.
- The shipped spec 0001 stays as it is. Its tests keep passing unchanged, except where the
  protected-tests rule allows an added expectation.
- Skip-link visibility (hidden until focus, visible on focus) depends on CSS and focus, which the
  HTML scan cannot see. Its proof is VERIFY's screenshot of the focused state plus the keyboard-only
  check; its presence, position and target are proven by tests.
- Split: ten criteria, at the size limit. They cover one capability: the guide's machine-checkable
  rules enforced, and the existing pages meeting them. Kept as one by the Analyst, 2026-12-18:
  splitting enforcement from conformance would leave `scripts/check` red between the two specs.
- OUT OF SCOPE:
  - Playwright, e2e, and real-browser contrast measurement;
  - visual regression;
  - automating the manual checks (keyboard-only, zoom, reduced motion, JavaScript off), which stay
    QA's;
  - the admin panel, which does not exist yet.

## Acceptance criteria
- [x] AC-1 — **Scan coverage.** `scripts/check` (fast) runs an accessibility scan with WCAG 2.2 A
  and AA rules on the home page "status shown", the home page "database down" and the "temporarily
  unavailable" page, and all three pass.
- [x] AC-2 — **Scan failure.** A planted violation (an image without alternative text, or a page
  without a language) turns the check red. The message names the page, the state, the rule and
  the element.
- [x] AC-3 — **Unscanned page.** A page added under `src/pages` with no scan turns the check red,
  naming the page.
- [x] AC-4 — **Contrast pass.** Every declared text/background pairing meets its WCAG AA threshold.
- [x] AC-5 — **Contrast failure.** A declared pairing below its threshold (for example, muted text
  on the surface colour set too dark) turns the check red, naming both tokens and the ratio.
- [x] AC-6 — **Token lint.** A raw colour, a raw font family, or a raw margin, padding or gap value
  in a stylesheet outside the token file turns the check red, citing UX-24. Each of the three kinds
  is shown red. The token file itself, and the allowed keywords, stay green.
- [x] AC-7 — **Existing styles.** The existing stylesheets pass the token lint. Any spacing value
  they need comes from a token.
- [x] AC-8 — **Skip link.** On every page in every state, the first focusable element is a "Skip to
  content" link to the main content. It is visually hidden until focused and visible when focused.
- [x] AC-9 — **Guide levels.** In `docs/design.md`, every rule enforced by this spec reads Level:
  tooling with its check step named. No "tooling: spec 0003" note remains. No rule claims tooling
  that `scripts/check` does not run.
- [x] AC-10 — **Speed.** The new checks run in the fast profile, which grows by at most about 15 s
  (measured before and after). Full `scripts/check` stays green.

## Definition of Done
- [x] Every acceptance criterion mapped to proof (test or reproducible observation)
- [x] `scripts/check` green
- [x] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [x] Docs / ADRs updated if behavior or architecture changed
- [x] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 0 after approval (5 self-critique gaps folded before approval) |
| Fix rounds | 2 (fix-1 review round 1; fix-2 VERIFY round 1) |
| Review findings: real / noise / deferred | 4 / 4 / 2 (review rounds 1–2: 3 / 2 / 2, plus 1 investigate → QA; VERIFY round 1: 1 / 2 / 0; plan checks: 12 / 3 / 1, as plan fixes and A-1…A-4) |
| Regressions introduced | 0 |
| Bugs escaped to production | — (not deployed yet) |
