# Spec 0014 — Database health check with its own timeout (mini)

- Status: In progress
- Mode: lite
- Plan: `specs/plans/0014-plan.md`
- Self-critique: done
- Sensitive area: none
- Source: backlog B-7 (`specs/backlog.md`)
- Design: none — no user interface
- Supersedes: none (spec 0001's AC-2 stays true; this changes how it is met)

## Intent
To make the status page answer fast while the database is down (spec 0001, AC-2), the whole
connection pool was given very short timeouts (500 ms to get a connection, 250 ms to validate one).
That is right for the health check but wrong for real work: under load, the admin panel and the
coming blog would fail requests after half a second instead of waiting for a free connection. The
health check should bound itself, and the pool should go back to normal timeouts.

## Changed behavior
- [ ] CB-1 — The database health check uses its own short-lived connection with a bound of about
  one second, not a connection from the pool: with the database unreachable it reports "down"
  within the web's budget (1.5 s in the test), and with every pool connection in use it still
  answers within that budget.
- [ ] CB-2 — The connection pool uses its normal timeouts again (Hikari defaults: 30 s to get a
  connection, 5 s to validate one), so application requests wait for a free connection instead of
  failing after 500 ms.

## Preserved behavior
- [ ] PB-1 — The health report is unchanged: status UP/DOWN, the "db" component UP/DOWN, the API
  version and the schema version; HTTP 200 when up, 503 when down.
- [ ] PB-2 — The first health call after the database goes down still answers within the 1.5 s budget
  and still carries the schema version read at startup.
- [ ] PB-3 — No database password appears in any log line, also when the health check fails.
- [ ] PB-4 — The stack smoke test still shows "database down" on /status while the database is
  stopped, including on the API's first request after a restart.

## Out of scope
Other pool settings (size, lifetimes), the schema-version read (already cached at startup), any
change to the web side's 2 s timeout, and the deploy spec's concerns (B-6, B-14).

## Definition of Done
- [ ] `scripts/check` green
- [ ] Independent review done; real findings fixed, noise rejected with written rationale, deferred ones in `specs/backlog.md`
- [ ] Criterion ↔ evidence table complete for CB-* **and** PB-*
- [ ] Spec moved to `specs/done/` (immutable there)
