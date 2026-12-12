package ca.phantomnomad.larderlists.data

import java.security.SecureRandom

enum class ListType { GROCERY, GIFT, GENERAL }

data class ShoppingList(
    val id: String,
    val name: String,
    val type: ListType,
    val groupByCategory: Boolean,
    val createdAt: Long,
)

data class Category(
    val id: String,
    val name: String,
    val sortOrder: Int,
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
)

data class LarderData(
    val lists: List<ShoppingList> = emptyList(),
    val categories: List<Category> = emptyList(),
    val items: List<Item> = emptyList(),
    /** Lower-cased item name -> category id, so "milk" lands in Dairy automatically next time. */
    val itemMemory: Map<String, String> = emptyMap(),
)

val DEFAULT_CATEGORIES = listOf(
    "Produce",
    "Bakery",
    "Deli",
    "Meat and Seafood",
    "Dairy and Eggs",
    "Frozen",
    "Baking",
    "Canned and Dry Goods",
    "Snacks",
    "Beverages",
    "Household",
    "Pet",
    "Pharmacy",
)

/** 15-character lowercase ids, the same format PocketBase uses, so records can keep their id when synced. */
object Ids {
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val random = SecureRandom()

    fun newId(): String = buildString(15) {
        repeat(15) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }
}
