#!/usr/bin/env bash
# Runs the CRM's two-step image upload against the local API, signed in as the dev editor:
#   1. POST /products/{id}/image/uploads   -> a short-lived upload URL (Azurite)
#   2. PUT the file straight to that URL    (the browser's step; the API never sees the bytes)
#   3. PUT /products/{id}/image             -> the API checks, processes and publishes it
# Prints the published image's URL, which opens in a browser (the public container is anonymous).
#
# Usage: scripts/upload-image.sh <product-id> <file> [alt text]
#        scripts/upload-image.sh              (lists product ids)
# Needs the API running with the dev profile (make up, make run), curl and jq.
set -euo pipefail

API="${API_URL:-http://localhost:8080}"
EMAIL="${DEV_EMAIL:-editor@deli.dev}"
PASSWORD="${DEV_PASSWORD:-Dev-password-123!}"
PRODUCT="${1:-}"
FILE="${2:-}"
ALT="${3:-}"

JAR="$(mktemp)"
trap 'rm -f "$JAR"' EXIT

# the XSRF-TOKEN cookie's current value (it can change after sign-in)
csrf() { awk '$6 == "XSRF-TOKEN" { print $7 }' "$JAR" | tail -n 1; }

# api METHOD PATH [JSON]: prints the body; exits with the problem detail on an error status
api() {
  local method="$1" path="$2" body="${3:-}" response status
  local args=(-s -w '\n%{http_code}' -c "$JAR" -b "$JAR" -X "$method" "$API$path")
  if [[ "$method" != "GET" ]]; then
    args+=(-H "X-XSRF-TOKEN: $(csrf)")
  fi
  if [[ -n "$body" ]]; then
    args+=(-H "Content-Type: application/json" -d "$body")
  fi
  response="$(curl "${args[@]}")" || { echo "Can't reach the API at $API. Is it running (make run)?" >&2; exit 1; }
  status="${response##*$'\n'}"
  response="${response%$'\n'*}"
  if (( status >= 400 )); then
    echo "$method $path failed ($status):" >&2
    echo "$response" | jq . >&2 2>/dev/null || echo "$response" >&2
    exit 1
  fi
  printf '%s' "$response"
}

api GET /auth/csrf >/dev/null
api POST /auth/login "$(jq -n --arg e "$EMAIL" --arg p "$PASSWORD" '{email: $e, password: $p}')" >/dev/null

if [[ -z "$PRODUCT" || -z "$FILE" ]]; then
  echo "Usage: make upload-image PRODUCT=<id> FILE=<path> [ALT=\"alt text\"]" >&2
  echo >&2
  echo "Products:" >&2
  api GET /products | jq -r '.[] | "  \(.id)  \(.name)\(if .image then "  (has an image)" else "" end)"' >&2
  exit 1
fi
[[ -f "$FILE" ]] || { echo "No such file: $FILE" >&2; exit 1; }

TYPE="$(file --mime-type -b "$FILE")"
SIZE="$(wc -c < "$FILE" | tr -d ' ')"
echo "Uploading $FILE ($TYPE, $SIZE bytes) to product $PRODUCT"

TICKET="$(api POST "/products/$PRODUCT/image/uploads" \
  "$(jq -n --arg t "$TYPE" --argjson s "$SIZE" '{contentType: $t, sizeBytes: $s}')")"
UPLOAD_URL="$(jq -r .uploadUrl <<< "$TICKET")"
UPLOAD_ID="$(jq -r .uploadId <<< "$TICKET")"

HEADERS=()
while IFS= read -r header; do
  HEADERS+=(-H "$header")
done < <(jq -r '.headers | to_entries[] | "\(.key): \(.value)"' <<< "$TICKET")

STATUS="$(curl -s -o /dev/null -w '%{http_code}' -X PUT -T "$FILE" "${HEADERS[@]}" "$UPLOAD_URL")"
if [[ "$STATUS" != "201" ]]; then
  echo "Upload to Blob Storage failed ($STATUS)" >&2
  exit 1
fi

PRODUCT_JSON="$(api PUT "/products/$PRODUCT/image" \
  "$(jq -n --arg id "$UPLOAD_ID" --arg alt "$ALT" '{uploadId: $id, altText: (if $alt == "" then null else $alt end)}')")"
echo "Published: $(jq -r .image.url <<< "$PRODUCT_JSON")"
echo "Alt text:  $(jq -r '.image.altText // "(none: the storefront uses the product name)"' <<< "$PRODUCT_JSON")"
