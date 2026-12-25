package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import kotlinx.serialization.*
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class ExpectationsTest {
    @Serializable private class OldNews(val day:Int,val title:String,val body:String)
    @Test fun snapshotAndOlderArticles() {
        val old=ProtoBuf.encodeToByteArray(OldNews.serializer(),OldNews(0,"Old","Text"))
        assertEquals(-1,ProtoBuf.decodeFromByteArray(News.serializer(),old).forecastComp)
        val w=World("test","Test",20000,2028,listOf("lol"))
        repeat(3) { w.teams.add(Team(it,it,"lol","Club$it","C$it","KR",elo=1600.0-it*100)) }
        val c=Competition(0,"Spring","Spring","lol",2028,CompTier.LEAGUE,leagueId=0,entrants=emptyList(),
            stages=mutableListOf(),teamIds=mutableListOf(1,2,0))
        w.comps.add(c)
        Expectations.review(w,c)
        assertTrue(w.news.isEmpty())
        Expectations.preview(w,c)
        w.teams[2].elo=2000.0
        c.placements.addAll(listOf(2,0,1))
        c.status=2
        Expectations.review(w,c)
        val result=w.news.last()
        assertEquals(listOf(0,1,2),result.teamIds)
        assertTrue(result.body.contains("+2"))
        val restored=ProtoBuf.decodeFromByteArray(News.serializer(),ProtoBuf.encodeToByteArray(News.serializer(),result))
        assertEquals(0,restored.forecastComp)
        assertEquals(4,Headlines.posts(w,"lol",setOf(1)).count { it.forecastComp==0 })
    }

    /** Some hundred leagues open on the same days: their expectations are one entry of a news list, the reader's own league's first. */
    @Test fun aDaysExpectationsAreOneStory() {
        val w=World("test","Test",20000,2028,listOf("lol"))
        repeat(12) { w.teams.add(Team(it,it,"lol","Club$it","C$it","KR",elo=1600.0-it*10)) }
        repeat(6) { k -> w.comps.add(Competition(k,"League $k","L$k","lol",2028,CompTier.LEAGUE,leagueId=k,entrants=emptyList(),
            stages=mutableListOf(),teamIds=mutableListOf(k*2,k*2+1),prestige=if (k==4) 80 else 50)) }
        repeat(9) { w.news.add(News(w.day-1,"Story $it","Text",listOf(0))) }
        for (c in w.comps) { Expectations.preview(w,c); w.news.add(News(w.day,"Between ${c.id}","Text",listOf(0))) }
        fun list(n:Int) = Headlines.latest(w,n)
        // Nobody's club: the leading league stands for all six.
        var one=list(8).single { it.news.title==Expectations.PREVIEW }
        assertEquals(4,one.news.forecastComp); assertEquals(5,one.others)
        assertSame(one.news,NewsArchive.at(w,one.index))
        assertEquals(8,list(8).size)
        assertEquals(listOf("Between 5","Between 4","Between 3"),list(8).filter { it.news.title!=Expectations.PREVIEW }.take(3).map { it.news.title })
        // A followed team's league comes first; every league's stays on record.
        w.followed.add(3)
        one=list(3).single { it.news.title==Expectations.PREVIEW }
        assertEquals(1,one.news.forecastComp); assertEquals(5,one.others)
        assertEquals(6,w.news.count { it.title==Expectations.PREVIEW })
        // The feed: the reader's league (on both networks), not all six.
        assertEquals(setOf(1),Headlines.posts(w,"lol",emptySet()).filter { it.forecastComp>=0 }.map { it.forecastComp }.toSet())
        w.followed.clear()
        assertEquals(setOf(4),Headlines.posts(w,null,emptySet()).filter { it.forecastComp>=0 }.map { it.forecastComp }.toSet())
    }

    /** The host cities of a season's events are known on one day: one entry, the reader's own game's first. */
    @Test fun aSeasonsHostCitiesAreOneStory() {
        val w=World("test","Test",20000,2028,listOf("lol","dota2"))
        w.teams.add(Team(0,0,"dota2","Club","C","KR"))
        fun event(id:Int,title:String,name:String,tier:CompTier,prestige:Int) = Competition(id,name,"E$id",title,2028,tier,entrants=emptyList(),stages=mutableListOf(),teamIds=mutableListOf(),prestige=prestige)
            .also { w.comps.add(it); w.news.add(News(w.day,"${it.name}${dev.uem.em.comp.Hosts.HOST_CITY}Seoul","Seoul wins the bid to host ${it.name}.")) }
        event(0,"lol","Worlds 2028",CompTier.WORLDS,100); event(1,"dota2","The International 2028",CompTier.WORLDS,95); event(2,"lol","Mid-Season Invitational 2028",CompTier.INTERNATIONAL,80)
        w.news.add(News(w.day,"A story","Text",listOf(0)))
        var list=Headlines.latest(w,8)
        assertEquals(listOf("A story","Worlds 2028: host city Seoul"),list.map { it.news.title }); assertEquals("and 2 other events",list[1].more)
        w.followed.add(0)
        list=Headlines.latest(w,8)
        assertEquals("The International 2028: host city Seoul",list[1].news.title); assertEquals(2,list[1].others)
    }
}
