# ataumutozsoy.com

Personal portfolio and blog — Astro SSR front end (`apps/web`), Spring Boot API (`apps/api`),
PostgreSQL, Docker Compose. Built with ANEW v2.3.2 — the rules are in [AGENTS.md](AGENTS.md).

## Run the stack locally

Needs Docker (on macOS e.g. Colima). Copy the env template once and set your own values:

```sh
cp .env.example .env
```

Start everything (web, API, database) — the site is then at http://127.0.0.1:4321/:

```sh
docker compose -f infra/docker-compose.yml --env-file .env up -d --build --wait
```

Set `WEB_PORT` in `.env` to serve it on another local port (default 4321).

Stop it and remove everything it created (containers, network, database volume):

```sh
docker compose -f infra/docker-compose.yml --env-file .env down -v --remove-orphans
```

## Verify

```sh
./scripts/check --fast   # quick: secrets, lint, types, component, unit + architecture tests
./scripts/check          # full: + API integration tests, build, stack smoke test, audit
```

Needs Node 24, pnpm, Java 25 (`JAVA_HOME`), gitleaks and Docker. On macOS with Colima,
Testcontainers also needs:

```sh
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```
