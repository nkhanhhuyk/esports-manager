package dev.uem.em

import dev.uem.em.comp.Prizes
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Contracts
import dev.uem.em.mgmt.Growth
import dev.uem.em.mgmt.Morale
import dev.uem.em.mgmt.Yearly
import dev.uem.em.model.CompTier
import dev.uem.em.persist.SaveStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A season with the new player and event systems: fourteen development factors move potential (a young player
 * with a good outlook gains, one with a poor outlook loses), every contract is recorded and readable by season,
 * end-of-season ratings are kept for the yearly table, morale and chemistry change match strength, each game's
 * popularity moves and the next season's prize pools follow it, and all of it survives a save and load.
 */
class ProgressionTest {
    @Test
    fun aSeasonOfProgression() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "progress", "P", Dates.day(2026, 11, 21))
        val out = StringBuilder()
        val initial = w.players.size
        val young = w.players.filter { !it.retired && Dates.ageAt(it.birth, w.day) <= 20 }
        val pa0 = young.associate { it.id to it.pa }
        val g = HashMap<Int, Double>()
        val ctx0 = Growth.ctx(w)
        assertEquals(14, Growth.outlook(w, young.first(), ctx0).factors.size)
        val startSeason = w.season
        val prizes0 = w.comps.filter { it.season == startSeason && it.tier == CompTier.WORLDS }.associate { it.titleId to it.prizePool }
        // Half a season, outlooks sampled monthly, then the rest of the season.
        var day = 0
        while (w.season == startSeason) {
            Advance.run(w, 30); day += 30
            val ctx = Growth.ctx(w)
            for (p in young) g[p.id] = (g[p.id] ?: 0.0) + Growth.outlook(w, p, ctx).score
        }
        val ranked = young.filter { !it.retired }.sortedBy { g[it.id] ?: 0.0 }
        val q = ranked.size / 4
        fun gain(list: List<dev.uem.em.model.Player>) = list.map { it.pa - (pa0[it.id] ?: it.pa) }.average()
        val low = gain(ranked.take(q)); val high = gain(ranked.takeLast(q))
        out.appendLine("young players ${ranked.size}: potential change, worst outlooks %+.2f, best %+.2f".format(low, high))
        assertTrue("a good outlook raises potential more than a poor one ($low vs $high)", high > low + 0.5)

        // Contracts and yearly ratings.
        val withContracts = w.players.count { it.contracts.isNotEmpty() }
        val signed = w.players.firstOrNull { p -> p.contracts.any { it.type == "signed" } && p.teamId >= 0 }
        out.appendLine("players with contract records: $withContracts")
        assertTrue(withContracts > 50)
        if (signed != null) assertTrue("a signing shows in its season", Contracts.inSeason(w, signed, signed.contracts.last { it.type == "signed" }.season).isNotEmpty())
        val rows = w.players.take(initial).filter { !it.retired }.map { Yearly.rows(it) }
        assertTrue("every active player of the season has a row for it", rows.all { r -> r.any { it.season == startSeason } })

        // Popularity moved and the new season's pools follow it.
        // NF61 adds one national multiplier per title and country to the global factors.
        val expected = w.titles.toMutableSet()
        for (title in w.titles) for (country in dev.uem.em.data.GameData.countries.keys) {
            val key = "$title:$country"
            expected.add(key)
            assertTrue("national popularity for $key", w.gamePop.getValue(key) in 0.70..1.40)
        }
        assertEquals(expected, w.gamePop.keys)
        out.appendLine("popularity: " + w.titles.joinToString { "$it %.3f".format(w.gamePop.getValue(it)) })
        for (c in w.comps.filter { it.season == w.season && it.tier == CompTier.WORLDS }) {
            val before = prizes0[c.titleId] ?: continue
            out.appendLine("${c.titleId} worlds pool ${before.toLong()} -> ${c.prizePool.toLong()} (${Prizes.explain(w, c)})")
            val pop = Prizes.pop(w, c.titleId)
            if (pop > 1.03) assertTrue("${c.titleId}: a more popular game pays more", c.prizePool > before)
            if (pop < 0.97) assertTrue("${c.titleId}: a less popular game pays less", c.prizePool < before)
        }

        // Morale and chemistry move match strength.
        assertTrue(Morale.playerFactor(95.0) > Morale.playerFactor(65.0) && Morale.playerFactor(20.0) < 0.96)
        assertTrue("chemistry matters", Morale.chemFactor(90.0) * Morale.chemAll(90.0) - Morale.chemFactor(30.0) * Morale.chemAll(30.0) > 0.12)

        // Save and load keep it all.
        val dir = File("build/progress-save").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        store.save("p", w)
        val back = store.load("p")
        val p = w.players.first { it.contracts.size >= 2 }
        val b = back.players[p.id]
        assertEquals(p.contracts.size, b.contracts.size)
        assertTrue(p.yearly.contentEquals(b.yearly))
        assertEquals(w.gamePop, back.gamePop)
        assertEquals(p.lockUntil, b.lockUntil)
        println(out); File("build/progression.txt").writeText(out.toString())
    }
}
