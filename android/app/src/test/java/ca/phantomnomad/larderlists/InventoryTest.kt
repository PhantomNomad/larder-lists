package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.data.Item
import ca.phantomnomad.larderlists.domain.Inventory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InventoryTest {

    private fun item(quantity: String) = Item(id = "i", listId = "l", parentId = null, name = "Peas", quantity = quantity)

    @Test
    fun blankMeansOne() = assertEquals(1, Inventory.count(item("")))

    @Test
    fun plainNumbersCount() = assertEquals(3, Inventory.count(item(" 3 ")))

    @Test
    fun otherQuantitiesDoNotCount() {
        assertNull(Inventory.count(item("2 kg")))
        assertNull(Inventory.count(item("0")))
    }

    @Test
    fun oneIsShownWithoutANumber() {
        assertEquals("", Inventory.withCount(item("2"), 1).quantity)
        assertEquals("4", Inventory.withCount(item(""), 4).quantity)
    }
}
