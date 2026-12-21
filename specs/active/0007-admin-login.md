# Spec 0007 — Admin sign-in

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0007-plan.md`
- Self-critique: done

## Intent
The owner wants a private admin area on ataumutozsoy.com. It is the first step towards editing the
home-page text from the admin panel instead of a file in the repository. This spec only covers
signing in and out: one admin account, a sign-in page, a protected admin home, and a sign-out.
Success means the owner can sign in from any browser, stays signed in through a deploy, and that
nobody else can reach anything in the admin area or its API. Not done here: two-factor sign-in (the
next spec, which ships before any editing feature), editing any content, changing the password from
the UI, a public link to the admin area, "remember me", and more than one admin.

## Requirements
- **R-1 — One admin account from server configuration.**
  - The admin's username and password come from the server's configuration; neither is in the
    repository.
  - The password is kept only as a slow one-way hash (Argon2id, `docs/security.md`) and is never
    stored, logged or returned in readable form.
  - On every start the configured username and password are the current ones:
    - when either differs from the stored one, it is replaced;
    - every existing admin session then ends. Changing the configuration is how the credentials
      are rotated.
  - A configured password shorter than 16 characters stops the API from starting; the log names
    the rule, never the value.
  - With no admin account stored and no username or password configured, the API refuses to start
    and its log names the missing setting (never a value).
- **R-2 — Sign-in.**
  - The sign-in page asks for a username and a password.
  - Correct credentials open the admin home.
  - Wrong credentials — an unknown username or a wrong password — get one generic message, and the
    response gives no hint of which was wrong: same message, same status, and no timing difference
    that tells them apart.
  - An empty field, a username longer than 64 characters or a password longer than 128 characters
    is refused on that field before any credential check or hashing.
  - After sign-in the admin home always opens: there is no "return to" address, so the sign-in
    page cannot redirect anywhere else.
  - A visitor who is already signed in and opens the sign-in page goes straight to the admin home.
- **R-3 — Login rate limit.**
  - After 5 failed sign-ins from one IP address within 15 minutes, that address gets "Too many
    attempts. Try again in N minutes." until its oldest counted failure is older than 15 minutes.
  - While an address is blocked, its credentials are not checked.
  - A successful sign-in clears that address's count.
  - The account itself is never locked: a block applies to one address only.
  - The address is the client address set by the site's own reverse proxy; a forwarding header
    sent by the client cannot change it.
  - Counts are kept in memory: an API restart clears them.
- **R-4 — Session.**
  - A sign-in starts a new session; an identifier issued before sign-in is never valid after it.
  - The session is kept on the server and survives an API restart or deploy.
  - The session cookie is `HttpOnly`, `Secure` and `SameSite=Strict`.
  - A session ends after 30 minutes without an admin request, or 8 hours after sign-in, whichever
    comes first. After that, the next admin page goes to the sign-in page with "Your session has
    ended. Sign in again."
  - Ended and expired sessions are deleted from storage within an hour.
- **R-5 — Protected admin area.**
  - The admin home shows "Signed in as <username>", a Sign out button, and a short note that
    editing features are coming.
  - Without a valid session:
    - every admin page goes to the sign-in page and shows no admin content;
    - every admin API request is refused (401).
  - A state-changing admin request without a valid CSRF token is refused (403), even with a valid
    session. This includes sign-in and sign-out.
- **R-6 — Sign-out.**
  - Sign out ends the session on the server at once.
  - It then shows the sign-in page with "You have signed out."
  - The browser's back button does not show admin content: admin pages are never stored by the
    browser or a proxy.
- **R-7 — Kept out of sight.**
  - Admin pages and the admin API send `X-Robots-Tag: noindex`.
  - The public site has no link to the admin area.
  - Errors from the admin API follow `docs/conventions.md` (Problem Details, no internals).
- **R-9 — Sign-in log.** Each sign-in success, failure and block is logged with its time, client
  address and outcome. The password is never logged; the username only on a success.
- **R-8 — API unavailable.** When the API cannot be reached, the sign-in page says "Sign-in is
  temporarily unavailable. Try again later." and the admin home is not shown.

## User experience
- **Flow:**
  1. The owner types `/admin` into the address bar.
  2. Not signed in, they land on the sign-in page.
  3. They enter the username and password and choose Sign in.
  4. The admin home opens.
  5. They choose Sign out and land on the sign-in page with a confirmation.
- **States of the sign-in page:**
  - empty form;
  - a field missing (message on the field);
  - wrong credentials (generic message);
  - rate-limited (with the minutes left);
  - session ended (notice);
  - signed out (notice);
  - sign-in unavailable (API down).
- **States of the admin home:** signed in (name, Sign out, the note); no permission (not signed in
  → the sign-in page, never an empty or broken admin page).
- **Design reference:** none — the flow above is the design. The pages use the site's tokens and
  both themes (spec 0006), the site header without the public navigation, and one form pattern
  (`docs/design.md` (g) Forms).
- **Accessibility:**
  - WCAG 2.2 AA.
  - Labelled inputs with `autocomplete="username"` and `current-password`, so password managers
    work.
  - Messages are announced: errors are linked to their field, and a page-level message receives
    focus.
  - Keyboard-only sign-in and sign-out.
  - The form works without JavaScript (a plain form post).
  - No motion beyond what spec 0006 allows.

## Constraints & out of scope
- **Sensitive areas** (`docs/domain.md`):
  - Authentication & authorization;
  - Secrets (the admin's bootstrap credentials);
  - Database migrations (the admin account and the stored sessions).
- **Rules that hold:** `docs/security.md` AuthN/AuthZ (Argon2id, cookie flags, timeouts, CSRF, rate
  limit, default deny on `/api/admin/**`, enforced in the API) and `docs/architecture.md`
  (`auth` module; `apps/web` never touches the database).
- **Split:** the 0006 split's admin work becomes three specs. 0007 is password sign-in, stored
  sessions, rate limit and the admin home. 0008 is two-factor (TOTP) sign-in: required enrolment on
  the first sign-in, 10 one-time recovery codes stored hashed, and a server-side reset flag; it
  ships before any editing feature. 0009 is editing the home-page text in the admin panel. Order
  kept as written — owner, 2026-12-20. Backlog B-1 (TOTP) moves to spec 0008, and B-12's "spec
  0008" now reads 0009.
- **Out of scope:**
  - two-factor sign-in (spec 0008);
  - any content editing (spec 0009);
  - a password change or reset screen (the password is rotated through configuration, R-1);
  - a public link to `/admin`;
  - "remember me" or any session longer than 8 hours;
  - more than one admin, or roles;
  - account lockout;
  - visitor accounts.

## Acceptance criteria
- [ ] AC-1 — On a start with no admin stored, the configured username and password create the admin: sign-in works with them, and the stored password is an Argon2id hash, never the plain text. With either setting missing and no admin stored, or a configured password shorter than 16 characters, the API does not start and the log names the missing setting or the rule without any value.
- [ ] AC-2 — When the configured password or username changes, the next start replaces the stored one: the old credentials stop working, the new ones work, and sessions from before the restart are no longer valid.
- [ ] AC-3 — Correct credentials open the admin home with "Signed in as <username>" and a Sign out button. The session cookie is `HttpOnly`, `Secure` and `SameSite=Strict`, and the session identifier differs from any issued before sign-in.
- [ ] AC-4 — An unknown username and a wrong password get the same message and the same status. The unknown-username path still runs a password hash check, so the two take comparable time (measured as no systematic gap over repeated attempts). An empty username or password, a username over 64 characters or a password over 128 characters is refused on its field without a credential check or hashing. A sign-in request carrying a "return to" address still lands on the admin home.
- [ ] AC-5 — The 6th failed attempt from one IP within 15 minutes, and every attempt after it until the window passes, gets "Too many attempts" with the minutes left (429 with `Retry-After`), even with correct credentials. Another IP can still sign in, and a success clears the count. A client-sent forwarding header does not change which address is counted.
- [ ] AC-6 — Without a valid session, every admin page goes to the sign-in page with no admin content in the response, and every `/api/admin/**` request gets 401. A state-changing admin request without a valid CSRF token gets 403, even with a valid session, and that includes sign-in and sign-out.
- [ ] AC-7 — A session ends after 30 minutes idle and after 8 hours absolute: the next admin page goes to the sign-in page with "Your session has ended. Sign in again." A session that is still valid survives an API restart. Ended and expired sessions are gone from storage within an hour.
- [ ] AC-8 — Sign out ends the session on the server: the old cookie is refused afterwards. The sign-in page shows "You have signed out." Admin pages carry headers that stop browser and proxy caching (`Cache-Control: no-store`).
- [ ] AC-9 — Admin pages and `/api/admin/**` responses send `X-Robots-Tag: noindex`. No public page links to `/admin`. Admin API errors are Problem Details with no stack trace or internals.
- [ ] AC-10 — With the API unreachable, the sign-in page shows "Sign-in is temporarily unavailable. Try again later." and `/admin` does not show the admin home.
- [ ] AC-11 — The sign-in page and the admin home pass the axe scan, the skip-link test and keyboard-only sign-in and sign-out, in both themes. Inputs carry their `autocomplete` values, field errors are linked to their inputs, the page-level message takes focus, and the form signs in with JavaScript off.
- [ ] AC-12 — A visitor who is already signed in and opens the sign-in page goes to the admin home.
- [ ] AC-13 — Each sign-in success, failure and block writes one log line with time, client address and outcome; no log line holds the password, and a failure's line holds no username.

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
