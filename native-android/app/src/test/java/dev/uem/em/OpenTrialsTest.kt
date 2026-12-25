package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.OpenTrials
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Open trial weekends of an amateur club you run (see mgmt.OpenTrials). */
class OpenTrialsTest {
    companion object {
        /** A career that runs an amateur club: the first club of [titleId] that can be taken over. */
        fun career(seed: String, titleId: String): Pair<World, Team> {
            TestData.init(); BoxStore.clear()
            val w = WorldGen.create(TestData.source, seed, "T", Dates.day(2026, 11, 21), titles = listOf(titleId))
            w.simDetail = "fast"
            PastPlaces.open(w)
            for (si in Amateur.scenes(w, titleId)) {
                val s = w.amScenes[si]
                val ci = s.clubs.indices.firstOrNull { AmateurJobs.open(w, si, it) } ?: continue
                val team = AmateurJobs.prepare(w, si, ci) ?: continue
                w.userOrg = team.orgId; w.spectator = false; w.sacked = false
                AmateurJobs.begin(w); Career.setupBoard(w)
                return w to team
            }
            error("no club")
        }
    }

    private fun weekend(titleId: String) {
        val (w, team) = career("open-trials-$titleId", titleId)
        val t = Catalogue.get(titleId)
        val org = w.orgs[team.orgId]
        assertNull(OpenTrials.blocked(w, team))
        val days = OpenTrials.days(w)
        assertTrue("Saturdays, at least two days ahead: ${days.map { Dates.format(it) }}", days.all { Dates.dow(it) == 6 && it >= w.day + 2 })
        assertFalse("not on another day", OpenTrials.book(w, team, "", days[0] + 1))
        val role = t.lineup[1]
        val before = org.balance; val price = OpenTrials.cost(w, team)
        assertTrue("a room for $price", price in 200.0..3_000.0)
        assertTrue(OpenTrials.book(w, team, role, days[0])); assertEquals(before - price, org.balance, 0.01)
        assertNotNull("one at a time", OpenTrials.blocked(w, team)); assertFalse(OpenTrials.book(w, team, role, days[1]))
        val roster = team.roster.toList()
        while (w.day < days[0]) Advance.day(w)

        // Enough for two mixed teams, more of the position asked for, everybody free and of the club's country.
        val x = OpenTrials.current(w, team)!!
        assertTrue("${x.guests.size} came", x.guests.size in t.teamSize * 2 - 2..t.teamSize * 2 + 8)
        assertTrue(x.guests.count { it.role == role } >= x.guests.count { it.role != role } / 2)
        assertEquals("nobody twice", x.guests.size, x.guests.map { it.playerId }.distinct().size)
        val home = Amateur.home(w, team)
        for (g in x.guests) {
            val p = w.players[g.playerId]
            assertTrue(p.handle, p.teamId < 0 && !p.retired && p.titleId == titleId && p.id !in roster)
            assertTrue("${p.handle}: ${p.nat} of $home", home in p.nats()); assertEquals(g.role, p.mainRole)
            assertTrue("${p.handle} is ${Dates.ageAt(p.birth, w.day)}", Dates.ageAt(p.birth, w.day) in t.minAge..23)
            assertTrue(g.first in 30..99 && g.second in 30..99); assertTrue("an amateur: ${p.ca}", p.ca < 70)
        }
        assertTrue("best marks first", x.guests.zipWithNext().all { (a, b) -> a.first + a.second >= b.first + b.second })
        assertTrue(w.inbox.any { OpenTrials.wrote(it) })
        val sum = x.guests.map { it.first + it.second to w.players[it.playerId].ca }
        println("TRIAL ${team.name} ($home): ${x.guests.joinToString { g -> w.players[g.playerId].let { "${it.handle} ${t.role(g.role).short} %.0f-%.0f ${OpenTrials.text(g)}".format(it.ca, it.pa) } }}")

        // Two sign on the spot, for an allowance; the others go home a week later.
        for (g in x.guests.take(2)) {
            val p = w.players[g.playerId]
            val r = OpenTrials.sign(w, x, g)
            assertTrue(r.text, r.ok); assertTrue(g.signed); assertEquals(team.id, p.teamId); assertTrue(p.id in team.roster); assertTrue("${p.salary}", p.salary in 200.0..20_000.0)
        }
        val again = ProtoBuf.decodeFromByteArray(World.serializer(), ProtoBuf.encodeToByteArray(World.serializer(), w))
        assertEquals("kept in the save", x.guests.map { it.playerId to it.signed }, again.openTrials.last().guests.map { it.playerId to it.signed })
        repeat(OpenTrials.STAY + 1) { Advance.day(w) }
        assertNull(OpenTrials.current(w, team)); assertFalse("gone home", OpenTrials.sign(w, x, x.guests.last()).ok)
        assertNotNull("not every week", OpenTrials.blocked(w, team))
        w.day = x.day + OpenTrials.PAUSE
        assertNull(OpenTrials.blocked(w, team))
        assertTrue(sum.isNotEmpty())
    }

    @Test fun aWeekendInOneGame() = weekend("lol")
    @Test fun aWeekendInAnother() = weekend("cs2")

    /** A club no national league knows (careers from before those leagues): its country's free agents and new faces. */
    @Test fun aClubWithoutANationalLeague() {
        val (w, team) = career("open-trials-alone", "cs2")
        w.amScenes.clear(); assertNull(Amateur.clubOf(w, team))
        val day = OpenTrials.days(w)[0]
        assertTrue(OpenTrials.book(w, team, "", day)); w.day = day; OpenTrials.daily(w)
        val g = w.openTrials.last().guests; val home = Amateur.home(w, team)
        assertTrue("${g.size}", g.size >= Catalogue.get("cs2").teamSize * 2 - 2)
        for (x in g) w.players[x.playerId].let { assertTrue(it.handle, home in it.nats() && it.teamId < 0 && it.ca < 70) }
        val r = OpenTrials.sign(w, w.openTrials.last(), g[0]); assertTrue(r.text, r.ok)
    }

    /** Good players tend to get good marks, but two scrims are not proof. */
    @Test fun theMarksSaySomethingNotEverything() {
        val (w, team) = career("open-trials-marks", "valorant")
        var r = 0.0
        repeat(6) { k ->
            val day = OpenTrials.days(w)[0]
            w.openTrials.clear(); w.orgs[team.orgId].balance = 50_000.0
            assertTrue(OpenTrials.book(w, team, "", day)); w.day = day; OpenTrials.daily(w)
            val g = w.openTrials.last().guests
            val a = g.map { (it.first + it.second).toDouble() }
            val b = g.map { x -> w.players[x.playerId].let { dev.uem.em.sim.Ratings.effectiveness(it, Catalogue.get(it.titleId), Catalogue.get(it.titleId).role(x.role)) } }
            val ma = a.average(); val mb = b.average()
            r += a.indices.sumOf { (a[it] - ma) * (b[it] - mb) } / Math.sqrt(a.sumOf { (it - ma) * (it - ma) } * b.sumOf { (it - mb) * (it - mb) })
            assertTrue("trial $k", g.isNotEmpty())
        }
        println("TRIAL marks and ability: correlation %.2f".format(r / 6))
        assertTrue("correlation ${r / 6}", r / 6 in 0.25..0.92)
    }
}
