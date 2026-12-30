package dev.uem.em

import dev.uem.em.core.*
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class CareerChoicesTest {
    private fun player(id:Int, birth:Int=2000) = Player(id,"A","B","P$id",Dates.day(birth,1,1),"KR","lol",
        listOf("mid"), dev.uem.em.model.Skills(DoubleArray(86){65.0}), DoubleArray(3){90.0})

    @Test fun changeSurvivesSaveAndPreservesManualLineup() {
        TestData.init()
        val w=World("roles","Team",Dates.day(2029,4,1),2029,listOf("lol"))
        val team=Team(0,0,"lol","Club","C","KR")
        w.teams.add(team)
        w.orgs.add(Org(0,"Club","C","KR","KR"))
        w.userOrg=0
        val p=player(0)
        w.players.add(p)
        team.roster.add(0)
        team.lineup.add(0)
        team.manualLineup=true
        p.teamId=0
        val roles=Catalogue.get("lol").lineup
        p.roles=listOf(roles.first())
        assertFalse(CareerChoices.train(w,p,"invalid"))
        assertTrue(CareerChoices.train(w,p,roles.last()))
        p.injuryUntil=w.day+2
        CareerChoices.practice(w,team,p)
        assertEquals(0,p.path!!.sessions)
        repeat(2) { w.day+=7; CareerChoices.practice(w,team,p) }
        val copy=ProtoBuf.decodeFromByteArray(World.serializer(),ProtoBuf.encodeToByteArray(World.serializer(),w))
        val q=copy.players.first()
        val club=copy.teams.first()
        repeat(2) { copy.day+=7; CareerChoices.practice(copy,club,q) }
        assertEquals(listOf(roles.last(),roles.first()),q.roles)
        assertEquals(listOf(0),club.lineup)
        assertTrue(club.manualLineup)
        assertEquals(1,q.path!!.moves.size)
        assertTrue(CareerChoices.train(copy,q,roles.first()))
        CareerChoices.stop(q)
        repeat(5) { CareerChoices.practice(copy,club,q) }
        assertEquals(roles.last(),q.mainRole)
    }

    @Test fun oneSeasonBreakAndProtectedVeterans() {
        TestData.init()
        val seed=generateSequence(0){it+1}.first { Rng.derive(it.toString(),"veteran",0,2029).next()<0.12 }
        val w=World(seed.toString(),"Team",Dates.day(2029,4,1),2029,listOf("lol"))
        val p=player(0,1995)
        val signed=player(1,1975).apply { teamId=0 }
        val old=player(2,1980).apply { retiredSeason=2020 }
        val free=player(3,1975)
        p.stats.add(SeasonLine(2028,"lol",0,gp=10))
        w.players.addAll(listOf(p,signed,old,free))
        val rng=generateSequence(0){it+1}.first { Rng.of(it.toString()).next()<.1 }
        CareerChoices.winter(w,Rng.of(rng.toString()))
        assertTrue(p.retired)
        assertEquals(2030,p.path!!.returnSeason)
        assertTrue(free.retired)
        assertTrue(CareerChoices.openToRotation(w,signed))
        w.season++
        w.day+=365
        CareerChoices.winter(w,Rng.of("next"))
        assertFalse(p.retired)
        assertEquals(-1,p.teamId)
        assertEquals(10,p.stats.totalGames())
        assertFalse(signed.retired)
        assertEquals(2020,old.retiredSeason)
    }

    /** Until 30 Dec 2026 nobody under 33 ever stopped: after seven seasons 29,500 players of a career had no club. */
    @Test fun playersWhoFindNoClubMoveOn() {
        // Just out of a contract, or a child: never. Two years and more without a club: more and more often, the good ones less.
        assertEquals(0.0, CareerChoices.movesOn(25, 0.6, 50.0, false, false), 0.0)
        assertEquals(0.0, CareerChoices.movesOn(17, 5.0, 40.0, false, false), 0.0)
        assertTrue(CareerChoices.movesOn(24, 3.2, 50.0, false, false) > CareerChoices.movesOn(24, 1.2, 50.0, false, false) * 3)
        assertTrue(CareerChoices.movesOn(24, 3.2, 63.0, false, false) < CareerChoices.movesOn(24, 3.2, 50.0, false, false) / 2)
        assertTrue(CareerChoices.movesOn(24, 3.2, 50.0, false, true) < CareerChoices.movesOn(24, 3.2, 50.0, false, false) / 2)
        // In an amateur or university club they go on until their late twenties.
        assertEquals(0.0, CareerChoices.movesOn(25, 9.0, 40.0, true, false), 0.0)
        assertTrue(CareerChoices.movesOn(31, 9.0, 40.0, true, false) in 0.3..0.6)

        TestData.init()
        val w = World("moves-on", "Team", Dates.day(2032, 1, 1), 2032, listOf("lol"))
        val team = Team(0, 0, "lol", "Club", "C", "KR"); w.teams.add(team)
        fun at(year: Int, club: Int) = CareerEntry(year, Dates.day(year, 1, 5), club, if (club >= 0) "signed" else "youth")
        repeat(900) { id ->
            w.players.add(player(id, 2008).apply {
                ca = 46.0; teamId = -1
                when (id / 300) { 0 -> career.add(at(2028, -1)); 1 -> career.add(at(2031, 0)); else -> { career.add(at(2028, 0)); teamId = 0; contractEnd = 2033 } }
            })
        }
        w.shortlist.addAll(0 until 20)
        CareerChoices.winter(w, Rng.of("x"))
        val gone = w.players.filter { it.retired }
        println("without a club for four years: ${gone.count { it.id < 300 }} of 300 stop; for one: ${gone.count { it.id in 300 until 600 }}; with a contract: ${gone.count { it.id >= 600 }}")
        assertTrue(gone.count { it.id < 300 } in 110..190)
        assertTrue(gone.none { it.id >= 300 && it.id < 600 } && gone.none { it.id >= 600 })
        assertTrue("players on your shortlist keep going", gone.none { it.id < 20 })
        assertTrue(gone.all { it.path?.chapter in CareerChoices.MOVED_ON && it.retiredSeason == 2032 && it.path?.returnSeason == 0 })
        // They do not come back as coaches, and nobody writes about them.
        assertTrue(w.news.none { n -> n.title.contains("retire", true) })
        Staffing.pool(w, Rng.of("staff"))
        assertTrue(w.staff.none { s -> gone.any { it.id == s.playerId } })
    }
}
