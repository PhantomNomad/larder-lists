package ca.phantomnomad.larderlists

import ca.phantomnomad.larderlists.domain.Emoji
import org.junit.Assert.assertEquals
import org.junit.Test

/** Candy whose name is only a brand (Open Food Facts often has no category for these). */
class CandySuggestionTest {

    private fun aisle(name: String) = Emoji.suggestAisleName(name)

    @Test
    fun toffifee() = assertEquals("Candy", aisle("Toffifee"))

    @Test
    fun candyBars() {
        for (name in listOf("Coffee Crisp", "Kit Kat 4 Finger", "Reese's Peanut Butter Cups", "Werther's Original", "Aero")) {
            assertEquals(name, "Candy", aisle(name))
        }
    }
}
