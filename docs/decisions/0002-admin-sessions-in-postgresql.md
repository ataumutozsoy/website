# ADR 0002 — Admin sessions live in PostgreSQL through Spring Session JDBC

- Status: Accepted
- Date: 2026-12-21

## Context
Spec 0007 adds the site's one admin sign-in. Its session must survive an API restart or deploy
(R-4), end after 30 minutes idle and 8 hours absolute, and be removable all at once when the
admin's credentials rotate (R-1). The stack has one API instance, one PostgreSQL database and no
cache or key-value store (`docs/architecture.md`), and the owner wants no new service to run on
the VPS. The owner chose "in the database" at clarify (spec 0007, 2026-12-20).

## Decision
Sessions are stored server-side in PostgreSQL with Spring Session JDBC. Flyway owns its two
tables (`V2__auth.sql`, the library's PostgreSQL schema); Spring Session never creates them. The
browser holds only an opaque `SESSION` cookie (`HttpOnly`, `Secure`, `SameSite=Strict`). The idle
limit is Spring Session's own; the absolute limit is a filter in the API's security chain that
reads the sign-in time stored in the session. A scheduled cleanup deletes expired rows every
15 minutes, and a credential rotation deletes every row.

## Consequences
- Buys: restarts and deploys keep the admin signed in; no new service, backup or secret; ending
  every session is one `DELETE`; sessions are inspectable with SQL.
- Costs: every admin request reads (and on change writes) a session row; the security context is
  JDK-serialized into the row, so a Spring Security upgrade can break stored sessions (B-15); the
  session tables are outside JPA, so `ddl-auto: validate` does not check them (a migration test
  does); the rate-limit counts stay in memory and a restart clears them (R-3, accepted).

## Alternatives considered
- **Servlet container sessions (in memory).** Simplest, but every restart or deploy signs the
  admin out, against R-4.
- **Redis via Spring Session Data Redis.** Fast and common, but a new service to run, secure and
  back up for one user's sessions.
- **Signed, stateless tokens (JWT in a cookie).** No server state, but a token cannot be ended on
  the server before it expires, so sign-out (R-6) and rotation (R-1) would need a deny list,
  which is server state again.

## Revisit triggers
- More than one API instance, or a second kind of user with many sessions.
- A Spring Security upgrade that changes the serialized context (B-15).
- Session reads showing up in admin response times.
