package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import org.junit.Assert.assertEquals
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_ROUNDTRIP=<save dir>`, `UEM_ROUNDTRIP_SLOT`): loads a copy of a real save, saves it and loads it again,
 * and checks that every player's season lines and every event's player statistics come back bit for bit (numbers by
 * their raw bits, so NaN, -0.0 and rounding all count). It writes the fingerprints to build/roundtrip.txt, so builds can
 * be compared too: the same save gives the same fingerprint before and after a change to how the numbers are packed.
 * It reads the data only through the plain list and map interfaces. The original save is not touched.
 */
class RoundTripProbeTest {
    private class Fp { var n = 0L; var h = 1469598103934665603L
        fun add(x: Long) { h = (h xor x) * 1099511628211L; h = h xor (h ushr 29); n++ }
        fun add(x: Int) = add(x.toLong())
        fun add(x: Double) = add(java.lang.Double.doubleToRawLongBits(x))
        fun add(s: String) { add(s.length); for (c in s) add(c.code) }
        override fun toString() = "$n values, hash ${java.lang.Long.toHexString(h)}"
    }

    private fun fingerprint(w: World): List<String> {
        val lines = Fp(); val retiredLines = Fp(); val stats = Fp(); val stage = Fp()
        var lineCount = 0; var rowCount = 0
        for (p in w.players) {
            val f = if (p.retired) retiredLines else lines
            f.add(p.id); f.add(p.stats.size)
            for (l in p.stats) {
                lineCount++
                f.add(l.season); f.add(l.titleId); f.add(l.teamId); f.add(l.gp); f.add(l.w); f.add(l.l); f.add(l.mvps); f.add(l.ratingSum)
                f.add(l.s.size); for (x in l.s) f.add(x)
            }
        }
        for (c in w.comps) {
            for ((map, f) in listOf(c.pstats to stats, c.stageStats to stage)) {
                f.add(c.id); f.add(map.size)
                for (k in map.keys.sorted()) {
                    val s = map[k]!!
                    rowCount++
                    f.add(k); f.add(s.teamId); f.add(s.gp); f.add(s.w); f.add(s.r); f.add(s.m)
                    f.add(s.v.size); for (x in s.v) f.add(x)
                }
            }
        }
        return listOf("players ${w.players.size}, season lines $lineCount, event stat rows $rowCount",
            "active players' season lines: $lines", "retired players' season lines: $retiredLines",
            "event player stats: $stats", "stage player stats: $stage")
    }

    @Test
    fun saveAndLoadKeepEveryNumber() {
        val src = System.getenv("UEM_ROUNDTRIP"); Assume.assumeTrue(src != null)
        TestData.init()
        val slot = System.getenv("UEM_ROUNDTRIP_SLOT") ?: "slot1"
        val work = File("build/roundtrip").apply { deleteRecursively(); mkdirs() }
        File(src!!).copyRecursively(work, overwrite = true)
        val out = StringBuilder()
        try {
            val store = SaveStore(work); BoxStore.clear(); BoxStore.store = store.pages()
            val t0 = System.currentTimeMillis()
            val w = store.load(slot)
            val a = fingerprint(w)
            out.appendLine("loaded in ${(System.currentTimeMillis() - t0) / 1000} s:"); a.forEach { out.appendLine("  $it") }
            val t1 = System.currentTimeMillis()
            store.save(slot, w)
            out.appendLine("saved in ${(System.currentTimeMillis() - t1) / 1000} s (${File(work, "$slot.uem").length() shr 20} MB)")
            BoxStore.clear()
            val again = SaveStore(work).load(slot)
            val b = fingerprint(again)
            out.appendLine("loaded again:"); b.forEach { out.appendLine("  $it") }
            assertEquals(a, b)
            out.appendLine("same after saving and loading")
        } finally { File("build/roundtrip.txt").writeText(out.toString()); BoxStore.store = null; BoxStore.clear() }
    }
}
