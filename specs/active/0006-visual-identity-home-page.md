# Spec 0006 — Visual identity and home page

- Status: Draft
- Mode: lite
- Plan: `specs/plans/0006-plan.md`
- Self-critique: pending

## Intent
The owner wants the site to feel like a bold, modern security-company website, taking the mood of
crowdstrike.com as inspiration: a dark, high-contrast look with one strong red accent, very large
headlines, a full-width opening section with a clear call to action, number bands and card grids.
The site is both personal and a place where people can learn: blog posts, guides, projects told as
case studies, and the owner's services with a way to get in touch. Those content types arrive in
later specs; this spec lays down the visual identity they will all use and replaces the
walking-skeleton home page with a real one.

Success means a first-time visitor lands on a home page that looks finished and confident, sees
who the owner is and what they offer, and can switch between a dark and a light theme. Every
colour still comes from the token file and passes WCAG 2.2 AA in both themes.

Deliberately not done here:
- copying any CrowdStrike asset: no logo, falcon figure, exact colour values, fonts, text or images;
- blog, guides, projects and the contact form (each its own spec; the form collects visitor data
  and is a sensitive area);
- a design file (the token file stays the design source, ADR 0001);
- analytics or any tracking (UX-50).

## Requirements
- **R-1 — tokens.** The token file defines a dark and a light theme: background, surface, raised
  surface, border, text, muted text, accent and accent-on-accent colours for each. The accent is
  the owner's own red, distinct from CrowdStrike's. Every text and control pair is declared in the
  contrast pairs and meets WCAG 2.2 AA in both themes (UX-14, UX-15).
- **R-2 — type scale.** One self-hosted family (Inter, as today) with a display scale: the hero
  headline is much larger than section headings, which are larger than body text. Body text stays
  at least 16 px with a line height of about 1.5 (UX-25), at most two weights per role (UX-26).
- **R-3 — theme.** The site opens in the dark theme. It opens in the light theme when the
  visitor's system asks for light (`prefers-color-scheme: light`) or when the visitor chose light
  before on this device. A visible theme control in the header switches between the two, says
  which theme is active, and its choice is remembered on the device only (no cookie, nothing sent
  to a server). Without JavaScript the system preference applies and the control is not shown.
- **R-4 — header.** A header on every page with the owner's name as the home link, the navigation
  and the theme control. The navigation holds only destinations that exist; later specs add theirs.
  The current page is marked (UX-1). On narrow screens the header stays usable without a menu
  script; the content reflows at 320 CSS px (UX-13).
- **R-5 — home page sections**, in this order:
  1. **Hero:** headline, one sentence on who the owner is, one primary call to action (UX-6).
  2. **Numbers band:** three or four true facts as large numbers with labels.
  3. **Services:** cards, one per service, each a title and a short description.
  4. **About:** a short text about the owner.
  5. **Footer:** owner name, the year, and the links that exist.
  The text of each section is the owner's: [NEEDS CLARIFICATION: Give the hero headline and sentence, the primary call to action and where it leads, the 3–4 numbers with labels, the services (title + one or two sentences each) and the about text — or allow clearly marked placeholder text that a later content change replaces before launch.]
- **R-6 — walking skeleton.** The API status line (spec 0001) leaves the home page.
  [NEEDS CLARIFICATION: Where does the API/database status go, and what does the home page do when the API is down? Recommendation: move the status line to a new `/status` page that keeps spec 0001's behaviour (live status, 503 "temporarily unavailable" when the API is down) and move `infra/smoke.sh`'s checks there; the home page no longer calls the API and always renders. UX-8: the pattern changes because the home page becomes static content.]
- **R-7 — motion.** Motion is limited to short transitions (theme switch, hover and focus feedback).
  With `prefers-reduced-motion: reduce` they are instant (UX-35). Nothing autoplays (UX-49).
- **R-8 — accessibility.** WCAG 2.2 AA on every changed page: one `h1`, landmarks, skip link,
  visible focus, keyboard operation of every control, 24 × 24 px targets (UX-9…UX-23).

## User experience
- **Flow:** a visitor opens `/` → sees the hero and its call to action → scrolls through numbers,
  services and about → reaches the footer. At any point they can switch the theme from the header.
- **States:**
  - home page in the dark theme; in the light theme;
  - theme control: dark active, light active, focused;
  - JavaScript unavailable: full content and navigation, theme from the system preference, no
    theme control;
  - reduced motion: no transitions;
  - narrow screen (320 CSS px) and 200 % text zoom: content reflows, nothing is cut off.
  The home page loads no data, so it has no loading, empty or error state of its own.
- **Design reference:** none — the token file and this spec are the design (ADR 0001). The mood
  reference is crowdstrike.com, for inspiration only; nothing is copied from it.
- **Accessibility:** WCAG 2.2 AA (docs/design.md). Keyboard path: skip link → home link →
  navigation → theme control → hero call to action → footer links. The theme control is a native
  button with an accessible name and a pressed state.

## Constraints & out of scope
- **Out of scope:** blog, guides, projects, the contact form and the contact data (later specs;
  contact data and the form are sensitive), a mobile menu script, animations beyond R-7, images
  other than optional decorative ones, a design file.
- **Sensitive area:** none. The theme choice stays on the device and is not personal data.
- **Speed.** The fast profile grows by no more than about 10 s (median of 3 runs), as in spec 0003.
- **Split:** proposed none; one capability (the public home page with its visual identity).

## Acceptance criteria
- [ ] AC-1 — The token file defines both themes with the roles in R-1, and the contrast test passes for every declared pair in both themes.
- [ ] AC-2 — With no stored choice and a dark (or no) system preference, `/` renders in the dark theme; with a light system preference it renders in the light theme.
- [ ] AC-3 — The theme control switches the theme, shows which one is active (visible label and `aria-pressed`), and the choice survives a reload on the same device; no cookie is set and no request is sent for it.
- [ ] AC-4 — With JavaScript off, `/` shows all its content and navigation in the system-preference theme and shows no theme control.
- [ ] AC-5 — `/` shows the header, hero (with one primary call to action), numbers band, services, about and footer, in that order, with the R-5 text.
- [ ] AC-6 — The header's navigation lists only existing destinations and marks the current page.
- [ ] AC-7 — The axe scan, the skip-link test and the contrast test pass for `/` in both themes; QA records the keyboard-only walk.
- [ ] AC-8 — At 320 CSS px and at 200 % text zoom, `/` has no horizontal scrolling and no cut-off content (QA screenshots in both themes).
- [ ] AC-9 — With `prefers-reduced-motion: reduce`, the theme switch and hover/focus feedback have no transition.
- [ ] AC-10 — The R-6 decision holds: the status line is no longer on `/`, and the `stack-smoke` step checks the status where R-6 puts it.

## Definition of Done
- [ ] Every acceptance criterion mapped to proof (test or reproducible observation)
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Docs / ADRs updated if behavior or architecture changed
- [ ] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | |
| Fix rounds | |
| Review findings: real / noise / deferred | |
| Regressions introduced | |
| Bugs escaped to production | |
