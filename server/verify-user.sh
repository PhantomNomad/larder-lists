#!/usr/bin/env bash
# Verify Larder Lists accounts by hand, for servers that can't send email.
#
#   ./verify-user.sh                      list accounts that aren't verified yet
#   ./verify-user.sh name@example.com     verify that account (and claim any invites waiting for it)
#
# Needs curl and jq. Set PB_ADMIN_EMAIL to your superuser email (it asks for the password),
# and PB_URL if the server isn't at http://127.0.0.1:18090.

set -uo pipefail

PB_URL="${PB_URL:-http://127.0.0.1:18090}"
: "${PB_ADMIN_EMAIL:?Set PB_ADMIN_EMAIL to your PocketBase superuser email}"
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

find_users() { # find_users FILTER
    curl -s -G "$PB_URL/api/collections/users/records" \
        -H "Authorization: $TOKEN" \
        --data-urlencode "filter=$1" \
        --data-urlencode "perPage=200" \
        --data-urlencode "sort=created"
}

if [[ $# -eq 0 ]]; then
    result=$(find_users "verified = false")
    count=$(echo "$result" | jq -r '.totalItems // 0')
    if [[ "$count" == 0 ]]; then
        echo "Every account is verified."
    else
        echo "Accounts waiting to be verified:"
        echo "$result" | jq -r '.items[] | "  \(.email)\t\(.name)\t(created \(.created[0:16]))"'
        echo
        echo "Verify one with: $0 EMAIL"
    fi
    exit 0
fi

email=$(echo "$1" | tr '[:upper:]' '[:lower:]')
result=$(find_users "email = \"$email\"")
id=$(echo "$result" | jq -r '.items[0].id // empty')
[[ -n "$id" ]] || { echo "No account with the email $email."; exit 1; }

if [[ $(echo "$result" | jq -r '.items[0].verified') == "true" ]]; then
    echo "$email is already verified."
    exit 0
fi

reply=$(curl -s -o /dev/null -w '%{http_code}' -X PATCH "$PB_URL/api/collections/users/records/$id" \
    -H "Authorization: $TOKEN" -H "Content-Type: application/json" --data '{"verified":true}')
if [[ "$reply" == 200 ]]; then
    echo "$email is now verified. Any invites waiting for them have been applied."
else
    echo "Couldn't verify $email (server replied $reply)."
    exit 1
fi
