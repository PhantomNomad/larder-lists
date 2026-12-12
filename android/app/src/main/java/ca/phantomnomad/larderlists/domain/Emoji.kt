package ca.phantomnomad.larderlists.domain

import ca.phantomnomad.larderlists.data.Category
import ca.phantomnomad.larderlists.data.DEFAULT_CATEGORIES
import ca.phantomnomad.larderlists.data.Item

/**
 * Emoji and aisle suggestions for items, aisle emoji, and the picker's choices.
 * Aisles are named by the default aisle names, so suggestions work for any list that uses them.
 */
object Emoji {

    // Default aisle names, as in DEFAULT_CATEGORIES.
    private const val PRODUCE = "Produce"
    private const val BAKERY = "Bakery"
    private const val DELI = "Deli"
    private const val MEAT = "Meat and Seafood"
    private const val DAIRY = "Dairy and Eggs"
    private const val FROZEN = "Frozen"
    private const val BAKING = "Baking"
    private const val PANTRY = "Canned and Dry Goods"
    private const val SNACKS = "Snacks"
    private const val DRINKS = "Beverages"
    private const val HOUSEHOLD = "Household"
    private const val PET = "Pet"
    private const val PHARMACY = "Pharmacy"

    /** What a word or phrase suggests: an emoji, and the default aisle it usually lives in (if any). */
    data class Suggestion(val emoji: String, val aisle: String?)

    private fun s(emoji: String, aisle: String?) = Suggestion(emoji, aisle)

    private val aisleDefaults: Map<String, String> =
        DEFAULT_CATEGORIES.associate { (name, icon) -> nameKey(name) to icon }

    /** An aisle's emoji: its own, or the default for its name, or a basket. */
    fun forAisle(category: Category?): String {
        if (category == null) return ""
        return category.icon.ifBlank { aisleDefaults[nameKey(category.name)] ?: "🧺" }
    }

    /** What to show beside an item: its own emoji, else its aisle's, else nothing. */
    fun forItem(item: Item, aisle: Category?): String = item.icon.ifBlank { forAisle(aisle) }

    /** Phrases are checked first, so "ice cream" beats "cream" and "peanut butter" beats "butter". */
    private val phrases = listOf(
        "ice cream" to s("🍦", FROZEN), "sour cream" to s("🥛", DAIRY), "whipping cream" to s("🥛", DAIRY),
        "cream cheese" to s("🧀", DAIRY), "cottage cheese" to s("🧀", DAIRY),
        "peanut butter" to s("🥜", PANTRY), "maple syrup" to s("🍁", PANTRY), "olive oil" to s("🫒", PANTRY),
        "chocolate chip" to s("🍪", BAKING), "baking soda" to s("🧂", BAKING), "baking powder" to s("🧂", BAKING),
        "cake mix" to s("🍰", BAKING), "icing sugar" to s("🍬", BAKING), "brown sugar" to s("🍬", BAKING),
        "hot dog bun" to s("🌭", BAKERY), "hamburger bun" to s("🍔", BAKERY), "hot dog" to s("🌭", MEAT),
        "ground beef" to s("🥩", MEAT), "chicken breast" to s("🍗", MEAT),
        "green onion" to s("🧅", PRODUCE), "sweet potato" to s("🍠", PRODUCE), "bell pepper" to s("🫑", PRODUCE),
        "orange juice" to s("🧃", DRINKS), "apple juice" to s("🧃", DRINKS), "sparkling water" to s("💧", DRINKS),
        "granola bar" to s("🍫", SNACKS),
        "toilet paper" to s("🧻", HOUSEHOLD), "paper towel" to s("🧻", HOUSEHOLD), "dish soap" to s("🧼", HOUSEHOLD),
        "hand soap" to s("🧼", HOUSEHOLD), "garbage bag" to s("🗑️", HOUSEHOLD), "trash bag" to s("🗑️", HOUSEHOLD),
        "plastic wrap" to s("🧻", HOUSEHOLD), "aluminum foil" to s("🧻", HOUSEHOLD),
        "cat food" to s("🐱", PET), "cat litter" to s("🐱", PET), "dog food" to s("🐶", PET), "dog treat" to s("🐶", PET),
    )

    /**
     * Single words. Short words (4 letters or fewer) must match a whole word or its plural, so "bun"
     * doesn't catch "bunch"; longer ones match the start of a word, so "strawberr" catches
     * strawberry and strawberries.
     */
    private val words = listOf(
        // Produce
        "pineapple" to s("🍍", PRODUCE), "apple" to s("🍎", PRODUCE), "banana" to s("🍌", PRODUCE),
        "orange" to s("🍊", PRODUCE), "lemon" to s("🍋", PRODUCE), "lime" to s("🍋", PRODUCE),
        "grapefruit" to s("🍊", PRODUCE), "grape" to s("🍇", PRODUCE), "strawberr" to s("🍓", PRODUCE),
        "raspberr" to s("🍓", PRODUCE), "blueberr" to s("🫐", PRODUCE), "berry" to s("🫐", PRODUCE), "berri" to s("🫐", PRODUCE),
        "cherr" to s("🍒", PRODUCE), "peach" to s("🍑", PRODUCE), "pear" to s("🍐", PRODUCE),
        "plum" to s("🍑", PRODUCE), "watermelon" to s("🍉", PRODUCE), "melon" to s("🍈", PRODUCE),
        "cantaloupe" to s("🍈", PRODUCE), "mango" to s("🥭", PRODUCE), "kiwi" to s("🥝", PRODUCE),
        "avocado" to s("🥑", PRODUCE), "tomato" to s("🍅", PRODUCE), "potato" to s("🥔", PRODUCE),
        "carrot" to s("🥕", PRODUCE), "corn" to s("🌽", PRODUCE), "cucumber" to s("🥒", PRODUCE),
        "zucchini" to s("🥒", PRODUCE), "squash" to s("🎃", PRODUCE), "pumpkin" to s("🎃", PRODUCE),
        "lettuce" to s("🥬", PRODUCE), "salad" to s("🥗", PRODUCE), "spinach" to s("🥬", PRODUCE),
        "kale" to s("🥬", PRODUCE), "cabbage" to s("🥬", PRODUCE), "celery" to s("🥬", PRODUCE),
        "broccoli" to s("🥦", PRODUCE), "cauliflower" to s("🥦", PRODUCE), "onion" to s("🧅", PRODUCE),
        "garlic" to s("🧄", PRODUCE), "ginger" to s("🫚", PRODUCE), "mushroom" to s("🍄", PRODUCE),
        "pepperoni" to s("🍕", DELI), "pepper" to s("🫑", PRODUCE), "pea" to s("🫛", PRODUCE),
        "herb" to s("🌿", PRODUCE), "cilantro" to s("🌿", PRODUCE), "parsley" to s("🌿", PRODUCE),
        "basil" to s("🌿", PRODUCE), "fruit" to s("🍎", PRODUCE), "vegetable" to s("🥦", PRODUCE),
        "veggie" to s("🥦", PRODUCE), "coconut" to s("🥥", PRODUCE),
        // Bakery
        "bread" to s("🍞", BAKERY), "loaf" to s("🍞", BAKERY), "bagel" to s("🥯", BAKERY),
        "bun" to s("🍞", BAKERY), "roll" to s("🍞", BAKERY), "croissant" to s("🥐", BAKERY),
        "tortilla" to s("🫓", BAKERY), "wrap" to s("🫓", BAKERY), "pita" to s("🫓", BAKERY),
        "naan" to s("🫓", BAKERY), "muffin" to s("🧁", BAKERY), "donut" to s("🍩", BAKERY),
        "doughnut" to s("🍩", BAKERY), "cake" to s("🍰", BAKERY), "pie" to s("🥧", BAKERY),
        // Deli
        "deli" to s("🥪", DELI), "salami" to s("🥓", DELI), "ham" to s("🍖", DELI),
        "hummus" to s("🫘", DELI), "sandwich" to s("🥪", DELI),
        // Meat and seafood
        "chicken" to s("🍗", MEAT), "turkey" to s("🦃", MEAT), "beef" to s("🥩", MEAT),
        "steak" to s("🥩", MEAT), "pork" to s("🥓", MEAT), "bacon" to s("🥓", MEAT),
        "sausage" to s("🌭", MEAT), "burger" to s("🍔", MEAT), "fish" to s("🐟", MEAT),
        "salmon" to s("🐟", MEAT), "cod" to s("🐟", MEAT), "shrimp" to s("🦐", MEAT),
        "prawn" to s("🦐", MEAT), "crab" to s("🦀", MEAT), "meatball" to s("🧆", MEAT), "meat" to s("🥩", MEAT),
        "hamburger" to s("🍔", MEAT),
        // Dairy and eggs
        "egg" to s("🥚", DAIRY), "milk" to s("🥛", DAIRY), "cream" to s("🥛", DAIRY),
        "butter" to s("🧈", DAIRY), "cheese" to s("🧀", DAIRY), "yogurt" to s("🥛", DAIRY),
        "yogourt" to s("🥛", DAIRY),
        // Frozen
        "fries" to s("🍟", FROZEN), "waffle" to s("🧇", FROZEN), "pizza" to s("🍕", FROZEN),
        "popsicle" to s("🍦", FROZEN), "ice" to s("🧊", FROZEN),
        // Baking
        "flour" to s("🌾", BAKING), "sugar" to s("🍬", BAKING), "yeast" to s("🍞", BAKING),
        "vanilla" to s("🍦", BAKING), "cocoa" to s("🍫", BAKING),
        // Canned and dry goods
        "rice" to s("🍚", PANTRY), "pasta" to s("🍝", PANTRY), "spaghetti" to s("🍝", PANTRY),
        "macaroni" to s("🍝", PANTRY), "noodle" to s("🍜", PANTRY), "cereal" to s("🥣", PANTRY),
        "oat" to s("🥣", PANTRY), "oatmeal" to s("🥣", PANTRY), "soup" to s("🥫", PANTRY),
        "bean" to s("🫘", PANTRY), "lentil" to s("🫘", PANTRY), "tuna" to s("🐟", PANTRY),
        "peanut" to s("🥜", PANTRY), "nut" to s("🥜", PANTRY), "almond" to s("🥜", PANTRY),
        "honey" to s("🍯", PANTRY), "jam" to s("🍓", PANTRY), "ketchup" to s("🍅", PANTRY),
        "mustard" to s("🌭", PANTRY), "mayo" to s("🥚", PANTRY), "mayonnaise" to s("🥚", PANTRY),
        "sauce" to s("🥫", PANTRY), "salsa" to s("🍅", PANTRY), "salt" to s("🧂", PANTRY),
        "spice" to s("🧂", PANTRY), "oil" to s("🫒", PANTRY), "vinegar" to s("🫙", PANTRY),
        "taco" to s("🌮", PANTRY),
        // Snacks
        "chip" to s("🍟", SNACKS), "popcorn" to s("🍿", SNACKS), "pretzel" to s("🥨", SNACKS),
        "cracker" to s("🍘", SNACKS), "cookie" to s("🍪", SNACKS), "chocolate" to s("🍫", SNACKS),
        "candy" to s("🍬", SNACKS), "gum" to s("🍬", SNACKS),
        // Beverages
        "coffee" to s("☕", DRINKS), "tea" to s("🍵", DRINKS), "juice" to s("🧃", DRINKS),
        "water" to s("💧", DRINKS), "pop" to s("🥤", DRINKS), "soda" to s("🥤", DRINKS),
        "beer" to s("🍺", DRINKS), "wine" to s("🍷", DRINKS),
        // Household
        "soap" to s("🧼", HOUSEHOLD), "detergent" to s("🧺", HOUSEHOLD), "laundry" to s("🧺", HOUSEHOLD),
        "sponge" to s("🧽", HOUSEHOLD), "batter" to s("🔋", HOUSEHOLD), "candle" to s("🕯️", HOUSEHOLD),
        "bulb" to s("💡", HOUSEHOLD), "garbage" to s("🗑️", HOUSEHOLD), "trash" to s("🗑️", HOUSEHOLD),
        "foil" to s("🧻", HOUSEHOLD), "napkin" to s("🧻", HOUSEHOLD), "tissue" to s("🤧", HOUSEHOLD),
        "bleach" to s("🧴", HOUSEHOLD), "cleaner" to s("🧴", HOUSEHOLD),
        // Pharmacy
        "shampoo" to s("🧴", PHARMACY), "conditioner" to s("🧴", PHARMACY), "lotion" to s("🧴", PHARMACY),
        "sunscreen" to s("🧴", PHARMACY), "toothpaste" to s("🪥", PHARMACY), "toothbrush" to s("🪥", PHARMACY),
        "floss" to s("🪥", PHARMACY), "deodorant" to s("🧴", PHARMACY), "medicine" to s("💊", PHARMACY),
        "vitamin" to s("💊", PHARMACY), "bandage" to s("🩹", PHARMACY), "diaper" to s("👶", PHARMACY),
        // Pet
        "litter" to s("🐱", PET), "kibble" to s("🐶", PET),
        // Gifts and everything else (no usual aisle)
        "gift" to s("🎁", null), "card" to s("💌", null), "book" to s("📚", null), "toy" to s("🧸", null),
        "game" to s("🎲", null), "sock" to s("🧦", null), "shirt" to s("👕", null), "flower" to s("💐", HOUSEHOLD),
        "plant" to s("🪴", null), "wrapping" to s("🎀", null),
    )

    private fun matches(token: String, word: String): Boolean =
        if (word.length <= 4) token == word || token == word + "s" || token == word + "es"
        else token.startsWith(word)

    /**
     * Best suggestion for an item name. Phrases first; otherwise the *last* word that matches,
     * because the noun usually comes last ("chicken soup" is soup, "bagged salad" is salad).
     * Anything with "frozen" in it goes to the Frozen aisle.
     */
    fun suggestFor(name: String): Suggestion? {
        val key = nameKey(name)
        if (key.isEmpty()) return null
        val tokens = key.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        val frozen = tokens.any { it == "frozen" }

        val found = phrases.firstOrNull { (phrase, _) -> key.contains(phrase) }?.second
            ?: tokens.asReversed().firstNotNullOfOrNull { token ->
                if (token == "frozen") null
                else words.firstOrNull { (word, _) -> matches(token, word) }?.second
            }

        return when {
            found == null && frozen -> Suggestion("❄️", FROZEN)
            found == null -> null
            frozen -> found.copy(aisle = FROZEN)
            else -> found
        }
    }

    /** Suggested emoji for a name, or null. */
    fun suggest(name: String): String? = suggestFor(name)?.emoji

    /** Suggested default aisle name for an item name ("Produce"), or null. */
    fun suggestAisleName(name: String): String? = suggestFor(name)?.aisle

    /** Choices in the emoji picker, roughly grouped like a store. */
    val picker = listOf(
        "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🥑",
        "🍅", "🥕", "🌽", "🥒", "🥬", "🥗", "🥦", "🧅", "🧄", "🥔", "🍠", "🍄", "🫑", "🫛", "🌿", "🎃",
        "🫒", "🌶️", "🫘", "🥜", "🫚",
        "🍞", "🥖", "🥯", "🥐", "🫓", "🧁", "🍰", "🥧", "🍪", "🍩", "🌾", "🧂", "🍯", "🍁",
        "🥛", "🧀", "🧈", "🥚", "🍦", "🍨", "🧇", "🧊",
        "🥩", "🍗", "🍖", "🥓", "🌭", "🍔", "🐟", "🦐", "🦀", "🦃",
        "🍚", "🍝", "🍜", "🥣", "🥫", "🫙", "🍕", "🌮", "🥪", "🍳",
        "🍿", "🥨", "🍘", "🍟", "🍫", "🍬", "🍭",
        "☕", "🍵", "🧃", "🥤", "💧", "🍺", "🍷",
        "❄️", "🧻", "🧼", "🧽", "🧺", "🧴", "🪥", "🗑️", "💡", "🔋", "🕯️",
        "💊", "🩹", "🤧", "👶", "🐱", "🐶", "🐾",
        "🎁", "🎀", "💌", "📚", "🧸", "🎲", "🧦", "👕", "💐", "🪴", "🛠️", "🛒",
    ).distinct()
}
