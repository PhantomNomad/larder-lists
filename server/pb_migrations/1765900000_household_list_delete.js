/// <reference path="../pb_data/types.d.ts" />

// Anyone in a household may delete the household's lists, not only the person who created them.
// (Someone a single list was shared with still can't; they can remove the share instead.)
migrate((app) => {
  const lists = app.findCollectionByNameOrId("lists");
  lists.deleteRule =
    "owner = @request.auth.id || (household != '' && household.household_members_via_household.user ?= @request.auth.id)";
  app.save(lists);
}, (app) => {
  const lists = app.findCollectionByNameOrId("lists");
  lists.deleteRule = "owner = @request.auth.id";
  app.save(lists);
});
