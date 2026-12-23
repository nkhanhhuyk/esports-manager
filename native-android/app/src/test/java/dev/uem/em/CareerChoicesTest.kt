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
}
