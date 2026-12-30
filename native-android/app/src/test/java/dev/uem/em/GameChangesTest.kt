package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.GameChanges
import dev.uem.em.model.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class GameChangesTest {
    @Test fun freshMasteryOldHistoryAndExistingCommitments() {
        TestData.init()
        val w = World("winter","test",Dates.day(2028,11,23),2029,listOf("lol","dota2","cs2"))
        w.teams.add(Team(0,0,"dota2","Team","T","KR"))
        w.teams.add(Team(1,1,"cs2","Other","O","KR"))
        fun free() = Player(w.players.size,"A","B","C",Dates.day(2006,1,1),"KR","lol",listOf("mid"),
            dev.uem.em.model.Skills(DoubleArray(86){65.0}),DoubleArray(3){85.0},ca=70.0).also { w.players.add(it) }
        val signed = free().apply { preContractTeam=0 }
        val p = free()
        p.profChar["old"]=93.0
        p.profTitle["lol"]=89.0
        p.stats.add(SeasonLine(2028,"lol",0,10))
        w.firstSeason=2029
        GameChanges.winter(w)
        assertEquals("lol",p.titleId)
        w.firstSeason=2028
        assertTrue("signed for the new season",GameChanges.cases(w).none { it.p === signed })
        GameChanges.change(w,p,"dota2",1)
        assertEquals("lol",signed.titleId)
        val q=ProtoBuf.decodeFromByteArray(Player.serializer(),ProtoBuf.encodeToByteArray(Player.serializer(),p))
        assertEquals("dota2",q.titleId)
        w.teams.add(Team(2, 2, "lol", "Old", "O", "KR"))
        assertEquals("lol", Transfer(w.day, 2028, p.id, 2, -1, 0.0, "release").gameAtMove(w))
        assertEquals("lol", Transfer(w.day - 1, 2028, p.id, -1, -1, 0.0, "trial").gameAtMove(w))
        assertEquals("dota2", Transfer(w.day, 2029, p.id, -1, 0, 0.0, "signed").gameAtMove(w))
        assertEquals("lol",q.stats.first().titleId)
        assertEquals(93.0,q.path!!.gameChange!!.characters.getValue("old"),0.01)
        assertFalse(q.profChar.containsKey("old"))
        assertTrue(q.profTitle.getValue("dota2") < q.profTitle.getValue("lol"))
        assertEquals(65.0,q.attrs[0],0.01)
    }

    /**
     * Until 30 Dec 2026 each game took the best free agent of the others on the day contracts ended: Peyz, Chovy or Massu played another game in
     * one career after the other. Now it is a handful of players whom no club of their own game is about to sign, and not the same in every career.
     */
    @Test fun aStarWhoseContractEndsStaysInTheGameAndCareersDiffer() {
        TestData.init()
        val moved=ArrayList<Set<String>>()
        for (seed in listOf("one","two","three")) {
            val w=dev.uem.em.gen.WorldGen.create(TestData.source,seed,"H",Dates.day(2026,11,21))
            w.firstSeason=w.season-1
            // The thirty best of every game are without a club on the day the clubs start to sign.
            val stars=w.titles.flatMap { id -> w.players.filter { it.titleId==id && !it.retired && it.teamId>=0 }.sortedByDescending { it.ca }.take(30) }
            for (p in stars) { w.teams[p.teamId].let { t -> t.roster.remove(p.id); t.lineup.replaceAll { if (it==p.id) -1 else it } }; p.teamId=-1; p.lockUntil=0 }
            assertTrue("a star may leave their game",GameChanges.cases(w).none { it.p in stars })
            for (year in 0 until 3) {
                val before=w.players.count { it.path?.gameChange!=null }
                GameChanges.winter(w)
                assertTrue("${w.players.count { it.path?.gameChange!=null }-before} in one winter",w.players.count { it.path?.gameChange!=null }-before in 0..6)
                w.season++; w.day+=365
            }
            val changed=w.players.filter { it.path?.gameChange!=null }
            assertTrue("nobody changed games in three winters",changed.isNotEmpty())
            assertTrue(changed.filter { it in stars }.joinToString { it.handle },changed.none { it in stars && (w.season-1-w.firstSeason)<1 })
            for (p in changed) assertEquals(dev.uem.em.titles.Catalogue.get(p.path!!.gameChange!!.from).engine,dev.uem.em.titles.Catalogue.get(p.titleId).engine)
            moved.add(changed.filter { it.real }.map { it.path!!.gameChange!!.from+"|"+it.handle }.toSet())
        }
        assertTrue("the same players in every career: $moved",moved.toSet().size>1)
    }

    /** A star whom the old rule sent into another game comes home once their club there is gone, or lets them go; nobody comes back who is better off. */
    @Test fun whoIsBetterAtTheOldGameReturnsToIt() {
        TestData.init()
        val w=dev.uem.em.gen.WorldGen.create(TestData.source,"home-again","H",Dates.day(2026,11,21))
        w.firstSeason=w.season-1
        val lol=w.players.filter { it.titleId=="lol" && it.teamId>=0 && !it.retired }.sortedByDescending { it.ca }
        val (star,signed,plain)=lol.take(3)
        val level=star.ca; val pool=star.profChar.toMap(); val roles=star.roles
        for (p in listOf(star,signed,plain)) {
            w.teams[p.teamId].let { t -> t.roster.remove(p.id); t.lineup.replaceAll { if (it==p.id) -1 else it } }; p.teamId=-1; p.lockUntil=0
            GameChanges.change(w,p,"dota2",0)
        }
        assertTrue("a beginner in the new game: ${star.ca} after $level",star.ca<level-10)
        val club=w.teams.first { it.titleId=="dota2" && it.active && it.leagueId>=0 && !w.isUserTeam(it.id) }
        club.roster.add(signed.id); signed.teamId=club.id; signed.contractEnd=w.season+3
        // At home in the new game by now: no reason to leave it.
        for (i in 0 until Attrs.COUNT) plain.attrs[i]=30.0
        plain.attrVersion++; plain.ca=80.0
        val left=w.day
        w.day+=365; w.season++
        GameChanges.winter(w)
        assertEquals("lol",star.titleId); assertEquals(roles,star.roles); assertEquals(pool,star.profChar.toMap())
        assertTrue("${star.ca} after $level",star.ca>level-8)
        assertEquals("lol",signed.titleId); assertEquals(-1,signed.teamId); assertFalse(signed.id in club.roster)
        assertEquals("dota2",plain.titleId)
        // The records know which game it was when.
        assertEquals("lol",GameChanges.gameOn(star,left-1)); assertEquals("dota2",GameChanges.gameOn(star,left+10)); assertEquals("lol",GameChanges.gameOn(star,w.day))
        assertEquals("lol",GameChanges.home(star))
        assertEquals(1,dev.uem.em.mgmt.Champions.rolesIn(star,"dota2").size)
        assertTrue(w.news.any { it.title=="Back in their game" && it.milestonePlayer==star.id })
        // Once is enough: they stay now.
        w.day+=365; w.season++
        GameChanges.winter(w)
        assertEquals("lol",star.titleId)
    }
}
