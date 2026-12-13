#!/usr/bin/env bash
# Try recipe import from the command line, as a regular (verified) Larder Lists user.
#
#   LARDER_EMAIL=you@example.com ./test-import.sh recipes.pdf
#   LARDER_EMAIL=you@example.com ./test-import.sh recipe.txt
#
# Prints the shopping list the server got back. Each run makes one paid call to Anthropic's API.
# Needs curl, jq and base64. Set PB_URL if the server isn't at http://127.0.0.1:18090.

set -uo pipefail
PB_URL="${PB_URL:-http://127.0.0.1:18090}"
: "${LARDER_EMAIL:?Set LARDER_EMAIL to your Larder Lists account email (not the superuser)}"
[[ $# -eq 1 && -f "$1" ]] || { echo "Usage: $0 FILE.pdf|FILE.txt"; exit 2; }
read -rsp "Password for $LARDER_EMAIL: " PASSWORD; echo

auth=$(curl -s -X POST "$PB_URL/api/collections/users/auth-with-password" -H "Content-Type: application/json" \
    --data "$(jq -n --arg i "$LARDER_EMAIL" --arg p "$PASSWORD" '{identity:$i,password:$p}')")
TOKEN=$(echo "$auth" | jq -r '.token // empty')
[[ -n "$TOKEN" ]] || { echo "Sign-in failed: $(echo "$auth" | jq -r '.message // .')"; exit 1; }

echo "Server says recipe import is on: $(curl -s "$PB_URL/api/larder/features" | jq -r .recipeImport)"

aisles=$(curl -s -G "$PB_URL/api/collections/categories/records" -H "Authorization: $TOKEN" \
    --data-urlencode "perPage=200" --data-urlencode "sort=sort_order" | jq '[.items[].name] | unique')

body=$(mktemp)
if [[ "$1" == *.pdf || "$1" == *.PDF ]]; then
    jq -n --rawfile pdf <(base64 -w0 "$1") --argjson a "$aisles" '{pdf:$pdf, aisles:$a}' > "$body"
else
    jq -n --rawfile t "$1" --argjson a "$aisles" '{text:$t, aisles:$a}' > "$body"
fi

echo "Asking Claude to read $1 (this can take up to a minute)..."
reply=$(curl -s -X POST "$PB_URL/api/larder/import-recipe" -H "Authorization: $TOKEN" \
    -H "Content-Type: application/json" --data @"$body" --max-time 240)
rm -f "$body"

if echo "$reply" | jq -e '.items' >/dev/null 2>&1; then
    echo "$reply" | jq -r '.items[] | "\(if .staple or .optional then "  ( )" else "  [x]" end) \(.emoji) \(.name)  \(.quantity)  [\(.aisle)]  for: \(.recipes | join(", "))\(if .note != "" then "  (\(.note))" else "" end)"'
    echo
    echo "$(echo "$reply" | jq '.items | length') items, read by $(echo "$reply" | jq -r .model). ( ) = starts unticked (staple or optional)."
else
    echo "Import failed: $(echo "$reply" | jq -r '.message // .' 2>/dev/null || echo "$reply")"
    exit 1
fi
