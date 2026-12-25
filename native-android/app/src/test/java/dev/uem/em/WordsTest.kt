package dev.uem.em

import dev.uem.em.core.aOrAn
import dev.uem.em.core.percent
import dev.uem.em.core.plusMinus
import dev.uem.em.core.signedAs
import org.junit.Assert.assertEquals
import org.junit.Test

/** Small words in generated texts: articles before a value, signs of numbers that round to nothing. */
class WordsTest {
    @Test
    fun articles() {
        val right = listOf("a pistol", "an eco", "a full", "a force", "an EXP Lane", "an Offlane", "a Jungler", "an Initiator", "a university", "a unique", "a one-off", "a European", "an 18-year-old", "a 17-year-old",
            "an 8.5", "a 7.8", "an 11-series", "a 110-series", "an 18–3", "a 21–4", "an $80K", "a $700K", "an 82-year-old", "a 1,100")
        for (r in right) assertEquals(r, aOrAn(r.substringAfter(' ')))
    }

    @Test
    fun signs() {
        assertEquals("0.0", plusMinus(-0.04)); assertEquals("0.0", plusMinus(0.04)); assertEquals("0.0", plusMinus(0.0))
        assertEquals("-0.1", plusMinus(-0.06)); assertEquals("+1.2", plusMinus(1.2)); assertEquals("0.00", plusMinus(-0.001, 2)); assertEquals("0", plusMinus(-0.4, 0))
        assertEquals("-3", signedAs("%+.0f", -3.2)); assertEquals("0", signedAs("%+.0f", -0.2)); assertEquals("5.0", signedAs("%.1f", 5.0))
    }

    /** 14 of 18 is 78 %, not 77; only a perfect record is 100 % and only no win at all is 0 %. */
    @Test
    fun percentages() {
        assertEquals(listOf(78, 67, 33, 50, 0, 100, 99, 1, 0), listOf(14 to 18, 12 to 18, 6 to 18, 1 to 2, 0 to 9, 9 to 9, 399 to 400, 1 to 400, 0 to 0).map { (a, b) -> percent(a, b) })
    }
}
