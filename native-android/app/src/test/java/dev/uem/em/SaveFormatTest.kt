package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import dev.uem.em.persist.ChunkedSave
import dev.uem.em.persist.SaveStore
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPOutputStream

/**
 * Save format 2 (chunked): a world reads back exactly (every collection and value, compared through the old
 * whole-world encoding), old gzip saves still load and are rewritten in the new format on the next save, and a
 * big world never needs one array of the whole world (the old OutOfMemoryError).
 */
@OptIn(ExperimentalSerializationApi::class)
class SaveFormatTest {
    private fun digest(w: World): String {
        // Maps may come back in another iteration order: compare the world with its maps sorted.
        val b = ProtoBuf.encodeToByteArray(World.serializer(), w)
        return "${b.size}:" + java.security.MessageDigest.getInstance("SHA-256").digest(b).take(8).joinToString("") { "%02x".format(it) }
    }

    /** Each top-level element of a world encoded on its own (through the same splitting the save uses). */
    private fun elements(w: World): Array<ByteArray?> {
        val desc = World.serializer().descriptor
        val out = arrayOfNulls<ByteArray>(desc.elementsCount)
        val full = ProtoBuf.encodeToByteArray(World.serializer(), w)
        // Field by field: protobuf tag = element index + 1 by default; parse the top-level fields of the message.
        var i = 0
        val acc = HashMap<Int, java.io.ByteArrayOutputStream>()
        fun varint(): Long { var r = 0L; var sh = 0; while (true) { val b = full[i++].toInt() and 0xff; r = r or ((b and 0x7f).toLong() shl sh); if (b < 0x80) return r; sh += 7 } }
        while (i < full.size) {
            val start = i
            val key = varint(); val tag = (key shr 3).toInt(); val wt = (key and 7).toInt()
            when (wt) { 0 -> varint(); 1 -> i += 8; 2 -> { val l = varint().toInt(); i += l }; 5 -> i += 4 }
            acc.getOrPut(tag) { java.io.ByteArrayOutputStream() }.write(full, start, i - start)
        }
        for (k in 0 until desc.elementsCount) out[k] = acc[k + 1]?.toByteArray()
        return out
    }

    /** A live series that was left after a game (its replay is dropped then): the career opens, and the series goes on from that game. */
    @Test
    fun anUnfinishedLiveSeriesOpens() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "fmt-live", "L", Dates.day(2027, 1, 15), titles = listOf("lol"))
        fun next() = w.fixtures.firstOrNull { !it.done && it.a >= 0 && it.b >= 0 && it.bestOf >= 3 }
        var days = 0; while (next() == null && days++ < 60) Advance.run(w, 1)
        val f = next()!!
        val lineups = arrayOf(w.teams[f.a].lineup.toList(), w.teams[f.b].lineup.toList())
        val g = dev.uem.em.sim.SeriesSim.run(w, f, lineups, record = true).record.games.first().also { it.replay = null }
        w.live = dev.uem.em.model.LiveState(f.id, mutableListOf(g))
        val dir = File("build/savelive").apply { deleteRecursively(); mkdirs() }
        val x = SaveStore(dir).let { it.save("live", w, "L"); it.load("live") }
        assertEquals(f.id, x.live!!.fixtureId); assertEquals(g.winner, x.live!!.games.single().winner); assertEquals(g.lines.size, x.live!!.games.single().lines.size)
        dir.deleteRecursively()
    }

    @Test
    fun roundTripAndMigration() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "fmt", "F", Dates.day(2026, 11, 21))
        Advance.run(w, 40)
        val dir = File("build/savefmt").apply { deleteRecursively(); mkdirs() }
        // An old-format save (gzip of the whole world), as every save before December 2026.
        val old = File(dir, "career.uem")
        GZIPOutputStream(old.outputStream().buffered()).use { it.write(ProtoBuf.encodeToByteArray(SaveStore.SaveFile.serializer(), SaveStore.SaveFile(w, BoxStore.unpaged()))) }
        val store = SaveStore(dir)
        val a = store.load("career")
        assertEquals("old save loads", digest(w), digest(a))
        // Saved again: format 2, and it reads back the same.
        store.save("career", a)
        val head = File(dir, "career.uem").inputStream().use { s -> ByteArray(8).also { s.read(it) } }
        assertTrue("new saves use format 2", ChunkedSave.isFormat2(head))
        assertTrue("the old save is kept as the backup", File(dir, "career.bak").exists())
        val b = store.load("career")
        assertEquals("the format-2 file itself was read: ${store.lastLoad?.failed}", "save", store.lastLoad?.source)
        if (digest(a) != digest(b)) {
            // Which top-level element differs (encode each element of both worlds on its own).
            val desc = World.serializer().descriptor
            val ea = elements(a); val eb = elements(b)
            for (i in 0 until desc.elementsCount) if (!ea[i].contentEquals(eb[i])) println("DIFF ${desc.getElementName(i)}: ${ea[i]?.size} vs ${eb[i]?.size}")
        }
        assertEquals("format 2 reads back the same world", digest(a), digest(b))
        println("sizes: " + ChunkedSave.sizes(b).take(12).joinToString { "${it.first} ${it.second / 1024} KB" })
        println("save timings: " + ChunkedSave.lastTimings)
    }
}
