package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.data.Item
import ca.phantomnomad.larderlists.data.formatPrice
import ca.phantomnomad.larderlists.data.parsePrice
import ca.phantomnomad.larderlists.domain.ScanMatching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanMatchingTest {

    private fun item(name: String, done: Boolean = false, parent: String? = null) =
        Item(id = name, listId = "l", parentId = parent, name = name, done = done)

    private val list = listOf(
        item("Milk"),
        item("Cat food"),
        item("Food"),
        item("Eggs"),
        item("Bread", done = true),
        item("Salmon", parent = "Cat food"),
    )

    private fun match(vararg names: String) = ScanMatching.findOnList(list, "l", names.toList())?.name

    @Test
    fun exactNameWins() = assertEquals("Milk", match("milk"))

    @Test
    fun itemWordsInsideProductName() {
        assertEquals("Milk", match("2% Partly Skimmed Milk"))
        assertEquals("Eggs", match("Large white egg"))
    }

    @Test
    fun mostSpecificItemWins() = assertEquals("Cat food", match("Friskies Salmon Pâté Cat Food"))

    @Test
    fun boughtItemsAndSubItemsAreIgnored() {
        assertNull(match("Whole wheat bread"))
        assertEquals("Cat food", match("Salmon cat food"))
    }

    @Test
    fun householdNameIsTriedBeforeTheDatabaseName() =
        assertEquals("Food", match("Food", "Friskies Salmon Pâté Cat Food"))

    @Test
    fun noMatch() = assertNull(match("Dish soap"))

    @Test
    fun prices() {
        assertEquals(649L, parsePrice("6.49"))
        assertEquals(649L, parsePrice("$6.49"))
        assertEquals(649L, parsePrice("6,49"))
        assertEquals(600L, parsePrice("6"))
        assertNull(parsePrice("six"))
        assertNull(parsePrice(""))
        assertEquals("$6.49", formatPrice(649))
        assertEquals("$0.05", formatPrice(5))
    }
}
