# Spec 0012 — Web backlog fixes (mini)

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0012-plan.md`
- Self-critique: done
- Sensitive area: none
- Source: backlog B-13, B-20, B-21, B-22 (`specs/backlog.md`); owner decision on B-21, 2026-12-23
- Design: none — the change follows `docs/design.md` (UX-13, UX-24, UX-35); no new visual design
- Supersedes: none (spec 0006's AC-8 and AC-9 stay true; this tightens them)

## Intent
Four small items left on the web side: the home page's headline and service cards still overflow
at 320 CSS px when the text is zoomed to 200 %, the hero button still jumps 2px on hover when the
visitor asks for reduced motion, the token file has no minimum pointer-target size, and two notes
still give the number 0008 to work that is not spec 0008. The owner chose to drop the jump under
reduced motion (2026-12-23). Nothing is added or redesigned.

## Changed behavior
- [ ] CB-1 — At 320 CSS px with the root text size at 200 %, the home page does not scroll
  sideways: the display headline and the service card titles wrap inside their box instead of
  overflowing (B-13).
- [ ] CB-2 — With reduced motion on, hovering the hero call to action does not move it (no
  transform); without reduced motion it still lifts 2px over 150 ms (B-21).
- [ ] CB-3 — The token file defines `$target-size` (2.75rem, 44px) as the minimum pointer-target
  size, with a comment that says what it is for; no component uses it yet (B-22).
- [ ] CB-4 — The comment at the top of `apps/web/src/data/home.ts` no longer names a spec number for
  the future move of the text to the database, and backlog B-1 no longer says "Now spec 0008"
  (two-factor login gets its number when its spec opens) (B-20).

## Preserved behavior
- [ ] PB-1 — At 320 CSS px and at 200 % zoom on their own, and at 1280 px, the home page looks and
  reads as before: same headline size and line breaks where nothing overflowed, same card grid.
- [ ] PB-2 — The theme switch knob still moves to show the selected theme, with and without reduced
  motion (the reduced-motion change is scoped to the hero button).
- [ ] PB-3 — All other transitions still stop under reduced motion, as the global rule says.
- [ ] PB-4 — Every existing check stays green: the token lint (UX-24), the contrast test, the
  accessibility scan and the home page tests.

## Out of scope
The final home page text (B-12, the owner's), the numbers band, any change to other pages or to
the design system artifact beyond re-syncing the Hero and Button notes for B-21 and adding
`target-size` to its tokens for B-22 (done after ship, recorded in the plan).

## Definition of Done
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Criterion ↔ evidence table complete for CB-* **and** PB-* (UI: before/after screenshots, agent-captured, judged at SHIP)
- [ ] Spec moved to `specs/done/` (immutable there)
