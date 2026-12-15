package dev.uem.em

import dev.uem.em.sim.Draft
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Probe (UEM_BOTLIST=1): what the bot laners' character lists hold under each bot-lane meta — how many mages are in the
 * top 14 and in the top 6 the AI looks at, and why the others are kept out. Writes build/bot-list.txt.
 */
class BotListProbeTest {
    @Test
    fun botLists() {
        assumeTrue(System.getenv("UEM_BOTLIST") == "1")
        val w = MobaBalanceTest.world()
        val sb = StringBuilder()
        for (id in listOf("lol", "mlbb", "wildrift", "hok")) {
            val t = Catalogue.get(id)
            val patch = Patch.of(w, t)
            val botIdx = t.lineupRoles.indexOfFirst { RoleMeta.pos(it.id) == RoleMeta.BOT }
            val role = t.lineupRoles[botIdx]
            val mageRx = Regex("mage|nuker|caster|spell", RegexOption.IGNORE_CASE); val mmRx = Regex("marksman|ranged|archer|shooter|hunter|agility carry", RegexOption.IGNORE_CASE)
            fun txt(c: dev.uem.em.titles.CharDef) = c.cls + " " + c.classes.joinToString(" ")
            val mages = t.characters.filter { mageRx.containsMatchIn(txt(it)) && !mmRx.containsMatchIn(txt(it)) }
            val extra = mages.filter { RoleMeta.botExtra(t, "bot-mage", it) }
            val native = mages.filter { it.fits(role) }
            sb.appendLine("$id: bot role ${role.id}; mages ${mages.size}, fit the bot role ${native.size}, admitted by the APC meta ${extra.size}")
            val teams = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 && it.parentId < 0 }.sortedByDescending { it.elo }.take(12)
            for (meta in listOf("bot-marksman", "bot-mage")) {
                var in14 = 0; var in6 = 0; var n = 0
                for (tm in teams) {
                    val lu = dev.uem.em.sim.Lineups.ensure(w, tm).map { w.players[it] }
                    val p = lu[botIdx]
                    val list = Draft.prefs(t, patch, p, botIdx, tm.style, meta, "")
                    n++
                    in14 += list.count { it in mages }
                    in6 += list.take(6).count { it in mages }
                    if (n <= 2) sb.appendLine("   $meta ${p.handle}: " + list.take(8).joinToString { c -> "${c.name}(${c.cls}${if (c in mages) ",M" else ""} meta ${"%.1f".format(patch.charMeta[c.id] ?: 0.0)} bias ${"%.2f".format(RoleMeta.botBias(meta, c))})" })
                }
                sb.appendLine("  $meta: mages per list ${"%.1f".format(in14.toDouble() / n)} of 14, ${"%.1f".format(in6.toDouble() / n)} of the top 6")
            }
        }
        println(sb); java.io.File("build/bot-list.txt").writeText(sb.toString())
    }
}
