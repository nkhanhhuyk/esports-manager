package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.DirectoryWatch
import dev.uem.em.mgmt.MapPools
import dev.uem.em.mgmt.PlayerFilter
import dev.uem.em.model.*
import dev.uem.em.persist.ChunkedSave
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MatchCalls
import dev.uem.em.sim.SeriesSim
import dev.uem.em.sim.UtilityLedger
import dev.uem.em.titles.Catalogue
import dev.uem.em.ui.Maps
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class FeatureIntegrationTest {
    @Test fun fullGamesWithExplicitInstructionsForBothTeams() {
        TestData.init()
        Maps.init(TestData.source)
        val w = WorldGen.create(TestData.source, "calls", "Test", Dates.day(2026, 11, 21))
        for (title in Catalogue.IDS) {
            val t = Catalogue.get(title)
            val teams = w.teams.filter {
                it.titleId == title && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.roster.size >= t.teamSize
            }.take(2)
            assertEquals(title, 2, teams.size)
            val comp = Competition(w.comps.size, "Test", "T", title, w.season, CompTier.LEAGUE,
                entrants = emptyList(), stages = mutableListOf())
            w.comps.add(comp)
            val fixture = Fixture(w.fixtures.size, comp.id, 0, title, w.day, teams[0].id, teams[1].id, 1)
            w.fixtures.add(fixture)
            val starters = Array<List<Int>>(2) { Lineups.auto(w, teams[it]) }
            val calls = MatchCalls.options(title).associate { it.key to it.choices.last() }.toMutableMap()
            assertTrue(title, calls.isNotEmpty())
            val agent = if (title == "valorant") t.characters.first { it.fits(t.lineupRoles[0]) }.id else ""
            if (agent.isNotEmpty()) for (map in MapPools.poolIds(w, title)) calls["agent/$map/0"] = agent
            val plans = Array<PrepPlan?>(2) { PrepPlan(fixture.id, teams[it].id, locked = true, calls = calls) }
            val game = SeriesSim.run(w, fixture, starters, prep = plans).record.games.single()
            assertEquals(title, t.teamSize * 2, game.lines.size)
            assertTrue(title, game.duration > 0)
            for (side in 0..1) {
                val lines = game.lines.filter { it.team == side }
                assertEquals(title, starters[side].toSet(), lines.map { it.playerId }.toSet())
                if (title == "valorant") {
                    assertEquals(agent, lines.single { it.roleId == t.lineup[0] }.charId)
                    assertEquals(t.teamSize, lines.map { it.charId }.distinct().size)
                }
            }
            if (t.isMoba) assertTrue(title, game.early.isNotEmpty())
            if (title == "cs2") {
                assertEquals(UtilityLedger.SIZE * game.lines.size, game.grenade.size)
                assertTrue(game.grenade.any { it > 0 })
            }
        }
    }

    @Test fun dashboardAndWeeklyAlertBaselineSurviveChunkedSave() {
        val w = World("watch", "Test", Dates.day(2028, 6, 1), 2028, listOf("lol"))
        w.dashboard = listOf("Calendar", "hide/guide", "Players")
        repeat(33) { id ->
            w.players.add(Player(id, "Test", "Player", "P$id", Dates.day(2008, 1, 1), "KR", "lol",
                listOf("mid"), dev.uem.em.model.Skills(86), DoubleArray(3), ca = if (id == 32) 60.0 else 80.0))
        }
        val filter = PlayerFilter(title = "lol", country = "KR", ability = 70, role = "mid")
        w.directoryWatches.add(DirectoryWatch(filter, true, DirectoryWatch.scan(w, filter).ids, intArrayOf(31)))
        val out = ByteArrayOutputStream()
        ChunkedSave.write(w, emptyList(), out, 1)
        val copy = ChunkedSave.read(out.toByteArray().inputStream()).first
        assertEquals(w.dashboard, copy.dashboard)
        val watch = copy.directoryWatches.single()
        assertEquals(filter, watch.filter)
        assertArrayEquals(intArrayOf(31), watch.recent)
        assertTrue(DirectoryWatch.changes(copy).single().fresh.isEmpty())
        copy.players[32].ca = 80.0
        DirectoryWatch.apply(copy, DirectoryWatch.changes(copy))
        assertArrayEquals(intArrayOf(32), watch.recent)
        assertEquals(1, copy.inbox.size)
    }
}
