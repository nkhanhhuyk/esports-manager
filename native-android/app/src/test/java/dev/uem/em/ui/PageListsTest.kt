package dev.uem.em.ui

import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the pages list is read from the calendar or in one pass over the save (23 Dec 2026: Home and the development
 * circuits stood still while they went through every series, for every team and player shown). Each short way gives
 * exactly what the long way over the whole save gives; and long names fit the top bar.
 */
class PageListsTest {
    private fun world(): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "lists", "Lists", Dates.day(2026, 11, 21), titles = listOf("mlbb"))
        w.simDetail = "fast"
        val first = w.teams.first { it.titleId == "mlbb" && it.active && it.parentId < 0 && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }
        w.userOrg = first.orgId; dev.uem.em.mgmt.Career.setupBoard(w)
        return w
    }

    private fun same(w: World) {
        val newest = compareByDescending<Fixture> { it.day }.thenByDescending { it.id }
        fun plays(f: Fixture, t: Int) = f.a == t || f.b == t
        val lines = Follow.lines(w, w.teams.map { it.id }, 5)
        var results = 0; var next = 0
        for (t in w.teams.indices) {
            val l = lines[t]!!
            assertEquals("results of ${w.teams[t].name}", w.fixtures.filter { it.done && plays(it, t) }.sortedWith(newest).take(5).map { it.id }, l.results.map { it.id })
            assertEquals("next series of ${w.teams[t].name}", w.fixtures.filter { !it.done && plays(it, t) }.minByOrNull { it.day }?.day, l.next?.day)
            results += l.results.size; if (l.next != null) next++
        }
        assertTrue("$results results and $next coming series compared", results > 100 && next > 10)
        val mine = { id: Int -> w.isUserTeam(id) }
        assertEquals(w.fixtures.filter { !it.done && it.day >= w.day && (mine(it.a) || mine(it.b)) }.sortedBy { it.day }.take(6).map { it.day }, Follow.upcoming(w, 6, team = mine).map { it.day })
    }

    @Test fun shortWaysGiveTheSame() {
        val w = world()
        var due = 0
        Advance.run(w, 150, false, {
            val slow = w.fixtures.asReversed().firstOrNull { !it.done && it.day <= w.day + 1 && (w.isUserTeam(it.a) || w.isUserTeam(it.b)) }
            assertEquals("the series due on ${Dates.format(w.day)}", slow?.id, Advance.userFixtureDue(w)?.id)
            if (slow != null) due++
        })
        assertTrue("$due days before or on a match day", due > 10)
        same(w)
        val slow = w.players.filter { !it.retired }.mapNotNull { p -> Circuits.evidence(w, p)?.takeIf { it.games >= 3 }?.let { p.id to it.rating } }
            .sortedWith(compareByDescending<Pair<Int, Double>> { it.second }.thenBy { it.first }).take(12)
        val fast = Circuits.prospects(w, "mlbb", 12).map { (p, e) -> p.id to e.rating }
        assertTrue("prospects: $fast", fast.size == 12)
        assertEquals(slow.map { it.first }, fast.map { it.first })
        for ((a, b) in slow.zip(fast)) assertEquals(a.second, b.second, 1e-9)

        // A club's record in each event of a season (its Statistics tab).
        var played = 0
        for (t in w.teams.filter { it.titleId == "mlbb" && it.active }.take(60)) {
            val byStage = w.comps.filter { it.season == w.season && t.id in it.teamIds }.sortedBy { it.startDay }.map { c ->
                val fx = c.stages.flatMap { it.fixtureIds }.map { w.fixtures[it] }.filter { it.done && (it.a == t.id || it.b == t.id) }
                Triple(c.id, fx.count { it.winner == t.id }, fx.size)
            }
            assertEquals(t.name, byStage, seriesByEvent(w, t.id, w.season).map { (c, won, n) -> Triple(c.id, won, n) })
            played += byStage.sumOf { it.third }
        }
        assertTrue("$played series", played > 200)

        // The top bar: every event and club fits two lines of a phone; on a wide screen the name stays whole.
        for (c in w.comps) {
            val s = Screen.Comp(c.id)
            assertTrue("'${barTitle(w, s, 18)}' (${c.name})", inTwoLines(barTitle(w, s, 18), 18) && barTitle(w, s, 18).isNotBlank())
            assertEquals(screenTitle(w, s), barTitle(w, s, 80))
        }
        for (t in w.teams) assertTrue(t.name, inTwoLines(barTitle(w, Screen.Team(t.id), 18), 18))
        assertTrue(inTwoLines("Shenzhen NINJAS IN PYJAMAS", 18) && !inTwoLines("League of Legends World Championship 2028", 18))
    }
}
