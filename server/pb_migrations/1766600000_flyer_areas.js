/// <reference path="../pb_data/types.d.ts" />

// Fliers by area: each household can choose one postal code and which stores' fliers it wants,
// and deals and fliers are kept per postal code.
migrate((app) => {
  const households = app.findCollectionByNameOrId("households");
  households.fields.add(new TextField({ name: "postal_code", max: 10 }));
  // "grocery", "all", or store names separated by commas; blank means the server's default.
  households.fields.add(new TextField({ name: "flyer_stores", max: 500 }));
  app.save(households);

  for (const name of ["deals", "flyers"]) {
    const c = app.findCollectionByNameOrId(name);
    c.fields.add(new TextField({ name: "postal_code", max: 10 }));
    c.indexes = (c.indexes || []).concat([`CREATE INDEX idx_${name}_postal ON ${name} (postal_code)`]);
    app.save(c);
  }
  // Deals fetched before this have no area; the next fetch brings them back with one.
  app.db().newQuery("DELETE FROM deals").execute();
  app.db().newQuery("DELETE FROM flyers").execute();
}, (app) => {
  const households = app.findCollectionByNameOrId("households");
  households.fields.removeByName("postal_code");
  households.fields.removeByName("flyer_stores");
  app.save(households);
  for (const name of ["deals", "flyers"]) {
    const c = app.findCollectionByNameOrId(name);
    c.indexes = (c.indexes || []).filter((i) => i.indexOf(`idx_${name}_postal`) < 0);
    c.fields.removeByName("postal_code");
    app.save(c);
  }
});
