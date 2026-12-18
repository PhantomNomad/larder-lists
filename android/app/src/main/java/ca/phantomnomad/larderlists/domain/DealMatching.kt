package ca.phantomnomad.larderlists.domain

import ca.phantomnomad.larderlists.data.Deal
import java.text.SimpleDateFormat
import java.util.Locale

/** Finding flier deals for the things on a list. */
object DealMatching {

    /**
     * The best current deal for an item called [name]: deals whose name contains every word of the
     * item's name ("Bacon" finds "Maple Leaf Bacon 375 g"), cheapest simple price first.
     * Very short names (one or two letters) never match, to avoid nonsense.
     */
    fun bestFor(name: String, deals: List<Deal>, now: Long = System.currentTimeMillis()): Deal? =
        matching(name, deals, now).firstOrNull()

    fun matching(name: String, deals: List<Deal>, now: Long = System.currentTimeMillis()): List<Deal> =
        Index(deals).matching(name, now)

    /**
     * Deals with their names already split into words, so matching many item names against
     * thousands of deals stays quick. Build one when the deals change, then ask it repeatedly.
     */
    class Index(deals: List<Deal>) {
        private val byWord: Map<String, List<Pair<Deal, Set<String>>>> = deals
            .map { d -> d to ScanMatching.words(nameKey(d.name)).toSet() }
            .flatMap { entry -> entry.second.map { word -> word to entry } }
            .groupBy({ it.first }, { it.second })

        fun best(name: String, now: Long = System.currentTimeMillis()): Deal? = matching(name, now).firstOrNull()

        fun matching(name: String, now: Long = System.currentTimeMillis()): List<Deal> {
            val itemWords = ScanMatching.words(nameKey(name)).filter { it.length > 2 }
            if (itemWords.isEmpty()) return emptyList()
            // Only deals containing the item's rarest word need checking.
            val candidates = itemWords.map { byWord[it].orEmpty() }.minByOrNull { it.size }.orEmpty()
            return candidates
                .filter { (d, words) ->
                    (d.validTo == null || d.validTo >= now) && (d.validFrom == null || d.validFrom <= now) &&
                        itemWords.all { it in words }
                }
                .map { it.first }
                .distinctBy { it.id }
                .sortedWith(compareBy<Deal> { it.priceCents == null || it.unit.isNotBlank() }.thenBy { it.priceCents ?: Long.MAX_VALUE })
        }
    }

    /** "until Thu" for this week, "until Dec 24" after that; blank if there's no end date. */
    fun untilText(validTo: Long?, now: Long = System.currentTimeMillis()): String {
        if (validTo == null) return ""
        val days = (validTo - now) / 86_400_000L
        val pattern = if (days < 6) "EEE" else "MMM d"
        return "until " + SimpleDateFormat(pattern, Locale.getDefault()).format(java.util.Date(validTo))
    }

    /** Server date "2026-12-25 06:59:59.000Z" as epoch millis; null if blank or unreadable. */
    fun parseServerDate(text: String): Long? {
        if (text.isBlank()) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS'Z'", Locale.US)
                .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                .parse(text)?.time
        }.getOrNull()
    }
}
