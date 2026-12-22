package dev.uem.em

import dev.uem.em.comp.Clashes
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A team due twice on one day plays the more important series; the other moves to the first day both teams are free and
 * its competition still finishes (QualificationTest finds the real cases: Challengers clubs at a VALORANT Masters).
 */
class ClashesTest {
    private fun move(w: World, f: Fixture, day: Int) {
        w.schedule[f.day]!!.remove(f.id); f.day = day; w.schedule.getOrPut(day) { ArrayList() }.add(f.id)
    }

    private fun twice(w: World): List<String> {
        val on = HashMap<Long, Int>()
        for (f in w.fixtures) for (t in intArrayOf(f.a, f.b)) on.merge(t.toLong() * 100_000 + f.day, 1, Int::plus)
        return on.filter { it.value > 1 }.keys.map { "${w.teams[(it / 100_000).toInt()].name} ${Dates.format((it % 100_000).toInt())}" }
    }

    @Test
    fun nobodyPlaysTwiceOnADay() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "clashes", "C", Dates.day(2026, 11, 21), titles = listOf("lol")).also { it.simDetail = "fast" }
        val lck = w.leagues.first { it.short == "LCK" }
        val split = w.comps.first { it.season == 2027 && it.leagueId == lck.id && it.split == 1 }
        while (split.status == 0) Advance.run(w, 1)
        val team = lck.teamIds[0]
        val mine = split.stages[0].fixtureIds.map { w.fixtures[it] }.filter { it.a == team || it.b == team }.sortedBy { it.day }
        assertEquals("nothing to settle in a league's own calendar", emptyList<String>(), twice(w))
        // Three of the club's league matches on one day: two of them move, to different days, and nobody plays twice.
        val day = mine[2].day
        move(w, mine[3], day); move(w, mine[4], day)
        w.userOrg = w.teams[team].orgId
        val mail = w.inbox.size
        assertEquals(2, Clashes.settle(w, day))
        assertEquals("settled once", 0, Clashes.settle(w, day))
        w.userOrg = -1
        assertEquals("the club's manager is told", mail + 2, w.inbox.size)
        println(w.inbox.takeLast(2).joinToString("\n") { "${it.subject}: ${it.body}" })
        assertEquals(emptyList<String>(), twice(w))
        assertTrue(listOf(mine[2], mine[3], mine[4]).count { it.day == day } == 1)
        for (f in mine) assertTrue("the calendar and the match agree", f.id in w.schedule[f.day].orEmpty())
        // An international match outranks a league match, whichever was drawn first.
        val fs = w.comps.first { it.season == 2027 && it.defKey == "lol:fs" }
        while (fs.status == 0) Advance.run(w, 1)
        assertTrue("the split is over before the First Stand, moved matches included", split.done)
        val event = fs.stages[0].fixtureIds.map { w.fixtures[it] }.first { !it.done }
        val own = Fixture(w.fixtures.size, w.comps.first { it.season == 2027 && it.leagueId == lck.id && it.split == 2 }.id, 0, "lol", event.day, event.a, lck.teamIds.first { it != event.a && it != event.b }, 3)
        w.fixtures.add(own); w.schedule[event.day]!!.add(0, own.id)
        val when_ = event.day
        assertEquals(1, Clashes.settle(w, when_))
        assertEquals("the First Stand match stays", when_, event.day)
        assertTrue("the league match moves", own.day > when_)
    }
}
