package dev.uem.em

import dev.uem.em.comp.Coefficients
import dev.uem.em.comp.Formats
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * League coefficients (22 Dec 2026): international places are shared out before every season on the leagues' two-year
 * coefficient, each event keeping its size; similar leagues get the same number, the most and fewest at most three apart.
 */
class CoefficientsTest {
    @Test
    fun placesFollowTheScores() {
        val caps = IntArray(6) { 6 }
        val s = Coefficients.allocate(doubleArrayOf(30.0, 28.0, 15.0, 12.0, 8.0, 4.0), 16, 1, caps)
        assertEquals(16, s.sum())
        assertTrue(s.toList().toString(), s.max() - s.min() <= 3)
        for (i in 1 until s.size) assertTrue("a better league never has fewer places: ${s.toList()}", s[i] <= s[i - 1])
        // Leagues of the same standing get the same number.
        val even = Coefficients.allocate(doubleArrayOf(10.0, 10.0, 10.0, 2.0, 2.0), 11, 1, IntArray(5) { 6 })
        assertEquals(listOf(3, 3, 3, 1, 1), even.toList())
        // Two clear leaders, three in the middle, one behind (the owner's example: four, two and one).
        val owner = Coefficients.allocate(doubleArrayOf(40.0, 38.0, 18.0, 17.0, 16.0, 6.0), 15, 1, IntArray(6) { 6 })
        assertEquals(listOf(4, 4, 2, 2, 2, 1), owner.toList())
        // Too few places for everyone: the best-placed leagues get one each.
        assertEquals(listOf(1, 1, 1, 0, 0), Coefficients.allocate(doubleArrayOf(5.0, 4.0, 3.0, 2.0, 1.0), 3, 1, IntArray(5) { 2 }).toList())
        // Caps hold.
        val capped = Coefficients.allocate(doubleArrayOf(100.0, 1.0, 1.0), 9, 1, intArrayOf(4, 4, 4))
        assertTrue(capped.toList().toString(), capped.all { it <= 4 } && capped.sum() == 9)
    }

    @Test
    fun aSeasonOfResultsMovesPlaces() {
        TestData.init()
        val w = WorldGen.create(TestData.source, TestData.seed("coef"), "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val tier1 = Formats.tier1(w, "lol")
        assertTrue(tier1.size >= 4)
        val before = Formats.KEYS.associateWith { Formats.seeds(w, "lol", it, tier1) }
        // Two seasons in which the weakest-ranked top league did best and the strongest worst.
        val tf = Formats.of(w, "lol")
        val next = w.season + 1
        tier1.forEachIndexed { i, l -> for (y in 1..2) tf.coef["${next - y}:${l.id}"] = 2.0 + 3.0 * i }
        Coefficients.reseat(w, "lol", next, tier1)
        for (key in Formats.KEYS) {
            val after = Formats.seeds(w, "lol", key, tier1)
            assertEquals("$key keeps its size", before.getValue(key).sum(), after.sum())
            assertTrue("$key within three: ${after.toList()}", Formats.isFair(after))
            assertTrue("$key: the league with the best coefficient has at least as many places as the one with the worst: ${after.toList()}", after.last() >= after.first())
        }
        val worlds = Formats.seeds(w, "lol", "worlds", tier1)
        assertTrue("Worlds places moved: ${before.getValue("worlds").toList()} -> ${worlds.toList()}", !worlds.contentEquals(before.getValue("worlds")))
        assertEquals(tier1.last().id, tf.rank.first())
        assertTrue(w.news.any { it.title.contains("international places for $next") })
        assertTrue(tf.log.any { it.kind == "coef" && it.effective == next })
        // The coefficient is the two seasons before.
        assertEquals(2 * (2.0 + 3.0 * (tier1.size - 1)), Coefficients.coefficient(w, "lol", tier1.last().id, next), 1e-9)
    }
}
