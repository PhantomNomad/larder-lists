/// <reference path="../pb_data/types.d.ts" />

// Larder Lists — initial schema.
// Written for the PocketBase v0.23+ JS migration API.

migrate((app) => {
  const users = app.findCollectionByNameOrId("users");

  const stamps = () => [
    { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
  ];
  const rel = (name, collectionId, opts = {}) =>
    Object.assign({ name, type: "relation", collectionId, maxSelect: 1, cascadeDelete: false, required: false }, opts);

  // ---- households -------------------------------------------------------
  const households = new Collection({
    type: "base",
    name: "households",
    fields: [
      { name: "name", type: "text", required: true, max: 100 },
      rel("owner", users.id, { required: true, cascadeDelete: true }),
      ...stamps(),
    ],
  });
  app.save(households);

  const householdMembers = new Collection({
    type: "base",
    name: "household_members",
    fields: [
      rel("household", households.id, { required: true, cascadeDelete: true }),
      rel("user", users.id, { required: true, cascadeDelete: true }),
      { name: "role", type: "select", values: ["owner", "member"], maxSelect: 1, required: true },
      ...stamps(),
    ],
    indexes: ["CREATE UNIQUE INDEX idx_household_members_unique ON household_members (household, user)"],
  });
  app.save(householdMembers);

  // ---- lists ------------------------------------------------------------
  const lists = new Collection({
    type: "base",
    name: "lists",
    fields: [
      { name: "name", type: "text", required: true, max: 100 },
      { name: "type", type: "select", values: ["grocery", "gift", "general"], maxSelect: 1, required: true },
      rel("owner", users.id, { required: true, cascadeDelete: true }),
      rel("household", households.id, { cascadeDelete: true }),
      { name: "group_by_category", type: "bool" },
      { name: "track_costs", type: "bool" },
      { name: "currency", type: "text", max: 3 },
      ...stamps(),
    ],
  });
  app.save(lists);

  const listShares = new Collection({
    type: "base",
    name: "list_shares",
    fields: [
      rel("list", lists.id, { required: true, cascadeDelete: true }),
      rel("user", users.id, { required: true, cascadeDelete: true }),
      { name: "role", type: "select", values: ["editor", "viewer"], maxSelect: 1, required: true },
      ...stamps(),
    ],
    indexes: ["CREATE UNIQUE INDEX idx_list_shares_unique ON list_shares (list, user)"],
  });
  app.save(listShares);

  const invites = new Collection({
    type: "base",
    name: "invites",
    fields: [
      { name: "email", type: "email", required: true },
      rel("household", households.id, { cascadeDelete: true }),
      rel("list", lists.id, { cascadeDelete: true }),
      { name: "role", type: "select", values: ["member", "editor", "viewer"], maxSelect: 1, required: true },
      rel("invited_by", users.id, { required: true, cascadeDelete: true }),
      ...stamps(),
    ],
  });
  app.save(invites);

  // ---- categories -------------------------------------------------------
  const categories = new Collection({
    type: "base",
    name: "categories",
    fields: [
      rel("household", households.id, { cascadeDelete: true }),
      rel("owner", users.id, { required: true, cascadeDelete: true }),
      { name: "name", type: "text", required: true, max: 60 },
      { name: "sort_order", type: "number", onlyInt: true },
      ...stamps(),
    ],
  });
  app.save(categories);

  // ---- items ------------------------------------------------------------
  const items = new Collection({
    type: "base",
    name: "items",
    fields: [
      rel("list", lists.id, { required: true, cascadeDelete: true }),
      { name: "name", type: "text", required: true, max: 200 },
      { name: "quantity", type: "number" },
      { name: "unit", type: "text", max: 20 },
      { name: "note", type: "text", max: 1000 },
      rel("category", categories.id),
      { name: "done", type: "bool" },
      rel("done_by", users.id),
      { name: "done_at", type: "date" },
      { name: "est_price_cents", type: "number", onlyInt: true },
      { name: "actual_price_cents", type: "number", onlyInt: true },
      { name: "sort_order", type: "number", onlyInt: true },
      ...stamps(),
    ],
  });
  app.save(items);
  // Self-relation for sub-items (needs the collection's own id, so added after the first save).
  items.fields.add(new RelationField({ name: "parent", collectionId: items.id, maxSelect: 1, cascadeDelete: true }));
  app.save(items);

  const itemMemory = new Collection({
    type: "base",
    name: "item_memory",
    fields: [
      rel("household", households.id, { cascadeDelete: true }),
      rel("owner", users.id, { required: true, cascadeDelete: true }),
      { name: "name_key", type: "text", required: true, max: 200 },
      rel("category", categories.id, { required: true, cascadeDelete: true }),
      ...stamps(),
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_item_memory_household ON item_memory (household, name_key) WHERE household != ''",
      "CREATE UNIQUE INDEX idx_item_memory_personal ON item_memory (owner, name_key) WHERE household = ''",
    ],
  });
  app.save(itemMemory);

  // ---- API rules --------------------------------------------------------
  // Set after every collection exists, because rules refer across collections.
  const AUTH = '@request.auth.id != ""';
  const listAccess = (p) =>
    `(${p}owner = @request.auth.id` +
    ` || ${p}household.household_members_via_household.user ?= @request.auth.id` +
    ` || ${p}list_shares_via_list.user ?= @request.auth.id)`;
  const scopeAccess =
    "(owner = @request.auth.id || (household != '' && household.household_members_via_household.user ?= @request.auth.id))";

  households.listRule = "household_members_via_household.user ?= @request.auth.id";
  households.viewRule = households.listRule;
  households.createRule = `${AUTH} && @request.body.owner = @request.auth.id`;
  households.updateRule = "owner = @request.auth.id && @request.body.owner:isset = false";
  households.deleteRule = "owner = @request.auth.id";
  app.save(households);

  // Members are only ever added by server hooks (household creation, accepted invites).
  householdMembers.listRule = "household.household_members_via_household.user ?= @request.auth.id";
  householdMembers.viewRule = householdMembers.listRule;
  householdMembers.createRule = null;
  householdMembers.updateRule = "household.owner = @request.auth.id && @request.body.household:isset = false && @request.body.user:isset = false";
  householdMembers.deleteRule = "household.owner = @request.auth.id || user = @request.auth.id";
  app.save(householdMembers);

  lists.listRule = listAccess("");
  lists.viewRule = listAccess("");
  lists.createRule =
    `${AUTH} && @request.body.owner = @request.auth.id && (household = '' || household.household_members_via_household.user ?= @request.auth.id)`;
  lists.updateRule = `${listAccess("")} && @request.body.owner:isset = false && @request.body.household:isset = false`;
  lists.deleteRule = "owner = @request.auth.id";
  app.save(lists);

  // Shares are only ever added by server hooks (accepted invites).
  listShares.listRule = "list.owner = @request.auth.id || user = @request.auth.id";
  listShares.viewRule = listShares.listRule;
  listShares.createRule = null;
  listShares.updateRule = "list.owner = @request.auth.id && @request.body.list:isset = false && @request.body.user:isset = false";
  listShares.deleteRule = "list.owner = @request.auth.id || user = @request.auth.id";
  app.save(listShares);

  const inviteManage =
    "invited_by = @request.auth.id || (household != '' && household.owner = @request.auth.id) || (list != '' && list.owner = @request.auth.id)";
  invites.listRule = `${inviteManage} || email = @request.auth.email`;
  invites.viewRule = invites.listRule;
  invites.createRule =
    `${AUTH} && @request.body.invited_by = @request.auth.id && (` +
    "(household != '' && list = '' && household.owner = @request.auth.id && @request.body.role = 'member')" +
    " || (list != '' && household = '' && list.owner = @request.auth.id && @request.body.role != 'member'))";
  invites.updateRule = null;
  invites.deleteRule = `${inviteManage} || email = @request.auth.email`;
  app.save(invites);

  categories.listRule = scopeAccess;
  categories.viewRule = scopeAccess;
  categories.createRule =
    `${AUTH} && @request.body.owner = @request.auth.id && (household = '' || household.household_members_via_household.user ?= @request.auth.id)`;
  categories.updateRule = `${scopeAccess} && @request.body.household:isset = false && @request.body.owner:isset = false`;
  categories.deleteRule = scopeAccess;
  app.save(categories);

  // Sub-items: parent must be in the same list, and must itself be top-level (one level only).
  const parentOk = "(parent = '' || (parent.list = list && parent.parent = ''))";
  items.listRule = listAccess("list.");
  items.viewRule = listAccess("list.");
  items.createRule = `${AUTH} && ${listAccess("list.")} && ${parentOk}`;
  items.updateRule = `${listAccess("list.")} && @request.body.list:isset = false && ${parentOk}`;
  items.deleteRule = listAccess("list.");
  app.save(items);

  itemMemory.listRule = scopeAccess;
  itemMemory.viewRule = scopeAccess;
  itemMemory.createRule =
    `${AUTH} && @request.body.owner = @request.auth.id && (household = '' || household.household_members_via_household.user ?= @request.auth.id)`;
  itemMemory.updateRule = `${scopeAccess} && @request.body.household:isset = false`;
  itemMemory.deleteRule = scopeAccess;
  app.save(itemMemory);
}, (app) => {
  for (const name of ["item_memory", "items", "categories", "invites", "list_shares", "lists", "household_members", "households"]) {
    try {
      app.delete(app.findCollectionByNameOrId(name));
    } catch (_) {}
  }
});
