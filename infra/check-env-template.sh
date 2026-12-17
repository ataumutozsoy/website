#!/bin/sh
# AC-6: the env template lists every required variable with a placeholder, and no real .env is tracked.
set -eu
cd "$(dirname "$0")/.."
fail=0
for var in DB_NAME DB_USER DB_PASSWORD; do
  grep -q "^$var=" .env.example || { echo "env-template: $var missing from .env.example"; fail=1; }
done
tracked=$(git ls-files -- '.env' '*/.env' '.env.*' '*/.env.*' | grep -v '\.env\.example$' || true)
[ -z "$tracked" ] || { echo "env-template: tracked env file(s): $tracked"; fail=1; }
[ "$fail" -eq 0 ] && echo "env-template: ok"
exit "$fail"
