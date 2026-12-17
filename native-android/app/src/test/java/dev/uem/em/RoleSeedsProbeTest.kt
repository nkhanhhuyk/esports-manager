package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.titles.Catalogue
import org.junit.Test
import java.io.File

/**
 * Probe (opt-in: UEM_ROLESEEDS=roles,roles2,…): RoleDeathsTest's kill order (bot-side carry against mid) in several
 * worlds, each run as that test runs its one ("roles", 62 days on the full engines), and pooled. Shows how far one
 * world's ratio moves from world to world. build/role-seeds.txt.
 */
class RoleSeedsProbeTest {
    @Test
    fun killOrderAcrossWorlds() {
        val seeds = System.getenv("UEM_ROLESEEDS")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: return
        TestData.init()
        val pooled = HashMap<String, HashMap<String, DoubleArray>>()
        val out = StringBuilder()
        for (seed in seeds) {
            BoxStore.clear()
            val w = WorldGen.create(TestData.source, seed, "Roles", Dates.day(2026, 11, 21))
            w.simDetail = "full"
            Advance.run(w, 62)
            val line = StringBuilder(seed)
            for (id in w.titles) {
                val t = Catalogue.get(id)
                if (!t.isMoba) continue
                val k = t.statIndex["k"] ?: continue
                val sums = HashMap<String, DoubleArray>()
                for (f in w.fixtures) {
                    if (!f.done || f.titleId != id) continue
                    val rec = BoxStore.get(w, f.id) ?: continue
                    for (g in rec.games) for (l in g.lines) {
                        val pos = dev.uem.em.titles.RoleMeta.pos(l.roleId)
                        sums.getOrPut(pos) { DoubleArray(2) }.let { it[0] += l.s[k]; it[1] += 1.0 }
                        pooled.getOrPut(id) { HashMap() }.getOrPut(pos) { DoubleArray(2) }.let { it[0] += l.s[k]; it[1] += 1.0 }
                    }
                }
                val bot = sums["bot"]?.let { it[0] / it[1] } ?: continue
                val mid = sums["mid"]?.let { it[0] / it[1] } ?: continue
                line.append(" · ${t.short} bot %.2f mid %.2f (%.3f, %d)".format(bot, mid, bot / mid, (sums["bot"]!![1]).toInt()))
            }
            out.appendLine(line)
            println(line)
        }
        out.append("pooled")
        for ((id, s) in pooled) {
            val bot = s["bot"]?.let { it[0] / it[1] } ?: continue
            val mid = s["mid"]?.let { it[0] / it[1] } ?: continue
            out.append(" · ${Catalogue.get(id).short} bot %.2f mid %.2f (%.3f)".format(bot, mid, bot / mid))
        }
        out.appendLine()
        println(out.lines().last { it.isNotBlank() })
        File("build/role-seeds.txt").writeText(out.toString())
    }
}
