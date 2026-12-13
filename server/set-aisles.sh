#!/usr/bin/env bash
# Reshape a household's aisles to match a layout file (see layouts/walmart.txt).
#
#   PB_ADMIN_EMAIL=you@example.com ./set-aisles.sh "Our Home" layouts/walmart.txt
#
# For each line of the layout, in order:
#   - an existing aisle with that name, or one of its "<- old names", is renamed, gets the emoji,
#     and is put in that position (items filed there stay put);
#   - otherwise a new aisle is added.
# Aisles not mentioned in the layout are kept, after the others. Nothing is deleted.
# Needs curl and jq. Set PB_URL if the server isn't at http://127.0.0.1:18090.

set -uo pipefail

PB_URL="${PB_URL:-http://127.0.0.1:18090}"
: "${PB_ADMIN_EMAIL:?Set PB_ADMIN_EMAIL to your PocketBase superuser email}"
[[ $# -eq 2 ]] || { echo "Usage: $0 \"HOUSEHOLD NAME\" LAYOUT_FILE"; exit 2; }
HOUSEHOLD_NAME=$1
LAYOUT=$2
[[ -f "$LAYOUT" ]] || { echo "No layout file at $LAYOUT"; exit 2; }
if [[ -z "${PB_ADMIN_PASSWORD:-}" ]]; then
    read -rsp "Superuser password: " PB_ADMIN_PASSWORD
    echo
fi
for tool in curl jq; do
    command -v "$tool" >/dev/null || { echo "Please install $tool first."; exit 2; }
done

auth=$(curl -s -X POST "$PB_URL/api/collections/_superusers/auth-with-password" \
    -H "Content-Type: application/json" \
    --data "$(jq -n --arg i "$PB_ADMIN_EMAIL" --arg p "$PB_ADMIN_PASSWORD" '{identity:$i,password:$p}')")
TOKEN=$(echo "$auth" | jq -r '.token // empty')
[[ -n "$TOKEN" ]] || { echo "Superuser sign-in failed: $(echo "$auth" | jq -r '.message // .')"; exit 1; }

get() { curl -s -G "$PB_URL/api/collections/$1/records" -H "Authorization: $TOKEN" --data-urlencode "filter=$2" --data-urlencode "perPage=500"; }
send() { # send METHOD PATH JSON -> prints HTTP status
    curl -s -o /tmp/set-aisles.$$ -w '%{http_code}' -X "$1" "$PB_URL$2" \
        -H "Authorization: $TOKEN" -H "Content-Type: application/json" --data "$3"
}

household=$(get households "name = \"$HOUSEHOLD_NAME\"")
HH_ID=$(echo "$household" | jq -r '.items[0].id // empty')
OWNER=$(echo "$household" | jq -r '.items[0].owner // empty')
[[ -n "$HH_ID" ]] || { echo "No household called \"$HOUSEHOLD_NAME\"."; exit 1; }

existing=$(get categories "household = \"$HH_ID\"")
echo "Household \"$HOUSEHOLD_NAME\" has $(echo "$existing" | jq '.items | length') aisles."
declare -A used=()
order=0
fails=0

while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%%#*}"                       # strip comments
    [[ -z "${line// }" ]] && continue
    emoji="${line%% *}"
    rest="${line#* }"
    name="${rest%%<-*}"; name="$(echo "$name" | sed 's/[[:space:]]*$//')"
    aliases=""
    [[ "$rest" == *"<-"* ]] && aliases="${rest#*<-}"
    order=$((order + 10))

    # Candidate names: the new name first, then any old names.
    candidates=$(jq -n --arg n "$name" --arg a "$aliases" \
        '[$n] + ($a | split("|") | map(gsub("^\\s+|\\s+$"; "")) | map(select(length > 0))) | map(ascii_downcase)')
    id=$(echo "$existing" | jq -r --argjson c "$candidates" \
        '[.items[] | select((.name | ascii_downcase) as $n | $c | index($n))][0].id // empty')

    body=$(jq -n --arg n "$name" --arg i "$emoji" --argjson o "$order" '{name:$n, icon:$i, sort_order:$o}')
    if [[ -n "$id" ]]; then
        old=$(echo "$existing" | jq -r --arg id "$id" '.items[] | select(.id == $id) | .name')
        status=$(send PATCH "/api/collections/categories/records/$id" "$body")
        if [[ "$old" == "$name" ]]; then what="kept      "; else what="renamed   "; fi
        used[$id]=1
        label="$emoji $name$( [[ "$old" != "$name" ]] && echo "  (was $old)")"
    else
        body=$(echo "$body" | jq --arg h "$HH_ID" --arg o "$OWNER" '. + {household:$h, owner:$o}')
        status=$(send POST "/api/collections/categories/records" "$body")
        what="added     "
        label="$emoji $name"
    fi
    if [[ "$status" == 200 ]]; then
        echo "  $what $label"
    else
        echo "  FAILED    $label (server replied $status: $(head -c 200 /tmp/set-aisles.$$))"
        fails=$((fails + 1))
    fi
done < "$LAYOUT"

# Aisles the layout didn't mention go after the others, in their current order.
while IFS=$'\t' read -r id name; do
    [[ -z "$id" || -n "${used[$id]:-}" ]] && continue
    order=$((order + 10))
    send PATCH "/api/collections/categories/records/$id" "$(jq -n --argjson o "$order" '{sort_order:$o}')" >/dev/null
    echo "  left as is $name (moved to the end)"
done < <(echo "$existing" | jq -r '.items | sort_by(.sort_order) | .[] | "\(.id)\t\(.name)"')

rm -f /tmp/set-aisles.$$
echo
[[ $fails -eq 0 ]] && echo "Done. The apps pick up the new aisles on their next sync." || { echo "$fails change(s) failed."; exit 1; }
