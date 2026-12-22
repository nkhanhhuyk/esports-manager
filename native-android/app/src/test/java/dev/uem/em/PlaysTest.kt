package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Plays
import dev.uem.em.mgmt.SplitAwards
import dev.uem.em.model.CompStats
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The play of the split / event (22 Dec 2026): the edition keeps its standout single game as series are applied, a
 * weaker game does not replace it, and the description names the player, the line and the opponent. Every other
 * competition gives an All-Pro team by position when it ends.
 */
class PlaysTest {
    @Test
    fun keepsTheStandoutGame() {
        TestData.init()
        val w = WorldGen.create(TestData.source, TestData.seed("plays"), "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val t = Catalogue.get("lol")
        // A league split (its teams are drawn when it starts, so they come from the league).
        val c = w.comps.filter { it.titleId == "lol" && it.leagueId >= 0 && it.split > 0 && !w.leagues[it.leagueId].academy && w.leagues[it.leagueId].teamIds.size >= 2 }.minBy { it.startDay }
        assertTrue(Plays.tracked(w, c))
        val (a, b) = w.leagues[c.leagueId].teamIds.let { it[0] to it[1] }
        fun line(pid: Int, side: Int, k: Int, d: Int, as_: Int, rating: Double): Line {
            val s = DoubleArray(t.stats.size)
            s[t.statIndex["k"]!!] = k.toDouble(); s[t.statIndex["d"]!!] = d.toDouble(); s[t.statIndex["a"]!!] = as_.toDouble()
            return Line(pid, side, w.players[pid].mainRole, t.characters.first().id, rating, s)
        }
        val pa = w.teams[a].roster.first(); val pb = w.teams[b].roster.first()
        val f = Fixture(900_000, c.id, 0, "lol", w.day, a, b, 3)
        assertNull(Plays.of(c))
        val g1 = GameRecord(winner = 0, duration = 1800, mapId = t.maps.firstOrNull()?.id ?: "", lines = listOf(line(pa, 0, 3, 2, 5, 1.1), line(pb, 1, 2, 3, 1, 0.9)))
        val g2 = GameRecord(winner = 1, duration = 1900, mapId = t.maps.firstOrNull()?.id ?: "", lines = listOf(line(pa, 0, 1, 4, 2, 0.8), line(pb, 1, 12, 0, 7, 1.6)))
        Plays.consider(w, c, f, listOf(g1, g2), intArrayOf(a, b))
        val best = Plays.of(c)
        assertNotNull(best); best!!
        assertEquals(pb, best.playerId)
        assertEquals(b, best.teamId)
        assertEquals(1, best.game)
        val text = Plays.text(w, c, best)
        assertTrue(text, text.startsWith("${w.players[pb].handle} (${w.teams[b].short}): 12/0/7"))
        assertTrue(text, text.contains("against ${w.teams[a].short}") && text.endsWith(", won"))
        // A weaker game later in the split does not replace it.
        val f2 = Fixture(900_001, c.id, 0, "lol", w.day + 1, a, b, 1)
        Plays.consider(w, c, f2, listOf(GameRecord(winner = 0, duration = 1700, mapId = "", lines = listOf(line(pa, 0, 5, 1, 4, 1.2)))), intArrayOf(a, b))
        assertEquals(pb, Plays.of(c)!!.playerId)
    }

    @Test
    fun everyOtherCompetitionGetsAnAllProTeam() {
        TestData.init()
        val w = WorldGen.create(TestData.source, TestData.seed("allpro"), "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val t = Catalogue.get("lol")
        val c = w.comps.first { it.titleId == "lol" && it.leagueId < 0 && Plays.tracked(w, it) }
        // An event that has not drawn its entrants yet: eight senior teams enter.
        if (c.teamIds.size < 8) c.teamIds = w.teams.filter { it.titleId == "lol" && it.nationalOf.isEmpty() && it.roster.size >= t.lineup.size && w.leagues.getOrNull(it.leagueId)?.academy == false }.take(8).map { it.id }.toMutableList()
        assertEquals(8, c.teamIds.size)
        c.unpackStats()
        // Every team's five starters played six games; the first team's are the best.
        for ((i, tid) in c.teamIds.withIndex()) for (pid in w.teams[tid].roster.take(t.lineup.size)) c.pstats[pid] = CompStats(tid, gp = 6, r = 6 * (1.3 - i * 0.03))
        c.placements = c.teamIds.toMutableList()
        SplitAwards.giveEvent(w, c)
        val aw = w.awards.filter { it.compId == c.id && SplitAwards.isEventTeam(it.name) }
        // Three All-Pro teams, like a league split's: a player per position in each, nobody in two of them.
        for (k in SplitAwards.EVENT_TEAMS.indices) {
            val team = aw.filter { SplitAwards.eventTeam(it.name) == k }
            assertTrue("one player per position in All-Pro team ${k + 1}: ${aw.map { it.name }}", team.size in (t.lineup.size - 1)..t.lineup.size)
            assertTrue(team.all { a -> w.players[a.playerId].mainRole.let { r -> a.name.endsWith(" ${t.role(r).short}") } })
            assertTrue("each with the club they played for", team.all { it.teamId in c.teamIds })
        }
        assertEquals("nobody is named twice", aw.size, aw.map { it.playerId }.distinct().size)
        assertTrue(aw.none { SplitAwards.isSplitAward(it.name) })
        // Once per edition; qualifiers have none.
        w.comps.firstOrNull { it.titleId == "lol" && it.tier == dev.uem.em.model.CompTier.CHALLENGER && it.leagueId < 0 }?.let { q ->
            q.unpackStats()
            if (q.teamIds.size < 4) q.teamIds = c.teamIds.take(4).toMutableList()
            for (tid in q.teamIds) for (pid in w.teams[tid].roster.take(t.lineup.size)) q.pstats[pid] = CompStats(tid, gp = 6, r = 6.0)
            SplitAwards.giveEvent(w, q)
            assertTrue(w.awards.none { it.compId == q.id })
        }
        SplitAwards.giveEvent(w, c)
        assertEquals(aw.size, w.awards.count { it.compId == c.id && SplitAwards.isEventTeam(it.name) })
    }
}
