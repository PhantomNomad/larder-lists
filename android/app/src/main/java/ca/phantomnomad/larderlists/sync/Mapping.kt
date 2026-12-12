package ca.phantomnomad.larderlists.sync

import ca.phantomnomad.larderlists.data.Category
import ca.phantomnomad.larderlists.data.Collections
import ca.phantomnomad.larderlists.data.Household
import ca.phantomnomad.larderlists.data.Invite
import ca.phantomnomad.larderlists.data.Item
import ca.phantomnomad.larderlists.data.LarderData
import ca.phantomnomad.larderlists.data.ListType
import ca.phantomnomad.larderlists.data.Member
import ca.phantomnomad.larderlists.data.Share
import ca.phantomnomad.larderlists.data.ShoppingList
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Converts between app records and PocketBase records.
 *
 * Each record has a "create" body (every field) and an "update" body. Update bodies leave out
 * fields the server forbids changing after creation (owner, household, which list an item is on).
 */
object Mapping {

    class Bodies(val create: JSONObject, val update: JSONObject)

    /** Request bodies for the current local copy of a record, or null if it no longer exists locally. */
    fun bodiesFor(data: LarderData, collection: String, id: String, userId: String): Bodies? = when (collection) {
        Collections.LISTS -> data.lists.find { it.id == id }?.let { listBodies(it, userId) }
        Collections.ITEMS -> data.items.find { it.id == id }?.let { itemBodies(it) }
        Collections.CATEGORIES -> data.categories.find { it.id == id }?.let { categoryBodies(it, userId) }
        else -> null
    }

    private fun listBodies(l: ShoppingList, userId: String): Bodies {
        val update = JSONObject()
            .put("name", l.name)
            .put("type", l.type.name.lowercase(Locale.ROOT))
            .put("group_by_category", l.groupByCategory)
        val create = JSONObject(update.toString())
            .put("id", l.id)
            .put("owner", l.ownerId ?: userId)
            .put("household", l.householdId ?: "")
            .put("currency", "CAD")
        return Bodies(create, update)
    }

    private fun itemBodies(i: Item): Bodies {
        val update = JSONObject()
            .put("name", i.name)
            .put("parent", i.parentId ?: "")
            .put("quantity", i.quantity)
            .put("note", i.note)
            .put("category", i.categoryId ?: "")
            .put("done", i.done)
            .put("sort_order", i.sortOrder)
            .put("icon", i.icon)
        val create = JSONObject(update.toString())
            .put("id", i.id)
            .put("list", i.listId)
        return Bodies(create, update)
    }

    private fun categoryBodies(c: Category, userId: String): Bodies {
        val update = JSONObject()
            .put("name", c.name)
            .put("sort_order", c.sortOrder)
            .put("icon", c.icon)
        val create = JSONObject(update.toString())
            .put("id", c.id)
            .put("owner", c.ownerId ?: userId)
            .put("household", c.householdId ?: "")
        return Bodies(create, update)
    }

    // ---- From the server ---------------------------------------------------

    fun listFrom(o: JSONObject) = ShoppingList(
        id = o.getString("id"),
        name = o.optString("name"),
        type = runCatching { ListType.valueOf(o.optString("type").uppercase(Locale.ROOT)) }.getOrDefault(ListType.GENERAL),
        groupByCategory = o.optBoolean("group_by_category", true),
        createdAt = parseDate(o.optString("created")),
        ownerId = o.optString("owner").ifBlank { null },
        householdId = o.optString("household").ifBlank { null },
    )

    fun itemFrom(o: JSONObject) = Item(
        id = o.getString("id"),
        listId = o.optString("list"),
        parentId = o.optString("parent").ifBlank { null },
        name = o.optString("name"),
        categoryId = o.optString("category").ifBlank { null },
        quantity = o.optString("quantity"),
        note = o.optString("note"),
        done = o.optBoolean("done", false),
        sortOrder = o.optLong("sort_order", 0L),
        icon = o.optString("icon"),
    )

    fun categoryFrom(o: JSONObject) = Category(
        id = o.getString("id"),
        name = o.optString("name"),
        sortOrder = o.optInt("sort_order", 0),
        householdId = o.optString("household").ifBlank { null },
        ownerId = o.optString("owner").ifBlank { null },
        icon = o.optString("icon"),
    )

    fun householdFrom(o: JSONObject) = Household(
        id = o.getString("id"),
        name = o.optString("name"),
        ownerId = o.optString("owner"),
    )

    fun memberFrom(o: JSONObject) = Member(
        id = o.getString("id"),
        householdId = o.optString("household"),
        userId = o.optString("user"),
        role = o.optString("role"),
        name = o.optString("name"),
        email = o.optString("email"),
    )

    fun shareFrom(o: JSONObject) = Share(
        id = o.getString("id"),
        listId = o.optString("list"),
        userId = o.optString("user"),
        role = o.optString("role"),
        name = o.optString("name"),
        email = o.optString("email"),
    )

    fun inviteFrom(o: JSONObject) = Invite(
        id = o.getString("id"),
        email = o.optString("email"),
        householdId = o.optString("household").ifBlank { null },
        listId = o.optString("list").ifBlank { null },
        role = o.optString("role"),
    )

    /** PocketBase dates look like "2026-12-12 19:39:21.123Z". */
    private fun parseDate(s: String): Long {
        if (s.isBlank()) return 0L
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return runCatching { format.parse(s)?.time }.getOrNull() ?: 0L
    }
}
