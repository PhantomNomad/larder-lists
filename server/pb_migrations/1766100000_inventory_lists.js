/// <reference path="../pb_data/types.d.ts" />

// Inventories (a freezer, a pantry) are lists of their own type.
migrate((app) => {
  const lists = app.findCollectionByNameOrId("lists");
  lists.fields.getByName("type").values = ["grocery", "gift", "general", "inventory"];
  app.save(lists);
}, (app) => {
  // Going back: inventories become general lists, so nothing is lost.
  app.db().newQuery("UPDATE lists SET type = 'general' WHERE type = 'inventory'").execute();
  const lists = app.findCollectionByNameOrId("lists");
  lists.fields.getByName("type").values = ["grocery", "gift", "general"];
  app.save(lists);
});
