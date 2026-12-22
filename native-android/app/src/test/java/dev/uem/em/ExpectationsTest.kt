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
}
