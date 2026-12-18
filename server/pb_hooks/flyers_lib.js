/// <reference path="../pb_data/types.d.ts" />

// Store fliers from Flipp, for one postal code. Loaded with require(`${__hooks}/flyers_lib.js`)
// from inside each handler.
//
// Flipp has no public API. These are the addresses its own website reads from, so they can change
// or stop working at any time, and using them this way isn't something Flipp has agreed to. That's
// why this is off unless LARDER_FLYERS_POSTAL_CODE is set, and it fetches only a few times a day.

const BASE = "https://flyers-ng.flippback.com/api/flipp";

function settings() {
  const postal = ($os.getenv("LARDER_FLYERS_POSTAL_CODE") || "").replace(/\s+/g, "").toUpperCase();
  const stores = ($os.getenv("LARDER_FLYERS_STORES") || "")
    .split(",").map((s) => s.trim().toLowerCase()).filter((s) => s);
  // "all" (or "*") fetches every flier for the postal code, not only grocery ones.
  const all = stores.some((s) => s === "all" || s === "*");
  return { postal, stores: all ? [] : stores, all, on: postal.length > 0 };
}

// A random session id, the way Flipp's website makes one.
function sid() {
  let s = "";
  for (let i = 0; i < 16; i++) s += Math.floor(Math.random() * 10);
  return s;
}

function getJson(url) {
  const res = $http.send({ url: url, method: "GET", timeout: 60, headers: { accept: "application/json" } });
  if (res.statusCode < 200 || res.statusCode >= 300) {
    throw new Error("Flipp replied " + res.statusCode + " for " + url.replace(/sid=\d+/, "sid=…"));
  }
  return res.json;
}

function str(v) {
  return v === null || v === undefined ? "" : String(v).trim();
}

// Flipp's dates look like "2026-12-18T00:00:00-07:00"; PocketBase wants UTC "YYYY-MM-DD HH:MM:SS.sssZ".
function pbDate(v) {
  const t = Date.parse(str(v));
  return isNaN(t) ? "" : new Date(t).toISOString().replace("T", " ");
}

function num(v) {
  const n = parseFloat(v);
  return isNaN(n) ? null : n;
}

function isGrocery(flyer) {
  const cats = Array.isArray(flyer.categories) ? flyer.categories : [];
  return cats.some((c) => /grocer/i.test(typeof c === "string" ? c : str(c && c.name)));
}

// Fetches the current fliers and replaces all stored deals. Returns a summary of what it did.
function refresh(app) {
  const cfg = settings();
  if (!cfg.on) return { on: false, message: "Set LARDER_FLYERS_POSTAL_CODE to turn fliers on." };

  const session = sid();
  const listing = getJson(BASE + "/data?locale=en&postal_code=" + encodeURIComponent(cfg.postal) + "&sid=" + session);
  const flyers = Array.isArray(listing.flyers) ? listing.flyers : [];

  const chosen = [];
  const skipped = {};
  for (const f of flyers) {
    const merchant = str(f.merchant) || str(f.name);
    const wanted = cfg.all
      ? true
      : cfg.stores.length
        ? cfg.stores.some((s) => merchant.toLowerCase().indexOf(s) >= 0)
        : isGrocery(f);
    if (wanted) chosen.push(f);
    else skipped[merchant] = true;
  }

  const rows = [];
  const flyerRows = [];
  const perStore = {};
  const failed = [];
  for (const f of chosen) {
    const merchant = str(f.merchant) || str(f.name);
    let reply;
    try {
      reply = getJson(BASE + "/flyers/" + f.id + "/flyer_items?locale=en&sid=" + session);
    } catch (err) {
      failed.push(merchant + ": " + String(err));
      continue;
    }
    flyerRows.push({
      flyer_id: str(f.id),
      merchant: merchant,
      name: str(f.name).slice(0, 300),
      path: str(f.path).slice(0, 300),
      width: num(f.width),
      height: num(f.height),
      resolutions: Array.isArray(f.resolutions) ? f.resolutions.map(Number).filter((x) => x > 0) : [],
      grocery: isGrocery(f),
      valid_from: pbDate(f.valid_from),
      valid_to: pbDate(f.valid_to),
    });
    const items = Array.isArray(reply) ? reply : (Array.isArray(reply.items) ? reply.items : []);
    for (const it of items) {
      const name = str(it.name);
      if (!name) continue; // banners and other pictures without a product
      const pre = str(it.pre_price_text);
      const price = str(it.price);
      const post = str(it.post_price_text);
      const number = parseFloat(price.replace(/[^0-9.]/g, ""));
      // "2/" before the price means a multi-buy, so the number isn't the price of one.
      const cents = price && !pre && !isNaN(number) ? Math.round(number * 100) : null;
      // Flipp sometimes sends "7.0"; show money as "$7.00".
      const shown = !isNaN(number) && /^\$?[0-9.]+$/.test(price) ? "$" + number.toFixed(2) : price;
      const text = (pre + shown + (post ? " " + post : "")).trim();
      rows.push({
        merchant: merchant,
        flyer_id: str(f.id),
        item_id: str(it.id),
        name: name.slice(0, 500),
        price_cents: cents,
        price_text: text.slice(0, 100),
        unit: post.slice(0, 40),
        sale_story: str(it.sale_story).slice(0, 300),
        grocery: isGrocery(f),
        // Where it sits on the flier, in full-size units from the top left. Flipp counts down
        // from the top in negative numbers, so those are flipped.
        left: num(it.left),
        right: num(it.right),
        top: it.top === null || it.top === undefined ? null : -num(it.top),
        bottom: it.bottom === null || it.bottom === undefined ? null : -num(it.bottom),
        image_url: str(it.cutout_image_url).slice(0, 500),
        valid_from: pbDate(it.valid_from || f.valid_from),
        valid_to: pbDate(it.valid_to || f.valid_to),
      });
      perStore[merchant] = (perStore[merchant] || 0) + 1;
    }
  }

  // If every flier failed, keep last time's deals rather than wiping them.
  if (chosen.length && !rows.length) {
    throw new Error("No flier could be read. " + failed.join("; "));
  }

  // Nothing new since last time? Leave the stored deals alone, so phones don't download them again.
  const fingerprint = (list) => list.map((r) => [r.merchant, r.item_id, r.name, r.price_text, r.valid_to, r.image_url].join("|")).sort().join("\n");
  const stored = arrayOf(new DynamicModel({ merchant: "", item_id: "", name: "", price_text: "", valid_to: "", image_url: "" }));
  let storedFlyers = -1;
  try {
    app.db().newQuery("SELECT merchant, item_id, name, price_text, valid_to, image_url FROM deals").all(stored);
    const c = new DynamicModel({ n: 0 });
    app.db().newQuery("SELECT COUNT(*) AS n FROM flyers").one(c);
    storedFlyers = c.n;
  } catch (_) {}
  const storedRows = stored.map((m) => ({
    merchant: m.merchant, item_id: m.item_id, name: m.name, price_text: m.price_text,
    // Stored dates come back as "2026-12-25 06:59:59.000Z", the same form pbDate() makes.
    valid_to: m.valid_to, image_url: m.image_url,
  }));
  if (storedFlyers === flyerRows.length && storedRows.length === rows.length && fingerprint(storedRows) === fingerprint(rows)) {
    return {
      on: true, unchanged: true, postalCode: cfg.postal, deals: rows.length, stores: perStore,
      otherStores: Object.keys(skipped).filter((m) => !perStore[m]).sort(), failed: failed,
    };
  }

  // Replace everything in one go, so the app never sees a half-updated set.
  app.runInTransaction((txApp) => {
    txApp.db().newQuery("DELETE FROM deals").execute();
    txApp.db().newQuery("DELETE FROM flyers").execute();
    const save = (collection, r) => {
      const rec = new Record(collection);
      for (const k in r) {
        if (r[k] !== null && r[k] !== "") rec.set(k, r[k]);
      }
      txApp.save(rec);
    };
    const dealsCollection = txApp.findCollectionByNameOrId("deals");
    for (const r of rows) save(dealsCollection, r);
    const flyersCollection = txApp.findCollectionByNameOrId("flyers");
    for (const r of flyerRows) save(flyersCollection, r);
  });

  return {
    on: true,
    postalCode: cfg.postal,
    deals: rows.length,
    stores: perStore,
    otherStores: Object.keys(skipped).filter((m) => !perStore[m]).sort(),
    failed: failed,
  };
}

module.exports = { settings, refresh };
