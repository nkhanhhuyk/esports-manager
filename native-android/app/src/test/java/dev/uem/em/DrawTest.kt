package dev.uem.em

import dev.uem.em.comp.Draw
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.IntList
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The draw of an international's opening stage (see comp.Draw): pots, clubs of a league kept apart, the balls kept with the stage. */
class DrawTest {
    private fun world(seed: String): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, TestData.seed(seed), "Draws", Dates.day(2026, 11, 21), titles = listOf("lol")).also { it.simDetail = "fast" }
    }

    /** A stage with [per] clubs of each of the first leagues, the strongest first. */
    private fun stage(w: World, type: StageType, groups: Int, per: List<Int>): Stage {
        val leagues = w.leagues.filter { it.titleId == "lol" && it.tier == 1 && !it.academy }.sortedByDescending { it.teamIds.size }
        val teams = per.flatMapIndexed { i, n -> leagues[i].teamIds.filter { w.teams[it].active }.take(n).also { assertEquals(n, it.size) } }.sortedByDescending { w.teams[it].elo }
        return Stage("Group Stage", type, w.day + 3, 3, groups = groups, advance = 2, teamIds = IntList.of(teams))
    }

    @Test
    fun everyGroupGetsATeamOfEveryPotAndLeaguesStayApart() {
        val w = world("draw-groups")
        for ((per, most) in listOf(listOf(4, 4, 4, 4) to 1, listOf(4, 3, 3, 3, 3) to 1, listOf(6, 5, 5) to 2)) {
            val st = stage(w, StageType.GROUPS, 4, per)
            val plan = Draw.plan(w, st)!!
            assertEquals(4, plan.places); assertEquals(4, plan.pots.size)
            val seen = HashSet<List<Int>>()
            for (k in 0 until 60) {
                val balls = Draw.run(plan, Rng.derive("groups", k))
                assertEquals(st.teamIds.toSet(), balls.map { it.team }.toSet()); assertEquals(16, balls.size)
                for ((g, bs) in balls.groupBy { it.place }) {
                    assertEquals("group $g: one of each pot", listOf(0, 1, 2, 3), bs.map { it.pot }.sorted())
                    val same = bs.groupingBy { w.teams[it.team].leagueId }.eachCount().values.max()
                    assertTrue("group $g has $same clubs of a league ($per)", same <= most)
                }
                // Pot after pot, and the top four are the seeds of the four groups.
                assertEquals(balls.map { it.pot }, balls.map { it.pot }.sorted())
                assertEquals(st.teamIds.take(4).toSet(), balls.take(4).map { it.team }.toSet())
                seen.add(balls.sortedBy { it.team }.map { it.place })
                // Whoever was passed over had a club of the same league.
                for ((i, b) in balls.withIndex()) for ((_, club) in Draw.passed(plan, balls.take(i), b)) assertEquals(w.teams[b.team].leagueId, w.teams[club].leagueId)
            }
            assertTrue("draws differ (${seen.size})", seen.size > 40)
        }
    }

    @Test
    fun anUnevenFieldAndASwissRound() {
        val w = world("draw-swiss")
        val uneven = Draw.plan(w, stage(w, StageType.GROUPS, 4, listOf(4, 4, 3, 3)))!!
        for (k in 0 until 40) {
            val sizes = Draw.run(uneven, Rng.derive("uneven", k)).groupBy { it.place }.values.map { it.size }.sorted()
            assertEquals(listOf(3, 3, 4, 4), sizes)
        }
        val st = stage(w, StageType.SWISS, 0, listOf(4, 4, 4, 4))
        val plan = Draw.plan(w, st)!!
        for (k in 0 until 40) {
            val balls = Draw.run(plan, Rng.derive("swiss", k))
            val pot = balls.associate { it.team to it.pot }
            val pairs = Draw.pairs(balls)
            assertEquals(8, pairs.size)
            for ((a, b) in pairs) {
                assertEquals("pot 1 meets pot 4, pot 2 meets pot 3", 3, pot.getValue(a) + pot.getValue(b))
                assertTrue("the higher pot first", pot.getValue(a) < pot.getValue(b))
                assertNotEquals("clubs of one league", w.teams[a].leagueId, w.teams[b].leagueId)
            }
        }
        // The chances of a club's opponents before a ball is out: one first opponent, from the pot it meets.
        val mine = plan.pots.first { it.index == 0 }.teams.first()
        val odds = Draw.chances(plan, emptyList(), mine, "x", 400)
        assertEquals("one opponent", 1.0, odds.values.sum(), 1e-6)
        assertTrue(odds.keys.all { it in plan.pots.first { p -> p.index == 3 }.teams })
        assertTrue("three or four of them can come (${odds.size})", odds.size >= 3)
        assertNull("nothing to draw for two teams", Draw.plan(w, Stage("x", StageType.SWISS, 0, 1, teamIds = IntList.of(st.teamIds.take(2)))))
    }

    @Test
    fun theFirstStandIsDrawnAndKept() {
        val w = world("draw-event")
        dev.uem.em.mgmt.Career.takeJob(w, w.orgs.maxByOrNull { it.rep }!!.id)
        val fs = w.comps.first { it.defKey == "lol:fs" || it.defKey == "lol:fs:playin" }
        assertTrue(Draw.drawn(fs))
        assertFalse("a league is not drawn", w.comps.filter { it.leagueId >= 0 }.any { Draw.drawn(it) })
        var g = 0
        while (fs.status == 0 && g++ < 200) Advance.run(w, 1)
        assertEquals(1, fs.status)
        val st = fs.stages.first()
        if (st.type != StageType.GROUPS && st.type != StageType.SWISS) return
        assertEquals("every team has its ball", st.teamIds.toSet(), st.balls.toSet())
        val balls = Draw.of(w, st)
        assertEquals(st.teamIds.size, balls.size)
        if (st.type == StageType.GROUPS) for (b in balls) assertEquals(st.standings.first { it.teamId == b.team }.group, b.place)
        // The draw read back is the draw that was made: the same balls into the same places.
        val again = Draw.run(Draw.plan(w, st)!!, Rng.derive(w.seed, "draw", fs.id, 0))
        assertEquals(again.map { Triple(it.team, it.pot, it.place) }, balls.map { Triple(it.team, it.pot, it.place) })
        assertNotNull("in the news", w.news.lastOrNull { it.title == "The draw for ${fs.short}" })
        for (id in fs.teamIds.filter { w.isMine(it) }) assertTrue(w.inbox.any { it.subject == "${fs.short}: the draw" && w.teams[id].name in it.body })
        // A stage of an older save has no balls: it was set by the seeding.
        st.balls = IntList()
        assertTrue(Draw.of(w, st).isEmpty())
    }
}
