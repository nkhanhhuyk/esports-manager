package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.NationalJobs
import dev.uem.em.mgmt.Nations
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Coaching a national team beside the club (see mgmt.NationalJobs): from the offer over the squad to the federation's verdict. */
class NationalJobsTest {
    private val start = Dates.day(2026, 11, 21)

    /** A career at the best-known club of one game: somebody federations think of. */
    private fun career(seed: String): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed(seed), "National", start, titles = listOf("lol"))
        val org = w.orgs.filter { o -> o.teams.any { w.teams[it].let { t -> t.active && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() && t.leagueId >= 0 } } }.maxByOrNull { it.rep }!!
        Career.takeJob(w, org.id)
        return w
    }

    private fun until(w: World, day: Int, stop: () -> Boolean = { false }) { var g = 0; while (w.day < day && !stop() && g++ < 500) Advance.run(w, 1) }

    @Test
    fun fromTheOfferToTheVerdict() {
        val w = career("national-job")
        until(w, Dates.day(2027, 2, 3)) { w.nationalOffers.isNotEmpty() }
        assertTrue("a federation offers its job on 1 February", w.nationalOffers.isNotEmpty())
        assertTrue("and writes to you", w.inbox.any { NationalJobs.wrote(it) })
        val o = w.nationalOffers.first()
        val nat = w.teams[o.teamId].nationalOf
        val job = NationalJobs.take(w, o.titleId, nat)!!
        val team = w.teams[job.teamId]
        assertEquals(team.id, w.nationalTeam)
        assertTrue("the other offers are gone", w.nationalOffers.isEmpty())
        assertFalse("its players stay their clubs'", w.isUserTeam(team.id)); assertTrue("its matches are yours", w.isMine(team.id))
        assertNotNull("one national team at a time", NationalJobs.blocked(w, "lol", if (nat == "KR") "CN" else "KR"))

        // Whom you want, whom you leave out.
        val role = Catalogue.get("lol").lineup[2]
        val fit = NationalJobs.candidates(w, job, role).filter { it.main && it.hindrance.isEmpty() }
        assertTrue("a strong nation has a choice of players (${fit.size})", fit.size >= 3)
        val out = fit[0].player.id; val wanted = fit[2].player.id
        NationalJobs.wish(w, wanted, true); NationalJobs.wish(w, out, false)

        // Ten days before the qualifier the staff propose a squad by those wishes; nothing is public yet.
        until(w, Dates.day(2027, 6, 1)) { job.naming >= 0 }
        assertTrue("the staff proposed a squad", NationalJobs.canName(w, job))
        val event = w.comps[job.naming]
        assertEquals("ten days before the event", event.startDay - Nations.SELECT_DAYS, w.day)
        assertTrue("called up as you asked", wanted in team.roster); assertFalse("left out as you asked", out in team.roster)
        assertTrue("not announced", w.squads.none { it.teamId == team.id && it.compId == event.id })
        assertEquals("a goal is set", event.id, job.runs.last().compId)
        // Other nations' squads are public.
        assertTrue(w.squads.any { it.compId == event.id && it.teamId != team.id })

        // You change it: a substitute goes, somebody else comes; a player takes another's place.
        val bench = team.roster.first { it !in team.lineup }
        val comes = NationalJobs.candidates(w, job, role).first { it.hindrance.isEmpty() && it.player.id !in team.roster }.player.id
        assertTrue(NationalJobs.swap(w, bench, comes)); assertTrue(comes in team.roster); assertFalse(bench in team.roster)
        assertTrue(NationalJobs.field(w, 2, comes)); assertEquals(comes, team.lineup[2])
        val roster = team.roster.toList(); val lineup = team.lineup.toList()

        // The save keeps the job with everything in it.
        val again = ProtoBuf.decodeFromByteArray(World.serializer(), ProtoBuf.encodeToByteArray(World.serializer(), w))
        assertEquals(job.teamId, again.nationalTeam); assertEquals(event.id, NationalJobs.now(again)!!.naming); assertEquals(roster, again.teams[team.id].roster.toList())

        // Left alone from here: on the day the squads are registered yours is announced as it stands, and plays as you set it up.
        until(w, event.startDay) { event.status == 1 }
        assertEquals(1, event.status); assertEquals(-1, job.naming)
        val pick = w.squads.last { it.teamId == team.id && it.compId == event.id }
        assertEquals("the squad you named is the one announced", roster.toSet(), pick.players.toSet())
        assertEquals("and the one that plays", roster.toSet(), team.roster.toSet())
        until(w, event.startDay + 1)
        assertEquals("in your lineup", lineup, team.lineup.toList())
        assertFalse("nobody is exchanged once the event runs", NationalJobs.swap(w, roster.first { it !in lineup }, out))

        // The event ends: a place, a verdict, a message; the wishes were for this squad.
        until(w, event.startDay + 40) { event.done }
        assertTrue(event.done)
        val run = job.runs.single()
        assertTrue("a place", run.place >= 1); assertTrue("series were played", run.won + run.lost > 0)
        if (run.place <= run.goal) assertTrue("content (${job.trust})", job.trust > 50) else assertTrue("not content (${job.trust})", job.trust < 50)
        assertTrue(w.inbox.last { NationalJobs.wrote(it) }.subject.startsWith(event.short))
        assertTrue(job.call.isEmpty() && job.leave.isEmpty())

        // 1 December: little trust ends the job; enough of it leads to a new contract at the end of the old one.
        job.trust = 10.0
        w.day = Dates.day(2027, 12, 1)
        NationalJobs.daily(w)
        assertEquals("the federation looks for somebody else", -1, w.nationalTeam)
        assertTrue(w.nationalJobs.single().ended > 0)
    }

    @Test
    fun aContractIsExtendedAndAnOpenJobAskedFor() {
        val w = career("national-open")
        val posts = NationalJobs.posts(w, "lol")
        assertTrue("many nations", posts.size > 30)
        assertTrue("the strongest asks for most", posts.first().demand > posts[10].demand)
        val shut = posts.firstOrNull { !it.open }
        if (shut != null) assertFalse("a bigger name is wanted", NationalJobs.apply(w, "lol", shut).first)
        val open = posts.first { it.open }
        val (ok, text) = NationalJobs.apply(w, "lol", open)
        assertTrue(text, ok)
        val job = NationalJobs.now(w)!!
        assertEquals("a second season follows the first", w.season + NationalJobs.YEARS - 1, job.until)
        job.trust = 70.0
        w.day = Dates.day(job.until, 12, 1); w.season = job.until
        NationalJobs.daily(w)
        assertEquals("extended", w.season + NationalJobs.YEARS, NationalJobs.now(w)!!.until)
        NationalJobs.end(w, "you stepped down")
        assertNull(NationalJobs.now(w)); assertEquals(-1, w.nationalTeam)
        assertTrue(w.news.last().title.startsWith("${w.managerName} leaves"))
    }
}
