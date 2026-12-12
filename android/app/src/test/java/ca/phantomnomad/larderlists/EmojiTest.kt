package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.data.Category
import ca.phantomnomad.larderlists.data.Item
import ca.phantomnomad.larderlists.domain.Emoji
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmojiTest {

    @Test
    fun suggestsFromCommonNames() {
        assertEquals("🥕", Emoji.suggest("Carrots"))
        assertEquals("🍓", Emoji.suggest("strawberries"))
        assertEquals("🥚", Emoji.suggest("Eggs"))
        assertEquals("🥛", Emoji.suggest("2% milk"))
    }

    @Test
    fun phrasesBeatSingleWords() {
        assertEquals("🍦", Emoji.suggest("Ice cream"))
        assertEquals("🧃", Emoji.suggest("Apple juice"))
        assertEquals("🐱", Emoji.suggest("Cat food"))
        assertEquals("🍍", Emoji.suggest("Pineapple"))
    }

    @Test
    fun shortWordsNeedWholeWords() {
        assertNull(Emoji.suggest("Bunch of something"))
        assertEquals("🍞", Emoji.suggest("Buns"))
        assertEquals("🌭", Emoji.suggest("Hot dog buns"))
        assertNull(Emoji.suggest("Zzyzx"))
    }

    @Test
    fun aisleDefaultsAndItemFallback() {
        val dairy = Category("d", "Dairy and Eggs", 10)
        assertEquals("🥛", Emoji.forAisle(dairy))
        assertEquals("🧀", Emoji.forAisle(dairy.copy(icon = "🧀")))
        assertEquals("🧺", Emoji.forAisle(Category("x", "Garden centre", 99)))
        val plain = Item(id = "i", listId = "l", parentId = null, name = "Thing", categoryId = "d")
        assertEquals("🥛", Emoji.forItem(plain, dairy))
        assertEquals("🎂", Emoji.forItem(plain.copy(icon = "🎂"), dairy))
        assertEquals("", Emoji.forItem(plain, null))
    }
}

class AisleSuggestionTest {

    @Test
    fun suggestsTheUsualAisle() {
        assertEquals("Produce", Emoji.suggestAisleName("Carrots"))
        assertEquals("Produce", Emoji.suggestAisleName("Bagged salad"))
        assertEquals("Dairy and Eggs", Emoji.suggestAisleName("2% milk"))
        assertEquals("Pet", Emoji.suggestAisleName("Cat food"))
        assertEquals("Produce", Emoji.suggestAisleName("Blueberries"))
    }

    @Test
    fun lastWordWins() {
        assertEquals("Canned and Dry Goods", Emoji.suggestAisleName("Chicken soup"))
        assertEquals("Beverages", Emoji.suggestAisleName("Iced tea"))
    }

    @Test
    fun frozenOverridesTheAisle() {
        assertEquals("Frozen", Emoji.suggestAisleName("Frozen peas"))
        assertEquals("🫛", Emoji.suggest("Frozen peas"))
        assertEquals("Frozen", Emoji.suggestAisleName("Frozen dinners"))
    }

    @Test
    fun giftsHaveNoAisle() {
        assertEquals(null, Emoji.suggestAisleName("Board game"))
        assertEquals("🎲", Emoji.suggest("Board game"))
    }
}
