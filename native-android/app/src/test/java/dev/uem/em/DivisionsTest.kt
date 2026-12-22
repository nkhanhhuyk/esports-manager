package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import kotlinx.serialization.*
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class DivisionsTest {
    private val w=World("test","League",20000,2028,listOf("lol","dota2"))
    init {
        TestData.init()
        w.leagues.add(League(0,"lol","KR",1,"League","L",mutableListOf(0)))
        repeat(3) { i ->
            w.teams.add(Team(i,i,if (i==0) "lol" else "dota2","Club$i","C$i","KR",leagueId=0,elo=1650.0,country="KR"))
            w.orgs.add(Org(i,"Club$i","C$i","KR","KR",rep=75.0,balance=30000000.0,teams=mutableListOf(i)))
        }
        w.userOrg=1
        w.role="owner"
    }

    @Test fun saleTransfersDivisionAndAcademyTogether() {
        val a=w.orgs[0]
        val b=w.orgs[1]
        val t=w.teams[0]
        a.distress=3
        w.teams.add(Team(3,0,"lol","Youth","Y","KR",parentId=0,country="KR"))
        a.teams.add(3)
        val fee=Divisions.reserve(w,t)*2.0
        assertTrue(Divisions.submit(w,b,t,fee))
        val loaded=ProtoBuf.decodeFromByteArray(World.serializer(),ProtoBuf.encodeToByteArray(World.serializer(),w))
        assertEquals(0,loaded.orgs[1].slotTarget)
        Divisions.settle(w)
        assertEquals(listOf(0),w.leagues[0].teamIds)
        assertEquals(1,t.orgId)
        assertEquals(1,w.teams[3].orgId)
        assertEquals(listOf(1,0,3),b.teams)
        assertEquals(30000000.0-fee,b.balance,.01)
        assertEquals(30000000.0+fee,a.balance,.01)
        assertEquals(-1,b.slotTarget)
        assertEquals(2028,a.closedSeason)
    }

    @Test fun competitiveSaleProtectsFrozenSeasonAndLosingBid() {
        w.orgs[0].distress=4
        val b=w.orgs[1]
        val price=Divisions.reserve(w,w.teams[0])
        w.firstSeason=w.season
        assertFalse(Divisions.submit(w,b,w.teams[0],price))
        Divisions.settle(w)
        assertEquals(0,w.teams[0].orgId)
        w.season++
        assertTrue(Divisions.submit(w,b,w.teams[0],price))
        Divisions.settle(w)
        assertEquals(2,w.teams[0].orgId)
        assertEquals(30000000.0,b.balance,0.0)
        assertTrue(w.inbox.isNotEmpty())
    }

    @Test fun rescueSponsorLossAndUnbidCollapseKeepContractsAndLeague() {
        val seller=w.orgs[0]
        seller.sponsors.add(Sponsor("Test",1000.0,2030))
        seller.balance=-80.0
        Divisions.month(w,seller,1000.0)
        assertTrue(seller.balance>0)
        seller.balance=-10.0
        Divisions.month(w,seller,1000.0)
        assertTrue(seller.sponsors.isEmpty())
        seller.distress=8
        w.orgs[2].balance=0.0
        Divisions.settle(w)
        assertEquals(2028,seller.closedSeason)
        assertEquals(3,w.teams[0].orgId)
        assertEquals(listOf(0),w.leagues[0].teamIds)
        assertEquals(1,w.teams[1].orgId)
    }
}
