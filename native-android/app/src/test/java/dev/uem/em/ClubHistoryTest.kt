package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class ClubHistoryTest {
    private fun clubs():World {
        TestData.init()
        val w=World("club","Club",Dates.day(2028,6,1),2028,listOf("lol","cs2"))
        w.userOrg=0
        for(i in 0..2) {
            w.orgs.add(Org(i,"Club$i","C$i","KR","KR",teams=mutableListOf(i),balance=9000000.0))
            w.teams.add(Team(i,i,if(i==2)"cs2" else "lol","Club$i","C$i","KR"))
        }
        return w
    }

    @Test fun ownershipSponsorAndTenure() {
        val w=clubs()
        val a=w.orgs[0]
        val b=w.orgs[2]
        assertFalse(ClubProjects.canJoin(w,a,w.orgs[1]))
        assertTrue(ClubProjects.canJoin(w,a,b))
        ManagerHistory.note(w)
        repeat(2) { ClubProjects.invest(w,a) }
        assertEquals(9400000.0,a.balance,.01)
        ClubProjects.acquire(w,a,b,true)
        assertEquals(0,b.ownerOrg)
        val sum=b.balance+a.balance
        val before=a.balance
        ClubProjects.distribute(w,b,10000.0)
        assertEquals(before+1000,a.balance,.01)
        assertEquals(sum,b.balance+a.balance,.01)
        w.sponsorOffers.add(SponsorOffer(1,0,"Store",100.0,2,0.0,w.day+1,rivalOrg=1,rivalPrice=90.0))
        w.day+=2
        repeat(2) { Commerce.expire(w) }
        assertEquals(1,w.orgs[1].sponsors.size)
        w.userOrg=1
        ManagerHistory.note(w)
        val copy=ProtoBuf.decodeFromByteArray(World.serializer(),ProtoBuf.encodeToByteArray(World.serializer(),w))
        assertTrue(copy.orgs[0].backed)
        assertEquals(0,copy.orgs[2].ownerOrg)
        assertEquals(listOf(0,1),copy.tenures.map { it.org })
        assertEquals(w.day,copy.tenures.first().until)
    }

    @Test fun missingGamesAndGoldenRoad() {
        val w=clubs()
        val t=Catalogue.get("lol")
        val lines=t.lineup.mapIndexed { i,role ->
            val p=Player(i,"A","B","P$i",0,"KR","lol",listOf(role),dev.uem.em.model.Skills(DoubleArray(86){60.0}),DoubleArray(3){90.0})
            w.players.add(p)
            p.stats.add(SeasonLine(2028,"lol",0,gp=2,w=2,ratingSum=2.5))
            Line(i,0,role,rating=1.25,s=DoubleArray(t.stats.size))
        }
        w.players.first().contracts.add(ContractRec(w.day,2028,0,50000.0,2029,"transfer"))
        w.transfers.add(Transfer(w.day,2028,0,1,0,123.0,"transfer"))
        val old=BoxStore.unpaged()
        try {
            BoxStore.clear()
            for(i in 0..2) {
                val c=Competition(i,"Event$i","E$i","lol",2028,listOf(CompTier.LEAGUE,CompTier.INTERNATIONAL,CompTier.WORLDS)[i],
                    entrants=emptyList(),stages=mutableListOf(Stage("Final",StageType.SINGLE_ELIM,w.day,1)),
                    teamIds=mutableListOf(0,1),status=2,placements=mutableListOf(0,1),defKey=listOf("lol:league","lol:msi","lol:worlds")[i])
                c.stages.first().fixtureIds.add(i)
                w.comps.add(c)
                w.fixtures.add(Fixture(i,i,0,"lol",w.day,0,1,1,done=true,winner=0,scoreA=1,winnerOdds=125))
                if(i!=1) BoxStore.put(w,MatchRecord(i,w.day,listOf(GameRecord(0,900,"",lines=lines))))
            }
            val book=CareerBook(w,"lol",2028,0)
            assertTrue(book.entries("Golden Road").single().label.contains("Golden Road"))
            assertEquals(3,book.entries("Upsets").size)
            assertTrue(book.rosters().single().text.contains("unchanged run 1"))
            assertTrue(dealReview(w,w.players.first()).single().text.contains("2 games"))
            assertTrue(book.grades().single().label.contains("Pending"))
        } finally { BoxStore.clear();BoxStore.restore(old) }
    }
}
