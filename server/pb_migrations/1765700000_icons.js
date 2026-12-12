/// <reference path="../pb_data/types.d.ts" />

// Emoji icons for items and aisles. Fills in icons for the default aisles that already exist.
migrate((app) => {
  for (const name of ["items", "categories"]) {
    const collection = app.findCollectionByNameOrId(name);
    collection.fields.add(new TextField({ name: "icon", max: 32 }));
    app.save(collection);
  }

  const defaults = {
    "Produce": "🥕",
    "Bakery": "🍞",
    "Deli": "🧀",
    "Meat and Seafood": "🥩",
    "Dairy and Eggs": "🥛",
    "Frozen": "❄️",
    "Baking": "🧁",
    "Canned and Dry Goods": "🥫",
    "Snacks": "🍿",
    "Beverages": "🥤",
    "Household": "🧻",
    "Pet": "🐾",
    "Pharmacy": "💊",
  };
  const records = app.findRecordsByFilter("categories", "icon = ''", "", 0, 0);
  for (const record of records) {
    const icon = defaults[record.get("name")];
    if (icon) {
      record.set("icon", icon);
      app.save(record);
    }
  }
}, (app) => {
  for (const name of ["items", "categories"]) {
    const collection = app.findCollectionByNameOrId(name);
    collection.fields.removeByName("icon");
    app.save(collection);
  }
});
