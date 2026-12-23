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
        GameChanges.winter(w)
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
}
