/// <reference path="../pb_data/types.d.ts" />

// Larder Lists server hooks (PocketBase v0.23+ JSVM).

// New household: add the owner as a member and seed the default aisle categories.
onRecordAfterCreateSuccess((e) => {
  const lib = require(`${__hooks}/invites_lib.js`);
  const hh = e.record;
  const ownerId = hh.get("owner");

  const member = new Record(e.app.findCollectionByNameOrId("household_members"));
  member.set("household", hh.id);
  lib.setPerson(member, e.app.findRecordById("users", ownerId));
  member.set("role", "owner");
  e.app.save(member);

  const categories = e.app.findCollectionByNameOrId("categories");
  lib.DEFAULT_CATEGORIES.forEach(([name, icon], i) => {
    const c = new Record(categories);
    c.set("household", hh.id);
    c.set("owner", ownerId);
    c.set("name", name);
    c.set("icon", icon);
    c.set("sort_order", (i + 1) * 10);
    e.app.save(c);
  });

  e.next();
}, "households");

// Store invite emails in lowercase so matching is reliable.
onRecordCreate((e) => {
  e.record.set("email", (e.record.get("email") || "").toLowerCase());
  e.next();
}, "invites");

// Invite to someone who already has a verified account: claim it straight away.
onRecordAfterCreateSuccess((e) => {
  const lib = require(`${__hooks}/invites_lib.js`);
  try {
    const user = e.app.findAuthRecordByEmail("users", e.record.get("email"));
    if (user.verified()) {
      lib.claimInvite(e.app, e.record, user);
    }
  } catch (_) {
    // No account yet: the invite stays pending until they sign up and verify.
  }
  e.next();
}, "invites");

// A user just verified their email (or was saved while verified): claim pending invites.
// Requiring verification stops someone signing up with another person's address to steal their invites.
onRecordAfterUpdateSuccess((e) => {
  const lib = require(`${__hooks}/invites_lib.js`);
  if (e.record.verified()) {
    lib.claimAllFor(e.app, e.record);
  }
  e.next();
}, "users");

// Moving a list into or out of a household: only its owner may, and only into a household they belong to.
onRecordUpdateRequest((e) => {
  if (!e.hasSuperuserAuth()) {
    const before = e.record.original().get("household");
    const after = e.record.get("household");
    if (before !== after) {
      const userId = e.auth ? e.auth.id : "";
      if (e.record.get("owner") !== userId) {
        throw new ForbiddenError("Only the list's owner can move it to another household.");
      }
      const lib = require(`${__hooks}/invites_lib.js`);
      if (after && !lib.isMember(e.app, after, userId)) {
        throw new ForbiddenError("You can only move a list into a household you belong to.");
      }
    }
  }
  e.next();
}, "lists");
