# Spec 0002 — UI/UX design governance

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0002-plan.md`
- Self-critique: done

## Intent
The site owner wants every user-facing change to ataumutozsoy.com (the public site and the
`/admin` panel) to follow one written set of UI/UX rules, and wants ANEW to apply those rules at
the steps it already has. Today ANEW only asks a spec for its flow, states and a design link
(ANEW-0008). It checks that designed states exist, but there are no project rules for
accessibility, the visual system, content, motion or forbidden patterns. Each spec, review and
verification therefore judges UI quality from scratch. Success means:
- the rules exist in one project document, each identified and with a stated enforcement level;
- the Analyst, Developer, Reviewer and QA each meet them at the right step;
- a reviewer can cite a broken rule by its id.

The rules are distilled from *UI/UX Design Guide* (Joel Parker Henderson, 2024-01-01; the owner's
copy, not stored in the repo) and bound to WCAG 2.2 AA. Deliberately not done here:
- the automated enforcement in `scripts/check` (accessibility scan, token lint) and bringing the
  existing pages into conformance, which is spec 0003;
- a new segment, role or gate (ANEW-0008 stands);
- any change to shipped specs.

## Requirements
1. **One governance document.** The project has a single UI/UX design guide, listed in AGENTS.md
   "Where things live".
   - Each rule has a stable id `UX-<n>` and one sentence stating it, and names its enforcement
     level: *tooling* (`scripts/check`), *review* (Reviewer), or *human* (owner at SHIP).
   - A rule meant for tooling that does not exist yet says *review* now, with "tooling: spec 0003".
2. **Coverage.** The guide has at least one rule in each of these areas:
   - (a) usability principles: the ten usability heuristics, learnability, consistency, low
     cognitive load;
   - (b) accessibility at **WCAG 2.2 Level AA**:
     - keyboard operability and visible focus;
     - text contrast and non-text contrast;
     - colour is never the only carrier of meaning;
     - text alternatives and labelled controls;
     - target size;
     - reflow at 320 CSS px and text zoom to 200 %;
     - semantic structure and landmarks, using ARIA only where native HTML cannot express it;
     - language of the page;
   - (c) visual system: design tokens are the single source of colour, type, spacing and layout
     width; typography and the type scale; spacing rhythm; mobile-first responsive layout;
   - (d) screen states: empty, loading, error, success, no permission, and JavaScript unavailable;
   - (e) motion: purposeful motion only, honouring `prefers-reduced-motion`, nothing that flashes;
     progressive enhancement, so content is complete without JavaScript;
   - (f) content and microcopy: plain English, labels, link text that names its destination,
     error messages that say what happened and how to recover, empty-state text;
   - (g) forms (admin): visible labels, inline validation tied to the field, errors announced to
     assistive technology, no loss of input on error;
   - (h) forbidden patterns: dark patterns (e.g. confirmshaming, disguised ads, forced action,
     hidden costs) and autoplaying media with sound;
   - (i) locale: English content, and dates and times shown in `Europe/Istanbul` in one format;
   - (j) severity: how a broken rule maps to a review severity (Critical/High/Medium/Low/Info),
     including "paper cuts" (small, cheap, real defects) as Low.
3. **ANALYZE meets the rules.** When a spec has a user interface, the Analyst is told to write its
   User experience against the guide. That means its accessibility expectations at the WCAG target,
   and its states, including the no-JavaScript and reduced-motion behaviour where they apply.
4. **PLAN meets the rules.** For UI work, the plan names the `UX-<n>` rules the change touches and
   the proof for each (a test, a tooling step, or a review/verify check).
5. **REVIEW meets the rules.** The review checks UI work against the guide. A broken rule is a
   finding that cites its `UX-<n>`, with the severity the guide assigns.
6. **VERIFY meets the rules.** For UI criteria, QA also runs the guide's manual checks:
   - a keyboard-only pass through the flow;
   - 320 CSS px width and 200 % text zoom;
   - reduced motion;
   - JavaScript off where the page must work without it.
   The evidence table records which checks ran, and their screenshots join the SHIP gallery.
7. **SHIP shows it.** The ship checklist and the pull-request template each carry one UI line:
   - for UI work, the guide's rules were checked in review and verify, and the gallery was looked
     at;
   - otherwise "no user interface".
8. **The decision is recorded.** An ADR records:
   - where the guide lives and how it plugs into the existing segments, with no new segment, role
     or gate (consistent with ANEW-0008);
   - the WCAG 2.2 AA target;
   - that the design source is the token file plus the guide, until a design file exists;
   - that the source book is cited, never stored;
   - that ANEW core prompts gain short references only, at the cost of small merges at `/upgrade`.
9. **Work without a UI is untouched.** A spec whose User experience is "none — no user interface"
   needs nothing from the guide. Every hook says so.

## User experience
none — no user interface. This spec changes the project's process documents, not the site.

## Constraints & out of scope
- Sensitive area: none (`docs/domain.md`). The change is documentation and process only: no code,
  test, configuration or script under `apps/`, `infra/` or `scripts/`.
- ANEW core files (`prompts/`, `specs/TEMPLATE.md`, `.claude/agents/reviewer.md`, `workflows/`)
  gain at most short references to the guide. The rules themselves live only in the project's own
  guide, so `/upgrade` meets small merges.
- Adapters stay thin (ANEW-0001). A hook lives in the shared prompt. Every installed copy of a
  hooked file keeps the same wording as its adapter source, so adapter parity holds. Note:
  `prompts/` and the agent files are not "documentation only" in the fix-round rule, so a Medium
  or higher fix round is re-reviewed.
- No rule is weakened: every existing gate, the "Known traps" in `docs/conventions.md` and
  ANEW-0008 stay as they are. The guide may cite them.
- The source book is cited by title, author and date, and is not copied into the repo. The guide
  is written in the project's own words, no longer than a working reference needs, with no quoted
  passages (Evidence policy, licence).
- Design source: the token file in `apps/web` and the guide. No design file exists. A UI spec may
  write "none — the flow above is the design". A design file that comes later is linked as a fixed
  version.
- OUT OF SCOPE:
  - automated accessibility scanning and token linting in `scripts/check`, and fixing the existing
    pages against the guide (spec 0003);
  - user research, personas, usability testing with participants, and analytics;
  - a component library or Storybook;
  - multi-language support.
- Split: proposed 0002 (governance documents and ANEW hooks) → 0003 (automated enforcement and
  conformance of existing pages). Accepted by the owner, 2026-12-18, at clarify.

## Acceptance criteria
- [x] AC-1 — The guide (`docs/design.md`) exists and is listed in AGENTS.md "Where things live".
  Every rule in it has a unique `UX-<n>` id and an enforcement level of tooling, review or human.
  No rule claims tooling that `scripts/check` does not run; such rules say "review" and
  "tooling: spec 0003".
- [x] AC-2 — The guide has at least one rule in each coverage area (a)–(j) of Requirement 2. Area
  (b) names WCAG 2.2 AA and covers each item listed there. Area (j) maps rule breaks to the review
  severities.
- [x] AC-3 — `specs/TEMPLATE.md` (User experience), `specs/TEMPLATE-mini.md` (`Design:`) and
  `prompts/spec.md` point the Analyst to the guide for UI work: accessibility at the WCAG target, the no-JavaScript and reduced-motion states
  where they apply. They also say that work without a user interface skips it.
- [x] AC-4 — `prompts/plan.md` asks a plan for UI work to list the `UX-<n>` rules it touches, each
  with its proof.
- [x] AC-5 — `prompts/review.md` and the reviewer agent definitions (`.claude/agents/reviewer.md`,
  its copy under `adapters/claude-code/`, and `adapters/github-copilot/agents/reviewer.agent.md`) tell the Reviewer to check UI
  work against the guide. They say a broken rule is a finding that cites its `UX-<n>` and takes the
  guide's severity.
- [x] AC-6 — `prompts/verify.md` and `docs/testing.md` (Evidence for UI criteria) require, for UI
  criteria, the guide's manual checks:
  - keyboard-only;
  - 320 CSS px and 200 % zoom;
  - reduced motion;
  - JavaScript off where required.
  The evidence table records each check that ran.
- [x] AC-7 — `docs/ship-checklist.md` and `.github/pull_request_template.md` each carry the same
  single UI line of Requirement 7.
- [x] AC-8 — An ADR in `docs/decisions/` records each decision listed in Requirement 8. It names
  ANEW-0008 and says it does not supersede it.
- [x] AC-9 — The change touches only these paths:
  - `docs/` and `specs/`;
  - `AGENTS.md`;
  - `prompts/`;
  - the reviewer agent files of AC-5;
  - `.github/pull_request_template.md`.
  After it, `./scripts/doctor --strict` passes and `./scripts/check` stays green.

## Definition of Done
- [x] Every acceptance criterion mapped to proof (test or reproducible observation)
- [x] `scripts/check` green
- [x] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [x] Docs / ADRs updated if behavior or architecture changed
- [x] Spec moved to `specs/done/` (it becomes immutable there)

## Scorecard (fill at ship — honest numbers make the process improvable)
| Metric | Value |
|---|---|
| Spec revisions | 0 after approval (3 self-critique gaps folded before approval) |
| Fix rounds | 1 (fix-1, documentation only) |
| Review findings: real / noise / deferred | 3 / 0 / 0 (plan check: 5 / 0 / 0, as amendments A-1…A-5) |
| Regressions introduced | 0 |
| Bugs escaped to production | — (not deployed yet) |
