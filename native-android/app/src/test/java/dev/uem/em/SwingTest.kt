package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Swings
import dev.uem.em.model.Attrs
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Off-season swings (BBGM style): ratings move both ways, with breakouts and slumps; young players gain on average
 * and older ones lose; attributes move unevenly; one season's swing says little about the next (a big year can be
 * followed by a step back and a poor one by a jump); nothing runs away (ratings stay on the scale, potential never
 * below ability).
 */
class SwingTest {
    @org.junit.Test fun chunkedSwingsMatchOnePass() {
        TestData.init()
        fun world() = dev.uem.em.gen.WorldGen.create(TestData.source, "chunk", "A",
            dev.uem.em.core.Dates.day(2026,11,21), titles = listOf("lol"))
        val a = world()
        val b = world()
        Swings.offSeason(a)
        val pass = Swings.SeasonPass(b)
        val ranges = b.players.indices.chunked(117).map { it.first()..it.last() }
        ranges.forEach(pass::measure)
        ranges.forEach(pass::applyChanges)
        pass.publish()
        org.junit.Assert.assertEquals(a.players.map { it.ca to it.pa }, b.players.map { it.ca to it.pa })
        org.junit.Assert.assertEquals(a.news.map { it.body }, b.news.map { it.body })
    }

    @Test
    fun offSeasonSwingsGoBothWaysAndDoNotCarryOver() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "swing", "X", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant"))
        val active = w.players.filter { !it.retired && it.teamId >= 0 }
        val groups0 = active.associate { it.id to Attrs.summaries(it.attrs).map { s -> s.second } }
        Swings.offSeason(w)
        val first = active.associate { it.id to it.swing.toDouble() }
        val kinds = active.groupingBy { it.swingKind }.eachCount()
        // A second off-season a year on.
        w.season++; w.day += 365
        Swings.offSeason(w)
        val second = active.associate { it.id to it.swing.toDouble() }

        val out = StringBuilder()
        val s1 = first.values.toList()
        val up = s1.count { it >= 2 }; val down = s1.count { it <= -2 }
        out.appendLine("players ${s1.size}: up ≥2 $up, down ≤-2 $down, mean %.2f, mean |swing| %.2f, kinds $kinds".format(s1.average(), s1.map { abs(it) }.average()))
        assertTrue("swings go up: $out", up > s1.size * 0.08)
        assertTrue("swings go down: $out", down > s1.size * 0.08)
        assertTrue("breakouts happen: $out", (kinds["breakout"] ?: 0) > 0)
        assertTrue("slumps happen: $out", (kinds["slump"] ?: 0) > 0)
        // Now and then a dramatic season either way (rarer than breakouts and slumps), at any level.
        val dramatic = active.filter { it.swingKind == "surge" || it.swingKind == "collapse" }
        out.appendLine("dramatic: ${dramatic.size} (${dramatic.count { it.swingKind == "surge" }} rises, ${dramatic.count { it.swingKind == "collapse" }} falls); " +
            "biggest %+.1f / %+.1f; among CA 75+ before: ${dramatic.count { it.ca - it.swing >= 75 }}".format(s1.maxOrNull() ?: 0.0, s1.minOrNull() ?: 0.0))
        assertTrue("dramatic rises happen: $out", (kinds["surge"] ?: 0) > 0)
        assertTrue("dramatic falls happen: $out", (kinds["collapse"] ?: 0) > 0)
        assertTrue("dramatic seasons stay rare: $out", dramatic.size < s1.size * 0.05)
        assertTrue("some swings are big: $out", (s1.maxOrNull() ?: 0.0) >= 6 && (s1.minOrNull() ?: 0.0) <= -6)
        assertTrue("swings are noticeable but not wild: $out", s1.map { abs(it) }.average() in 1.0..4.5)

        // Age: the young gain on average, the old lose.
        fun mean(f: (Double) -> Boolean) = active.filter { f(Dates.ageFloat(it.birth, w.day - 365)) }.map { first[it.id]!! }.let { if (it.isEmpty()) 0.0 else it.average() }
        val young = mean { it < 21 }; val old = mean { it >= 29 }
        out.appendLine("mean swing: under 21 %+.2f, 29 and over %+.2f".format(young, old))
        assertTrue("young players gain more than older ones: $out", young > old)

        // Attributes move unevenly: for players with a real swing, the nine group summaries do not all move alike.
        var uneven = 0; var checked = 0
        for (p in active) {
            if (abs(first[p.id]!!) < 2) continue
            val before = groups0[p.id]!!
            // Compare the first-swing state is gone (two swings since), so compare totals: spread of group changes.
            val after = Attrs.summaries(p.attrs).map { it.second }
            val ch = before.indices.map { after[it] - before[it] }
            val m = ch.average()
            val sd = sqrt(ch.sumOf { (it - m) * (it - m) } / ch.size)
            checked++
            if (sd > 0.5) uneven++
        }
        out.appendLine("uneven attribute moves: $uneven of $checked")
        assertTrue("attributes move unevenly: $out", checked > 0 && uneven > checked * 0.6)

        // Little carry-over: one season's swing barely predicts the next; reversals both ways exist.
        val xs = active.map { first[it.id]!! }; val ys = active.map { second[it.id]!! }
        val mx = xs.average(); val my = ys.average()
        val cov = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
        val corr = cov / sqrt(xs.sumOf { (it - mx) * (it - mx) } * ys.sumOf { (it - my) * (it - my) })
        val bigThenDown = active.count { first[it.id]!! >= 3 && second[it.id]!! < 0 }
        val poorThenUp = active.count { first[it.id]!! <= -2 && second[it.id]!! >= 3 }
        out.appendLine("year-to-year correlation %.2f; big year then a step back: $bigThenDown; poor year then a jump: $poorThenUp".format(corr))
        assertTrue("swings do not carry over strongly: $out", corr < 0.4)
        assertTrue("a big year can be followed by a step back: $out", bigThenDown > 0)
        assertTrue("a poor year can be followed by a jump: $out", poorThenUp > 0)

        // Nothing runs away.
        for (p in active) {
            assertTrue("${p.handle} CA on the scale", p.ca in 1.0..99.0)
            assertTrue("${p.handle} PA ≥ CA", p.pa >= p.ca - 1e-6 && p.pa <= 99.0)
            assertTrue("${p.handle} attributes on the scale", p.attrs.all { it in 1.0..99.0 })
        }
        println(out); java.io.File("build/swing.txt").writeText(out.toString())
    }
}
