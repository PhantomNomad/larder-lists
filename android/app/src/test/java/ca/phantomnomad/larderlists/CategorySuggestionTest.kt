package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.domain.Emoji
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Open Food Facts categories (as it sends them, general first) turned into an aisle. */
class CategorySuggestionTest {

    private fun aisle(vararg categories: String) = Emoji.suggestFromCategories(categories.toList())?.aisles?.firstOrNull()

    @Test
    fun cheeseIsDairy() = assertEquals(
        "Dairy and Eggs",
        aisle("en:dairies", "en:fermented-foods", "en:fermented-milk-products", "en:cheeses"),
    )

    @Test
    fun pieFillingIsBaking() = assertEquals(
        "Baking Supplies",
        aisle("en:plant-based-foods-and-beverages", "en:plant-based-foods", "en:fruits-and-vegetables-based-foods", "en:pie-fillings"),
    )

    @Test
    fun chipsAreSnacks() = assertEquals(
        "Snacks",
        aisle("en:plant-based-foods-and-beverages", "en:snacks", "en:salty-snacks", "en:crisps", "en:potato-crisps"),
    )

    @Test
    fun juiceIsADrinkNotProduce() = assertEquals(
        "Beverages",
        aisle("en:plant-based-foods-and-beverages", "en:beverages", "en:fruit-based-beverages", "en:fruit-juices", "en:orange-juices"),
    )

    @Test
    fun frozenWinsOverEverything() = assertEquals(
        "Frozen Foods",
        aisle("en:meals", "en:pizzas", "en:frozen-foods", "en:frozen-pizzas"),
    )

    @Test
    fun cannedVegetablesArePantry() = assertEquals(
        "Pantry Staples",
        aisle("en:plant-based-foods", "en:canned-foods", "en:canned-vegetables", "en:canned-corn"),
    )

    @Test
    fun macaroniIsPantry() = assertEquals("Pantry Staples", aisle("en:meals", "en:pasta-dishes", "en:macaroni-and-cheese"))

    @Test
    fun beerIsAlcohol() = assertEquals("Alcohol", aisle("en:beverages", "en:alcoholic-beverages", "en:beers"))

    @Test
    fun nothingUsefulIsNull() = assertNull(aisle("en:plant-based-foods-and-beverages", "fr:quelque-chose"))
}
