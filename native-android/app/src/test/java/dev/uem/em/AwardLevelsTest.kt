package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Legacy
import dev.uem.em.mgmt.Levels
import dev.uem.em.model.Award
import dev.uem.em.model.ofSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The levels clubs play at (mgmt.Levels): with a second division in every region (22 December 2026), whose best clubs win
 * most of their games, the season awards of a game are won at the top level, a club that went down keeps the level it had
 * in the season it played, and an award of a lower league or an academy counts less toward a player's legacy.
 */
class AwardLevelsTest {
    /** Well-known Counter-Strike players start in their own positions (scripts/data/roles_cs2.py); before 22 December 2026 the AWPer was the second name of the list. */
    @Test fun knownCounterStrikePositions() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("csroles"), "R", Dates.day(2026, 11, 21), titles = listOf("cs2"))
        val lineup = dev.uem.em.titles.Catalogue.get("cs2").lineup
        for ((handle, role) in listOf("torzsi" to "awper", "ZywOo" to "awper", "sh1ro" to "awper", "m0NESY" to "awper", "w0nderful" to "awper", "molodoy" to "awper",
            "910" to "awper", "donk" to "rifler", "NiKo" to "rifler", "ropz" to "lurker", "xertioN" to "entry")) {
            val p = w.players.first { it.titleId == "cs2" && it.handle == handle && it.teamId >= 0 }
            assertEquals("$handle of ${w.teams[p.teamId].name}", role, p.mainRole)
            assertTrue("$handle starts", p.id in w.teams[p.teamId].lineup)
        }
        for (l in w.leagues.filter { it.titleId == "cs2" && it.tier == 1 }) for (tid in l.teamIds) {
            val five = w.teams[tid].lineup.map { w.players[it].mainRole }
            assertEquals("${w.teams[tid].name}: $five", lineup.toSet(), five.toSet())
        }
    }

    @Test fun seasonAwardsAreWonAtTheTopLevel() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("awardlevels"), "A", Dates.day(2026, 11, 21), titles = listOf("cs2"))
        w.simDetail = "fast"
        w.userOrg = -1
        val season = w.season
        val start = w.leagues.filter { it.titleId == "cs2" }.associate { it.id to it.teamIds.toList() }
        while (w.season == season) Advance.run(w, 20)
        val at = Levels.clubs(w, "cs2", season)
        val tops = w.leagues.filter { it.titleId == "cs2" && it.tier == 1 && !it.academy }
        for (l in tops) for (tid in start.getValue(l.id)) assertEquals("${w.teams[tid].name} played ${l.name} in $season", Levels.TOP, at[tid])
        val moved = tops.flatMap { l -> start.getValue(l.id).filter { it !in l.teamIds } }
        println("clubs that left a top league after $season: ${moved.joinToString { w.teams[it].name }}")
        assertTrue("clubs go down from Counter-Strike's top leagues", moved.isNotEmpty())
        // The game's season awards: to players of top-league clubs (or national teams).
        val aw = w.awards.filter { it.season == season && it.titleId == "cs2" && it.compId < 0 && it.playerId >= 0 && Levels.of(w, it) == Levels.TOP }
        assertTrue("season awards: ${aw.map { it.name }}", aw.any { it.name.contains("Season MVP") } && aw.count { it.name.contains("All-Pro") } == 5)
        for (a in aw) {
            val lines = w.players[a.playerId].stats.ofSeason(season).filter { it.titleId == "cs2" }
            assertTrue("${a.name}: ${w.players[a.playerId].handle} of ${lines.map { w.teams[it.teamId].name }}", lines.any { at[it.teamId] == Levels.TOP || w.teams[it.teamId].nationalOf.isNotEmpty() })
        }
        // Lower leagues give awards of their own, at their own weight.
        fun of(level: Int, name: String) = w.awards.firstOrNull { it.season == season && it.playerId >= 0 && it.name.contains(name) && Levels.of(w, it) == level }
        val top = of(Levels.TOP, "Player of the Year"); val low = of(Levels.LOWER, "Player of the Year")
        assertTrue("a top league's and a lower league's award: ${top?.name} ${low?.name}", top != null && low != null)
        assertEquals(3.0, Legacy.awardPts(w, top!!), 1e-9)
        assertEquals(3.0 * Levels.weight(Levels.LOWER), Legacy.awardPts(w, low!!), 1e-9)
        // An academy league's award (Counter-Strike has no academy league; awards of older saves name no competition).
        val acad = Award(season, "cs2", "CS EU Academy MVP", low.playerId)
        assertEquals(Levels.ACADEMY, Levels.of(w, acad))
        assertTrue("academy MVP: ${Legacy.awardPts(w, acad)}", Legacy.awardPts(w, acad) <= 1.0)
        assertEquals(Levels.TOP, Levels.of(w, Award(season, "cs2", "CS2 Season MVP", low.playerId)))
    }
}
