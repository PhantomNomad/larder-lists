package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.data.Deal
import ca.phantomnomad.larderlists.domain.DealMatching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DealMatchingTest {

    private val now = 1_000_000_000_000L

    private fun deal(id: String, name: String, cents: Long?, unit: String = "", to: Long? = now + 86_400_000L) =
        Deal(id, "Walmart", name, cents, "", unit, "", null, to)

    private val deals = listOf(
        deal("a", "Maple Leaf Bacon 375 g, Selected Varieties", 497),
        deal("b", "Great Value Bacon 500 g", 397),
        deal("c", "Pork loin", 499, unit = "/lb"),
        deal("d", "Old Bacon", 100, to = now - 1),
        deal("e", "Doritos Tortilla Chips", null),
    )

    @Test
    fun cheapestCurrentMatchWins() = assertEquals("b", DealMatching.bestFor("Bacon", deals, now)?.id)

    @Test
    fun everyWordMustAppear() = assertEquals("a", DealMatching.bestFor("Maple leaf bacon", deals, now)?.id)

    @Test
    fun pluralsMatch() = assertEquals("e", DealMatching.bestFor("chips", deals, now)?.id)

    @Test
    fun noMatchIsNull() = assertNull(DealMatching.bestFor("Milk", deals, now))

    @Test
    fun tinyNamesNeverMatch() = assertNull(DealMatching.bestFor("g", deals, now))

    @Test
    fun serverDatesParse() = assertEquals(0L, DealMatching.parseServerDate("1970-01-01 00:00:00.000Z"))
}
