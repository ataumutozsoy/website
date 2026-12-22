# Security

> Decided at bootstrap (2026-12-17). Baseline rules agents must honor in every plan and review.

## Secrets
- Secrets never enter the repo, specs, prompts, or chat. `.env` is gitignored; provide `.env.example`.
- Agents never print secret values, even when debugging.
- On the VPS, secrets live in a `.env` file with mode `600`, owned by the deploy user.
- The admin account is created and rotated from `ADMIN_USERNAME` / `ADMIN_PASSWORD` on every start;
  a change replaces the stored credentials and ends every session (spec 0007, R-1). No password
  in code or repo, and none in a log line.
- gitleaks scans the repo in `scripts/check` (and as a pre-commit hook).
- The repository is **public**: anything committed is published.

## Input & output
- Every admin input is validated on the server (Bean Validation); the client-side checks are convenience only.
- SQL only through JPA or parameterized queries; never string-concatenated SQL.
- Rendered Markdown HTML is sanitized (allow-list) or raw HTML is disabled.
- Errors follow `docs/conventions.md` (Problem Details; no stack traces, SQL or internals).
- HTTP headers (Caddy + Spring): `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`,
  `Referrer-Policy: strict-origin-when-cross-origin`, and a strict **Content-Security-Policy**:
  scripts only from the site's own origin, nonces for inline scripts, no third-party CDN.
- `/admin`, `/api/auth` and `/api/admin` send `X-Robots-Tag: noindex`; `/admin` pages also send
  `Cache-Control: no-store`.

## AuthN / AuthZ
- One admin user. Passwords hashed with **Argon2id**.
- Session cookie: `HttpOnly`, `Secure`, `SameSite=Strict`; idle timeout 30 min, absolute 8 h.
  Sessions are stored in PostgreSQL (ADR 0002); a sign-in always starts a new session id.
- Sign-in, the signed-in admin and sign-out are `/api/auth/session` (POST / GET / DELETE), with
  the CSRF token from `GET /api/auth/csrf`. The flow is browser → web (`/admin/**`, server-side)
  → api; the browser never calls the API itself (spec 0007).
- CSRF protection on for every state-changing request, sign-in and sign-out included. CSRF is
  checked before authorization: no token gives `403`, a token without a session `401`.
- Login rate limit: **5 failed attempts per 15 minutes per client address**, blocking the address
  only, never the account. The address is the web's socket peer, sent as `X-Client-Address`;
  the API trusts it only because the routing rule in `docs/architecture.md` keeps the API
  reachable from the web alone (B-14 for the reverse proxy).
- Each sign-in success, failure and block is logged with time, client address and outcome; the
  username only on a success, the password never.
- **Default deny:** everything under `/api/admin/**` requires an authenticated admin;
  `/api/public/**` is read-only and returns published content only (BR-2). Authorization is
  enforced in the API (Spring Security), never only in the web UI.
- TOTP two-factor login: spec 0008, before any editing feature ships.

## Dependencies
- A new library is added only with a reason in the spec or plan: actively maintained, license
  MIT / Apache-2.0 / BSD / ISC (anything else needs the owner's approval).
- Versions are pinned (pnpm lockfile, Gradle version catalog + wrapper); no CDN-loaded scripts.
- Dependabot opens weekly update PRs. `pnpm audit` and OWASP Dependency-Check run in the full
  profile; High/Critical findings fail the check.

## Server (VPS)
- SSH with keys only; root login and password auth disabled.
- `ufw`: only 22, 80, 443 open; `fail2ban` on; `unattended-upgrades` for security updates.
- PostgreSQL is reachable only on the internal Docker network.
- Backups: nightly `pg_dump`, encrypted with **age**; the last 3 kept on the server. The owner's
  Mac pulls them daily (`launchd` + `rsync` over SSH) and keeps 7 days. A restore is tested
  before the first production release.

## Review lens
Security is a mandatory dimension of every independent review (see `prompts/review.md`), not a
separate afterthought phase.
