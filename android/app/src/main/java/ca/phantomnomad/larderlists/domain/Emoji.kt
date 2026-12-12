package ca.phantomnomad.larderlists.domain

import ca.phantomnomad.larderlists.data.Category
import ca.phantomnomad.larderlists.data.DEFAULT_CATEGORIES
import ca.phantomnomad.larderlists.data.Item

/** Emoji for aisles and items: defaults, suggestions from item names, and the picker's choices. */
object Emoji {

    private val aisleDefaults: Map<String, String> =
        DEFAULT_CATEGORIES.associate { (name, icon) -> nameKey(name) to icon }

    /** An aisle's emoji: its own, or the default for its name, or a basket. */
    fun forAisle(category: Category?): String {
        if (category == null) return ""
        return category.icon.ifBlank { aisleDefaults[nameKey(category.name)] ?: "🧺" }
    }

    /** What to show beside an item: its own emoji, else its aisle's, else nothing. */
    fun forItem(item: Item, aisle: Category?): String = item.icon.ifBlank { forAisle(aisle) }

    /** Phrases checked first, so "ice cream" wins over "cream" and "apple juice" over "apple". */
    private val phrases = listOf(
        "ice cream" to "🍦", "sour cream" to "🥛", "whipping cream" to "🥛", "cream cheese" to "🧀",
        "peanut butter" to "🥜", "chocolate chip" to "🍪", "hot dog" to "🌭", "green onion" to "🧅",
        "sweet potato" to "🍠", "bell pepper" to "🫑", "orange juice" to "🧃", "apple juice" to "🧃",
        "toilet paper" to "🧻", "paper towel" to "🧻", "dish soap" to "🧼", "hand soap" to "🧼",
        "cat food" to "🐱", "cat litter" to "🐱", "dog food" to "🐶", "dog treat" to "🐶",
        "maple syrup" to "🍁", "olive oil" to "🫒", "garbage bag" to "🗑️", "trash bag" to "🗑️",
    )

    /**
     * Single words. Short words (4 letters or fewer) must match exactly or as a plural, so "bun"
     * doesn't catch "bunch"; longer ones match the start of a word, so "strawberr" catches both
     * strawberry and strawberries.
     */
    private val words = listOf(
        // Produce
        "pineapple" to "🍍", "apple" to "🍎", "banana" to "🍌", "orange" to "🍊", "lemon" to "🍋",
        "lime" to "🍋", "grape" to "🍇", "strawberr" to "🍓", "raspberr" to "🍓", "blueberr" to "🫐",
        "cherr" to "🍒", "peach" to "🍑", "pear" to "🍐", "watermelon" to "🍉", "melon" to "🍈",
        "mango" to "🥭", "kiwi" to "🥝", "avocado" to "🥑", "tomato" to "🍅", "potato" to "🥔",
        "carrot" to "🥕", "corn" to "🌽", "cucumber" to "🥒", "lettuce" to "🥬", "spinach" to "🥬",
        "kale" to "🥬", "cabbage" to "🥬", "celery" to "🥬", "broccoli" to "🥦", "onion" to "🧅",
        "garlic" to "🧄", "mushroom" to "🍄", "pepper" to "🫑", "coconut" to "🥥", "olive" to "🫒",
        // Bakery and baking
        "bread" to "🍞", "loaf" to "🍞", "bagel" to "🥯", "bun" to "🍞", "croissant" to "🥐",
        "tortilla" to "🫓", "pita" to "🫓", "muffin" to "🧁", "cupcake" to "🧁", "cake" to "🍰",
        "pie" to "🥧", "cookie" to "🍪", "flour" to "🌾", "sugar" to "🍬", "yeast" to "🍞",
        // Dairy and eggs
        "egg" to "🥚", "milk" to "🥛", "cream" to "🥛", "butter" to "🧈", "cheese" to "🧀",
        "yogurt" to "🥛", "yogourt" to "🥛",
        // Meat and fish
        "chicken" to "🍗", "turkey" to "🦃", "beef" to "🥩", "steak" to "🥩", "pork" to "🥓",
        "bacon" to "🥓", "ham" to "🍖", "sausage" to "🌭", "burger" to "🍔", "fish" to "🐟",
        "salmon" to "🐟", "tuna" to "🐟", "cod" to "🐟", "shrimp" to "🦐", "prawn" to "🦐", "crab" to "🦀",
        // Pantry
        "rice" to "🍚", "pasta" to "🍝", "spaghetti" to "🍝", "macaroni" to "🍝", "noodle" to "🍜",
        "cereal" to "🥣", "oat" to "🥣", "oatmeal" to "🥣", "soup" to "🥫", "bean" to "🫘",
        "peanut" to "🥜", "nut" to "🥜", "almond" to "🥜", "honey" to "🍯", "jam" to "🍓",
        "ketchup" to "🍅", "salt" to "🧂", "spice" to "🧂", "oil" to "🫒", "pizza" to "🍕",
        "taco" to "🌮", "sandwich" to "🥪",
        // Snacks and drinks
        "chip" to "🍟", "popcorn" to "🍿", "pretzel" to "🥨", "cracker" to "🍘", "chocolate" to "🍫",
        "candy" to "🍬", "coffee" to "☕", "tea" to "🍵", "juice" to "🧃", "water" to "💧",
        "pop" to "🥤", "soda" to "🥤", "beer" to "🍺", "wine" to "🍷",
        // Household and pharmacy
        "soap" to "🧼", "detergent" to "🧺", "laundry" to "🧺", "shampoo" to "🧴", "lotion" to "🧴",
        "toothpaste" to "🪥", "toothbrush" to "🪥", "sponge" to "🧽", "batter" to "🔋",
        "candle" to "🕯️", "bulb" to "💡", "garbage" to "🗑️", "trash" to "🗑️", "tissue" to "🤧",
        "diaper" to "👶", "medicine" to "💊", "vitamin" to "💊", "bandage" to "🩹",
        // Gifts and everything else
        "gift" to "🎁", "card" to "💌", "book" to "📚", "toy" to "🧸", "game" to "🎲",
        "sock" to "🧦", "shirt" to "👕", "flower" to "💐", "plant" to "🪴", "wrapping" to "🎀",
    )

    /** Suggests an emoji from an item's name, or null if nothing obvious matches. */
    fun suggest(name: String): String? {
        val key = nameKey(name)
        if (key.isEmpty()) return null
        phrases.firstOrNull { (phrase, _) -> key.contains(phrase) }?.let { return it.second }
        val tokens = key.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        for ((word, emoji) in words) {
            val hit = tokens.any { token ->
                if (word.length <= 4) token == word || token == word + "s" || token == word + "es"
                else token.startsWith(word)
            }
            if (hit) return emoji
        }
        return null
    }

    /** Choices in the emoji picker, roughly grouped like a store. */
    val picker = listOf(
        "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🥑",
        "🍅", "🥕", "🌽", "🥒", "🥬", "🥦", "🧅", "🧄", "🥔", "🍠", "🍄", "🫑", "🫒", "🌶️", "🫘", "🥜",
        "🍞", "🥖", "🥯", "🥐", "🫓", "🧁", "🍰", "🥧", "🍪", "🍩", "🌾", "🧂", "🍯", "🍁",
        "🥛", "🧀", "🧈", "🥚", "🍦", "🍨",
        "🥩", "🍗", "🍖", "🥓", "🌭", "🍔", "🐟", "🦐", "🦀", "🦃",
        "🍚", "🍝", "🍜", "🥣", "🥫", "🍕", "🌮", "🥪", "🍳",
        "🍿", "🥨", "🍘", "🍟", "🍫", "🍬", "🍭",
        "☕", "🍵", "🧃", "🥤", "💧", "🍺", "🍷", "🧊",
        "❄️", "🧻", "🧼", "🧽", "🧺", "🧴", "🪥", "🗑️", "💡", "🔋", "🕯️",
        "💊", "🩹", "🤧", "👶", "🐱", "🐶", "🐾",
        "🎁", "🎀", "💌", "📚", "🧸", "🎲", "🧦", "👕", "💐", "🪴", "🛠️", "🛒", "🧺",
    ).distinct()
}
