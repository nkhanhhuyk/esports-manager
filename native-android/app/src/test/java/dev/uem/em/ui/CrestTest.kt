package dev.uem.em.ui

import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.persist.ChunkedSave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The crest maker (ui.Crest): a crest's saved form reads back the same; bad or old text gives sensible values; the game's
 * own crest for a club is the generated logo as it was (shape and stripes from the seed, emblem from the name, letters
 * from the short name); random crests keep the emblem apart from the field; a save keeps the crests you made.
 */
class CrestTest {
    @Test
    fun savedFormDefaultsAndRandomCrests() {
        // Round trip.
        for (s in 0L until 200L) {
            val c = Crest.random(s * 7919, listOf("#123456", "#F5F5F5", "#AA0000"), "T${s % 10}X")
            val back = Crest.parse(c.encode())
            assertNotNull(back); assertEquals(c.encode(), back!!.encode())
            assertTrue("emblem apart from the field: ${c.encode()}", abs(Crest.light(c.c1) - Crest.light(c.c2)) > 0.35)
            assertTrue(c.shape in Crest.SHAPES.indices && c.div in Crest.DIVISIONS.indices && c.pattern in Crest.PATTERNS.indices && c.border in Crest.BORDERS.indices)
            assertTrue(Crest.CHARGES.any { it.first == c.charge })
        }
        // Not a crest, or broken parts: null, or the defaults for the broken parts.
        assertNull(Crest.parse(null)); assertNull(Crest.parse("")); assertNull(Crest.parse("hello"))
        val odd = Crest.parse("v1|s=99|d=-1|p=x|m=UNICORN|t=a-b!cd|a=#12|b=#ABCDEF|r=7")!!
        assertEquals(0, odd.shape); assertEquals(0, odd.div); assertEquals(0, odd.pattern); assertEquals(Crest.LETTERS, odd.charge)
        assertEquals("ABC", odd.text); assertEquals(Crest().c1, odd.c1); assertEquals("#ABCDEF", odd.c2); assertEquals(2, odd.border)
        assertEquals("T1", Crest.cleanText("t-1")); assertEquals("ABC", Crest.cleanText("abcd"))
        // The game's own crest: as the generated logo was drawn.
        for (seed in listOf(1, 17, 12345, -987, 424242)) {
            val c = Crest.default(seed, "Night Wolves", "NW", null, null)
            assertEquals(GenArt.mix(seed, 2) % 4, c.shape)
            assertEquals(if (GenArt.mix(seed, 4) % 2 == 0) 1 else 0, c.pattern)
            assertEquals("WOLF", c.charge); assertEquals(0, c.div); assertEquals(2, c.border)
            assertEquals(Crest.hex(GenArt.hue(seed, 0.6f, 0.7f)), c.c1)
        }
        val letters = Crest.default(5, "Team Quartz", "T.Q", androidx.compose.ui.graphics.Color.Red, androidx.compose.ui.graphics.Color.White)
        assertEquals(Crest.LETTERS, letters.charge); assertEquals("TQ", letters.text); assertEquals("#FF0000", letters.c1); assertEquals("#FFFFFF", letters.c2)
        // Hex and colours.
        assertEquals("#1D4ED8", Crest.hex(Crest.color("#1d4ed8")))
        assertTrue(Crest.validColor("#a1B2c3")); assertTrue(!Crest.validColor("#12345")); assertTrue(!Crest.validColor("123456#"))
    }

    @Test
    fun aSaveKeepsYourCrests() {
        TestData.init()
        val w = WorldGen.create(TestData.source, TestData.seed("crest"), "C", Dates.day(2026, 11, 21))
        val org = w.orgs.first { !it.real && it.teams.isNotEmpty() }
        val mine = Crest.random(42, TeamColors.of(org), org.short)
        w.crests[org.id] = mine.encode()
        val bytes = java.io.ByteArrayOutputStream().also { ChunkedSave.write(w, emptyList(), it) }.toByteArray()
        val back = ChunkedSave.read(bytes.inputStream()).first
        assertEquals(mine.encode(), back.crests[org.id])
        assertEquals(mine, Crest.saved(back, org.id))
        assertNull(Crest.saved(back, org.id + 100_000))
    }
}
