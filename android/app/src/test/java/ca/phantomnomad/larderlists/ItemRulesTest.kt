package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.data.Category
import ca.phantomnomad.larderlists.data.Item
import ca.phantomnomad.larderlists.domain.CheckState
import ca.phantomnomad.larderlists.domain.buildSections
import ca.phantomnomad.larderlists.domain.checkState
import ca.phantomnomad.larderlists.domain.nameKey
import ca.phantomnomad.larderlists.domain.toggleChild
import ca.phantomnomad.larderlists.domain.toggleParent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemRulesTest {

    private fun item(id: String, parent: String? = null, done: Boolean = false, category: String? = null, order: Long = 0) =
        Item(id = id, listId = "list", parentId = parent, name = id, categoryId = category, done = done, sortOrder = order)

    @Test
    fun plainItemFollowsItsOwnDoneFlag() {
        assertEquals(CheckState.NONE, checkState(item("milk"), emptyList()))
        assertEquals(CheckState.ALL, checkState(item("milk", done = true), emptyList()))
    }

    @Test
    fun parentShowsDashWhenSomeSubItemsBought() {
        val cat = item("catfood")
        val kids = listOf(item("salmon", "catfood", done = true), item("turkey", "catfood"))
        assertEquals(CheckState.PARTIAL, checkState(cat, kids))
    }

    @Test
    fun tappingPartialParentChecksEverything() {
        val cat = item("catfood")
        val kids = listOf(item("salmon", "catfood", done = true), item("turkey", "catfood"))
        val changed = toggleParent(cat, kids)
        assertTrue(changed.all { it.done })
        assertEquals(3, changed.size)
    }

    @Test
    fun tappingFullyBoughtParentUnchecksEverything() {
        val cat = item("catfood", done = true)
        val kids = listOf(item("salmon", "catfood", done = true), item("turkey", "catfood", done = true))
        assertTrue(toggleParent(cat, kids).none { it.done })
    }

    @Test
    fun checkingLastSubItemMarksParentDone() {
        val cat = item("catfood")
        val salmon = item("salmon", "catfood", done = true)
        val turkey = item("turkey", "catfood")
        val changed = toggleChild(cat, listOf(salmon, turkey), turkey).associateBy { it.id }
        assertTrue(changed.getValue("turkey").done)
        assertTrue(changed.getValue("catfood").done)
    }

    @Test
    fun uncategorizedComesFirstThenAisleOrderAndEmptyAislesAreHidden() {
        val categories = listOf(Category("dairy", "Dairy", 20), Category("produce", "Produce", 10), Category("deli", "Deli", 15))
        val items = listOf(
            item("milk", category = "dairy"),
            item("apples", category = "produce"),
            item("mystery"),
            item("ghost", category = "deleted-category"),
        )
        val sections = buildSections(items, categories, grouped = true)
        assertEquals(listOf("Uncategorized", "Produce", "Dairy"), sections.map { it.title })
        assertEquals(listOf("mystery", "ghost").sorted(), sections[0].items.map { it.id }.sorted())
    }

    @Test
    fun ungroupedListIsOneSectionInSortOrder() {
        val items = listOf(item("b", order = 2), item("a", order = 1))
        val sections = buildSections(items, emptyList(), grouped = false)
        assertEquals(1, sections.size)
        assertEquals(null, sections[0].title)
        assertEquals(listOf("a", "b"), sections[0].items.map { it.id })
    }

    @Test
    fun nameKeyIgnoresCaseAndSpaces() {
        assertEquals(nameKey("milk"), nameKey("  Milk "))
    }
}
