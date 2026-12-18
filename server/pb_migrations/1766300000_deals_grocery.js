/// <reference path="../pb_data/types.d.ts" />

// Marks which deals come from grocery fliers, so the app tags list items only with those.
migrate((app) => {
  const deals = app.findCollectionByNameOrId("deals");
  deals.fields.add(new BoolField({ name: "grocery" }));
  app.save(deals);
}, (app) => {
  const deals = app.findCollectionByNameOrId("deals");
  deals.fields.removeByName("grocery");
  app.save(deals);
});
