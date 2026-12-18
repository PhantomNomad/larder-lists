/// <reference path="../pb_data/types.d.ts" />

// Store fliers: fetched every six hours when LARDER_FLYERS_POSTAL_CODE is set (see flyers_lib.js).

cronAdd("larder_flyers", "23 */6 * * *", () => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  if (!lib.settings().on) return;
  try {
    const r = lib.refresh($app);
    $app.logger().info("Fliers refreshed", "deals", r.deals, "stores", JSON.stringify(r.stores));
  } catch (err) {
    $app.logger().error("Flier refresh failed", "error", String(err));
  }
});

// Fetch now, for the superuser (server/flyers.sh). Replies with what was fetched and which other
// stores have fliers for the postal code, to help pick LARDER_FLYERS_STORES.
routerAdd("POST", "/api/larder/flyers/refresh", (e) => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  try {
    return e.json(200, lib.refresh($app));
  } catch (err) {
    return e.json(502, { message: String(err) });
  }
}, $apis.requireSuperuserAuth());

// The current deals for the app. ?since=<updated> answers {unchanged:true} if nothing is newer,
// so phones only download the whole set when the fliers have actually been refreshed.
routerAdd("GET", "/api/larder/deals", (e) => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  if (!lib.settings().on) return e.json(200, { on: false, updated: "", deals: [] });

  const newest = new DynamicModel({ updated: "" });
  try {
    $app.db().newQuery("SELECT COALESCE(MAX(created), '') AS updated FROM deals").one(newest);
  } catch (_) {}
  const updated = newest.updated || "";
  const since = String((e.requestInfo().query || {})["since"] || "");
  if (since && since === updated) return e.json(200, { on: true, unchanged: true, updated: updated });

  const now = new Date().toISOString().replace("T", " ");
  const records = $app.findRecordsByFilter("deals", "valid_to = '' || valid_to >= {:now}", "merchant,name", 0, 0, { now: now });
  const deals = records.map((r) => ({
    id: r.id,
    merchant: r.getString("merchant"),
    name: r.getString("name"),
    priceCents: r.getInt("price_cents") || null,
    priceText: r.getString("price_text"),
    unit: r.getString("unit"),
    saleStory: r.getString("sale_story"),
    validFrom: r.getString("valid_from"),
    validTo: r.getString("valid_to"),
    flyerId: r.getString("flyer_id"),
    grocery: r.getBool("grocery"),
  }));
  return e.json(200, { on: true, updated: updated, deals: deals });
}, $apis.requireAuth("users"));
