#!/usr/bin/env bash
# Wipes every piece of local dev data, e.g. after the CRM's smoke tests (which leave a deactivated
# "Smoke Invitee" per run, and anything a failed run didn't clean up):
#   1. SQL Server: drops and recreates the dev database (the test database is left alone)
#   2. Azurite:    deletes its volume, so every blob goes (published images and pending uploads)
#   3. Mailpit:    deletes every message
# The next `make run` re-applies the migrations, recreates the storage containers and reseeds the
# users and the sample catalog (with images). Nothing in dev is precious, so there's no prompt.
#
# Usage: scripts/wipe-dev.sh   (or `make wipe-dev`). Run from backend/, with `make up` done.
# Needs DB_USERNAME, DB_PASSWORD and DB_NAME in the environment (the Makefile exports .env).
set -euo pipefail

cd "$(dirname "$0")/.."

: "${DB_USERNAME:?not set: run through make (it loads .env)}"
: "${DB_PASSWORD:?not set: run through make (it loads .env)}"
: "${DB_NAME:?not set: run through make (it loads .env)}"

API="${API_URL:-http://localhost:8080}"
MAILPIT="${MAILPIT_URL:-http://localhost:8025}"

if ! docker inspect -f '{{.State.Running}}' deli-mssql 2>/dev/null | grep -q true; then
  echo "SQL Server isn't running. Start the infra with 'make up' first." >&2
  exit 1
fi

# Checked before wiping: once the database is gone the app can't answer properly.
api_running=false
if curl -s -o /dev/null --max-time 2 "$API/auth/csrf"; then
  api_running=true
fi

echo "Dropping and recreating the dev database [$DB_NAME]..."
docker exec -e SQLCMDPASSWORD="$DB_PASSWORD" deli-mssql /opt/mssql-tools18/bin/sqlcmd \
  -S localhost -U "$DB_USERNAME" -C -b -Q \
  "IF DB_ID('$DB_NAME') IS NOT NULL BEGIN ALTER DATABASE [$DB_NAME] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$DB_NAME]; END; CREATE DATABASE [$DB_NAME];" \
  >/dev/null

echo "Deleting every blob in Azurite..."
# The volume's real name carries the compose project's prefix, so look it up by its labels.
project="$(docker inspect -f '{{ index .Config.Labels "com.docker.compose.project" }}' deli-azurite 2>/dev/null || true)"
docker compose rm --stop --force azurite >/dev/null 2>&1 || true
if [[ -n "$project" ]]; then
  volumes="$(docker volume ls -q --filter "label=com.docker.compose.project=$project" \
    --filter "label=com.docker.compose.volume=azurite_data")"
  if [[ -n "$volumes" ]]; then
    # shellcheck disable=SC2086 # one name per line
    docker volume rm $volumes >/dev/null
  fi
fi
docker compose up -d azurite >/dev/null 2>&1

echo "Deleting every email in Mailpit..."
if ! curl -s -o /dev/null --fail --max-time 5 -X DELETE "$MAILPIT/api/v1/messages"; then
  echo "  (Mailpit isn't reachable at $MAILPIT; skipped)"
fi

echo
echo "Dev data wiped."
if [[ "$api_running" == true ]]; then
  echo "The API is still running against the empty database: restart it to reseed ('make run' again,"
  echo "or 'docker compose restart backend' if it runs in Docker)."
  echo "With APP_SEED_CATALOG=false in backend/.env only the accounts come back: load a catalogue with tools/catalogue-import."
else
  echo "Starting the API ('make run' or 'docker compose up') re-applies the migrations and reseeds."
  echo "With APP_SEED_CATALOG=false in backend/.env only the accounts come back: load a catalogue with tools/catalogue-import."
fi
