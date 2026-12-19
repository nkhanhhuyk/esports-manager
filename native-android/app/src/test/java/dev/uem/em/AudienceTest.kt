package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.*
import kotlinx.serialization.protobuf.ProtoBuf

@OptIn(ExperimentalSerializationApi::class)
class AudienceTest {
    @Test fun localAndGlobalInterest() {
        TestData.init()
        val w=World("a","test",20000,2028,listOf("lol"))
        val t=Team(0,0,"lol","Club","C","KR",country="KR")
        w.teams.add(t)
        val org=Org(0,"Club","C","KR","KR",teams=mutableListOf(0))
        w.orgs.add(org)
        val before=Economy.monthly(w,org).revenue.getValue("Media")
        assertEquals(1.0,Audience.team(w,t),0.0)
        w.gamePop["lol:KR"]=1.3
        assertTrue(Economy.monthly(w,org).revenue.getValue("Media")>before)
        assertEquals(1.0,Audience.index(w,"lol","JP"),0.0)
        w.gamePop["lol"]=.75
        assertEquals(.75,Audience.index(w,"lol","JP"),0.0)
        w.gamePop.clear()
        Audience.rollover(w)
        val normal=w.gamePop.getValue("lol:KR")
        w.gamePop.clear()
        w.comps.add(Competition(0,"Cup","Cup","lol",2028,CompTier.WORLDS,entrants=emptyList(),stages=mutableListOf(),status=2,placements=mutableListOf(0)))
        Audience.rollover(w)
        assertTrue(w.gamePop.getValue("lol:KR")>normal)
        val restored=ProtoBuf.decodeFromByteArray(World.serializer(),ProtoBuf.encodeToByteArray(World.serializer(),w))
        assertEquals(w.gamePop,restored.gamePop)
    }
}
