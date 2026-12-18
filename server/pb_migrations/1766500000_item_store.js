/// <reference path="../pb_data/types.d.ts" />

// Which store an item is to be bought at (set when it's added from a flier; blank otherwise).
migrate((app) => {
  const items = app.findCollectionByNameOrId("items");
  items.fields.add(new TextField({ name: "store", max: 200 }));
  app.save(items);
}, (app) => {
  const items = app.findCollectionByNameOrId("items");
  items.fields.removeByName("store");
  app.save(items);
});
