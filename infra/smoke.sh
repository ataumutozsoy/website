#!/bin/sh
# Stack smoke test (spec 0001): the real stack, started and stopped inside this one step.
# The status checks read /status since spec 0006 (R-6, AC-10); the home page no longer calls the API.
#   AC-1  GET /status → 200, server-rendered, one h1, live status (API version, database up, schema)
#   AC-11 the API publishes no port; the public entry point serves no health details
#   AC-2  database stopped → GET /status still renders, status shows database down; also on the
#         API's first request after a restart (cold start, review round 2, L-1)
#   AC-3  API stopped → GET /status → 503 "temporarily unavailable", no internals; GET / → 200
#         with the hero and no status line (spec 0006, AC-10)
#   AC-5  the generated database password appears in no log line of any service (since spec 0007
#         also both admin passwords, in the logs of every api container the run used)
#   0007  admin sign-in on the real stack (spec 0007): AC-1 the API starts with per-run admin
#         credentials; AC-6 /admin without a cookie; AC-3 sign in, strict cookies, "Signed in as";
#         AC-7 a session survives an API restart; AC-8 sign out, old cookie refused; AC-2 a new
#         password on a recreated api; AC-10 sign-in with the API stopped. All before the db stop
#         (plan check round 2, L-6).
#   AC-7  down -v leaves no container, network or volume of the project
# Resource hygiene: a fixed project name, `down -v` on every exit path, the exit code kept.
set -u
cd "$(dirname "$0")/.."

PROJECT=website-smoke
# Its own port, so check passes while the local stack runs on 4321 (spec 0013, CB-3). Exported as well,
# because compose lets a WEB_PORT in the shell override the env file.
WEB_PORT=14321
export WEB_PORT
URL=http://127.0.0.1:$WEB_PORT/
STATUS_URL=${URL}status
tmp=$(mktemp -d)
env_file="$tmp/smoke.env"
# Throwaway credentials, generated per run — never the developer's .env.
rand() { od -An -N8 -tx1 /dev/urandom | tr -d ' \n'; }
password="smoke-$(rand)"
admin_user="smoke-admin-$(rand)"
admin_pw="smoke-admin-pw-$(rand)"
admin_pw2="smoke-admin-pw2-$(rand)"
write_env() { # $1: the admin password
  printf 'DB_NAME=website\nDB_USER=website\nDB_PASSWORD=%s\nADMIN_USERNAME=%s\nADMIN_PASSWORD=%s\nWEB_PORT=%s\n' \
    "$password" "$admin_user" "$1" "$WEB_PORT" >"$env_file"
}
write_env "$admin_pw"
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
started() { compose logs --no-color api 2>/dev/null | grep -c 'Started WebsiteApplication'; }

# The admin pages, as a browser without JavaScript uses them (spec 0007). The host is localhost,
# which browsers and curl treat as secure, so the Secure cookies are kept (plan, Risks). Cookies
# are tracked by hand from each Set-Cookie: SESSION and XSRF-TOKEN, nothing else.
ADMIN=http://localhost:$WEB_PORT
session=
xsrf=
jar() {
  j=
  [ -n "$session" ] && j="SESSION=$session"
  [ -n "$xsrf" ] && j="${j:+$j; }XSRF-TOKEN=$xsrf"
  printf '%s' "$j"
}
cookie_in() { sed -n "s/^[Ss]et-[Cc]ookie: $1=\([^;]*\).*/\1/p" "$tmp/h" | tail -1 | tr -d '\r'; }
absorb() {
  grep -qi '^set-cookie: SESSION=' "$tmp/h" && session=$(cookie_in SESSION)
  grep -qi '^set-cookie: XSRF-TOKEN=' "$tmp/h" && xsrf=$(cookie_in XSRF-TOKEN)
  return 0
}
location() { sed -n 's/^[Ll]ocation: //p' "$tmp/h" | tr -d '\r'; }
form_token() { sed -n 's/.*name="_csrf" value="\([^"]*\)".*/\1/p' "$tmp/b" | head -1; }
# call METHOD PATH [curl args…]: sets $code, leaves the body in $tmp/b and headers in $tmp/h.
call() {
  method=$1 path=$2
  shift 2
  c=$(jar)
  set -- -s -o "$tmp/b" -D "$tmp/h" -w '%{http_code}' --max-time 10 \
    --resolve localhost:$WEB_PORT:127.0.0.1 -X "$method" "$@"
  [ -n "$c" ] && set -- "$@" -H "Cookie: $c"
  [ "$method" = POST ] && set -- "$@" -H "Origin: $ADMIN"
  code=$(curl "$@" "$ADMIN$path" 2>/dev/null) || code=000
  absorb
}
sign_in() { # $1 username, $2 password
  call GET /admin/login
  token=$(form_token)
  call POST /admin/login --data-urlencode "username=$1" --data-urlencode "password=$2" \
    --data-urlencode "_csrf=$token"
}
wait_for_api() { # $1: the Started count before the restart
  i=0
  until [ "$(started)" -gt "$1" ]; do
    i=$((i + 1)); [ "$i" -le 90 ] || fail "$2: API did not start again"
    sleep 2
  done
}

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

# --- 0007 AC-1: the API started (the status page above) with this run's admin credentials
compose logs --no-color api >"$tmp/api.log" 2>&1
grep -q 'Admin account created from configuration' "$tmp/api.log" \
  || fail "0007 AC-1 the API did not create the admin from configuration"
ok "0007 AC-1 the API started and created the admin from the per-run credentials"

# --- 0007 AC-6, AC-9: no session, no admin content
call GET /admin
[ "$code" = 303 ] && [ "$(location)" = /admin/login ] || fail "0007 AC-6 /admin without a cookie answered $code $(location)"
! grep -q 'Signed in as' "$tmp/b" || fail "0007 AC-6 /admin without a cookie showed admin content"
grep -qi '^x-robots-tag: noindex' "$tmp/h" || fail "0007 AC-9 /admin sent no X-Robots-Tag"
grep -qi '^cache-control: no-store' "$tmp/h" || fail "0007 AC-8 /admin sent no Cache-Control: no-store"
ok "0007 AC-6 /admin without a cookie goes to sign-in, noindex and no-store"

# --- 0007 AC-3: sign in
sign_in "$admin_user" "$admin_pw"
[ "$code" = 303 ] && [ "$(location)" = /admin ] || fail "0007 AC-3 sign-in answered $code $(location)"
line=$(grep -i '^set-cookie: SESSION=' "$tmp/h" | tail -1)
for flag in HttpOnly Secure 'SameSite=Strict'; do
  printf '%s' "$line" | grep -qi "$flag" || fail "0007 AC-3 the session cookie lacks $flag"
done
call GET /admin
[ "$code" = 200 ] && grep -q "Signed in as $admin_user" "$tmp/b" || fail "0007 AC-3 /admin answered $code without 'Signed in as'"
grep -q 'Sign out' "$tmp/b" || fail "0007 AC-3 /admin has no Sign out button"
ok "0007 AC-3 sign-in opens the admin home; the session cookie is HttpOnly, Secure, SameSite=Strict"

# --- 0007 AC-7: a valid session survives an API restart
before=$(started)
compose restart api >/dev/null 2>&1 || fail "0007 AC-7 API did not restart"
wait_for_api "$before" "0007 AC-7"
i=0
until call GET /admin && [ "$code" = 200 ]; do
  [ "$code" = 303 ] && [ "$(location)" = '/admin/login?ended' ] && fail "0007 AC-7 the session ended with the restart"
  i=$((i + 1)); [ "$i" -le 30 ] || fail "0007 AC-7 /admin never came back (last: $code $(location))"
  sleep 2
done
grep -q "Signed in as $admin_user" "$tmp/b" || fail "0007 AC-7 /admin after the restart is not the admin home"
ok "0007 AC-7 the session survives an API restart"

# --- 0007 AC-8: sign out ends the session on the server
old_session=$session
token=$(form_token)
call POST /admin/logout --data-urlencode "_csrf=$token"
[ "$code" = 303 ] && [ "$(location)" = '/admin/login?signed-out' ] || fail "0007 AC-8 sign-out answered $code $(location)"
call GET '/admin/login?signed-out'
grep -q 'You have signed out.' "$tmp/b" || fail "0007 AC-8 no 'You have signed out.'"
session=$old_session
call GET /admin
[ "$code" = 303 ] && [ "$(location)" = '/admin/login?ended' ] || fail "0007 AC-8 the old cookie still answered $code $(location)"
session=
ok "0007 AC-8 sign-out ends the session; the old cookie is refused"

# --- 0007 AC-2: a new password, on a recreated api, replaces the old one and ends every session.
# The recreate drops the old container's logs, so they are kept for AC-5 first (round 2, L-6).
sign_in "$admin_user" "$admin_pw"
[ "$code" = 303 ] || fail "0007 AC-2 sign-in before the rotation answered $code"
pre_rotation=$session
compose logs --no-color >"$tmp/logs-before" 2>&1 || fail "0007 AC-2 could not keep the logs"
write_env "$admin_pw2"
compose up -d --wait api >/dev/null 2>&1 || fail "0007 AC-2 the api was not recreated"
i=0
until call GET /admin/login && [ "$code" = 200 ] && [ -n "$(form_token)" ]; do
  i=$((i + 1)); [ "$i" -le 90 ] || fail "0007 AC-2 sign-in never came back (last: $code)"
  sleep 2
done
session=
sign_in "$admin_user" "$admin_pw"
[ "$code" = 401 ] && grep -q 'Username or password is incorrect.' "$tmp/b" || fail "0007 AC-2 the old password answered $code"
sign_in "$admin_user" "$admin_pw2"
[ "$code" = 303 ] && [ "$(location)" = /admin ] || fail "0007 AC-2 the new password answered $code"
signed_in=$session
session=$pre_rotation
call GET /admin
[ "$code" = 303 ] && [ "$(location)" = '/admin/login?ended' ] || fail "0007 AC-2 a session from before the rotation answered $code $(location)"
session=$signed_in
ok "0007 AC-2 the new password works, the old one does not, earlier sessions ended"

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
# Spec 0007 AC-10: sign-in says it is unavailable, and the admin home is not shown.
call GET /admin/login
[ "$code" = 503 ] && grep -q 'Sign-in is temporarily unavailable. Try again later.' "$tmp/b" \
  || fail "0007 AC-10 /admin/login with the API stopped answered $code"
call GET /admin
[ "$code" = 303 ] && ! grep -q 'Signed in as' "$tmp/b" || fail "0007 AC-10 /admin with the API stopped answered $code"
ok "0007 AC-10 API stopped → sign-in unavailable, no admin home"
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
# Counted from a baseline: spec 0007's checks restarted and recreated the api (round 2, L-6).
before=$(started)
compose start api >/dev/null 2>&1 || fail "AC-2 cold: API did not restart"
wait_for_api "$before" "AC-2 cold"
sleep 2 # let the ready-time schema read finish
compose stop db >/dev/null 2>&1
cold=$(curl -s -o "$tmp/body" -w '%{http_code} %{time_total}' --max-time 10 "$STATUS_URL" 2>/dev/null)
[ "${cold%% *}" = 200 ] && grep -q 'database down' "$tmp/body" \
  || fail "AC-2 cold: first request after an API restart with the database down answered ${cold%% *}"
ok "AC-2 cold start: first request with the database down renders database down (${cold#* } s)"

# --- AC-5 (review round 1, L-1): every log line the stack wrote, all services
compose logs --no-color >"$tmp/logs" 2>"$tmp/logs.err" || fail "AC-5 could not read the stack's logs"
cat "$tmp/logs-before" >>"$tmp/logs" # the api container that spec 0007's AC-2 replaced
grep -q 'Started WebsiteApplication' "$tmp/logs" || fail "AC-5 the API's logs are missing from what was checked"
grep -q 'database system is ready' "$tmp/logs" || fail "AC-5 the database's logs are missing from what was checked"
grep -q 'Admin credentials changed from configuration' "$tmp/logs" || fail "AC-5 the replaced api's logs are missing"
! grep -qF "$password" "$tmp/logs" || fail "AC-5 the database password appears in the stack's logs"
! grep -qF "$admin_pw" "$tmp/logs" || fail "AC-5 the first admin password appears in the stack's logs"
! grep -qF "$admin_pw2" "$tmp/logs" || fail "AC-5 the second admin password appears in the stack's logs"
grep -q 'Sign-in success' "$tmp/logs" && grep -q 'Sign-in failure' "$tmp/logs" \
  || fail "0007 AC-13 the sign-in log lines are missing"
! grep 'Sign-in failure' "$tmp/logs" | grep -qF "$admin_user" || fail "0007 AC-13 a failure's line holds the username"
ok "AC-5 neither the database password nor an admin password appears in any service's log"

# --- AC-7
compose down -v --remove-orphans >/dev/null 2>&1 || fail "AC-7 down failed"
left=$( (docker ps -aq --filter "label=com.docker.compose.project=$PROJECT"
  docker network ls -q --filter "label=com.docker.compose.project=$PROJECT"
  docker volume ls -q --filter "label=com.docker.compose.project=$PROJECT") | wc -l | tr -d ' ')
[ "$left" = 0 ] || fail "AC-7 $left container/network/volume left behind"
ok "AC-7 down -v left nothing behind"
echo "smoke: all checks passed"
