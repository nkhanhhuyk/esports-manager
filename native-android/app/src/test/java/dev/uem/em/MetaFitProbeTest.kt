package dev.uem.em

import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Measurement only (UEM_METAFIT=1): the share of each position's pool that fits each role meta. */
class MetaFitProbeTest {
    @Test
    fun fitShares() {
        assumeTrue(System.getenv("UEM_METAFIT") == "1")
        TestData.init()
        val out = StringBuilder()
        for (id in listOf("mlbb", "wildrift", "hok", "lol", "dota2")) {
            val t = Catalogue.get(id)
            out.appendLine("== $id")
            for (role in t.lineupRoles) {
                val pos = RoleMeta.pos(role.id)
                val pool = t.characters.filter { it.fits(role) }
                val group = when (pos) { RoleMeta.TOP -> "top"; RoleMeta.JUNGLE -> "jungle"; RoleMeta.MID -> "mid"; RoleMeta.SUPPORT -> "support"; else -> "bot" }
                val opts = RoleMeta.OPTIONS.filter { it.group == group }
                val line = opts.joinToString(" | ") { o ->
                    val n = pool.count { c -> if (pos == RoleMeta.BOT) RoleMeta.fitsMeta("", o.id, pos, c) else RoleMeta.fitsMeta(o.id, "bot-marksman", pos, c) }
                    "%s %d%%".format(o.id, 100 * n / maxOf(1, pool.size))
                }
                out.appendLine("  ${role.id} (${pool.size}): $line")
                if (pos == RoleMeta.SUPPORT || pos == RoleMeta.TOP) out.appendLine("    classes: " + pool.groupingBy { it.cls }.eachCount().entries.joinToString(", ") { "${it.key} ${it.value}" })
            }
        }
        java.io.File("build/meta-fit.txt").writeText(out.toString())
        println(out)
    }
}
