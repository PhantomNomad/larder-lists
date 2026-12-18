#!/usr/bin/env bash
# Larder Lists server smoke test.
#
# Creates throwaway test users, checks the access rules and invite hooks behave,
# then deletes everything it created. Safe to run against a live server.
#
# Needs: curl, jq. Run on the server machine:
#   PB_ADMIN_EMAIL=you@example.com ./smoke-test.sh
# (it asks for the superuser password). Override the address with PB_URL.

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

RUN="t$(date +%s)"
PASS="Test-${RUN}-pw!"
FAILS=0
STATUS=0
BODY=""
CREATED_USERS=()

# api METHOD PATH TOKEN [JSON] -> sets STATUS and BODY
api() {
    local method=$1 path=$2 token=$3 data=${4:-}
    local args=(-s -o /tmp/larder-smoke.$$ -w '%{http_code}' -X "$method" "$PB_URL$path"
                -H "Content-Type: application/json")
    [[ -n "$token" ]] && args+=(-H "Authorization: $token")
    [[ -n "$data" ]] && args+=(--data "$data")
    STATUS=$(curl "${args[@]}")
    BODY=$(cat /tmp/larder-smoke.$$)
}

check() { # check "description" expected actual
    if [[ "$2" == "$3" ]]; then
        printf '  \e[32mPASS\e[0m %s\n' "$1"
    else
        printf '  \e[31mFAIL\e[0m %s (expected %s, got %s)\n' "$1" "$2" "$3"
        [[ -n "$BODY" ]] && printf '       last response: %s\n' "$(echo "$BODY" | head -c 300)"
        FAILS=$((FAILS + 1))
    fi
}

count() { # count TOKEN COLLECTION [FILTER]
    local filter=${3:-}
    local q="/api/collections/$2/records?perPage=200"
    [[ -n "$filter" ]] && q+="&filter=$(jq -rn --arg f "$filter" '$f|@uri')"
    api GET "$q" "$1"
    echo "$BODY" | jq -r '.totalItems // "error"'
}

cleanup() {
    echo "Cleaning up test users (their households, lists and items go with them)..."
    for id in "${CREATED_USERS[@]}"; do
        api DELETE "/api/collections/users/records/$id" "$ADMIN"
    done
    rm -f /tmp/larder-smoke.$$
}

# ---------------------------------------------------------------------------
echo "Server: $PB_URL"
api GET /api/health ""
check "server is healthy" 200 "$STATUS"

api POST /api/collections/_superusers/auth-with-password "" \
    "$(jq -n --arg i "$PB_ADMIN_EMAIL" --arg p "$PB_ADMIN_PASSWORD" '{identity:$i,password:$p}')"
[[ "$STATUS" == 200 ]] || { echo "Superuser sign-in failed ($STATUS): $BODY"; exit 1; }
ADMIN=$(echo "$BODY" | jq -r .token)
trap cleanup EXIT

make_user() { # make_user NAME VERIFIED -> prints id
    api POST /api/collections/users/records "$ADMIN" "$(jq -n \
        --arg e "$1-$RUN@example.invalid" --arg p "$PASS" --arg n "$1" --argjson v "$2" \
        '{email:$e,password:$p,passwordConfirm:$p,name:$n,verified:$v}')"
    echo "$BODY" | jq -r .id
}
login() { # login NAME -> prints token
    api POST /api/collections/users/auth-with-password "" \
        "$(jq -n --arg i "$1-$RUN@example.invalid" --arg p "$PASS" '{identity:$i,password:$p}')"
    echo "$BODY" | jq -r .token
}

echo "Creating test users..."
ALICE_ID=$(make_user alice true); CREATED_USERS+=("$ALICE_ID")
BOB_ID=$(make_user bob true);     CREATED_USERS+=("$BOB_ID")
CAROL_ID=$(make_user carol true); CREATED_USERS+=("$CAROL_ID")
ALICE=$(login alice); BOB=$(login bob); CAROL=$(login carol)
check "test users can sign in" 3 "$(for t in "$ALICE" "$BOB" "$CAROL"; do [[ "$t" != null && -n "$t" ]] && echo ok; done | wc -l | tr -d ' ')"

echo "Households..."
api POST /api/collections/households/records "$ALICE" "$(jq -n --arg o "$ALICE_ID" '{name:"Smoke test house",owner:$o}')"
check "Alice can create a household" 200 "$STATUS"
HOUSE=$(echo "$BODY" | jq -r .id)
check "hook made Alice a member" 1 "$(count "$ALICE" household_members "household = '$HOUSE'")"
check "hook seeded 23 default aisles" 23 "$(count "$ALICE" categories "household = '$HOUSE'")"
api POST /api/collections/households/records "$BOB" "$(jq -n --arg o "$ALICE_ID" '{name:"Fake",owner:$o}')"
check "Bob can't create a household owned by Alice" 400 "$STATUS"

echo "Lists and items..."
api POST /api/collections/lists/records "$ALICE" "$(jq -n --arg o "$ALICE_ID" --arg h "$HOUSE" \
    '{name:"Groceries",type:"grocery",owner:$o,household:$h,group_by_category:true}')"
check "Alice can create a household list" 200 "$STATUS"
LIST=$(echo "$BODY" | jq -r .id)
api POST /api/collections/items/records "$ALICE" "$(jq -n --arg l "$LIST" '{list:$l,name:"Cat food",sort_order:1}')"
check "Alice can add an item" 200 "$STATUS"
CATFOOD=$(echo "$BODY" | jq -r .id)
api POST /api/collections/items/records "$ALICE" "$(jq -n --arg l "$LIST" --arg p "$CATFOOD" '{list:$l,parent:$p,name:"Salmon",sort_order:1}')"
check "Alice can add a sub-item" 200 "$STATUS"
SALMON=$(echo "$BODY" | jq -r .id)
api POST /api/collections/items/records "$ALICE" "$(jq -n --arg l "$LIST" --arg p "$SALMON" '{list:$l,parent:$p,name:"Too deep"}')"
check "sub-sub-items are refused (one level only)" 400 "$STATUS"

echo "Outsiders..."
check "Bob (not a member) sees no lists" 0 "$(count "$BOB" lists)"
check "Bob sees no items" 0 "$(count "$BOB" items)"
api GET "/api/collections/lists/records/$LIST" "$BOB"
check "Bob can't open Alice's list directly" 404 "$STATUS"
api POST /api/collections/items/records "$BOB" "$(jq -n --arg l "$LIST" '{list:$l,name:"Sneaky"}')"
check "Bob can't add items to Alice's list" 400 "$STATUS"
api POST /api/collections/household_members/records "$BOB" "$(jq -n --arg h "$HOUSE" --arg u "$BOB_ID" '{household:$h,user:$u,role:"member"}')"
check "Bob can't add himself to the household" 403 "$STATUS"

echo "Household invite (existing, verified user)..."
api POST /api/collections/invites/records "$ALICE" "$(jq -n --arg h "$HOUSE" --arg e "BOB-$RUN@example.invalid" --arg by "$ALICE_ID" \
    '{household:$h,email:$e,role:"member",invited_by:$by}')"
check "Alice can invite Bob (email case doesn't matter)" 200 "$STATUS"
check "Bob is now a household member" 2 "$(count "$ALICE" household_members "household = '$HOUSE'")"
check "Bob now sees the household list" 1 "$(count "$BOB" lists)"
check "Bob now sees its items" 2 "$(count "$BOB" items)"
check "the invite was used up" 0 "$(count "$ALICE" invites)"
api POST /api/collections/invites/records "$BOB" "$(jq -n --arg h "$HOUSE" --arg e "carol-$RUN@example.invalid" --arg by "$BOB_ID" \
    '{household:$h,email:$e,role:"member",invited_by:$by}')"
check "only the owner can invite to a household" 400 "$STATUS"

echo "Direct list share..."
check "Carol sees no lists yet" 0 "$(count "$CAROL" lists)"
api POST /api/collections/invites/records "$ALICE" "$(jq -n --arg l "$LIST" --arg e "carol-$RUN@example.invalid" --arg by "$ALICE_ID" \
    '{list:$l,email:$e,role:"editor",invited_by:$by}')"
check "Alice can share the list with Carol" 200 "$STATUS"
check "Carol now sees the list" 1 "$(count "$CAROL" lists)"
api POST /api/collections/items/records "$CAROL" "$(jq -n --arg l "$LIST" '{list:$l,name:"Milk",sort_order:2}')"
check "Carol can add items" 200 "$STATUS"
check "Carol sees no household aisles (not a member)" 0 "$(count "$CAROL" categories "household = '$HOUSE'")"

echo "Invite for someone without an account yet..."
api POST /api/collections/invites/records "$ALICE" "$(jq -n --arg h "$HOUSE" --arg e "dave-$RUN@example.invalid" --arg by "$ALICE_ID" \
    '{household:$h,email:$e,role:"member",invited_by:$by}')"
check "Alice can invite Dave before he signs up" 200 "$STATUS"
check "the invite stays pending" 1 "$(count "$ALICE" invites)"
DAVE_ID=$(make_user dave false); CREATED_USERS+=("$DAVE_ID")
DAVE=$(login dave)
check "unverified Dave is not let in yet" 0 "$(count "$DAVE" lists)"
api PATCH "/api/collections/users/records/$DAVE_ID" "$ADMIN" '{"verified":true}'
check "Dave verifies his email" 200 "$STATUS"
check "Dave's invite is claimed after verifying" 1 "$(count "$DAVE" lists)"
check "and the invite is used up" 0 "$(count "$ALICE" invites)"

echo "Moving lists between households..."
check "membership records carry names and emails" 3 "$(count "$ALICE" household_members "household = '$HOUSE' && email != '' && name != ''")"
api POST /api/collections/lists/records "$CAROL" "$(jq -n --arg o "$CAROL_ID" '{name:"Carol personal",type:"general",owner:$o}')"
CAROL_LIST=$(echo "$BODY" | jq -r .id)
api PATCH "/api/collections/lists/records/$CAROL_LIST" "$CAROL" "$(jq -n --arg h "$HOUSE" '{household:$h}')"
check "Carol can't move her list into a household she isn't in" 403 "$STATUS"
api PATCH "/api/collections/lists/records/$LIST" "$BOB" '{"household":""}'
check "Bob (a member, not the owner) can't take the list out of the household" 403 "$STATUS"
api PATCH "/api/collections/lists/records/$LIST" "$BOB" '{"name":"Groceries (renamed)"}'
check "but Bob can still edit it" 200 "$STATUS"
api POST /api/collections/lists/records "$ALICE" "$(jq -n --arg o "$ALICE_ID" '{name:"Hardware",type:"general",owner:$o}')"
ALICE_LIST2=$(echo "$BODY" | jq -r .id)
check "Bob can't see Alice's personal list" 1 "$(count "$BOB" lists)"
api PATCH "/api/collections/lists/records/$ALICE_LIST2" "$ALICE" "$(jq -n --arg h "$HOUSE" '{household:$h}')"
check "Alice can move her list into her household" 200 "$STATUS"
check "and Bob can see it now" 2 "$(count "$BOB" lists)"

echo "Products (barcodes and prices)..."
api POST /api/collections/products/records "$ALICE" "$(jq -n --arg o "$ALICE_ID" --arg h "$HOUSE" \
    '{owner:$o,household:$h,name_key:"milk",name:"Milk",code:"0012345678905",last_price_cents:649}')"
check "Alice can save a household product" 200 "$STATUS"
PRODUCT=$(echo "$BODY" | jq -r .id)
check "Bob (household) sees it" 1 "$(count "$BOB" products "code = '0012345678905'")"
check "Carol (not in the household) doesn't" 0 "$(count "$CAROL" products)"
api PATCH "/api/collections/products/records/$PRODUCT" "$BOB" '{"last_price_cents":699}'
check "Bob can update its price" 200 "$STATUS"
api POST /api/collections/products/records "$BOB" "$(jq -n --arg o "$BOB_ID" --arg h "$HOUSE" \
    '{owner:$o,household:$h,name_key:"milk",name:"Milk"}')"
check "a second Milk in the same household is refused" 400 "$STATUS"

echo "Inventories..."
api POST /api/collections/lists/records "$ALICE" "$(jq -n --arg o "$ALICE_ID" --arg h "$HOUSE" '{name:"Freezer",type:"inventory",owner:$o,household:$h}')"
check "Alice can create a household inventory" 200 "$STATUS"
check "Bob (household) sees it" 1 "$(count "$BOB" lists "type = 'inventory'")"

echo "Fliers..."
api GET /api/larder/deals ""
check "deals need a signed-in user" 401 "$STATUS"
api GET /api/larder/deals "$ALICE"
check "a signed-in user can read deals" 200 "$STATUS"
api GET /api/collections/deals/records "$ALICE"
check "the deals table itself is superuser-only" 403 "$STATUS"
api PATCH "/api/collections/households/records/$HOUSE" "$ALICE" '{"postal_code":"nope"}'
check "a household's postal code must look like one" 400 "$STATUS"
api PATCH "/api/collections/households/records/$HOUSE" "$ALICE" '{"postal_code":"t9w 1b8","flyer_stores":" grocery "}'
check "Alice (owner) can set the household's postal code" 200 "$STATUS"
check "it's stored as T9W1B8" T9W1B8 "$(echo "$BODY" | jq -r .postal_code)"
api PATCH "/api/collections/households/records/$HOUSE" "$BOB" '{"postal_code":"T5K2J1"}'
check "Bob (not the owner) can't change it" 404 "$([[ $STATUS == 200 ]] && echo changed || echo 404)"
api GET "/api/larder/deals?household=$HOUSE" "$BOB"
check "Bob can read his household's deals" 200 "$STATUS"
api GET "/api/larder/deals?household=$HOUSE" "$CAROL"
check "Carol (not in the household) can't" 403 "$STATUS"

echo "Deleting lists..."
api POST /api/collections/lists/records "$ALICE" "$(jq -n --arg o "$ALICE_ID" --arg h "$HOUSE" '{name:"Short-lived",type:"general",owner:$o,household:$h}')"
DOOMED=$(echo "$BODY" | jq -r .id)
api POST /api/collections/items/records "$ALICE" "$(jq -n --arg l "$DOOMED" '{list:$l,name:"Something"}')"
api DELETE "/api/collections/lists/records/$LIST" "$CAROL"
check "Carol (shared with, not in the household) can't delete the list" refused "$([[ $STATUS == 204 ]] && echo deleted || echo refused)"
api DELETE "/api/collections/lists/records/$DOOMED" "$BOB"
check "Bob (in the household, not the owner) can delete a household list" 204 "$STATUS"
check "and its items go with it" 0 "$(count "$ALICE" items "list = '$DOOMED'")"
api DELETE "/api/collections/lists/records/$CAROL_LIST" "$BOB"
check "Bob can't delete Carol's personal list" refused "$([[ $STATUS == 204 ]] && echo deleted || echo refused)"

echo "Leaving..."
api GET "/api/collections/household_members/records?filter=$(jq -rn --arg f "user = '$BOB_ID'" '$f|@uri')" "$BOB"
BOB_MEMBERSHIP=$(echo "$BODY" | jq -r '.items[0].id')
api DELETE "/api/collections/household_members/records/$BOB_MEMBERSHIP" "$BOB"
check "Bob can leave the household" 204 "$STATUS"
check "and no longer sees its lists" 0 "$(count "$BOB" lists)"

echo "Deleting an account..."
ERIN_ID=$(make_user erin true);   CREATED_USERS+=("$ERIN_ID")
FRANK_ID=$(make_user frank true); CREATED_USERS+=("$FRANK_ID")
ERIN=$(login erin); FRANK=$(login frank)
api POST /api/collections/households/records "$ERIN" "$(jq -n --arg o "$ERIN_ID" '{name:"Erin and Frank",owner:$o}')"
SHARED=$(echo "$BODY" | jq -r .id)
api POST /api/collections/household_members/records "$ADMIN" "$(jq -n --arg h "$SHARED" --arg u "$FRANK_ID" '{household:$h,user:$u,role:"member"}')"
api POST /api/collections/households/records "$ERIN" "$(jq -n --arg o "$ERIN_ID" '{name:"Just Erin",owner:$o}')"
SOLO=$(echo "$BODY" | jq -r .id)
api POST /api/collections/lists/records "$ERIN" "$(jq -n --arg o "$ERIN_ID" --arg h "$SHARED" '{name:"Shared groceries",type:"grocery",owner:$o,household:$h}')"
SHARED_LIST=$(echo "$BODY" | jq -r .id)
api POST /api/collections/lists/records "$ERIN" "$(jq -n --arg o "$ERIN_ID" '{name:"Erin only",type:"general",owner:$o}')"
ERIN_LIST=$(echo "$BODY" | jq -r .id)
api POST /api/larder/delete-account "" '{"password":"x"}'
check "deleting needs a signed-in user" 401 "$STATUS"
api POST /api/larder/delete-account "$ERIN" '{"password":"wrong password"}'
check "a wrong password is refused" 400 "$STATUS"
api POST /api/larder/delete-account "$ERIN" "$(jq -n --arg p "$PASS" '{password:$p}')"
check "Erin can delete her account" 200 "$STATUS"
api GET "/api/collections/users/records/$ERIN_ID" "$ADMIN"
check "her account is gone" 404 "$STATUS"
api GET "/api/collections/households/records/$SHARED" "$FRANK"
check "the shared household carries on" 200 "$STATUS"
check "with Frank as its owner" "$FRANK_ID" "$(echo "$BODY" | jq -r .owner)"
api GET "/api/collections/lists/records/$SHARED_LIST" "$FRANK"
check "Frank still has the shared list" 200 "$STATUS"
check "and now owns it" "$FRANK_ID" "$(echo "$BODY" | jq -r .owner)"
api GET "/api/collections/households/records/$SOLO" "$ADMIN"
check "the household with only Erin in it is gone" 404 "$STATUS"
api GET "/api/collections/lists/records/$ERIN_LIST" "$ADMIN"
check "and so is her personal list" 404 "$STATUS"
api GET /privacy ""
check "the privacy page is there" 200 "$STATUS"
api GET /delete-account ""
check "the delete-account page is there" 200 "$STATUS"

echo
if [[ $FAILS -eq 0 ]]; then
    echo "All checks passed."
else
    echo "$FAILS check(s) failed."
fi
exit $FAILS
