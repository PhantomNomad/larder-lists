/// <reference path="../pb_data/types.d.ts" />

// Flier deals, fetched by the server (pb_hooks/flyers.pb.js) for one postal code and shown to
// everyone on the server. Only the server writes them; the app reads them through /api/larder/deals.
migrate((app) => {
  const deals = new Collection({
    type: "base",
    name: "deals",
    // No API rules: superusers only. Everyone else goes through the /api/larder/deals route.
    listRule: null,
    viewRule: null,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "merchant", type: "text", required: true, max: 200 },
      { name: "flyer_id", type: "text", max: 40 },
      { name: "item_id", type: "text", max: 40 },
      { name: "name", type: "text", required: true, max: 500 },
      // The price as a number when it's a simple price; empty for "2 for $5" and the like.
      { name: "price_cents", type: "number", onlyInt: true },
      // The price as the flier prints it, like "$3.97", "2/$5.00" or "$4.99 /lb".
      { name: "price_text", type: "text", max: 100 },
      { name: "unit", type: "text", max: 40 },
      { name: "sale_story", type: "text", max: 300 },
      { name: "valid_from", type: "date" },
      { name: "valid_to", type: "date" },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    ],
    indexes: ["CREATE INDEX idx_deals_valid_to ON deals (valid_to)"],
  });
  app.save(deals);
}, (app) => {
  app.delete(app.findCollectionByNameOrId("deals"));
});
