#!/bin/sh
# AC-6: the env template lists every required variable with a placeholder value (never a real
# one — review round 1, M-2), and no real .env file is tracked.
set -eu
cd "$(dirname "$0")/.."
fail=0
for var in DB_NAME DB_USER DB_PASSWORD ADMIN_USERNAME ADMIN_PASSWORD; do
  line=$(grep "^$var=" .env.example || true)
  [ -n "$line" ] || { echo "env-template: $var missing from .env.example"; fail=1; continue; }
  value=${line#*=}
  case "$value" in
    '' | change-me | website) ;;   # the placeholders the template may hold
    *) echo "env-template: $var in .env.example is not a placeholder (allowed: empty, change-me, website)"; fail=1 ;;
  esac
done
tracked=$(git ls-files -- '.env' '*/.env' '.env.*' '*/.env.*' | grep -v '\.env\.example$' || true)
[ -z "$tracked" ] || { echo "env-template: tracked env file(s): $tracked"; fail=1; }
[ "$fail" -eq 0 ] && echo "env-template: ok"
exit "$fail"
