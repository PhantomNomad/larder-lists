package ca.phantomnomad.larderlists.domain

import ca.phantomnomad.larderlists.data.Category
import ca.phantomnomad.larderlists.data.DEFAULT_CATEGORIES
import ca.phantomnomad.larderlists.data.Item

/**
 * Emoji and aisle suggestions for items, aisle emoji, and the picker's choices.
 * Aisles are named by the default aisle names, so suggestions work for any list that uses them.
 */
object Emoji {

    // Aisles, as the names a household might use for them, best first. A suggestion matches the
    // first of these names that the list's household actually has. Some fall back to a broader
    // aisle: cereal goes to Pantry Staples if there's no Breakfast and Cereal aisle.
    private val PRODUCE = listOf("Produce")
    private val BAKERY = listOf("Bread and Bakery", "Bakery")
    private val DELI = listOf("Deli")
    private val MEAT = listOf("Meat and Seafood", "Meat")
    private val DAIRY = listOf("Dairy and Eggs", "Dairy")
    private val FROZEN = listOf("Frozen Foods", "Frozen")
    private val BAKING = listOf("Baking Supplies", "Baking")
    private val PANTRY = listOf("Pantry Staples", "Canned and Dry Goods", "Pantry")
    private val BREAKFAST = listOf("Breakfast and Cereal", "Breakfast") + PANTRY
    private val SNACKS = listOf("Snacks")
    private val CANDY = listOf("Candy") + SNACKS
    private val DRINKS = listOf("Beverages", "Drinks")
    private val ALCOHOL = listOf("Alcohol", "Beer and Wine") + DRINKS
    private val HOUSEHOLD = listOf("Household")
    private val PET = listOf("Pet", "Pets")
    private val PHARMACY = listOf("Pharmacy", "Health and Beauty")
    private val CLOTHES = listOf("Clothes", "Clothing", "Apparel")
    private val ELECTRONICS = listOf("Electronics")
    private val TOYS = listOf("Toys")
    private val SPORTS = listOf("Sporting Goods", "Sports")
    private val CAMPING = listOf("Camping") + SPORTS
    private val AUTOMOTIVE = listOf("Automotive", "Auto")
    private val SEASONAL = listOf("Seasonal", "Holiday")

    /** What a word or phrase suggests: an emoji, and the aisle names it usually lives under (best first). */
    data class Suggestion(val emoji: String, val aisles: List<String>)

    private fun s(emoji: String, aisles: List<String>?) = Suggestion(emoji, aisles.orEmpty())

    private val aisleDefaults: Map<String, String> =
        DEFAULT_CATEGORIES.associate { (name, icon) -> nameKey(name) to icon } + mapOf(
            // Names used before the Walmart-style layout.
            "bakery" to "🍞", "frozen" to "❄️", "baking" to "🧁", "canned and dry goods" to "🥫",
        )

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
        // Candy bars named only by brand.
        "coffee crisp" to s("🍫", CANDY), "kit kat" to s("🍫", CANDY), "oh henry" to s("🍫", CANDY),
        "mr big" to s("🍫", CANDY), "jelly bean" to s("🍬", CANDY), "peanut butter cup" to s("🍫", CANDY),
        "peanut butter" to s("🥜", PANTRY), "maple syrup" to s("🍁", BREAKFAST), "pancake mix" to s("🥞", BREAKFAST), "olive oil" to s("🫒", PANTRY),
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
        "motor oil" to s("🛢️", AUTOMOTIVE), "washer fluid" to s("🚗", AUTOMOTIVE), "windshield washer" to s("🚗", AUTOMOTIVE),
        "phone case" to s("📱", ELECTRONICS), "sleeping bag" to s("⛺", CAMPING), "bug spray" to s("🦟", CAMPING),
        "christmas light" to s("🎄", SEASONAL), "wrapping paper" to s("🎁", SEASONAL), "gift bag" to s("🎁", SEASONAL),
        "board game" to s("🎲", TOYS),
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
        "macaroni" to s("🍝", PANTRY), "noodle" to s("🍜", PANTRY), "cereal" to s("🥣", BREAKFAST),
        "oat" to s("🥣", BREAKFAST), "oatmeal" to s("🥣", BREAKFAST),
        "pancake" to s("🥞", BREAKFAST), "syrup" to s("🍁", BREAKFAST), "granola" to s("🥣", BREAKFAST), "soup" to s("🥫", PANTRY),
        "bean" to s("🫘", PANTRY), "lentil" to s("🫘", PANTRY), "tuna" to s("🐟", PANTRY),
        "peanut" to s("🥜", PANTRY), "nut" to s("🥜", PANTRY), "almond" to s("🥜", PANTRY),
        "honey" to s("🍯", PANTRY), "jam" to s("🍓", PANTRY), "ketchup" to s("🍅", PANTRY),
        "mustard" to s("🌭", PANTRY), "mayo" to s("🥚", PANTRY), "mayonnaise" to s("🥚", PANTRY),
        "sauce" to s("🥫", PANTRY), "salsa" to s("🍅", PANTRY), "salt" to s("🧂", PANTRY),
        "spice" to s("🧂", PANTRY), "oil" to s("🫒", PANTRY), "vinegar" to s("🫙", PANTRY),
        "taco" to s("🌮", PANTRY),
        // Snacks
        "chip" to s("🍟", SNACKS), "popcorn" to s("🍿", SNACKS), "pretzel" to s("🥨", SNACKS),
        "cracker" to s("🍘", SNACKS), "cookie" to s("🍪", SNACKS), "chocolate" to s("🍫", CANDY),
        "candy" to s("🍬", CANDY), "gum" to s("🍬", CANDY), "mint" to s("🍬", CANDY),
        "gummy" to s("🍬", CANDY), "gummies" to s("🍬", CANDY), "licorice" to s("🍬", CANDY),
        "toffee" to s("🍬", CANDY), "toffifee" to s("🍬", CANDY), "caramel" to s("🍬", CANDY),
        "fudge" to s("🍬", CANDY), "truffle" to s("🍫", CANDY), "lollipop" to s("🍭", CANDY),
        "marshmallow" to s("🍬", CANDY), "bonbon" to s("🍬", CANDY), "jujube" to s("🍬", CANDY),
        "smarties" to s("🍬", CANDY), "skittles" to s("🍬", CANDY), "starburst" to s("🍬", CANDY),
        "nerds" to s("🍬", CANDY), "werther" to s("🍬", CANDY), "kitkat" to s("🍫", CANDY),
        "snickers" to s("🍫", CANDY), "twix" to s("🍫", CANDY), "aero" to s("🍫", CANDY),
        "caramilk" to s("🍫", CANDY), "rolo" to s("🍫", CANDY), "hershey" to s("🍫", CANDY),
        "reese" to s("🍫", CANDY), "lindt" to s("🍫", CANDY), "ferrero" to s("🍫", CANDY),
        "kinder" to s("🍫", CANDY), "toblerone" to s("🍫", CANDY), "turtles" to s("🍫", CANDY),
        // Beverages
        "coffee" to s("☕", DRINKS), "tea" to s("🍵", DRINKS), "juice" to s("🧃", DRINKS),
        "water" to s("💧", DRINKS), "pop" to s("🥤", DRINKS), "soda" to s("🥤", DRINKS),
        "beer" to s("🍺", ALCOHOL), "wine" to s("🍷", ALCOHOL), "champagne" to s("🍾", ALCOHOL),
        "vodka" to s("🍸", ALCOHOL), "whisk" to s("🥃", ALCOHOL), "rum" to s("🥃", ALCOHOL), "cider" to s("🍺", ALCOHOL),
        // Household
        "soap" to s("🧼", HOUSEHOLD), "detergent" to s("🧺", HOUSEHOLD), "laundry" to s("🧺", HOUSEHOLD),
        "sponge" to s("🧽", HOUSEHOLD), "batter" to s("🔋", ELECTRONICS), "candle" to s("🕯️", HOUSEHOLD),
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
        // Clothes
        "sock" to s("🧦", CLOTHES), "shirt" to s("👕", CLOTHES), "pant" to s("👖", CLOTHES), "jean" to s("👖", CLOTHES),
        "underwear" to s("🩲", CLOTHES), "jacket" to s("🧥", CLOTHES), "coat" to s("🧥", CLOTHES),
        "glove" to s("🧤", CLOTHES), "mitt" to s("🧤", CLOTHES), "toque" to s("🧢", CLOTHES), "hat" to s("🧢", CLOTHES),
        "shoe" to s("👟", CLOTHES), "boot" to s("🥾", CLOTHES), "pajama" to s("👕", CLOTHES), "pyjama" to s("👕", CLOTHES),
        // Electronics
        "charger" to s("🔌", ELECTRONICS), "cable" to s("🔌", ELECTRONICS), "usb" to s("🔌", ELECTRONICS),
        "hdmi" to s("🔌", ELECTRONICS), "headphone" to s("🎧", ELECTRONICS), "earbud" to s("🎧", ELECTRONICS),
        "speaker" to s("🔊", ELECTRONICS), "printer" to s("🖨️", ELECTRONICS), "ink" to s("🖨️", ELECTRONICS),
        "tv" to s("📺", ELECTRONICS), "phone" to s("📱", ELECTRONICS),
        // Toys
        "toy" to s("🧸", TOYS), "lego" to s("🧱", TOYS), "puzzle" to s("🧩", TOYS), "doll" to s("🪆", TOYS),
        "game" to s("🎲", TOYS), "crayon" to s("🖍️", TOYS),
        // Sporting goods
        "ball" to s("⚽", SPORTS), "hockey" to s("🏒", SPORTS), "skate" to s("⛸️", SPORTS), "fishing" to s("🎣", SPORTS),
        "golf" to s("⛳", SPORTS), "bike" to s("🚲", SPORTS), "bicycle" to s("🚲", SPORTS), "yoga" to s("🧘", SPORTS),
        // Camping
        "camping" to s("⛺", CAMPING), "tent" to s("⛺", CAMPING), "propane" to s("🔥", CAMPING),
        "lantern" to s("🏮", CAMPING), "cooler" to s("🧊", CAMPING), "firewood" to s("🪵", CAMPING),
        // Automotive
        "antifreeze" to s("🚗", AUTOMOTIVE), "wiper" to s("🚗", AUTOMOTIVE), "tire" to s("🛞", AUTOMOTIVE),
        "car" to s("🚗", AUTOMOTIVE),
        // Seasonal
        "christmas" to s("🎄", SEASONAL), "halloween" to s("🎃", SEASONAL), "easter" to s("🐣", SEASONAL),
        "ornament" to s("🎄", SEASONAL), "decoration" to s("🎄", SEASONAL), "wrapping" to s("🎀", SEASONAL),
        "costume" to s("🎃", SEASONAL),
        // Gifts and everything else (no usual aisle)
        "gift" to s("🎁", null), "card" to s("💌", null), "book" to s("📚", null),
        "flower" to s("💐", HOUSEHOLD), "plant" to s("🪴", null),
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
            frozen -> found.copy(aisles = FROZEN)
            else -> found
        }
    }

    /** Suggested emoji for a name, or null. */
    fun suggest(name: String): String? = suggestFor(name)?.emoji

    /** Aisle names an item usually lives under, best first ("Produce"), or empty if there's no idea. */
    fun suggestAisleNames(name: String): List<String> = suggestFor(name)?.aisles.orEmpty()

    /** The best aisle name for an item, or null. */
    fun suggestAisleName(name: String): String? = suggestAisleNames(name).firstOrNull()

    /**
     * Open Food Facts category ids (like "en:salty-snacks"), turned into a suggestion. Checked
     * most specific first; ids that say where the product is sold come first in this table, so
     * "en:fruit-juices" is a drink and "en:canned-vegetables" is pantry, not produce.
     */
    private val categoryRules: List<Pair<List<String>, Suggestion>> = listOf(
        listOf("frozen", "ice-creams") to s("❄️", FROZEN),
        listOf("alcoholic-beverages", "beers", "wines", "spirits", "ciders") to s("🍷", ALCOHOL),
        listOf("pet-food", "dog-food", "cat-food") to s("🐾", PET),
        listOf("baby-foods", "baby-milks") to s("👶", PANTRY),
        listOf("juices", "nectars", "sodas", "waters", "soft-drinks", "beverages", "drinks", "coffees", "teas") to s("🥤", DRINKS),
        listOf("canned", "tinned", "soups", "pastas", "rices", "noodles", "sauces", "condiments", "spreads",
            "oils", "vinegars", "pickles", "spices", "legumes", "dried", "pasta", "macaroni") to s("🥫", PANTRY),
        listOf("breakfast-cereals", "cereals", "granola", "mueslis", "pancake") to s("🥣", BREAKFAST),
        listOf("flours", "sugars", "baking", "yeasts", "pie-fillings", "cake-mixes") to s("🧁", BAKING),
        listOf("confectioneries", "candies", "chocolates", "gummies", "chewing-gum") to s("🍬", CANDY),
        listOf("snacks", "chips", "crisps", "popcorn", "crackers", "pretzels", "nuts", "cookies", "biscuits") to s("🍿", SNACKS),
        listOf("cheeses", "dairies", "dairy", "milks", "yogurts", "butters", "creams", "eggs") to s("🧀", DAIRY),
        listOf("breads", "bakery", "pastries", "cakes", "bagels", "tortillas", "buns") to s("🍞", BAKERY),
        listOf("deli", "cold-cuts", "hams", "salamis") to s("🥪", DELI),
        listOf("meats", "poultry", "chicken", "beef", "pork", "fish", "seafood", "sausages") to s("🥩", MEAT),
        listOf("fresh-fruits", "fresh-vegetables", "fruits", "vegetables", "salads", "herbs") to s("🥕", PRODUCE),
    )

    /**
     * A suggestion from Open Food Facts categories ("en:cheeses", general first, specific last,
     * as it lists them), for products whose names don't say what they are ("Old Dutch Ripples").
     */
    fun suggestFromCategories(categories: List<String>): Suggestion? {
        val ids = categories
            .filter { it.startsWith("en:") }
            .map { it.removePrefix("en:").lowercase() }
            // Catch-alls that say nothing about where it's sold.
            .filterNot { it.startsWith("plant-based-foods") || it == "foods" || it == "groceries" || it == "beverages-and-beverages-preparations" }
        if (ids.isEmpty()) return null
        // Anything frozen goes to the Frozen aisle, whatever else it is.
        if (ids.any { it.contains("frozen") }) return s("❄️", FROZEN)
        for (id in ids.asReversed()) {
            val parts = id.split('-')
            categoryRules.firstOrNull { (keys, _) ->
                keys.any { key -> if (key.contains('-')) id.contains(key) else key in parts }
            }?.let { return it.second }
        }
        // Otherwise the words of the most specific category ("en:pumpkin-pie-filling" -> filling, pie...).
        for (id in ids.asReversed()) {
            suggestFor(id.replace('-', ' '))?.let { return it }
        }
        return null
    }

    /** Choices in the emoji picker, roughly grouped like a store. */
    val picker = listOf(
        "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🥑",
        "🍅", "🥕", "🌽", "🥒", "🥬", "🥗", "🥦", "🧅", "🧄", "🥔", "🍠", "🍄", "🫑", "🫛", "🌿", "🎃",
        "🫒", "🌶️", "🫘", "🥜", "🫚",
        "🍞", "🥖", "🥯", "🥐", "🫓", "🧁", "🍰", "🥧", "🍪", "🍩", "🌾", "🧂", "🍯", "🍁",
        "🥛", "🧀", "🧈", "🥚", "🍦", "🍨", "🧇", "🧊",
        "🥩", "🍗", "🍖", "🥓", "🌭", "🍔", "🐟", "🦐", "🦀", "🦃",
        "🍚", "🍝", "🍜", "🥣", "🥞", "🥫", "🫙", "🍕", "🌮", "🥪", "🍳",
        "🍿", "🥨", "🍘", "🍟", "🍫", "🍬", "🍭",
        "☕", "🍵", "🧃", "🥤", "💧", "🍺", "🍷", "🍾", "🥃",
        "❄️", "🧻", "🧼", "🧽", "🧺", "🧴", "🪥", "🗑️", "💡", "🔋", "🕯️",
        "💊", "🩹", "🤧", "👶", "🐱", "🐶", "🐾",
        "👕", "👖", "🧥", "🧤", "🧢", "🧦", "👟", "🥾",
        "🔌", "🔋", "🎧", "📱", "📺", "🖨️",
        "🧸", "🧩", "🧱", "🎲", "🖍️", "⚽", "🏒", "⛸️", "🎣", "⛳", "🚲",
        "⛺", "🔥", "🪵", "🏮", "🚗", "🛞", "🛢️",
        "🎄", "🎃", "🐣", "🎁", "🎀", "💌", "📚", "💐", "🪴", "🛠️", "🛒",
    ).distinct()
}
