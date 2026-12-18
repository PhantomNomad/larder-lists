package ca.phantomnomad.larderlists.domain

import ca.phantomnomad.larderlists.data.Item

/** Finds which item on a list a scanned product is. */
object ScanMatching {

    /**
     * The unbought, top-level item on [listId] that a product called any of [names] most likely is.
     * An exact name wins. Otherwise an item matches when every word of its name appears in the
     * product's name ("Milk" matches "2% Partly Skimmed Milk"), and the most specific such item
     * wins ("Cat food" beats "Food").
     */
    fun findOnList(items: List<Item>, listId: String, names: List<String>): Item? {
        val candidates = items.filter { it.listId == listId && it.parentId == null && !it.done }
        val keys = names.map { nameKey(it) }.filter { it.isNotEmpty() }
        if (candidates.isEmpty() || keys.isEmpty()) return null

        for (key in keys) {
            candidates.firstOrNull { nameKey(it.name) == key }?.let { return it }
        }
        for (key in keys) {
            val productWords = words(key).toSet()
            candidates
                .filter { item ->
                    val itemWords = words(nameKey(item.name))
                    itemWords.isNotEmpty() && itemWords.all { it in productWords }
                }
                .maxByOrNull { words(nameKey(it.name)).size }
                ?.let { return it }
        }
        return null
    }

    /** Words in singular form, so "eggs" matches "egg" and "berries" matches "berry". */
    fun words(text: String): List<String> =
        text.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.map { singular(it) }

    private fun singular(word: String): String = when {
        word.length > 4 && word.endsWith("ies") -> word.dropLast(3) + "y"
        word.length > 4 && word.endsWith("oes") -> word.dropLast(2)
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }
}
