package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Who dies in MOBA games: in pro play the winners die far less than the losers (LoL ≈ 8 against 17 a game),
 * because the team that wins the game wins its fights. Plays many single games on the full engine between
 * league teams of each MOBA and compares winners' and losers' deaths and kills, and their creep score by how
 * one-sided the games were (the farm follows the game).
 */
class FightOutcomeTest {
    @Test
    fun winnersDieLessThanLosers() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("fights"), "F", Dates.day(2026, 11, 21))
        val out = StringBuilder()
        val problems = ArrayList<String>()
        val n = System.getenv("UEM_FIGHT_GAMES")?.toIntOrNull() ?: 400
        val phase = HashMap<String, Array<IntArray>>()
        val only = System.getenv("UEM_FIGHT_TITLES")?.split(",")?.map { it.trim() }?.toSet()
        for ((k, id) in listOf("mlbb", "wildrift", "hok", "lol", "dota2").withIndex()) {
            if (only != null && id !in only) continue
            val t = Catalogue.get(id)
            val comp = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.circuit.isBlank() }
            val teams = w.teams.filter { it.titleId == id && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.roster.size >= t.teamSize }.sortedByDescending { it.elo }.take(16)
            val d = t.statIndex["d"]!!; val kk = t.statIndex["k"]!!; val cs = t.statIndex["cs"]!!; val gold = t.statIndex["gold"]!!
            // Per game, for the farm by how one-sided it was (FarmDiagTest.closeness): the winners' gold lead, both teams'
            // creep score and gold, the length and the winners' share of the kills.
            val farm = ArrayList<DoubleArray>()
            var wd = 0.0; var ld = 0.0; var wk = 0.0; var lk = 0.0; var games = 0; var dur = 0.0
            val byRole = HashMap<String, DoubleArray>()
            var moreKillsWon = 0; var moreKillsGames = 0; var moreObjWon = 0; var moreObjGames = 0; var strongerWon = 0; var agree = 0; var agreeGames = 0
            // Honor of Kings, MLBB and Wild Rift sit closest to their limits: 600 games measure them, not the noise of a small sample
            // (120 LoL games moved the ratio by ±0.05 from one world to the next; 400 by about ±0.025).
            val games0 = if ((id == "hok" || id == "mlbb" || id == "wildrift") && System.getenv("UEM_FIGHT_GAMES") == null) 600 else n
            for (i in 0 until games0) {
                val a = teams[i % teams.size]; val b = teams[(i * 7 + 3) % teams.size]
                if (a.id == b.id) continue
                val f = Fixture(-(4_000_000 + k * 10_000 + i), comp.id, 0, id, w.day, a.id, b.id, 1)
                val diag = System.getenv("UEM_FIGHT_DIAG") != null && id in setOf("hok", "mlbb")
                val o = SeriesSim.run(w, f, arrayOf(Lineups.ensure(w, a).toList(), Lineups.ensure(w, b).toList()), record = diag)
                if (diag) for (g in o.record.games) {
                    val ev = dev.uem.em.sim.ReplayCodec.events(g.replay ?: continue, t, w)
                    for (e in ev) if (e.kind == "kill" && e.b >= 0) {
                        val vt = g.lines.firstOrNull { it.playerId == e.b }?.team ?: continue
                        val ph = if (e.t < 300) 0 else if (e.t < 720) 1 else 2
                        phase.getOrPut(id) { Array(2) { IntArray(4) } }[if (vt == g.winner) 0 else 1][ph]++
                        if (e.team < 0) phase[id]!![if (vt == g.winner) 0 else 1][3]++
                    }
                }
                for (g in o.record.games) {
                    games++; dur += g.duration / 60.0
                    val kills = IntArray(2); for (l in g.lines) kills[l.team] += l.s[kk].toInt()
                    if (kills[0] != kills[1]) { moreKillsGames++; if ((kills[0] > kills[1]) == (g.winner == 0)) moreKillsWon++ }
                    val objs = IntArray(2); for (c in g.objs) objs[c and 1]++
                    if (objs[0] != objs[1]) { moreObjGames++; if ((objs[0] > objs[1]) == (g.winner == 0)) moreObjWon++ }
                    if (objs[0] != objs[1] && kills[0] != kills[1]) { agreeGames++; if ((objs[0] > objs[1]) == (kills[0] > kills[1])) agree++ }
                    if ((a.elo >= b.elo) == (g.winner == 0)) strongerWon++
                    for (l in g.lines) if (l.team == g.winner) { wd += l.s[d]; wk += l.s[kk] } else { ld += l.s[d]; lk += l.s[kk] }
                    for (l in g.lines) byRole.getOrPut(l.roleId) { DoubleArray(4) }.let { it[0] += l.s[kk]; it[1] += l.s[d]; it[2] += l.s[t.statIndex["a"]!!]; it[3] += 1.0 }
                    val tot = DoubleArray(6)
                    for (l in g.lines) { val wl = if (l.team == g.winner) 0 else 1; tot[wl * 2] += l.s[cs]; tot[wl * 2 + 1] += l.s[gold]; tot[4 + wl] += l.s[kk] }
                    farm += doubleArrayOf(tot[1] / maxOf(1.0, tot[3]) - 1, tot[0], tot[1], tot[2], tot[3], g.duration / 60.0, tot[4] / maxOf(1.0, tot[4] + tot[5]))
                }
            }
            val ratio = (wd / games) / (ld / games).coerceAtLeast(0.01)
            out.appendLine("%s: %d games, %.1f min · winners K %.1f D %.1f · losers K %.1f D %.1f · winners' deaths / losers' %.2f · won by: more kills %d%%, more objectives %d%%, higher Elo %d%% · more objectives = more kills %d%%".format(t.short, games, dur / games, wk / games, wd / games, lk / games, ld / games, ratio,
                100 * moreKillsWon / moreKillsGames.coerceAtLeast(1), 100 * moreObjWon / moreObjGames.coerceAtLeast(1), 100 * strongerWon / games.coerceAtLeast(1), 100 * agree / agreeGames.coerceAtLeast(1)))
            out.appendLine("  KDA by position: " + t.lineup.joinToString(" | ") { r -> byRole[r]?.let { s -> "%s %.1f/%.1f/%.1f %.2f".format(t.role(r).short, s[0] / s[3], s[1] / s[3], s[2] / s[3], (s[0] + s[2]) / maxOf(1.0, s[1])) } ?: "" })
            // Pro games are far more lopsided (LoL ≈ 0.5); the engines reach 0.6-0.75. Honor of Kings was 1.09 before
            // heroes left tower range, objectives needed the fight won around them and teams contested enemy objectives.
            // MLBB and Wild Rift measured 0.77-0.81 over four worlds (their side-lane deaths away from the fights followed
            // the result too little) until real death timers (Wild Rift's published table, longer MLBB / HoK timers), map
            // awareness after laning (a lone hero backs off when enemies gather; side laners stay in their tower's reach),
            // leaving lost trades and collapses scaled by the power lead: 600 games here MLBB 0.74, Wild Rift 0.62, Honor
            // of Kings 0.75 (three other samples of 400: 0.71-0.73, 0.50-0.63, 0.78-0.80). The limits followed (were 0.83 / 0.92).
            // December 2026 (form on the day instead of large minute-to-minute swings, items that multiply, dives that read
            // the defenders' death timers): MLBB 0.64, Wild Rift 0.54, HoK 0.68, LoL 0.69, Dota 2 0.57. Limits 0.75 (were
            // 0.8, HoK 0.85).
            val limit = 0.75
            if (ratio > limit) problems.add("${t.short}: winners die almost as often as losers (%.2f)".format(ratio))
            // The farm follows the game (December 2026): in games one team ran away with, its creep score is well ahead
            // (pro play: a stomp is won on the map as well as in the fights); in the middle third it is still ahead; close
            // games are farmed about evenly either way. Before map control (MobaEngine.MAP_PRESSURE) the losers matched
            // the winners even in the most one-sided third (Honor of Kings +1%, LoL +5%) and out-farmed them in the middle.
            out.append(FarmDiagTest.closeness(farm))
            val th = FarmDiagTest.thirds(farm)
            if (th[2] < 0.10) problems.add("${t.short}: winners of the most one-sided games barely out-farm the losers (%+.0f%% creep score)".format(100 * th[2]))
            if (th[1] < 0.0) problems.add("${t.short}: losers out-farm the winners in the middle third by gold lead (%+.0f%% creep score)".format(100 * th[1]))
            if (th[0] < -0.15) problems.add("${t.short}: losers of close games out-farm the winners by far (%+.0f%% creep score)".format(100 * th[0]))
        }
        for ((id, ph) in phase) out.appendLine("$id deaths (0-5 min / 5-12 / 12+ / executions): winners ${ph[0].joinToString("/")}, losers ${ph[1].joinToString("/")}")
        println(out); File("build/fights.txt").writeText(out.toString())
        assertTrue(problems.joinToString("; "), problems.isEmpty())
    }
}
