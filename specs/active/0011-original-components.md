# Spec 0011 — Original marketing components

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0011-plan.md`
- Self-critique: done

## Intent
The owner likes how large security-company sites present themselves, and named
crowdstrike.com (seen 2026-12-23) as the reference. The goal is a set of the site's OWN components
that bring the same qualities: a dense, confident home page, recent writing up front, products
shown through tabs, proof from customers and a clear call to action. They are added to the
owner's claude.ai design system as designed components, ready for later page specs to build.
Success is components a visitor would never mistake for the reference: built only from this
site's tokens, voice and content, while still reading as the same class of site. Deliberately not
done: no copy of the reference's layout, measurements, imagery, icons, copy or branding; no
change to the site's code; no new tokens.

## Requirements
- **R-1 — Inventory.** Six components, chosen for a personal portfolio and blog (owner's decision,
  2026-12-23): `AnnouncementBar`, `MetricStrip`, `PostCard` with its `LatestGrid`, `TabbedShowcase`,
  `TestimonialCard`, `CtaBand`. Left out: a mega menu (the site has two links), pricing bundles (no
  packages are sold), a chat assistant and a cookie banner (UX-49, UX-50).
- **R-1a — Principles taken from the reference.** Only these general layout and interaction ideas,
  each applied with this site's own tokens and words:
  - the latest posts in an asymmetric grid on wide screens (a wide card beside a narrow one, then
    the reverse), one column on narrow screens;
  - a showcase with vertical tabs on wide screens that becomes an accordion on narrow screens;
  - a row of article cards that scrolls sideways on narrow screens and forms equal columns on wide
    screens;
  - a slight image zoom on hover, off with reduced motion;
  - short colour transitions on controls, and pointer targets of at least 44 × 44 CSS px.
  The reference's colour values, font families, measurements and class names, including those in
  the owner-supplied extraction `CrowdStrike_Web_Design_System.zip` (2026-12-23), are not used.
- **R-2 — Original, not copied.** Each component is designed from principles written down in the
  spec's plan (what the reference does and why it works), never from the reference's markup, CSS,
  measurements, assets or text. No CrowdStrike name, logo, colour, font, icon, image or copy appears
  in the system.
- **R-3 — This site's system only.** Every colour, font, size, weight, space, radius and width
  comes from the existing tokens (`_tokens.scss`, as mirrored in the design system). A value the
  design needs that has no token is not added; it is listed as a proposal for a later
  `_tokens.scss` spec. The only breakpoint is the site's existing 40rem; any other width is a
  token proposal.
- **R-3a — Styles.** The new components' CSS is a clearly marked "Proposed" section appended to the
  system's `components/bundle.css`, written only with `var(--<token>)` values; the site's own CSS
  in that file is not touched.
- **R-4 — Content.** Copy follows the site's voice (`docs/design.md` area (f)). Where real content
  does not exist yet (posts, customer quotes, figures), the preview uses placeholder content, each
  item visibly labelled "Example". No invented customer, quote or figure is presented as real.
  - Images: the site has no photographs and stock images would be invented content, so an image
    area is a fixed-ratio `color-raised` block labelled "Example image".
  - Testimonials: every quote is an example; the guideline says a real quote on the site needs
    the quoted person's written consent, which makes that page's spec a personal-data spec
    (`docs/domain.md`, Sensitive areas).
- **R-5 — States and motion.** Each component specifies and previews its states (rest, hover,
  keyboard focus, selected tab, empty list, and for the tabbed showcase JavaScript unavailable:
  every panel shown in order, UX-33, UX-37). Nothing autoplays or rotates on its own; any
  transition is short and stops with reduced motion (UX-34, UX-35, UX-36).
- **R-5a — Announcement bar.** It is not dismissible (remembering a dismissal needs storage, which
  needs its own spec), holds one link, and uses no urgency pressure (UX-48).
- **R-6 — Accessible by construction.** Tabs follow the WAI-ARIA tabs pattern (arrow keys, one tab
  stop); every control is reachable and visibly focused; text contrast holds in both themes
  (UX-10, UX-11, UX-14, UX-19, UX-21).
- **R-7 — Guidance.** Each component's guideline says when to use it, what the consumer provides,
  its states, the `UX-<n>` rules it carries and the principle from the reference it answers.
- **R-8 — Kept apart.** The components form their own group ("Proposed"), marked as not yet on
  the site; the spec 0008 components and the spec 0010 patterns stay unchanged.

## User experience
- Flow: the owner opens the design system → Components → "Proposed" → opens a component, reads its
  guideline, tries its states (hover, Tab, arrow keys on tabs), switches dark and light.
- States: per component, R-5.
- Design reference: none fixed — crowdstrike.com is inspiration only and is not linked as a design.
- Accessibility: R-6; keyboard-only walk-through and 320 CSS px reflow are checked in VERIFY
  (UX-12, UX-13).

## Constraints & out of scope
- **Depends on specs 0008 and 0010:** BUILD starts only after both have shipped (one writer to the
  artifact at a time).
- No file under `apps/` or `docs/` changes. Not a sensitive area: placeholder content only, no
  visitor data.
- Out of scope: building these components on the site (each needs a page spec), new tokens, a
  mega menu, pricing, a chat assistant, a cookie banner, carousels.

## Acceptance criteria
- [ ] AC-1 — Each component agreed in R-1 has a guideline and a preview in the "Proposed" group.
- [ ] AC-2 — No CrowdStrike name, logo, colour value, font, icon, image or copy appears in any file
  of the system.
- [ ] AC-3 — Every value in the new components is an existing token, or is listed as a token
  proposal and not used.
- [ ] AC-4 — Every placeholder item is labelled "Example"; no unlabelled figure, quote, customer or
  post exists.
- [ ] AC-5 — Each state in R-5 has a preview, in dark and in light; nothing moves on its own, and
  with reduced motion nothing moves at all.
- [ ] AC-6 — The tabbed showcase works with the keyboard as the WAI-ARIA tabs pattern says; its
  preview script loads nothing from the network and respects reduced motion; with JavaScript off
  every panel shows.
- [ ] AC-7 — Text in every preview reaches 4.5:1 (3:1 for large text and non-text) in both themes.
- [ ] AC-8 — Each guideline names its use, inputs, states, `UX-<n>` rules and reference principle.
- [ ] AC-9 — The spec 0008 components and spec 0010 patterns are unchanged.
- [ ] AC-10 — No file under `apps/` or `docs/` changes.

## Definition of Done
- [ ] Every acceptance criterion mapped to proof (test or reproducible observation)
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Docs / ADRs updated if behavior or architecture changed
- [ ] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 2 (R-1 inventory and principles; self-critique folded) |
| Fix rounds | 1 |
| Review findings: real / noise / deferred | 4 / 0 / 0 (plan check: 17 real) |
| Regressions introduced | 0 |
| Bugs escaped to production | 0 so far |
