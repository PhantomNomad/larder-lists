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
        assertEquals("Pantry Staples", Emoji.suggestAisleName("Chicken soup"))
        assertEquals("Beverages", Emoji.suggestAisleName("Iced tea"))
    }

    @Test
    fun frozenOverridesTheAisle() {
        assertEquals("Frozen Foods", Emoji.suggestAisleName("Frozen peas"))
        assertEquals("🫛", Emoji.suggest("Frozen peas"))
        assertEquals("Frozen Foods", Emoji.suggestAisleName("Frozen dinners"))
    }

    @Test
    fun walmartSections() {
        assertEquals("Breakfast and Cereal", Emoji.suggestAisleName("Cheerios cereal"))
        assertEquals("Candy", Emoji.suggestAisleName("Chocolate bar"))
        assertEquals("Alcohol", Emoji.suggestAisleName("Red wine"))
        assertEquals("Bread and Bakery", Emoji.suggestAisleName("Bagels"))
    }

    @Test
    fun fallsBackToABroaderAisle() {
        // A household without a Breakfast and Cereal aisle still gets cereal into the pantry.
        val names = Emoji.suggestAisleNames("Cereal")
        assertEquals("Breakfast and Cereal", names.first())
        assertEquals(true, "Pantry Staples" in names)
        assertEquals(true, "Canned and Dry Goods" in names)
    }

    @Test
    fun giftsHaveNoAisle() {
        assertEquals(null, Emoji.suggestAisleName("Gift card"))
        assertEquals("💌", Emoji.suggest("Gift card"))
    }

    @Test
    fun generalMerchandise() {
        assertEquals("Toys", Emoji.suggestAisleName("Board game"))
        assertEquals("Clothes", Emoji.suggestAisleName("Wool socks"))
        assertEquals("Electronics", Emoji.suggestAisleName("USB-C charger"))
        assertEquals("Electronics", Emoji.suggestAisleName("AA batteries"))
        assertEquals("Camping", Emoji.suggestAisleName("Propane"))
        assertEquals("Automotive", Emoji.suggestAisleName("Windshield washer fluid"))
        assertEquals("Seasonal", Emoji.suggestAisleName("Wrapping paper"))
        assertEquals("Pantry Staples", Emoji.suggestAisleName("Olive oil"))
        assertEquals("Automotive", Emoji.suggestAisleName("Motor oil"))
    }
}
