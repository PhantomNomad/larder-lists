#!/usr/bin/env bash
# Fetch store fliers now and show what came in, as the PocketBase superuser.
#
#   PB_ADMIN_EMAIL=you@example.com ./flyers.sh           fetch now and print a summary
#   PB_ADMIN_EMAIL=you@example.com ./flyers.sh bacon     ...then show the deals matching "bacon"
#
# Needs fliers turned on in server/.env (see server/README.md) and the container recreated.
# Shows each postal code fetched (the default and households' own), and the other stores with
# fliers in each, to help choose stores.
# Needs curl and jq. Set PB_URL if the server isn't at http://127.0.0.1:18090.

set -uo pipefail
PB_URL="${PB_URL:-http://127.0.0.1:18090}"
: "${PB_ADMIN_EMAIL:?Set PB_ADMIN_EMAIL to the superuser email}"
read -rsp "Superuser password: " PASSWORD; echo

auth=$(curl -s -X POST "$PB_URL/api/collections/_superusers/auth-with-password" -H "Content-Type: application/json" \
    --data "$(jq -n --arg i "$PB_ADMIN_EMAIL" --arg p "$PASSWORD" '{identity:$i,password:$p}')")
TOKEN=$(echo "$auth" | jq -r '.token // empty')
[[ -n "$TOKEN" ]] || { echo "Sign-in failed: $(echo "$auth" | jq -r '.message // .')"; exit 1; }

echo "Fetching fliers (this takes a few seconds per store)..."
reply=$(curl -s -X POST "$PB_URL/api/larder/flyers/refresh" -H "Authorization: $TOKEN" --max-time 300)
if ! echo "$reply" | jq -e '.on' >/dev/null 2>&1; then
    echo "Failed: $(echo "$reply" | jq -r '.message // .')"
    exit 1
fi
if [[ "$(echo "$reply" | jq -r .on)" != true ]]; then
    echo "$(echo "$reply" | jq -r .message)"
    exit 1
fi

echo "$reply" | jq -r '
    (.areas[] |
        if .error then "Postal code \(.postalCode): failed: \(.error)"
        else
            "Postal code \(.postalCode): \(.deals) deals\(if .unchanged then " (same as last time, so phones skip the download)" else "" end)",
            (.stores | to_entries[] | "  \(.key): \(.value)"),
            "  Other stores with fliers here (not fetched): \(if (.otherStores | length) == 0 then "none" else (.otherStores | join(", ")) end)",
            (if ((.failed // []) | length) > 0 then "  Couldn'"'"'t read:", (.failed[] | "    \(.)") else empty end)
        end, ""),
    (if (.skippedAreas | length) > 0 then "Not fetched (over the limit of \(.maxAreas) postal codes; raise LARDER_FLYERS_MAX_AREAS): \(.skippedAreas | join(", "))" else empty end)'

if [[ $# -ge 1 ]]; then
    echo
    echo "Deals matching \"$1\":"
    curl -s -G "$PB_URL/api/collections/deals/records" -H "Authorization: $TOKEN" \
        --data-urlencode "perPage=100" --data-urlencode "filter=name ~ '$(echo "$1" | sed "s/'//g")'" \
        --data-urlencode "sort=merchant,name" |
        jq -r '.items[] | "  \(.postal_code) \(.merchant): \(.name)  \(.price_text)  \(.sale_story)"'
fi
