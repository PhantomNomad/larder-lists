package ca.phantomnomad.larderlists.data

import java.security.SecureRandom

enum class ListType { GROCERY, GIFT, GENERAL }

data class ShoppingList(
    val id: String,
    val name: String,
    val type: ListType,
    val groupByCategory: Boolean,
    val createdAt: Long,
    /** Server user id of the owner. Null until the list is first synced. */
    val ownerId: String? = null,
    /** Household the list belongs to, or null for a personal list. */
    val householdId: String? = null,
)

/** An aisle. Household aisles have householdId set; personal aisles don't. */
data class Category(
    val id: String,
    val name: String,
    val sortOrder: Int,
    val householdId: String? = null,
    val ownerId: String? = null,
    /** Emoji shown for the aisle; blank means "use the default for this aisle's name". */
    val icon: String = "",
)

enum class OpKind { UPSERT, DELETE }

/**
 * A local change waiting to be sent to the server. The record itself isn't stored here:
 * the current local copy is sent when the op goes out, so several edits become one request.
 * [seq] changes whenever the op is touched again, so a change made while a send is in
 * flight is never mistaken for one that was already sent.
 */
data class PendingOp(
    val collection: String,
    val id: String,
    val kind: OpKind,
    val seq: Long,
)

/** A list entry. Top-level items have parentId == null; sub-items point at their parent (one level only). */
data class Item(
    val id: String,
    val listId: String,
    val parentId: String?,
    val name: String,
    val categoryId: String? = null,
    val quantity: String = "",
    val note: String = "",
    val done: Boolean = false,
    val sortOrder: Long = 0,
    /** The item's own emoji; blank means "show its aisle's emoji". */
    val icon: String = "",
)

data class LarderData(
    val lists: List<ShoppingList> = emptyList(),
    val categories: List<Category> = emptyList(),
    val items: List<Item> = emptyList(),
    /** Lower-cased item name -> category id, so "milk" lands in Dairy automatically next time. */
    val itemMemory: Map<String, String> = emptyMap(),
    /** Lower-cased item name -> emoji, so carrots get their carrot again next time. */
    val iconMemory: Map<String, String> = emptyMap(),
    /** Changes not yet sent to the server, oldest first. Empty when not signed in. */
    val outbox: List<PendingOp> = emptyList(),
)

/** The aisles that apply to a list: its household's aisles, or your personal ones. */
fun LarderData.categoriesFor(list: ShoppingList): List<Category> =
    categories.filter { it.householdId == list.householdId }

object Collections {
    const val LISTS = "lists"
    const val ITEMS = "items"
    const val CATEGORIES = "categories"
}

/** Default aisles with their emoji, in a typical store-walking order. */
val DEFAULT_CATEGORIES = listOf(
    "Produce" to "🥕",
    "Bakery" to "🍞",
    "Deli" to "🧀",
    "Meat and Seafood" to "🥩",
    "Dairy and Eggs" to "🥛",
    "Frozen" to "❄️",
    "Baking" to "🧁",
    "Canned and Dry Goods" to "🥫",
    "Snacks" to "🍿",
    "Beverages" to "🥤",
    "Household" to "🧻",
    "Pet" to "🐾",
    "Pharmacy" to "💊",
)

/** 15-character lowercase ids, the same format PocketBase uses, so records can keep their id when synced. */
object Ids {
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val random = SecureRandom()

    fun newId(): String = buildString(15) {
        repeat(15) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }
}
