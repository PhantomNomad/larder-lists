/// <reference path="../pb_data/types.d.ts" />

// Flier pages for the app's flier viewer: each flier's picture layout, and where each deal sits on it.
migrate((app) => {
  const flyers = new Collection({
    type: "base",
    name: "flyers",
    // Superusers only; the app gets fliers through /api/larder/deals.
    listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null,
    fields: [
      { name: "flyer_id", type: "text", required: true, max: 40 },
      { name: "merchant", type: "text", required: true, max: 200 },
      { name: "name", type: "text", max: 300 },
      // Where its picture pieces live on Flipp's image server, like "flyers/<uuid>/".
      { name: "path", type: "text", max: 300 },
      // Full size, in the same units as the deals' positions.
      { name: "width", type: "number" },
      { name: "height", type: "number" },
      // How much each zoom level is shrunk, most shrunk first ([12, 8.1, ..., 1]).
      { name: "resolutions", type: "json", maxSize: 2000 },
      { name: "grocery", type: "bool" },
      { name: "valid_from", type: "date" },
      { name: "valid_to", type: "date" },
    ],
  });
  app.save(flyers);

  const deals = app.findCollectionByNameOrId("deals");
  for (const n of ["left", "top", "right", "bottom"]) deals.fields.add(new NumberField({ name: n }));
  deals.fields.add(new TextField({ name: "image_url", max: 500 }));
  app.save(deals);
}, (app) => {
  app.delete(app.findCollectionByNameOrId("flyers"));
  const deals = app.findCollectionByNameOrId("deals");
  for (const n of ["left", "top", "right", "bottom", "image_url"]) deals.fields.removeByName(n);
  app.save(deals);
});
