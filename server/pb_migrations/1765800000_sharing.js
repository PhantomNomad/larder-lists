/// <reference path="../pb_data/types.d.ts" />

// Sharing support:
// - household_members and list_shares carry the person's name and email, so the app can show who's
//   in a household or has a list without opening up the users collection.
// - List owners may now change a list's household; the larder.pb.js hook checks they're allowed.
migrate((app) => {
  for (const name of ["household_members", "list_shares"]) {
    const collection = app.findCollectionByNameOrId(name);
    collection.fields.add(new TextField({ name: "name", max: 100 }));
    collection.fields.add(new EmailField({ name: "email" }));
    app.save(collection);

    for (const record of app.findRecordsByFilter(name, "email = ''", "", 0, 0)) {
      try {
        const user = app.findRecordById("users", record.get("user"));
        record.set("name", user.get("name"));
        record.set("email", user.email());
        app.save(record);
      } catch (_) {}
    }
  }

  const lists = app.findCollectionByNameOrId("lists");
  lists.updateRule = lists.updateRule.replace(" && @request.body.household:isset = false", "");
  app.save(lists);
}, (app) => {
  for (const name of ["household_members", "list_shares"]) {
    const collection = app.findCollectionByNameOrId(name);
    collection.fields.removeByName("name");
    collection.fields.removeByName("email");
    app.save(collection);
  }
  const lists = app.findCollectionByNameOrId("lists");
  if (!lists.updateRule.includes("@request.body.household:isset")) {
    lists.updateRule += " && @request.body.household:isset = false";
    app.save(lists);
  }
});
