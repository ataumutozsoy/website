# Spec 0015 — Sign-in hardening from the backlog (mini)

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0015-plan.md`
- Self-critique: done
- Sensitive area: Authentication & authorization (`docs/domain.md`, sensitive area 4)
- Source: backlog B-15, B-16, B-17, B-18, B-19 (`specs/backlog.md`)
- Design: none — no user interface change (the existing "Your session has ended" message is reused)
- Supersedes: none (spec 0007's criteria stay true; this tightens how they are met)

## Intent
Spec 0007 shipped the admin sign-in with five small gaps deferred: a stored session that can no
longer be read after an upgrade shows an error instead of asking the admin to sign in again; the
failed-sign-in memory never forgets an address that stopped trying; the password hash is a little
below OWASP's memory minimum; and two guarantees (signing in after a username change, the error
filter's position) are true today but no test would notice if they broke. This closes them before
the admin panel grows.

## Changed behavior
- [ ] CB-1 — A stored session whose sign-in data can no longer be read (for example written by an
  older version) counts as no session: the request gets the same 401 Problem as an ended session,
  so the admin sees "Your session has ended. Sign in again."; the unreadable session is removed,
  and no stack trace or session content reaches the response or the log.
- [ ] CB-2 — The sign-in rate limit forgets an address once it has no failure inside the window
  and no attempt in flight, without waiting for that address to try again: a periodic sweep
  (at least once per window) removes it, so the memory no longer grows with every address that
  failed once.
- [ ] CB-3 — New password hashes use Argon2id with at least 19 MiB of memory, 2 iterations and 1
  lane (OWASP's minimum); the dummy hash checked for an unknown username uses the same
  parameters, so both still cost the same time.

## Preserved behavior
- [ ] PB-1 — A password hash stored with the old parameters still signs in; it is replaced only
  when the password is rotated (spec 0007's rotation), not on sign-in.
- [ ] PB-2 — After a username rotation the old username is refused with the usual "wrong
  credentials" Problem and the new one signs in (B-18: now proven by a sign-in, not only by the
  stored row).
- [ ] PB-3 — A failing session lookup or commit is still a Problem Details response (503 with the database down), never
  Tomcat's HTML page: the error filter runs outside the session filter, and a test now fails if
  that order changes (B-19).
- [ ] PB-4 — The rate limit itself is unchanged: the same number of failures per window blocks an
  address, a success clears it, parallel attempts cannot slip past it, and the retry-after value
  is the same.
- [ ] PB-5 — A readable session works exactly as before (sign-in, current-session check, sign-out,
  idle and absolute timeouts, CSRF), and no password, hash or session content appears in any log
  line.

## Out of scope
TOTP or any second factor (B-1); the client-address model behind a proxy (deploy spec, B-14);
re-hashing on sign-in; ending every session on deploy; any web or UI change. The
`requestRejectedHandler()` javadoc is corrected (comment only, B-19), with no behavior change.

## Definition of Done
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Criterion ↔ evidence table complete for CB-* **and** PB-*
- [ ] Spec moved to `specs/done/` (immutable there)
