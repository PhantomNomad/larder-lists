/// <reference path="../pb_data/types.d.ts" />

// Item quantity becomes free text ("2 cans", "1 kg") instead of a number.
migrate((app) => {
  const items = app.findCollectionByNameOrId("items");
  items.fields.removeByName("quantity");
  app.save(items);
  items.fields.add(new TextField({ name: "quantity", max: 50 }));
  app.save(items);
}, (app) => {
  const items = app.findCollectionByNameOrId("items");
  items.fields.removeByName("quantity");
  app.save(items);
  items.fields.add(new NumberField({ name: "quantity" }));
  app.save(items);
});
