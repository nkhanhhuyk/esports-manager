package dev.uem.em

import dev.uem.em.mgmt.Leadership
import dev.uem.em.model.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

class LeadershipTest {
    @OptIn(ExperimentalSerializationApi::class)
    @Test fun defaultsOverridesAbsenceAndSave() {
        TestData.init()
        val w = World("lead", "Team", 50, 2029, listOf("lol"))
        val t = Team(0,0,"lol","One","O","KR")
        w.teams.add(t)
        w.orgs.add(Org(0,t.name,t.short,"KR","KR"))
        w.userOrg=0
        repeat(3) { i ->
            val p = Player(i,"A","B","P$i",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(DoubleArray(86){50.0}),DoubleArray(3))
            p.teamId=0
            w.players.add(p)
            t.roster.add(i)
            t.lineup.add(i)
        }
        w.players[0].attrs[Attrs.idx("leadership")]=95.0
        w.players[1].attrs[Attrs.idx("shotcalling")]=95.0
        assertEquals(0,Leadership.pick(w,t,t.lineup,true)?.id)
        assertEquals(1,Leadership.pick(w,t,t.lineup,false)?.id)
        val auto = Leadership.coordination(w,t,t.lineup)
        assertTrue(Leadership.support(w,t,2)>0)
        assertEquals(0.0,Leadership.support(w,t,0),0.0)
        assertTrue(Leadership.assign(w,t,true,2))
        assertTrue(Leadership.assign(w,t,false,2))
        assertTrue(auto>Leadership.coordination(w,t,t.lineup))
        assertEquals(1,Leadership.pick(w,t,listOf(0,1),false)?.id)
        assertFalse(Leadership.assign(w,t,false,44))
        val copy=ProtoBuf.decodeFromByteArray(World.serializer(),ProtoBuf.encodeToByteArray(World.serializer(),w))
        assertEquals(2,copy.teams[0].caller)
        assertEquals(2,copy.teams[0].captain)
        w.players[2].injuryUntil=55
        assertEquals(0,Leadership.pick(w,t,t.lineup,true)?.id)
        w.day=56
        assertEquals(2,Leadership.pick(w,t,t.lineup,true)?.id)
        assertTrue(Leadership.assign(w,t,true,-1))
        assertEquals(0,Leadership.pick(w,t,t.lineup,true)?.id)
        w.role="gm"
        assertFalse(Leadership.assign(w,t,true,2))
    }
}
