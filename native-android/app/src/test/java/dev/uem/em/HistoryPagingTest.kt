package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.game.Caches
import dev.uem.em.model.*
import dev.uem.em.persist.ChunkedSave
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalSerializationApi::class)
class HistoryPagingTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun event(id: Int, n: Int): Competition {
        val c = Competition(id, "Cup", "C", "lol", 2026 + id, CompTier.CUSTOM,
            entrants = emptyList(), stages = ArrayList(), status = 2)
        repeat(n) { i ->
            c.pstats[i * 3] = CompStats(i, i + 1, i, i + .125, 2, doubleArrayOf(-0.0, -1.25, i.toDouble()))
            c.stageStats[i + 500000] = CompStats(i, i + 1, i, i + .5, 0, doubleArrayOf(7.0, -4.0))
        }
        c.packStats()
        return c
    }

    private fun bytes(w: World) = ProtoBuf.encodeToByteArray(World.serializer(), w)

    @Test fun mappedTablesKeepEveryByteAndCanBeEdited() {
        val w = World("test", "test", 1, 2126, listOf("lol"))
        val p = Player(0, "A", "B", "P", 0, "KR", "lol", listOf("mid"), DoubleArray(86), DoubleArray(3))
        w.players.add(p)
        val lines = p.stats as SeasonLines
        for (season in 2026 until 2126) {
            lines.add(SeasonLine(season, "lol", 0, gp = 1, ratingSum = 7.125))
            lines.pack(season + 1)
            w.comps.add(event(season - 2026, 160))
            w.transfers.add(Transfer(1, season, 0, -1, 7, season + .125, "move"))
            if (season - 2025 in listOf(10, 25, 50, 100)) {
                val original = bytes(w)
                val batch = HistoryBatch(tmp.root, 0)
                batch.world(w)
                assertNull(batch.unavailable)
                assertTrue(batch.mappedBytes > 0)
                assertTrue(lines.mapped)
                assertTrue(w.comps.all { (it.pstats as StatMap).mapped && (it.stageStats as StatMap).mapped })
                assertArrayEquals(original, bytes(w))
                assertEquals(season - 2025, lines.totalGames())
                assertEquals(0, tmp.root.listFiles()!!.size)
                val again = HistoryBatch(tmp.root, 0)
                again.world(w)
                assertEquals(0L, again.mappedBytes)
            }
        }
        val table = w.comps.first().pstats
        var sum = 0
        table.forEachHead { key, team, count -> assertEquals(key, team * 3); sum += count }
        assertEquals(160 * 161 / 2, sum)
        assertEquals((-0.0).toRawBits(), table.getValue(3).v.first().toRawBits())
        assertNull(table[2])
        table[3] = CompStats(9, 99)
        assertEquals(99, table.getValue(3).gp)
        assertEquals(2, w.comps.last().pstats.getValue(3).gp)
        assertEquals(100, w.transfers.forPlayer(0).size)
        assertEquals(2026.125, w.transfers.removeAt(0).fee, 0.0)
        lines[4] = SeasonLine(2030, "lol", 0, gp = 7)
        assertEquals(106, lines.totalGames())
    }

    @Test fun lowSpaceAndIoFailureKeepOriginalData() {
        val c = event(0, 20)
        val original = ProtoBuf.encodeToByteArray(Competition.serializer(), c)
        for (batch in listOf(HistoryBatch(tmp.root, Long.MAX_VALUE / 2), HistoryBatch(tmp.newFile(), 0))) {
            batch.competition(c)
            batch.flush()
            assertNotNull(batch.unavailable)
            assertFalse((c.pstats as StatMap).mapped)
            assertArrayEquals(original, ProtoBuf.encodeToByteArray(Competition.serializer(), c))
        }
    }

    @Test fun oldAndNewReadersAgreeAcrossChunksAndSlotChanges() {
        val w = World("test", "test", 1, 2026, listOf("lol"))
        repeat(410) { w.comps.add(event(it, 8)) }
        fun save(world: World) = ByteArrayOutputStream().also { ChunkedSave.write(world, emptyList(), it, 1) }.toByteArray()
        val original = save(w)
        val a = ChunkedSave.read(original.inputStream(), tmp.root).first
        assertTrue((a.comps.last().stageStats as StatMap).mapped)
        val b = ChunkedSave.read(save(a).inputStream()).first
        assertArrayEquals(bytes(w), bytes(b))
        assertArrayEquals(original, save(a))
        b.comps[1].pstats.clear()
        assertEquals(8, a.comps[1].pstats.size)
    }

    @Test fun trimKeepsUnsavedMatchReports() {
        val w = World("test", "test", 1, 2026, listOf("lol"))
        val r = MatchRecord(0, 1, emptyList())
        BoxStore.clear()
        try {
            BoxStore.put(w, r)
            Caches.trim(w)
            assertSame(r, BoxStore.unpaged().single())
        } finally { BoxStore.clear() }
    }
}
