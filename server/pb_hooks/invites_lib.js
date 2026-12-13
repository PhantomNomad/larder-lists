// Shared helpers for Larder Lists hooks.
// Loaded with require(`${__hooks}/invites_lib.js`) from inside each handler,
// because PocketBase hook handlers can't see variables declared outside them.

// [name, emoji icon], in store-walking order.
const DEFAULT_CATEGORIES = [
  ["Produce", "🥕"],
  ["Meat and Seafood", "🥩"],
  ["Deli", "🧀"],
  ["Dairy and Eggs", "🥛"],
  ["Bread and Bakery", "🍞"],
  ["Frozen Foods", "❄️"],
  ["Pantry Staples", "🥫"],
  ["Breakfast and Cereal", "🥣"],
  ["Baking Supplies", "🧁"],
  ["Snacks", "🍿"],
  ["Candy", "🍬"],
  ["Beverages", "🥤"],
  ["Alcohol", "🍷"],
  ["Household", "🧻"],
  ["Pet", "🐾"],
  ["Pharmacy", "💊"],
  ["Clothes", "👕"],
  ["Electronics", "🔌"],
  ["Toys", "🧸"],
  ["Sporting Goods", "⚽"],
  ["Camping", "⛺"],
  ["Automotive", "🚗"],
  ["Seasonal", "🎄"],
];

function exists(app, collection, filter, params) {
  try {
    app.findFirstRecordByFilter(collection, filter, params);
    return true;
  } catch (_) {
    return false;
  }
}

function isMember(app, householdId, userId) {
  return exists(app, "household_members", "household = {:h} && user = {:u}", { h: householdId, u: userId });
}

// Copy the person's display name and email onto a membership or share record.
function setPerson(record, user) {
  record.set("user", user.id);
  record.set("name", user.get("name"));
  record.set("email", user.email());
}

// Turn one invite into a household membership or list share for `user`, then delete it.
function claimInvite(app, invite, user) {
  const householdId = invite.get("household");
  const listId = invite.get("list");

  if (householdId) {
    if (!exists(app, "household_members", "household = {:h} && user = {:u}", { h: householdId, u: user.id })) {
      const m = new Record(app.findCollectionByNameOrId("household_members"));
      m.set("household", householdId);
      setPerson(m, user);
      m.set("role", "member");
      app.save(m);
    }
  } else if (listId) {
    if (!exists(app, "list_shares", "list = {:l} && user = {:u}", { l: listId, u: user.id })) {
      const s = new Record(app.findCollectionByNameOrId("list_shares"));
      s.set("list", listId);
      setPerson(s, user);
      s.set("role", invite.get("role") === "viewer" ? "viewer" : "editor");
      app.save(s);
    }
  }

  app.delete(invite);
}

// Claim every pending invite addressed to this user's email.
function claimAllFor(app, user) {
  const email = (user.email() || "").toLowerCase();
  if (!email) return;
  const pending = app.findRecordsByFilter("invites", "email = {:email}", "", 0, 0, { email: email });
  for (const invite of pending) {
    claimInvite(app, invite, user);
  }
}

module.exports = { DEFAULT_CATEGORIES, claimInvite, claimAllFor, isMember, setPerson };
