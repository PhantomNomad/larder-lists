/// <reference path="../pb_data/types.d.ts" />

// Store fliers (see flyers_lib.js): fetched every six hours, and within 15 minutes for a postal code
// that a household has just set.

cronAdd("larder_flyers", "23 */6 * * *", () => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  if (!lib.settings().on) return;
  try {
    const r = lib.refresh($app, {});
    $app.logger().info("Fliers refreshed", "areas", JSON.stringify(r.areas.map((a) => [a.postalCode, a.deals, a.error || ""])));
  } catch (err) {
    $app.logger().error("Flier refresh failed", "error", String(err));
  }
});

cronAdd("larder_flyers_new_areas", "*/15 * * * *", () => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  if (!lib.settings().on) return;
  try {
    const r = lib.refresh($app, { onlyMissing: true });
    if (r.areas && r.areas.length) {
      $app.logger().info("Fliers fetched for new areas", "areas", JSON.stringify(r.areas.map((a) => [a.postalCode, a.deals, a.error || ""])));
    }
  } catch (err) {
    $app.logger().error("Flier fetch for new areas failed", "error", String(err));
  }
});

// Fetch now, for the superuser (server/flyers.sh). Replies with what was fetched for each area and
// which other stores have fliers there, to help choose stores.
routerAdd("POST", "/api/larder/flyers/refresh", (e) => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  try {
    return e.json(200, lib.refresh($app, {}));
  } catch (err) {
    return e.json(502, { message: String(err) });
  }
}, $apis.requireSuperuserAuth());

// The current deals for the app, for one household's area and choice of stores (?household=<id>),
// or the server default's without one. ?since=<updated> answers {unchanged:true} if nothing is
// newer, so phones only download the whole set when the fliers or the choice have changed.
routerAdd("GET", "/api/larder/deals", (e) => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  const cfg = lib.settings();

  const query = e.requestInfo().query || {};
  const householdId = String(query["household"] || "");
  let household = null;
  if (householdId) {
    try {
      household = $app.findRecordById("households", householdId);
      const member = $app.findFirstRecordByFilter(
        "household_members", "household = {:h} && user = {:u}", { h: householdId, u: e.auth.id });
      if (!member) household = null;
    } catch (_) {
      household = null;
    }
    if (!household) return e.json(403, { message: "You're not in that household." });
  }
  if (!cfg.on) return e.json(200, { on: false, updated: "", deals: [], flyers: [] });
  const area = lib.effective(cfg, household);
  if (!area.postal) {
    return e.json(200, { on: true, area: "", updated: "", deals: [], flyers: [] });
  }

  const newest = new DynamicModel({ updated: "" });
  try {
    $app.db()
      .newQuery("SELECT COALESCE(MAX(created), '') AS updated FROM deals WHERE postal_code = {:p}")
      .bind({ p: area.postal })
      .one(newest);
  } catch (_) {}
  // The marker covers the area and the choice of stores too, so changing either sends a new set.
  const updated = newest.updated ? [area.postal, area.stores, newest.updated].join("|") : "";
  const since = String(query["since"] || "");
  if (since && since === updated) return e.json(200, { on: true, unchanged: true, area: area.postal, updated: updated });

  const now = new Date().toISOString().replace("T", " ");
  const records = $app.findRecordsByFilter(
    "deals", "postal_code = {:p} && (valid_to = '' || valid_to >= {:now})", "merchant,name", 0, 0,
    { p: area.postal, now: now });
  const deals = records
    .filter((r) => lib.wants(area.stores, r.getString("merchant"), r.getBool("grocery")))
    .map((r) => ({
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
      left: r.getFloat("left"),
      top: r.getFloat("top"),
      right: r.getFloat("right"),
      bottom: r.getFloat("bottom"),
      imageUrl: r.getString("image_url"),
    }));
  let flyers = [];
  try {
    flyers = $app.findRecordsByFilter(
      "flyers", "postal_code = {:p} && (valid_to = '' || valid_to >= {:now})", "merchant", 0, 0,
      { p: area.postal, now: now })
      .filter((r) => lib.wants(area.stores, r.getString("merchant"), r.getBool("grocery")))
      .map((r) => {
        let res = [];
        try { res = JSON.parse(r.getString("resolutions") || "[]"); } catch (_) {}
        return {
          id: r.getString("flyer_id"),
          merchant: r.getString("merchant"),
          name: r.getString("name"),
          path: r.getString("path"),
          width: r.getFloat("width"),
          height: r.getFloat("height"),
          resolutions: res,
          grocery: r.getBool("grocery"),
          validTo: r.getString("valid_to"),
        };
      });
  } catch (_) {}
  return e.json(200, { on: true, area: area.postal, updated: updated, deals: deals, flyers: flyers });
}, $apis.requireAuth("users"));

// A household's postal code is stored without spaces, in capitals, and must look like a postal code
// (or a US ZIP code). Its choice of stores is trimmed. (Each handler runs on its own, so the check
// is written out in both.)
onRecordCreateRequest((e) => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  const postal = lib.normalizePostal(e.record.getString("postal_code"));
  if (postal && !lib.validPostal(postal)) {
    throw new BadRequestError("That doesn't look like a postal code. Use one like T9W 1B8 (or a 5-digit US ZIP code).");
  }
  e.record.set("postal_code", postal);
  e.record.set("flyer_stores", e.record.getString("flyer_stores").trim().slice(0, 500));
  e.next();
}, "households");

onRecordUpdateRequest((e) => {
  const lib = require(`${__hooks}/flyers_lib.js`);
  const postal = lib.normalizePostal(e.record.getString("postal_code"));
  if (postal && !lib.validPostal(postal)) {
    throw new BadRequestError("That doesn't look like a postal code. Use one like T9W 1B8 (or a 5-digit US ZIP code).");
  }
  e.record.set("postal_code", postal);
  e.record.set("flyer_stores", e.record.getString("flyer_stores").trim().slice(0, 500));
  e.next();
}, "households");
