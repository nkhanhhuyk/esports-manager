package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.sim.DraftSession
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class PlaybooksTest {
    @Test fun storedPlansAreSnapshotsAndUnavailableStartersFallBack() {
        TestData.init()
        val w = World("plans","test",Dates.day(2029,4,1),2029,listOf("lol"),userOrg=0)
        val t = Catalogue.get("lol")
        val team = Team(0,0,t.id,"Club","C","KR")
        w.teams.add(team)
        w.comps.add(Competition(0,"League","L",t.id,w.season,CompTier.LEAGUE,entrants=emptyList(),stages=mutableListOf()))
        val f = Fixture(0,0,0,t.id,w.day+2,0,1,3)
        for ((id,role) in t.lineup.withIndex()) {
            w.players.add(Player(id,"A","B","P$id",Dates.day(2005,1,1),"KR",t.id,listOf(role),
                dev.uem.em.model.Skills(DoubleArray(86){65.0}),DoubleArray(3){90.0},teamId=0))
            team.roster.add(id)
            team.lineup.add(id)
        }
        val draft=DraftBoard(priority="one",threat="two",counter="three",backup="four")
        val p=PrepPlan(f.id,0,"counter",board=draft)
        assertTrue(Playbooks.save(team,1,p))
        p.board=null
        assertTrue(Playbooks.save(team,2,p))
        val copy=ProtoBuf.decodeFromByteArray(Team.serializer(),ProtoBuf.encodeToByteArray(Team.serializer(),team))
        val book=copy.playbooks.first()
        assertEquals(2,copy.playbooks.size)
        assertEquals(listOf("three","one","four"),book.board!!.choices(listOf("two")))
        assertTrue(Playbooks.apply(w,f,team,book))
        assertEquals(team.lineup,Playbooks.lineup(w,f,team,emptyList()))
        w.players.first().injuryUntil=w.day+9
        assertTrue(Playbooks.lineup(w,f,team,emptyList()).isEmpty())
        assertFalse(Playbooks.apply(w,f,team,book))
        w.players.first().injuryUntil=0
        Prep.planFor(w,f.id,0)!!.locked=true
        assertFalse(Playbooks.apply(w,f,team,book))
    }

    @Test fun automaticDraftRespectsLocksAndUsesBackup() {
        TestData.init()
        val t=Catalogue.get("lol")
        val players=Array(2) { side -> t.lineup.mapIndexed { i,role ->
            Player(5*side+i,"A","B","P$i",Dates.day(2005,1,1),"KR",t.id,listOf(role),
                dev.uem.em.model.Skills(DoubleArray(86){65.0}),DoubleArray(3){90.0}) } }
        val heroes=t.characters.filter { it.fits(t.lineupRoles.first()) }
        val board=DraftBoard(priority=heroes[0].id,ban=heroes[1].id,backup=heroes[2].id)
        val other=DraftBoard(ban=heroes[3].id)
        val session=DraftSession(t,Patch(emptyMap(),emptyMap()),players,arrayOf("",""),0,
            arrayOf(setOf(board.priority),setOf(board.backup)),Rng.of("playbooks"),boards=arrayOf(board,other))
        session.aiStep()
        assertTrue(session.bans.contains(board.ban))
        while (session.current()?.second == true) {
            val side = session.current()!!.first
            session.ban(t.characters.first { it.id != board.backup && session.legal(side,true,it.id) }.id)
        }
        val result=session.runAll()
        assertFalse(board.priority in result.picks[0])
        assertTrue(board.backup in result.picks[0])
        assertEquals(10,result.picks.flatMap { it }.distinct().size)
    }
}
