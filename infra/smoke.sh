#!/bin/sh
# Stack smoke test (spec 0001): the real stack, started and stopped inside this one step.
# The status checks read /status since spec 0006 (R-6, AC-10); the home page no longer calls the API.
#   AC-1  GET /status → 200, server-rendered, one h1, live status (API version, database up, schema)
#   AC-11 the API publishes no port; the public entry point serves no health details
#   AC-2  database stopped → GET /status still renders, status shows database down; also on the
#         API's first request after a restart (cold start, review round 2, L-1)
#   AC-3  API stopped → GET /status → 503 "temporarily unavailable", no internals; GET / → 200
#         with the hero and no status line (spec 0006, AC-10)
#   AC-5  the generated database password appears in no log line of any service
#   AC-7  down -v leaves no container, network or volume of the project
# Resource hygiene: a fixed project name, `down -v` on every exit path, the exit code kept.
set -u
cd "$(dirname "$0")/.."

PROJECT=website-smoke
URL=http://127.0.0.1:4321/
STATUS_URL=${URL}status
tmp=$(mktemp -d)
env_file="$tmp/smoke.env"
# Throwaway credentials, generated per run — never the developer's .env.
password="smoke-$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')"
printf 'DB_NAME=website\nDB_USER=website\nDB_PASSWORD=%s\n' "$password" >"$env_file"
compose() { docker compose -p "$PROJECT" -f infra/docker-compose.yml --env-file "$env_file" "$@"; }

cleanup() {
  compose down -v --remove-orphans >/dev/null 2>&1
  rm -rf "$tmp"
}
trap 'cleanup' EXIT
trap 'exit 130' INT TERM

fail() { echo "smoke: FAIL — $*"; exit 1; }
ok() { echo "smoke: ok — $*"; }
page() { curl -s -o "$tmp/body" -w '%{http_code}' --max-time 10 "${1:-$STATUS_URL}" 2>/dev/null || echo 000; }

compose up -d --build --wait >"$tmp/up.log" 2>&1 || { tail -20 "$tmp/up.log"; fail "stack did not start"; }

# The API needs a few seconds after its container starts: poll until the status line is live.
i=0
until [ "$(page)" = 200 ] && grep -q 'database up' "$tmp/body"; do
  i=$((i + 1)); [ "$i" -le 90 ] || fail "status page never showed database up (last: $(page))"
  sleep 2
done

# --- AC-1
grep -q 'lang="en"' "$tmp/body" || fail "AC-1 no lang=en"
[ "$(grep -o '<h1' "$tmp/body" | wc -l | tr -d ' ')" = 1 ] || fail "AC-1 not exactly one h1"
grep -q 'Site status' "$tmp/body" || fail "AC-1 no status heading"
grep -q 'API 0.1.0' "$tmp/body" || fail "AC-1 no API version"
grep -q 'schema 2' "$tmp/body" || fail "AC-1 no schema version"
ok "AC-1 status page 200 with heading and live status"

# --- AC-11
published() { docker inspect -f '{{json .NetworkSettings.Ports}}' "$(compose ps -q "$1")" | grep -c HostPort; }
[ "$(published api)" = 0 ] || fail "AC-11 the API publishes a port"
[ "$(published db)" = 0 ] || fail "AC-11 the database publishes a port"
[ "$(published web)" != 0 ] || fail "AC-11 probe broken: the web publishes no port"
for path in actuator/health actuator api/actuator/health; do
  code=$(curl -s -o "$tmp/h" -w '%{http_code}' --max-time 10 "$URL$path")
  [ "$code" = 404 ] || fail "AC-11 $URL$path answered $code"
  ! grep -q 'schemaVersion' "$tmp/h" || fail "AC-11 $URL$path leaked health details"
done
ok "AC-11 no API/db port published; no health details at the public entry point"

# --- AC-2
compose stop db >/dev/null 2>&1
i=0
until [ "$(page)" = 200 ] && grep -q 'database down' "$tmp/body"; do
  i=$((i + 1)); [ "$i" -le 15 ] || fail "AC-2 status page did not show database down (last: $(page))"
  sleep 2
done
ok "AC-2 database stopped → page renders with database down"

# --- AC-3
compose stop api >/dev/null 2>&1
code=$(page)
[ "$code" = 503 ] || fail "AC-3 expected 503 with the API stopped, got $code"
grep -q 'temporarily unavailable' "$tmp/body" || fail "AC-3 no temporarily-unavailable page"
for internal in ECONNREFUSED ENOTFOUND 'api:8081' TypeError Exception; do
  ! grep -q "$internal" "$tmp/body" || fail "AC-3 page leaks '$internal'"
done
ok "AC-3 API stopped → 503 temporarily-unavailable page, no internals"
# Spec 0006 AC-10: the home page calls no API, so it still renders with the API stopped. Only
# stable hooks are checked, never the draft text.
code=$(page "$URL")
[ "$code" = 200 ] || fail "0006 AC-10 home page answered $code with the API stopped"
[ "$(grep -o '<h1' "$tmp/body" | wc -l | tr -d ' ')" = 1 ] || fail "0006 AC-10 home page: not exactly one h1"
grep -q 'data-testid="hero"' "$tmp/body" || fail "0006 AC-10 home page has no hero"
! grep -q 'data-testid="status-line"' "$tmp/body" || fail "0006 AC-10 home page still shows the status line"
ok "0006 AC-10 API stopped → home page still renders, with no status line"

# --- AC-2, cold start (review round 2, L-1): a freshly started API whose database dies before any
# request reaches it. One request, no retry: it must render "database down" within the web's 2 s.
compose up -d --wait db >/dev/null 2>&1 || fail "AC-2 cold: database did not restart"
compose start api >/dev/null 2>&1 || fail "AC-2 cold: API did not restart"
i=0
until [ "$(compose logs --no-color api 2>/dev/null | grep -c 'Started WebsiteApplication')" -ge 2 ]; do
  i=$((i + 1)); [ "$i" -le 90 ] || fail "AC-2 cold: API did not start again"
  sleep 2
done
sleep 2 # let the ready-time schema read finish
compose stop db >/dev/null 2>&1
cold=$(curl -s -o "$tmp/body" -w '%{http_code} %{time_total}' --max-time 10 "$STATUS_URL" 2>/dev/null)
[ "${cold%% *}" = 200 ] && grep -q 'database down' "$tmp/body" \
  || fail "AC-2 cold: first request after an API restart with the database down answered ${cold%% *}"
ok "AC-2 cold start: first request with the database down renders database down (${cold#* } s)"

# --- AC-5 (review round 1, L-1): every log line the stack wrote, all services
compose logs --no-color >"$tmp/logs" 2>"$tmp/logs.err" || fail "AC-5 could not read the stack's logs"
grep -q 'Started WebsiteApplication' "$tmp/logs" || fail "AC-5 the API's logs are missing from what was checked"
grep -q 'database system is ready' "$tmp/logs" || fail "AC-5 the database's logs are missing from what was checked"
! grep -qF "$password" "$tmp/logs" || fail "AC-5 the database password appears in the stack's logs"
ok "AC-5 the database password appears in no service's log"

# --- AC-7
compose down -v --remove-orphans >/dev/null 2>&1 || fail "AC-7 down failed"
left=$( (docker ps -aq --filter "label=com.docker.compose.project=$PROJECT"
  docker network ls -q --filter "label=com.docker.compose.project=$PROJECT"
  docker volume ls -q --filter "label=com.docker.compose.project=$PROJECT") | wc -l | tr -d ' ')
[ "$left" = 0 ] || fail "AC-7 $left container/network/volume left behind"
ok "AC-7 down -v left nothing behind"
echo "smoke: all checks passed"
