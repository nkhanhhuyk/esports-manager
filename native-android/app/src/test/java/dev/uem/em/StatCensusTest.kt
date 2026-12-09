package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.persist.SaveStore
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_CENSUS=<save dir>`): what the numbers in a long career's statistics look like (whole numbers, halves,
 * exact floats), to choose how finished seasons and events are packed. Prints counts and the bytes each packing needs.
 */
class StatCensusTest {
    private fun varint(v: Long): Int { var x = (v shl 1) xor (v shr 63); var n = 1; while (x ushr 7 != 0L) { x = x ushr 7; n++ }; return n }

    @Test
    fun census() {
        val dir = System.getenv("UEM_CENSUS"); Assume.assumeTrue(dir != null)
        TestData.init()
        val store = SaveStore(File(dir!!)); BoxStore.clear(); BoxStore.store = store.pages()
        val w = store.load(System.getenv("UEM_HEAP_SLOT") ?: "slot1")
        val sb = StringBuilder("world ${dev.uem.em.core.Dates.format(w.day)} season ${w.season}: ${w.players.size} players (${w.players.count { it.retired }} retired)\n")
        // Players' season lines.
        var lines = 0; var whole = 0; var halves = 0; var floats = 0; var rFloat = 0; var old = 0
        var bytesVar = 0L; var bytesFloat = 0L; var bytesNow = 0L
        val widths = HashMap<Int, Int>()
        for (p in w.players) for (l in p.stats) {
            lines++; if (l.season < w.season) old++
            widths.merge(l.s.size, 1, Int::plus)
            if (l.s.all { it == Math.rint(it) }) whole++
            val half = l.s.all { it * 2 == Math.rint(it * 2) && Math.abs(it) < 1e15 }
            if (half) halves++
            if (l.s.all { it.toFloat().toDouble() == it }) floats++
            if (l.ratingSum.toFloat().toDouble() == l.ratingSum) rFloat++
            bytesNow += 48 + 16 + 8L * l.s.size + 4
            var b = 1 + 1 + varint(l.teamId.toLong()) + varint(l.gp.toLong()) + varint(l.w.toLong()) + varint(l.l.toLong()) + varint(l.mvps.toLong()) + 8 + 1 + 4
            b += if (half) l.s.sumOf { varint(Math.rint(it * 2).toLong()) } else 8 * l.s.size
            bytesVar += b
            bytesFloat += 4 + 1 + 4 * 6 + 8 + 4L * l.s.size
        }
        sb.appendLine("season lines $lines (finished seasons $old): widths $widths; stats all whole $whole, all halves $halves, all exact floats $floats; rating sum exact float $rFloat")
        sb.appendLine("  as objects about %.1f MB; packed with variable-length whole numbers %.1f MB; packed as floats %.1f MB".format(bytesNow / 1048576.0, bytesVar / 1048576.0, bytesFloat / 1048576.0))
        // Events' player stats (pstats and stage stats).
        for ((label, pick) in listOf<Pair<String, (dev.uem.em.model.Competition) -> Map<Int, dev.uem.em.model.CompStats>>>("event stats" to { it.pstats }, "stage stats" to { it.stageStats })) {
            var rows = 0; var rh = 0; var rf = 0; var bv = 0L; var bf = 0L; var maps = 0; var packed = 0
            for (c in w.comps) {
                val m = pick(c); if (m.isEmpty()) continue
                maps++; if ((m as? dev.uem.em.model.StatMap)?.packed == true) packed++
                var last = 0
                for (k in m.keys.sorted()) {
                    val s = m[k]!!
                    rows++
                    val half = s.v.all { it * 2 == Math.rint(it * 2) && Math.abs(it) < 1e15 }
                    if (half) rh++
                    if (s.v.all { it.toFloat().toDouble() == it }) rf++
                    bf += 4 + 16 + 8 + 4L * s.v.size
                    bv += 4 + varint((k - last).toLong()) + varint(s.teamId.toLong()) + varint(s.gp.toLong()) + varint(s.w.toLong()) + varint(s.m.toLong()) + 8 +
                        (if (half) s.v.sumOf { varint(Math.rint(it * 2).toLong()) } else 8 * s.v.size)
                    last = k
                }
            }
            sb.appendLine("$label: $maps events ($packed packed), $rows rows; all halves $rh, exact floats $rf; packed now (floats) %.1f MB, variable-length %.1f MB".format(bf / 1048576.0, bv / 1048576.0))
        }
        println(sb); File("build/stat-census.txt").writeText(sb.toString())
    }
}
