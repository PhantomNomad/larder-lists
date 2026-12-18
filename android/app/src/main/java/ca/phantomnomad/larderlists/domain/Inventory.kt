package ca.phantomnomad.larderlists.domain

import ca.phantomnomad.larderlists.data.Item

/** Counting things in an inventory, where an item's quantity is how many are on hand. */
object Inventory {

    /** How many are on hand: blank means 1, "3" means 3. Null for anything else ("2 kg", "half"). */
    fun count(item: Item): Int? {
        val q = item.quantity.trim()
        if (q.isEmpty()) return 1
        return q.toIntOrNull()?.takeIf { it > 0 }
    }

    /** The item with [count] on hand; a single one is shown without a number. */
    fun withCount(item: Item, count: Int): Item = item.copy(quantity = if (count <= 1) "" else count.toString())
}
