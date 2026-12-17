# Domain

> Decided at bootstrap (2026-12-17). The shared language between the owner, humans and agents.

## Ubiquitous language

| Term | Meaning | Notes / not to be confused with |
|---|---|---|
| **Project** | A portfolio entry: title, short description, technologies, links (repo/demo), `featured` flag, date | Not the ANEW "project" (this repository) |
| **Post** | A blog article: title, slug, summary, Markdown body, tags, `publishedAt`, draft state | |
| **Tag** | A label grouping posts | Not a git tag |
| **Draft** | A post (or project) not yet published; visible only in `/admin` | Not an ANEW spec `Status: Draft` |
| **Published** | Visible on the public site, RSS and sitemap; has a `publishedAt` | |
| **Slug** | Unique, lowercase, hyphenated URL name, e.g. `/blog/my-first-post` | |
| **Admin** | The site owner, the only user who can log in | Visitors are anonymous |
| **Admin panel** | The `/admin` UI in `apps/web` | |

## Business rules
- **BR-1:** Posts and projects are stored in PostgreSQL and edited through the admin panel. A post
  body is stored as raw Markdown and rendered to sanitized HTML on the server (Shiki for code).
  The schema is versioned with Flyway migrations only.
- **BR-2:** A draft never appears on the public site, in RSS, in the sitemap, or in any
  `/api/public/**` response — not even by direct slug URL (404).
- **BR-3:** A slug is unique per content type and matches `^[a-z0-9]+(-[a-z0-9]+)*$` (≤ 100 chars).
  Once content is published its slug does not change; if it must, a redirect from the old slug is added.
- **BR-4:** Posts are listed by `publishedAt`, newest first.

## Key domain invariants
- Draft content is never served publicly (BR-2).
- A published URL keeps working (BR-3).
- Only an authenticated admin can create, change, publish or delete content.

## Sensitive areas
1. **Personal data & privacy** — the owner's contact data, location, any visitor tracking/cookies if added.
2. **Secrets** — deploy credentials, database passwords, admin bootstrap credentials; never in the repo.
3. **Publication control** — the draft filter (BR-2); a leak is irreversible (search engines, RSS readers).
4. **Authentication & authorization** — admin login, sessions, CSRF, password hashing, login rate limit.
5. **Database migrations & backups** — a migration that changes live data cannot be undone; daily backups must work.

Any feature that collects visitor data (forms, comments, analytics) becomes sensitive automatically.
