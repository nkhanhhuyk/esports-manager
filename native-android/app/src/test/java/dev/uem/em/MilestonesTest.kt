package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class MilestonesTest {
    @Serializable private class OldNews(val day: Int, val title: String, val body: String, val teamIds: List<Int>)
    @Test fun oldNewsAndResumingAtThreshold() {
        val bytes = ProtoBuf.encodeToByteArray(OldNews.serializer(), OldNews(1,"A","B",listOf(4)))
        assertEquals(-1, ProtoBuf.decodeFromByteArray(News.serializer(), bytes).milestonePlayer)
        TestData.init()
        val w = WorldGen.create(TestData.source, "mile", "M", Dates.day(2026,11,21), titles = listOf("lol"))
        val p = w.players.first { it.teamId >= 0 }
        val t = Catalogue.get("lol")
        val line = SeasonLine(w.season, t.id, p.teamId, gp = 100, w = 100, s = DoubleArray(t.stats.size))
        line.s[t.statIndex.getValue("k")] = 1001.0
        p.stats.add(line)
        Milestones.played(w, p, p.teamId, true, 4, false)
        val stories = w.news.filter { it.milestonePlayer == p.id }
        assertEquals(3, stories.size)
        assertEquals(3, Social.feed(w, t.id).count { it.key.startsWith("milestone-") })
        assertEquals(p.id, ProtoBuf.decodeFromByteArray(News.serializer(), ProtoBuf.encodeToByteArray(News.serializer(), stories.first())).milestonePlayer)
        p.milestoneTotals = null
        line.gp++
        Milestones.played(w, p, p.teamId, false, 0, false)
        assertEquals(3, w.news.count { it.milestonePlayer == p.id })
    }
}
