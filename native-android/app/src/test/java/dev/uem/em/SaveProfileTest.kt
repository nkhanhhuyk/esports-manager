package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.persist.ChunkedSave
import dev.uem.em.persist.SaveStore
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assume
import org.junit.Test
import java.io.File

/** What a save is made of (UEM_SAVEPROF=save directory, UEM_SAVEPROF_SLOT=slot): collections and the fields of their elements. */
@OptIn(ExperimentalSerializationApi::class)
class SaveProfileTest {
    private fun <T> fieldBytes(ser: KSerializer<T>, items: List<T>): List<Pair<String, Long>> {
        val desc = ser.descriptor
        val acc = LongArray(desc.elementsCount + 1)
        for (it in items) {
            val b = ProtoBuf.encodeToByteArray(ser, it)
            var i = 0
            fun varint(): Long { var r = 0L; var sh = 0; while (true) { val x = b[i++].toInt() and 0xff; r = r or ((x and 0x7f).toLong() shl sh); if (x < 0x80) return r; sh += 7 } }
            while (i < b.size) {
                val start = i
                val key = varint(); val tag = (key shr 3).toInt(); val wt = (key and 7).toInt()
                when (wt) { 0 -> varint(); 1 -> i += 8; 2 -> { val l = varint().toInt(); i += l }; 5 -> i += 4 }
                if (tag in 1..desc.elementsCount) acc[tag - 1] += (i - start).toLong()
            }
        }
        return (0 until desc.elementsCount).map { desc.getElementName(it) to acc[it] }.sortedByDescending { it.second }
    }

    @Test
    fun profile() {
        val dir = System.getenv("UEM_SAVEPROF"); Assume.assumeTrue(dir != null)
        TestData.init()
        val store = SaveStore(File(dir!!)); BoxStore.clear(); BoxStore.store = store.pages()
        val t0 = System.currentTimeMillis()
        val w = store.load(System.getenv("UEM_SAVEPROF_SLOT") ?: "slot1")
        val t1 = System.currentTimeMillis()
        if (System.getenv("UEM_SAVEPROF_HOLD") != null) { repeat(3) { System.gc(); Thread.sleep(500) }; val rt0 = Runtime.getRuntime(); println("LIVE ${(rt0.totalMemory() - rt0.freeMemory()) / 1024 / 1024} MB"); File("build/saveprof.pid").writeText("ready"); Thread.sleep(90_000) }
        val sb = StringBuilder("world ${dev.uem.em.core.Dates.format(w.day)}; load ${t1 - t0} ms (${ChunkedSave.lastTimings})\n")
        val sizes = ChunkedSave.sizes(w)
        sb.appendLine("total raw ${sizes.sumOf { it.second } / 1024 / 1024} MB")
        for ((n, v) in sizes.take(20)) sb.appendLine("  %-40s %8d KB".format(n, v / 1024))
        sb.appendLine("players by field:"); for ((n, v) in fieldBytes(dev.uem.em.model.Player.serializer(), w.players).take(14)) sb.appendLine("  %-24s %8d KB".format(n, v / 1024))
        sb.appendLine("competitions by field:"); for ((n, v) in fieldBytes(dev.uem.em.model.Competition.serializer(), w.comps).take(10)) sb.appendLine("  %-24s %8d KB".format(n, v / 1024))
        sb.appendLine("teams by field:"); for ((n, v) in fieldBytes(dev.uem.em.model.Team.serializer(), w.teams).take(8)) sb.appendLine("  %-24s %8d KB".format(n, v / 1024))
        sb.appendLine("fixtures by field:"); for ((n, v) in fieldBytes(dev.uem.em.model.Fixture.serializer(), w.fixtures).take(8)) sb.appendLine("  %-24s %8d KB".format(n, v / 1024))
        // Save to a scratch copy: time and file size in format 2.
        val out = File("build/saveprof").apply { deleteRecursively(); mkdirs() }
        val s2 = SaveStore(out)
        val t2 = System.currentTimeMillis(); s2.save("p", w); val t3 = System.currentTimeMillis()
        sb.appendLine("format-2 save ${t3 - t2} ms (${ChunkedSave.lastTimings}), ${File(out, "p.uem").length() / 1024 / 1024} MB; old file ${File(dir, "slot1.uem").length() / 1024 / 1024} MB")
        val t4 = System.currentTimeMillis(); s2.load("p"); sb.appendLine("format-2 load ${System.currentTimeMillis() - t4} ms (${ChunkedSave.lastTimings})")
        val rt = Runtime.getRuntime(); sb.appendLine("heap used ${(rt.totalMemory() - rt.freeMemory()) / 1024 / 1024} MB")
        println(sb); File("build/save-profile.txt").writeText(sb.toString())
    }
}
