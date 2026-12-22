package dev.uem.em

import dev.uem.em.mgmt.ChampionshipSkins
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class ChampionshipSkinsTest {
    @Test fun onlyParticipantsAndOneLaunchEvenAfterReload() {
        TestData.init()
        for (title in listOf("lol","cs2","valorant","mlbb","hok","wildrift","dota2")) {
            val w = World("skins","test",20,2027,listOf(title))
            val org = Org(0,"Home","H","KR","KR",teams=mutableListOf(0))
            w.orgs.add(org)
            w.teams.add(Team(0,0,title,"Home","H","KR"))
            val t = Catalogue.get(title)
            repeat(4) { id ->
                val p = Player(id,"A","B","P$id",0,"KR",title,t.lineup,DoubleArray(86),DoubleArray(3))
                t.characters.firstOrNull()?.let { p.profChar[it.id] = 96.0 }
                w.players.add(p)
            }
            val c = Competition(0,"Final","F",title,2027,CompTier.WORLDS,entrants=emptyList(),stages=ArrayList(),
                status=2,placements=mutableListOf(0),defKey="$title:worlds:playin")
            w.comps.add(c)
            c.pstats[0] = CompStats(0,gp=6)
            c.pstats[1] = CompStats(0,gp=1)
            c.pstats[2] = CompStats(0,gp=0)
            c.pstats[3] = CompStats(1,gp=5)
            val money = org.balance
            val fans = org.fans
            ChampionshipSkins.launch(w,c)
            assertNull(c.skinLine)
            assertTrue(org.ledger.isEmpty())
            c.defKey = "$title:worlds"
            fun copy() = ProtoBuf.decodeFromByteArray(Competition.serializer(),ProtoBuf.encodeToByteArray(Competition.serializer(),c))
            assertNull(copy().skinLine)
            ChampionshipSkins.launch(w,c)
            val line = c.skinLine!!
            assertEquals(listOf(0,1),line.designs.map { it.player })
            assertTrue(line.designs.all { it.target.isNotEmpty() })
            assertTrue(line.revenue>0 && line.fans>0)
            assertEquals(money + line.revenue,org.balance,0.001)
            assertEquals(line.fans.toDouble(),org.fans-fans,0.51)
            assertEquals(1,ChampionshipSkins.history(w,null,1).size)
            assertTrue(ChampionshipSkins.history(w,null,2).isEmpty())
            w.players[0].handle = "renamed"
            val restored = copy()
            assertEquals(line,restored.skinLine)
            assertEquals("P0",restored.skinLine!!.designs.first().handle)
            ChampionshipSkins.launch(w,restored)
            assertEquals(1,org.ledger.size)
            assertEquals(1,w.news.size)
        }
    }
}
