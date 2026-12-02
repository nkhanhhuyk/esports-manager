package dev.uem.em

import dev.uem.em.comp.AllStars
import dev.uem.em.comp.Formats
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * All-star events for every game with two or more top leagues: every top league's all-stars (two per position)
 * in a single-elimination bracket where every series is best of seven, and the squads rotate between games so every
 * all-star plays.
 */
class AllStarTest {
    @Test
    fun everyLeagueEveryAllStarPlays() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "allstar", "A", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        val season = w.season
        while (w.season == season) Advance.run(w, 30)
        val out = StringBuilder()
        var events = 0
        val bad = ArrayList<String>()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val c = w.comps.firstOrNull { it.season == season && it.defKey == "$id:allstar" }
            val leagues = Formats.tier1(w, id)
            if (leagues.size < 2) { assertTrue("$id: no all-star event without two top leagues", c == null); continue }
            assertTrue("$id: an all-star event", c != null)
            c!!
            events++
            assertEquals("$id: every top league", leagues.size, c.entrants.size)
            assertEquals("$id: finished", 2, c.status)
            val fixtures = w.fixtures.filter { it.compId == c.id }
            assertTrue(fixtures.isNotEmpty())
            var played = 0; var squads = 0; var rotations = 0
            for (f in fixtures) {
                assertEquals("$id: best of seven", 7, f.bestOf)
                val rec = BoxStore.get(w, f.id) ?: continue
                assertTrue("$id: a Bo7 is decided at four wins", maxOf(f.scoreA, f.scoreB) == 4)
                rotations += rec.games.sumOf { g -> g.subs.count { it.endsWith("|allstar") } }
                for ((side, tid) in listOf(f.a, f.b).withIndex()) {
                    val reg = c.registrations[tid]?.players.orEmpty()
                    assertEquals("$id: ${w.teams[tid].short} registers every all-star", t.lineup.size * AllStars.PER_ROLE, reg.size)
                    val appeared = rec.games.flatMap { g -> g.lines.filter { it.team == side }.map { it.playerId } }.toSet()
                    // Everyone fit to play on the day (an all-star injured after being named cannot).
                    squads++; if (reg.all { it in appeared || w.players[it].injuryUntil > f.day }) played++
                    else {
                        val miss = reg.filter { it !in appeared }.map { w.players[it] }
                        out.appendLine("$id ${w.teams[tid].short} ${Dates.format(f.day)}: ${reg.count { it in appeared }}/${reg.size} played in ${rec.games.size} games; missing " +
                            miss.joinToString { p -> "${p.handle} (${p.roles.joinToString("/")}, inj ${p.injuryUntil > f.day}, club ${w.teams.getOrNull(p.teamId)?.short})" } +
                            "; subs " + rec.games.flatMap { it.subs }.joinToString(";"))
                    }
                }
            }
            out.appendLine("${c.name} ($id): ${c.entrants.size} leagues, ${fixtures.size} series, ${rotations} rotation substitutions, champion ${w.teams[c.placements[0]].name}")
            if (played < squads) bad.add("$id: every fit all-star played in every series: $played of $squads")
            if (rotations == 0) bad.add("$id: squads rotate")
        }
        println(out)
        assertTrue(bad.joinToString(), bad.isEmpty())
        assertTrue("events for several games", events >= 3)
    }
}
