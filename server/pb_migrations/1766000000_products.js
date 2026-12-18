/// <reference path="../pb_data/types.d.ts" />

// Product memory for barcode scanning and price comparison: one record per product name per
// household (or per person, for personal lists), with its barcode, emoji, aisle and last price.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users");
  const households = app.findCollectionByNameOrId("households");
  const categories = app.findCollectionByNameOrId("categories");

  const products = new Collection({
    type: "base",
    name: "products",
    fields: [
      { name: "household", type: "relation", collectionId: households.id, maxSelect: 1, cascadeDelete: true },
      { name: "owner", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: true, required: true },
      { name: "name_key", type: "text", required: true, max: 200 },
      { name: "name", type: "text", required: true, max: 200 },
      { name: "code", type: "text", max: 32 },
      { name: "icon", type: "text", max: 32 },
      { name: "category", type: "relation", collectionId: categories.id, maxSelect: 1, cascadeDelete: false },
      { name: "last_price_cents", type: "number", onlyInt: true },
      { name: "last_price_at", type: "date" },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_products_household ON products (household, name_key) WHERE household != ''",
      "CREATE UNIQUE INDEX idx_products_personal ON products (owner, name_key) WHERE household = ''",
      "CREATE INDEX idx_products_code ON products (code)",
    ],
  });
  app.save(products);

  const scopeAccess =
    "(owner = @request.auth.id || (household != '' && household.household_members_via_household.user ?= @request.auth.id))";
  products.listRule = scopeAccess;
  products.viewRule = scopeAccess;
  products.createRule =
    "@request.auth.id != '' && @request.body.owner = @request.auth.id && " +
    "(household = '' || household.household_members_via_household.user ?= @request.auth.id)";
  products.updateRule = scopeAccess + " && @request.body.household:isset = false && @request.body.owner:isset = false";
  products.deleteRule = scopeAccess;
  app.save(products);
}, (app) => {
  app.delete(app.findCollectionByNameOrId("products"));
});
