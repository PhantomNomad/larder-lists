/// <reference path="../pb_data/types.d.ts" />

// Store fliers from Flipp, by postal code. Loaded with require(`${__hooks}/flyers_lib.js`) from
// inside each handler.
//
// Flipp has no public API. These are the addresses its own website reads from, so they can change
// or stop working at any time, and using them this way isn't something Flipp has agreed to. That's
// why this is off unless the server's owner turns it on, why it fetches only a few times a day, and
// why the number of postal codes it fetches is capped.
//
// Each household can set one postal code and a choice of stores; households that don't use the
// server's default (LARDER_FLYERS_POSTAL_CODE and LARDER_FLYERS_STORES). Deals and fliers are kept
// per postal code ("area"), fetched once for everyone in that area.
//
// A choice of stores is "grocery" (grocery fliers), "all" (every flier), or a comma-separated list
// of store names (part of a name is enough). Blank means the server's default choice.

const BASE = "https://flyers-ng.flippback.com/api/flipp";

function normalizePostal(v) {
  return String(v || "").replace(/\s+/g, "").toUpperCase();
}

// A Canadian postal code (T9W1B8) or a US ZIP code (12345).
function validPostal(p) {
  return /^[A-Z][0-9][A-Z][0-9][A-Z][0-9]$/.test(p) || /^[0-9]{5}$/.test(p);
}

function settings() {
  const flag = ($os.getenv("LARDER_FLYERS") || "").trim().toLowerCase();
  const defaultPostal = normalizePostal($os.getenv("LARDER_FLYERS_POSTAL_CODE"));
  // On if LARDER_FLYERS says so; without it, on whenever a default postal code is set (the
  // original way of turning fliers on).
  const on = flag ? ["on", "1", "true", "yes"].indexOf(flag) >= 0 : defaultPostal.length > 0;
  const max = parseInt($os.getenv("LARDER_FLYERS_MAX_AREAS") || "", 10);
  return {
    on: on,
    defaultPostal: validPostal(defaultPostal) ? defaultPostal : "",
    defaultStores: ($os.getenv("LARDER_FLYERS_STORES") || "").trim(),
    maxAreas: isNaN(max) || max < 1 ? 5 : max,
  };
}

// { all, names } from a choice of stores; blank and "grocery" both mean grocery fliers only.
function parseStores(text) {
  const parts = String(text || "").split(",").map((s) => s.trim().toLowerCase()).filter((s) => s);
  if (parts.some((s) => s === "all" || s === "*")) return { all: true, names: [] };
  return { all: false, names: parts.filter((s) => s !== "grocery") };
}

function isGrocery(flyer) {
  const cats = Array.isArray(flyer.categories) ? flyer.categories : [];
  return cats.some((c) => /grocer/i.test(typeof c === "string" ? c : str(c && c.name)));
}

// Does a choice of stores include this store's flier?
function wants(choice, merchant, grocery) {
  const c = parseStores(choice);
  if (c.all) return true;
  if (c.names.length) return c.names.some((n) => merchant.toLowerCase().indexOf(n) >= 0);
  return !!grocery;
}

// The household's (or the server default's) postal code and choice of stores.
function effective(cfg, household) {
  const postal = household ? normalizePostal(household.getString("postal_code")) : "";
  const stores = household ? household.getString("flyer_stores").trim() : "";
  return {
    postal: validPostal(postal) ? postal : cfg.defaultPostal,
    stores: stores || cfg.defaultStores,
  };
}

// The areas to fetch: the default first, then households' postal codes oldest first, up to the cap.
// Each area carries every choice of stores asked for in it, so one fetch covers them all.
function areas(app, cfg) {
  const byPostal = {};
  const order = [];
  const skipped = [];
  const add = (postal, stores) => {
    if (!validPostal(postal)) return;
    if (!byPostal[postal]) {
      if (order.length >= cfg.maxAreas) {
        if (skipped.indexOf(postal) < 0) skipped.push(postal);
        return;
      }
      byPostal[postal] = [];
      order.push(postal);
    }
    byPostal[postal].push(stores);
  };
  if (cfg.defaultPostal) add(cfg.defaultPostal, cfg.defaultStores);
  let households = [];
  try {
    households = app.findRecordsByFilter("households", "postal_code != ''", "created", 0, 0);
  } catch (_) {}
  for (const h of households) {
    const e = effective(cfg, h);
    add(e.postal, e.stores);
  }
  return { list: order.map((p) => ({ postal: p, choices: byPostal[p] })), skipped: skipped };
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

function num(v) {
  const n = parseFloat(v);
  return isNaN(n) ? null : n;
}

// Flipp's dates look like "2026-12-18T00:00:00-07:00"; PocketBase wants UTC "YYYY-MM-DD HH:MM:SS.sssZ".
function pbDate(v) {
  const t = Date.parse(str(v));
  return isNaN(t) ? "" : new Date(t).toISOString().replace("T", " ");
}

// Fetches one area's fliers and replaces its stored deals, unless nothing has changed.
function refreshArea(app, area) {
  const session = sid();
  const listing = getJson(BASE + "/data?locale=en&postal_code=" + encodeURIComponent(area.postal) + "&sid=" + session);
  const flyers = Array.isArray(listing.flyers) ? listing.flyers : [];

  const chosen = [];
  const skipped = {};
  for (const f of flyers) {
    const merchant = str(f.merchant) || str(f.name);
    if (area.choices.some((c) => wants(c, merchant, isGrocery(f)))) chosen.push(f);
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
      postal_code: area.postal,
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
        postal_code: area.postal,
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

  const summary = {
    postalCode: area.postal,
    deals: rows.length,
    stores: perStore,
    otherStores: Object.keys(skipped).filter((m) => !perStore[m]).sort(),
    failed: failed,
  };

  // If every flier failed, keep last time's deals rather than wiping them.
  if (chosen.length && !rows.length) {
    throw new Error("No flier could be read. " + failed.join("; "));
  }

  // Nothing new since last time? Leave the stored deals alone, so phones don't download them again.
  const fingerprint = (list) => list.map((r) => [r.merchant, r.item_id, r.name, r.price_text, r.valid_to, r.image_url].join("|")).sort().join("\n");
  const stored = arrayOf(new DynamicModel({ merchant: "", item_id: "", name: "", price_text: "", valid_to: "", image_url: "" }));
  let storedFlyers = -1;
  try {
    app.db()
      .newQuery("SELECT merchant, item_id, name, price_text, valid_to, image_url FROM deals WHERE postal_code = {:p}")
      .bind({ p: area.postal })
      .all(stored);
    const c = new DynamicModel({ n: 0 });
    app.db().newQuery("SELECT COUNT(*) AS n FROM flyers WHERE postal_code = {:p}").bind({ p: area.postal }).one(c);
    storedFlyers = c.n;
  } catch (_) {}
  const storedRows = stored.map((m) => ({
    merchant: m.merchant, item_id: m.item_id, name: m.name, price_text: m.price_text,
    // Stored dates come back as "2026-12-25 06:59:59.000Z", the same form pbDate() makes.
    valid_to: m.valid_to, image_url: m.image_url,
  }));
  if (storedFlyers === flyerRows.length && storedRows.length === rows.length && fingerprint(storedRows) === fingerprint(rows)) {
    summary.unchanged = true;
    return summary;
  }

  // Replace this area's deals in one go, so the app never sees a half-updated set.
  app.runInTransaction((txApp) => {
    txApp.db().newQuery("DELETE FROM deals WHERE postal_code = {:p}").bind({ p: area.postal }).execute();
    txApp.db().newQuery("DELETE FROM flyers WHERE postal_code = {:p}").bind({ p: area.postal }).execute();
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
  return summary;
}

// Fetches every area (or, with onlyMissing, only areas that have nothing stored yet, such as a
// postal code a household just set), and drops areas nobody uses any more.
function refresh(app, opts) {
  const cfg = settings();
  if (!cfg.on) return { on: false, message: "Fliers are off. Set LARDER_FLYERS=on (and a default LARDER_FLYERS_POSTAL_CODE) in server/.env." };
  const found = areas(app, cfg);
  let list = found.list;

  if (opts && opts.onlyMissing) {
    list = list.filter((a) => {
      const c = new DynamicModel({ n: 0 });
      try {
        app.db().newQuery("SELECT COUNT(*) AS n FROM flyers WHERE postal_code = {:p}").bind({ p: a.postal }).one(c);
      } catch (_) {}
      return c.n === 0;
    });
  }

  const results = [];
  for (const a of list) {
    try {
      results.push(refreshArea(app, a));
    } catch (err) {
      results.push({ postalCode: a.postal, error: String(err) });
    }
  }

  // Forget areas no household (and not the default) uses any more.
  const inUse = found.list.map((a) => a.postal);
  const storedAreas = arrayOf(new DynamicModel({ p: "" }));
  try {
    app.db().newQuery("SELECT DISTINCT postal_code AS p FROM flyers").all(storedAreas);
  } catch (_) {}
  for (const s of storedAreas) {
    if (inUse.indexOf(s.p) >= 0) continue;
    app.db().newQuery("DELETE FROM deals WHERE postal_code = {:p}").bind({ p: s.p }).execute();
    app.db().newQuery("DELETE FROM flyers WHERE postal_code = {:p}").bind({ p: s.p }).execute();
  }

  return { on: true, areas: results, skippedAreas: found.skipped, maxAreas: cfg.maxAreas };
}

module.exports = { settings, refresh, normalizePostal, validPostal, effective, wants };
