# Spec 0001 — Walking skeleton

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0001-plan.md`
- Self-critique: done

## Intent
The site owner needs the smallest end-to-end slice of ataumutozsoy.com that proves the whole
stack works together before any real feature is built. A visitor opening the home page gets a
server-rendered page from the front end. That page shows live status data that the front end
obtained from the API, and that the API read from the database, whose schema was created by
versioned migrations. The whole stack starts with one command, and the planned quality gates
(`scripts/check`) become real and green, locally and in CI. Success means every layer and every
gate exists and is green, so later features only add behavior. Deliberately not done here: real
content (posts and projects), the admin panel, the production deploy, and the e2e journeys.

## Requirements
1. The home page is rendered on the server and shows the site name ("Ata Umut Özsoy"), a one-line
   tagline, and a status line with three values reported by the API at request time: the API
   version, the database state (`up` / `down`), and the applied database schema version. The
   tagline reads "Software engineer · Portfolio and blog coming soon." The API version comes from
   the build (starting at `0.1.0`), never from a hand-written value. The status line is a
   temporary skeleton element: the first real home page spec removes it.
2. The API reports its health, including whether the database is reachable and which schema
   version is applied. When the database is unreachable, it reports the database as `down` and
   answers as unavailable (HTTP 503). The detailed health report is reachable only from inside the
   stack's internal network, never from outside; the front end reads it on the server.
3. When the API cannot be reached, or does not answer within 2 seconds, the home page answers with a meaningful "temporarily
   unavailable" error page (HTTP 503), never a blank page and never internal details.
4. On an empty database, starting the stack creates the schema through versioned migrations,
   with no manual step. The API refuses to start when the schema does not match what it expects.
5. Database credentials and every other secret come only from the environment. The repository
   holds a template of the required variables with placeholder values and no real secret. For
   this spec the required secrets are the database name, user and password. A
   missing required variable stops the service at startup with a message that names the variable
   but never prints a secret value.
6. One command starts the whole stack locally (front end, API, database); one command stops it
   and removes everything it created.
7. The quality gates planned at bootstrap become real: `scripts/check` runs secrets scanning,
   front-end lint, type check, component tests and build, API formatting, unit and architecture
   tests, API integration tests against a real database with the coverage threshold, and the
   front-end dependency audit. CI runs the full profile on every pull request.

## User experience
- Flow: visitor opens `/` → sees the site name, tagline and status line.
- States:
  - Success: name, tagline, status line with API version, database `up`, schema version.
  - Database down (API up): the page renders; the status line shows database `down`.
  - API down: a "temporarily unavailable" page, HTTP 503.
  - Loading: none — the page is rendered on the server; no client-side loading state.
  - No permission: none — the page is public.
- Design reference: none — the flow above is the design. A plain placeholder layout; font Inter,
  self-hosted.
- Accessibility: `lang="en"`, exactly one `h1` (the site name), text contrast at least WCAG AA,
  the page is readable without JavaScript.

## Constraints & out of scope
- Sensitive area: secrets, migrations (`docs/domain.md` 2 and 5).
- Out of scope: posts, projects, tags and any content model; the admin panel and login; the
  production deploy to the VPS (DNS, TLS, server hardening, backups) — its own spec; e2e
  journeys (activated with the admin panel spec); OWASP Dependency-Check (B-2); GSAP, Splide and
  Lottie (added with the first feature that uses them).
- Every check step runs leaving nothing behind (`docs/testing.md`, Resource hygiene).
- Split: proposed none; kept as one — owner, single capability (prove the stack end to end); 11 criteria.

## Acceptance criteria
- [ ] AC-1 — With the stack running and the database up, `GET /` answers 200 with server-rendered HTML (present without JavaScript) that contains the site name in the only `h1`, the tagline, and a status line showing the API version, database `up` and the applied schema version, as the API reports them at request time; the page has `lang="en"`.
- [ ] AC-2 — With the API up and the database unreachable, the API's health report says the database is `down` and answers 503, and `GET /` still renders with the status line showing database `down`.
- [ ] AC-3 — With the API unreachable or not answering within 2 seconds, `GET /` answers 503 with a "temporarily unavailable" page that contains no stack trace, host name, port or exception text.
- [ ] AC-4 — Starting the API against an empty database creates the schema through the versioned migrations, and the reported schema version equals the latest migration; started against a schema that does not match the entities, the API fails to start.
- [ ] AC-5 — With a required secret variable missing, the service stops at startup with a message naming the variable; no secret value appears in any log line in any test.
- [ ] AC-6 — The repository contains a template of every required environment variable with placeholder values, no real `.env` file is tracked, and the secrets scan finds nothing.
- [ ] AC-7 — One documented command starts web, API and database locally and `GET /` then satisfies AC-1; one documented command stops them and leaves no container, network or volume of the project behind.
- [ ] AC-8 — The architecture tests fail when a controller uses a repository, when domain code uses web types, or when one module uses another module's internals (forbidden dependencies 2–4); the front end has no database driver dependency (rule 1).
- [ ] AC-9 — `./scripts/check --fast` and `./scripts/check` are green with every step named in Requirement 7 active, the coverage threshold enforced (shown by a deliberate break: an untested domain class turns check red), and the residue test clean for both profiles.
- [ ] AC-10 — On a pull request, CI runs the full profile and it is green.
- [ ] AC-11 — The detailed health report cannot be reached from outside the stack (a request through the public entry point gets no health details), while the front end reads it on the server.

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
