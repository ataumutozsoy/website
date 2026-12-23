# UI/UX design guide

> Decided in spec 0002 (2026-12-18); the decision is ADR 0001 (`docs/decisions/0001-ui-ux-design-governance.md`).
> The project's UI/UX rules for the public site and the `/admin` panel. Agents read this file
> for any work whose spec has a user interface.

## Purpose and scope
These rules turn "does it look and work right?" into checks that ANEW already runs. ANEW-0008
puts the flow, the states and the design link in the spec; this guide adds the project's
standing rules that every such spec, plan, review and verification is held to. It adds no
segment, role or gate.

Work whose spec says "User experience: none — no user interface" skips this guide entirely.

**Source.** The rules are distilled, in this project's own words, from *UI/UX Design Guide* by
Joel Parker Henderson (2024-01-01). The book is cited, not stored in the repo. The accessibility
rules are bound to **WCAG 2.2 Level AA**.

**Design source.** There is no design file. The visual source of truth is the token file
`apps/web/src/styles/_tokens.scss` plus this guide. The token file defines two themes, dark (the
default) and light, as palette maps of role colours; only its `theme-properties` mixin writes them
as `--color-<role>` custom properties, and components use the `$color-<role>` tokens. A design file that comes later is linked from
a spec as a fixed version (ANEW-0008), and it does not override a rule here without a spec change.

## How each segment uses it
- **ANALYZE (Analyst):** the spec's User experience names the accessibility expectations at the
  WCAG target and lists every state of area (d) that applies, including "JavaScript unavailable"
  and "reduced motion" where the screen has script or motion. Each listed state gets a criterion.
- **PLAN (Developer):** the plan lists the `UX-<n>` rules the change touches, each with its proof:
  a test, a `scripts/check` step, or a review/verify check.
- **REVIEW (Reviewer):** UI work is checked against the rules below. A broken rule is a finding
  that cites its `UX-<n>` and takes the severity of area (j).
- **VERIFY (QA):** for UI criteria, QA runs the manual checks (`UX-12`, `UX-13`, `UX-35`, `UX-37`:
  keyboard-only, 320 CSS px and 200 % zoom, reduced motion, JavaScript off where required). The
  evidence table records which ran; their screenshots join the SHIP gallery (`docs/testing.md`,
  Evidence for UI criteria).
- **SHIP (owner):** looks at the gallery; the ship checklist's UI line confirms the rules were
  checked in review and verify.

## Rule format and enforcement levels
Each rule is one line: id, statement, level. Ids are stable and never reused; a removed rule
keeps its id, struck through.
- **tooling** — a `scripts/check` step fails when the rule breaks.
- **review** — the Reviewer checks it (and QA where a manual check is named).
- **human** — the owner judges it at SHIP, from the gallery.

A rule a check enforces only in part reads "Level: tooling (<step>: what it covers); review for
<the rest>": the named step fails on what it covers, and the Reviewer checks the rest. The
checks are described in spec 0003: the accessibility scan, the contrast test and the skip-link
test in `web-component`, and the token lint in `web-lint`.

## (a) Usability principles
- **UX-1** — The interface shows where the visitor is and what is happening (current page marked in navigation, progress or state visible). — Level: review
- **UX-2** — Words, icons and order follow the visitor's world, not internal names (no API, database or ANEW terms on screen). — Level: review
- **UX-3** — The same thing looks and behaves the same everywhere: one name, one style and one place per control across the site and the admin panel. — Level: review
- **UX-4** — Prevent errors before reporting them: constrain inputs, confirm destructive actions (delete, unpublish) and make them undoable where the domain allows. — Level: review
- **UX-5** — Recognition over recall: options and their effect are visible; nothing depends on remembering a value from another screen. — Level: review
- **UX-6** — Each screen has one primary purpose and at most one primary action; secondary content does not compete with it (low cognitive load, minimalist design). — Level: human
- **UX-7** — A first-time visitor can find a post, a project and the contact links from the home page in one step each (learnability). — Level: review
- **UX-8** — Do not change a pattern that works without knowing why it is there (Chesterton's fence): a spec that removes or alters an existing pattern names the reason. — Level: review

## (b) Accessibility — WCAG 2.2 Level AA
- **UX-9** — The target is WCAG 2.2 Level AA on every page of the public site and the admin panel; a known gap is a finding, never a silent exception. — Level: tooling (`web-component`: axe scan of every page and state for the automatable WCAG 2.2 A/AA rules); review for the rest
- **UX-10** — Every interactive element is reachable and operable with the keyboard alone, in a logical order, with no keyboard trap. — Level: review
- **UX-11** — Keyboard focus is always visible and is never entirely hidden by sticky headers or overlays (WCAG 2.4.7, 2.4.11). — Level: review
- **UX-12** — QA walks each UI flow keyboard-only (Tab, Shift+Tab, Enter, Space, Escape) and records it in the evidence table. — Level: review
- **UX-13** — Content reflows without loss or two-way scrolling at 320 CSS px width, and text zoomed to 200 % stays readable and usable (WCAG 1.4.10, 1.4.4); QA checks both. — Level: review
- **UX-14** — Text contrast is at least 4.5:1 (3:1 for large text) against its actual background, including over images. — Level: tooling (`web-component`: contrast of the pairs declared in `src/styles/contrast-pairs.ts`); review for undeclared uses and text over images
- **UX-15** — Non-text contrast — control borders, focus indicators, icons that carry meaning — is at least 3:1 (WCAG 1.4.11). — Level: review
- **UX-16** — Colour is never the only carrier of meaning: state, errors and links also differ in text, shape or underline (colour-blind safe). — Level: review
- **UX-17** — Every meaningful image has a text alternative that says what it shows or does; decorative images have empty alt text. — Level: tooling (`web-component`: axe scan — alternative text present); review for whether it describes the image
- **UX-18** — Every control has an accessible name that matches its visible label. — Level: tooling (`web-component`: axe scan — accessible names); review for whether the name matches the visible label
- **UX-19** — Pointer targets are at least 24 × 24 CSS px or have that much spacing, except links inside running text and targets with an equivalent control that meets the size (WCAG 2.5.8). — Level: review
- **UX-20** — Pages use semantic HTML: one `h1`, headings in order, landmarks (`header`, `nav`, `main`, `footer`), lists as lists, buttons as buttons and links as links. — Level: tooling (`web-component`: axe scan — an `h1` exists, heading order, exactly one `main` landmark, regions, list structure); review for only one `h1`, the other landmarks, and buttons versus links
- **UX-21** — ARIA is used only where native HTML cannot express the role or state, and never contradicts it. — Level: review
- **UX-22** — Every page declares its language (`lang="en"`); a passage in another language declares its own. — Level: tooling (`web-component`: axe scan — page `lang`); review for passages in another language
- **UX-23** — A page has a unique, descriptive `<title>` and a skip link to the main content. — Level: tooling (`web-component`: the skip-link test, and axe `document-title` for a non-empty title); review for a unique, descriptive title

## (c) Visual system
- **UX-24** — Colours, font families, spacing steps and layout widths come only from the token file (`apps/web/src/styles/_tokens.scss`); a new value is added there first. — Level: tooling (`web-lint`: outside the token file, stylelint refuses raw colours, font families and spacing in `.scss` files and `.astro` style blocks, raw-valued local variables and colour functions, and raw colours or lengths in Sass at-rule parameters; ESLint refuses `style` attributes that set a colour, a font family, spacing, or an image or filter property); review for layout widths
- **UX-25** — One type scale: body text at least 16 px equivalent, line height about 1.5 for body text, line length about 45–80 characters. — Level: review
- **UX-26** — At most two font weights per text role and one self-hosted family (`docs/conventions.md`, Font). — Level: review
- **UX-27** — Spacing uses the token steps, so related items sit closer than unrelated ones (proximity shows grouping). — Level: human
- **UX-28** — Layout is mobile-first: base styles target the narrowest screen, wider layouts are added with `min-width` media queries. — Level: review
- **UX-29** — Styles follow BEM, one partial per component (`docs/conventions.md`, Naming). — Level: review

## (d) Screen states
- **UX-30** — Every screen that loads or lists data specifies and implements its empty, loading, error and success states; admin screens also no-permission (ANEW-0008). — Level: review
- **UX-31** — A loading state that lasts more than about one second shows progress; content does not jump when it arrives (reserved space). — Level: review
- **UX-32** — An error state says what happened, what the visitor can do next, and never shows a stack trace, SQL or internal name (`docs/conventions.md`, Error handling). — Level: review
- **UX-33** — Every public page states its behaviour without JavaScript: its content and navigation are complete without it (progressive enhancement). — Level: review

## (e) Motion and progressive enhancement
- **UX-34** — Motion serves a purpose (orientation, feedback, continuity), never decoration alone, and runs no longer than needed. — Level: human
- **UX-35** — With `prefers-reduced-motion: reduce`, animation, parallax and autoplay stop or become instant; QA checks this setting (`docs/conventions.md`, Known traps). — Level: review
- **UX-36** — Nothing flashes more than three times per second, and moving content that lasts over five seconds can be paused (WCAG 2.3.1, 2.2.2). — Level: review
- **UX-37** — Script adds to working HTML: with JavaScript off the page still shows its content and links, and QA checks it where the spec requires it. — Level: review
- **UX-38** — Animation libraries (GSAP, Splide, Lottie) clean up on page swap and add no layout shift (`docs/conventions.md`, Known traps). — Level: review

## (f) Content and microcopy
- **UX-39** — Content is plain English: short sentences, active voice, no jargon the visitor would not use. — Level: review
- **UX-40** — Link text names its destination ("Read the post on Astro", not "click here"); a link that opens a new tab or a file says so. — Level: review
- **UX-41** — Button labels are verbs that name the result ("Publish post", not "OK"). — Level: review
- **UX-42** — Empty states tell the visitor or admin what will appear and, in the admin panel, how to create it. — Level: review
- **UX-43** — Error messages name the problem and the fix in the visitor's words, without blame. — Level: review

## (g) Forms (admin)
- **UX-44** — Every field has a visible label (a placeholder is not a label) and says when it is required. — Level: review
- **UX-45** — Validation errors appear next to the field, are tied to it programmatically (`aria-describedby`), and a summary at the top links to each. — Level: review
- **UX-46** — Errors are announced to assistive technology, and focus moves to the error summary on submit. — Level: review
- **UX-47** — A failed submit never loses what the admin typed. — Level: review

## (h) Forbidden patterns
- **UX-48** — No dark patterns: no confirmshaming, disguised ads, forced action, hidden costs, pre-ticked consent, sneaking or nagging. — Level: review
- **UX-49** — No media autoplays with sound; no content is hidden behind a modal the visitor did not ask for. — Level: review
- **UX-50** — No third-party tracking or cookies without a spec (`docs/domain.md`, Sensitive areas: personal data). — Level: review

## (i) Locale
- **UX-51** — Site content is English only (`docs/conventions.md`, Language); no translated variants. — Level: review
- **UX-52** — Dates and times are shown in `Europe/Istanbul`, in one format everywhere, with a machine-readable `<time datetime>` (`docs/conventions.md`, Data rules). — Level: review

## (j) Severity of a broken rule
A broken rule is a review finding citing its `UX-<n>`, with this severity:

| Severity | When |
|---|---|
| Critical | A broken rule blocks a core journey for a group of users (keyboard or screen-reader users cannot read a post or the admin cannot publish), or a dark pattern (UX-48) or tracking without a spec (UX-50) ships. |
| High | A WCAG 2.2 AA failure on a page or state (area b, UX-36), a reduced-motion failure (UX-35, a project rule: `docs/conventions.md`, Known traps), a missing state that the spec lists (UX-30), or lost input (UX-47). |
| Medium | A broken rule that makes a task harder but not impossible: confusing error text, inconsistent control, a missing no-JS fallback (UX-33, UX-37). |
| Low | A paper cut: a small, cheap, real defect — misaligned spacing, an off-token value, a weak link label — that blocks nobody. |
| Info | A suggestion that no rule requires. |

A `human` rule is judged at SHIP; a reviewer may still note it as Info.
