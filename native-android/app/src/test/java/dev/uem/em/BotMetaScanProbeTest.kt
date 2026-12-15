package dev.uem.em

import dev.uem.em.core.Rng
import dev.uem.em.sim.Draft
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Probe (UEM_BOTSCAN=1): the share of mages drafted in the bot slot in a marksman and in a mage APC meta (as
 * [MetaTest.botLaneMetaDrivesTheDraft] counts them) for several weights of the role metas in the players' lists
 * ([Draft.ROLE_PREF]) and in the picks ([Draft.ROLE_META]). Writes build/bot-scan.txt.
 */
class BotMetaScanProbeTest {
    @Test
    fun scan() {
        Assume.assumeTrue(System.getenv("UEM_BOTSCAN") != null)
        val w = MobaBalanceTest.world()
        val sb = StringBuilder()
        val pref0 = Draft.ROLE_PREF; val meta0 = Draft.ROLE_META; val sw0 = RoleMeta.BOT_SWITCH
        // pref/meta/switch: Draft.ROLE_PREF, Draft.ROLE_META, RoleMeta.BOT_SWITCH.
        val configs = (System.getenv("UEM_BOTSCAN_CFG") ?: "1.6/1.5/1.0,1.6/1.5/0.8,1.6/1.5/0.65,1.6/1.5/0.5,1.6/1.5/0.4,1.0/1.0/0.65").split(',').map { it.split('/').map { x -> x.toDouble() } }
        try {
            for ((pref, meta, sw) in configs) {
                Draft.ROLE_PREF = pref; Draft.ROLE_META = meta; RoleMeta.BOT_SWITCH = sw
                for (p in w.players) p.prefCache = null
                val line = StringBuilder("pref %.1f meta %.1f switch %.2f:".format(pref, meta, sw))
                for (id in listOf("lol", "mlbb", "wildrift", "hok")) {
                    val t = Catalogue.get(id)
                    val patch = Patch.of(w, t)
                    val botIdx = t.lineupRoles.indexOfFirst { RoleMeta.pos(it.id) == RoleMeta.BOT }
                    val teams = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 && it.parentId < 0 }.sortedByDescending { it.elo }.take(12)
                    fun share(botMeta: String): Double {
                        var n = 0; var hit = 0
                        for ((i, a) in teams.withIndex()) for (rep in 0..1) {
                            val b = teams[(i + 5 + rep) % teams.size]
                            val lu = arrayOf(dev.uem.em.sim.Lineups.ensure(w, a).map { w.players[it] }, dev.uem.em.sim.Lineups.ensure(w, b).map { w.players[it] })
                            val r = dev.uem.em.sim.DraftSession(t, patch, lu, arrayOf(a.style, b.style), rep, arrayOf(emptySet(), emptySet()), Rng.of("bot|$id|$botMeta|$i" + if (rep > 0) "|$rep" else ""), botMeta = botMeta).runAll()
                            for (side in 0..1) {
                                val c = r.assign[side][lu[side][botIdx].id]?.let { t.charIndex[it] } ?: continue
                                n++; if (Regex("mage", RegexOption.IGNORE_CASE).containsMatchIn(c.cls) && !(c.cls + c.classes.joinToString()).contains("marksman", ignoreCase = true)) hit++
                            }
                        }
                        return hit.toDouble() / n.coerceAtLeast(1)
                    }
                    line.append("  $id %.0f%% → %.0f%%".format(share("bot-marksman") * 100, share("bot-mage") * 100))
                }
                println(line); sb.appendLine(line)
            }
        } finally { Draft.ROLE_PREF = pref0; Draft.ROLE_META = meta0; RoleMeta.BOT_SWITCH = sw0; for (p in w.players) p.prefCache = null }
        File("build/bot-scan.txt").writeText(sb.toString())
    }
}
