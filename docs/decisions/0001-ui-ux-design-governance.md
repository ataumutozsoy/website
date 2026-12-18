# ADR 0001 — UI/UX design governance lives in docs/design.md and plugs into the existing segments

- Status: Accepted
- Date: 2026-12-18

## Context
ANEW-0008 puts user experience in the spec: flow, states, design link and accessibility, with one
criterion per state and screenshots checked at VERIFY. It deliberately does not judge visual
quality, and the project had no standing UI/UX rules. Each spec, review and verification
therefore judged accessibility, the visual system, content, motion and forbidden patterns from
scratch. The site is about to gain its real public pages and the `/admin` panel, so the owner
wants one written rule set before that work starts (spec 0002).

## Decision
The project's UI/UX rules live in one project document, `docs/design.md`, listed in AGENTS.md.
Each rule has a stable `UX-<n>` id and an enforcement level (tooling / review / human). ANEW meets
them at the steps it already has, through short references:
- **ANALYZE:** the spec template and `prompts/spec.md`.
- **PLAN:** `prompts/plan.md`, where a UI plan lists the rules it touches with a proof for each.
- **REVIEW:** `prompts/review.md` and the reviewer agents, where a broken rule is a finding citing
  `UX-<n>` at the guide's severity.
- **VERIFY:** `prompts/verify.md` and `docs/testing.md`, which add the manual checks: keyboard-only,
  320 CSS px and 200 % zoom, reduced motion, and JavaScript off.
- **SHIP:** one UI line in the ship checklist and the PR template.

Further decisions:
- **Accessibility target.** WCAG 2.2 Level AA.
- **Design source.** The token file `apps/web/src/styles/_tokens.scss` plus the guide, until a
  design file exists; a later design file is linked as a fixed version (ANEW-0008).
- **Source book.** *UI/UX Design Guide* (Joel Parker Henderson, 2024-01-01) is cited, never
  stored; the rules are written in the project's own words.
- **No new process.** No new segment, role or gate is added. Work with no user interface skips
  the guide.

This ADR refines ANEW-0008 for this project and does not supersede it. Using the project's own
token file as the design source is a project convention. It is not the design-tool integration
(exports, tokens, frame sync) that ANEW-0008 rejected: no tool is connected, and nothing enters
the ANEW core beyond a pointer.

## Consequences
- **Benefits:**
  - UI work is judged against the same written rules at every step.
  - Reviewers cite a rule id instead of an opinion.
  - QA's manual accessibility checks are named and recorded.
  - Spec 0003 can automate the rules marked "tooling: spec 0003" without changing the process.
- **Costs:**
  - The guide must be kept current, and a rule change is a spec change.
  - Most rules are review-level until spec 0003 ships, so they depend on reviewer attention.
  - Twelve files that `scripts/upgrade` manages now carry a short reference, so each becomes a
    `merge` entry at `/upgrade` and the reference is re-applied by hand:
    - `.github/pull_request_template.md`, `specs/TEMPLATE.md`, `specs/TEMPLATE-mini.md`;
    - `prompts/spec.md`, `prompts/plan.md`, `prompts/review.md`, `prompts/verify.md`;
    - `docs/testing.md`, `docs/ship-checklist.md`;
    - `adapters/claude-code/.claude/agents/reviewer.md`,
      `adapters/github-copilot/agents/reviewer.agent.md`;
    - the installed `.claude/agents/reviewer.md`.

## Alternatives considered
- **A design segment with a Designer role and gate.** Rejected, for the reasons in ANEW-0008: a
  stage ANEW cannot validate, and one-person scale.
- **Rules copied into each core prompt.** Rejected: large upgrade merges, and the rules would drift
  apart. One document with pointers keeps a single source.
- **No hooks, only the document.** Rejected: reviewers and QA would have to remember to read it,
  which is the gap this decision closes.
- **WCAG 2.1 AA or 2.2 AAA.** 2.1 AA lacks 2.2's AA additions (2.4.11 focus not obscured, 2.5.7
  dragging movements, 2.5.8 target size, 3.3.8 accessible authentication — the last matters for
  the `/admin` login); AAA (7:1
  contrast) is impractical for a personal site.

## Revisit triggers
- A design file is adopted: decide whether it or the token file wins on conflict.
- Review findings cite the same `UX-<n>` repeatedly: automate it (spec 0003 or later).
- An ANEW release adds its own UI/UX guidance: merge into it or record why not.
