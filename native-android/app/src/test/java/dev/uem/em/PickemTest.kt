package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.PickCall
import dev.uem.em.mgmt.Pickem
import dev.uem.em.mgmt.Spoilers
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pick'em (see mgmt.Pickem): the call of a world championship, the other three calls, the points round by round and at the end. */
class PickemTest {
    @Test
    fun aChampionshipCalledAndCounted() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("pickem"), "Pickem", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        Career.takeJob(w, w.orgs.filter { o -> o.teams.any { w.teams[it].let { t -> t.active && t.leagueId >= 0 && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() } } }.maxByOrNull { it.rep }!!.id)
        val c = w.comps.first { Pickem.championship(it) && it.season == 2027 }
        assertFalse("not open months ahead", Pickem.open(w, c)); assertTrue(Pickem.openNow(w).isEmpty())
        var g = 0
        while (c.status == 0 && g++ < 400) Advance.run(w, 1)
        assertEquals(1, c.status)
        assertTrue("open once the field is known", Pickem.open(w, c)); assertEquals(listOf(c.id), Pickem.openNow(w).map { it.id })

        // The rounds halve down to the champion, every one worth eight points.
        val sizes = Pickem.sizes(c)
        assertEquals(1, sizes.last()); assertTrue(sizes.zipWithNext().all { (a, b) -> a > b })
        if (sizes.first() == 8) assertEquals(32, Pickem.most(c))
        assertEquals("Champion", Pickem.label(c, sizes.size - 1)); assertEquals("Final", Pickem.label(c, sizes.size - 2))

        val base = Pickem.byRating(w, c).rounds.map { it.teams.toList() }
        assertNull(Pickem.problem(c, base))
        // What is not a call: too few teams, a finalist who does not get that far, too many of one group.
        assertNotNull(Pickem.problem(c, base.dropLast(1)))
        val stranger = c.teamIds.first { it !in base[0] }
        assertNotNull(Pickem.problem(c, base.dropLast(1) + listOf(listOf(stranger))))
        if (c.stages[0].type == StageType.GROUPS) {
            val group = Pickem.groupOf(c); val full = group.getValue(base[0][0])
            val third = c.teamIds.first { group[it] == full && it !in base[0] }
            val other = base[0].last { group[it] != full }
            assertNotNull("three of a group", Pickem.problem(c, listOf(base[0] - other + third) + base.drop(1).map { r -> r.map { if (it == other) third else it } }))
        }
        assertTrue(Pickem.call(w, c, base)); assertEquals(1, w.pickems.size)
        // Changed before the first match: still one call, the others' stay as they were.
        val e = Pickem.entry(w, c)!!; val fans = e.fans.rounds.map { it.teams.toList() }
        val changed = base.dropLast(1) + listOf(listOf(base[sizes.size - 2].last()))
        assertTrue(Pickem.call(w, c, changed)); assertEquals(1, w.pickems.size); assertEquals(changed, e.yours.rounds.map { it.teams.toList() }); assertEquals(fans, e.fans.rounds.map { it.teams.toList() })
        for (x in Pickem.calls(e)) assertNull("every one of the four is a possible call", Pickem.problem(c, x.rounds.map { it.teams }))
        val again = ProtoBuf.decodeFromByteArray(World.serializer(), ProtoBuf.encodeToByteArray(World.serializer(), w))
        assertEquals("kept in the save", changed, Pickem.entry(again, again.comps[c.id])!!.yours.rounds.map { it.teams.toList() })

        // Round after round is settled, and what is settled stays so.
        var known = Pickem.reached(w, c)
        assertTrue("nothing is settled yet", known.all { it == null }); assertEquals(0, Pickem.points(c, e.experts, known))
        g = 0
        var last = 0
        while (!c.done && g++ < 90) {
            Advance.run(w, 1)
            val now = Pickem.reached(w, c)
            for (i in known.indices) if (known[i] != null) assertEquals("round $i", known[i], now[i])
            for (i in 1 until now.size) if (now[i] != null && now[i - 1] != null) assertTrue(now[i - 1]!!.containsAll(now[i]!!))
            known = now
            Pickem.points(c, e.experts, now).let { assertTrue(it >= last); last = it }
            if (c.stages[0].fixtureIds.any { w.fixtures[it].done }) assertFalse("closed with the first match", Pickem.call(w, c, base))
        }
        assertTrue(c.done)
        assertEquals("the last word", listOf(c.placements.first()), Pickem.reached(w, c).last()!!.toList())
        // The four are counted; a perfect call makes every point.
        for (x in Pickem.calls(e)) assertTrue(x.points in 0..Pickem.most(c))
        assertEquals(Pickem.most(c), Pickem.points(c, PickCall(Pickem.reached(w, c).map { r -> dev.uem.em.mgmt.PickRound(dev.uem.em.model.IntList.of(r!!.toList())) }), Pickem.reached(w, c)))
        assertTrue(w.inbox.any { it.from == "Pick'em" && it.subject.startsWith(c.short) })
        assertEquals(1, Pickem.history(w).size)
        // With a result of it covered neither the message nor the years tell anything before it is seen.
        val final = c.stages.last().fixtureIds.last { w.fixtures[it].done }
        w.covered.add(final)
        val told = w.inbox.size
        Pickem.settle(w, c)
        assertEquals(told + 1, w.inbox.size)
        w.inbox.last().let { m -> assertTrue(Pickem.wrote(m)); for (id in c.placements.take(4)) assertFalse("${m.subject}: ${m.body}", w.teams[id].name in m.subject + m.body) }
        assertTrue(Pickem.history(w).isEmpty())
        Spoilers.reveal(w, final)
        assertEquals(1, Pickem.history(w).size)
        println("PICKEM points ${Pickem.calls(e).map { it.points }} of ${Pickem.most(c)}")
    }
}
