package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.SeriesSim
import org.junit.Test
import java.io.File
import java.util.function.Consumer

/**
 * Tuning aid (UEM_DEATH_DIAG=1, UEM_DEATH_GAMES games per title, default 300; UEM_DEATH_TITLES, default
 * mlbb,wildrift,hok): where the winners and the losers die on the full MOBA engines, from [MobaEngine.deathHook]:
 * by phase, depth toward the enemy base, allies near, enemies on the victim, under an enemy tower, hunted, the plans,
 * the victim's task and the gold lead at the time. build/death-diag.txt.
 */
class DeathDiagTest {
    @Test
    fun deaths() {
        if (System.getenv("UEM_DEATH_DIAG") == null) return
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed(System.getenv("UEM_DEATH_SEED") ?: "fights"), "F", Dates.day(2026, 11, 21))
        val n = System.getenv("UEM_DEATH_GAMES")?.toIntOrNull() ?: 300
        val ids = (System.getenv("UEM_DEATH_TITLES") ?: "mlbb,wildrift,hok").split(',')
        val out = StringBuilder()
        for ((k, id) in ids.withIndex()) {
            val t = dev.uem.em.titles.Catalogue.get(id)
            val comp = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.circuit.isBlank() }
            val teams = w.teams.filter { it.titleId == id && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.roster.size >= t.teamSize }.sortedByDescending { it.elo }.take(16)
            val rows = ArrayList<IntArray>()
            // [winner 0 / loser 1] buckets
            val b = HashMap<String, IntArray>()
            fun add(key: String, wl: Int, v: Int = 1) { b.getOrPut(key) { IntArray(2) }[wl] += v }
            var games = 0; var mins = 0.0; var fav = 0
            for (i in 0 until n) {
                val a = teams[i % teams.size]; val bb = teams[(i * 7 + 3) % teams.size]
                if (a.id == bb.id) continue
                val f = Fixture(-(5_000_000 + k * 10_000 + i), comp.id, 0, id, w.day, a.id, bb.id, 1)
                rows.clear()
                MobaEngine.deathHook = Consumer { rows.add(it) }
                val o = try { SeriesSim.run(w, f, arrayOf(Lineups.ensure(w, a).toList(), Lineups.ensure(w, bb).toList())) } finally { MobaEngine.deathHook = null }
                val g = o.record.games.firstOrNull() ?: continue
                games++; mins += g.duration / 60.0
                if ((a.elo >= bb.elo) == (g.winner == 0)) fav++
                val teamOf = HashMap<Int, Int>(); for (l in g.lines) teamOf[l.playerId] = l.team
                // Fights: deaths less than 12 s apart. Who won each (fewer deaths) against the gold lead when it began.
                var c0 = 0; var cDeaths = IntArray(2); var cLead = 0; var last = -99; var cMin = 0; var cGear = IntArray(9)
                fun closeFight() {
                    if (cDeaths[0] + cDeaths[1] == 0) return
                    val size = if (cDeaths[0] + cDeaths[1] >= 3) "teamfight" else "skirmish"
                    val ph = if (cMin < 12) "early" else "late"
                    val bucket = if (cLead >= 10) "winner ahead 10%+" else if (cLead >= 3) "winner ahead 3-10%" else if (cLead > -3) "even" else if (cLead > -10) "winner behind 3-10%" else "winner behind 10%+"
                    add("fight $ph $size $bucket: deaths", 0, cDeaths[0]); add("fight $ph $size $bucket: deaths", 1, cDeaths[1])
                    add("fight $ph $size $bucket: won", if (cDeaths[0] < cDeaths[1]) 0 else 1, if (cDeaths[0] == cDeaths[1]) 0 else 1)
                    // How decisive fights are: the deaths of the side that won the fight (0) and of the side that lost it (1).
                    add("shape $ph $size: deaths of fight winner / loser", 0, minOf(cDeaths[0], cDeaths[1])); add("shape $ph $size: deaths of fight winner / loser", 1, maxOf(cDeaths[0], cDeaths[1]))
                    add("shape $ph $size: fights / clean (0 deaths)", 0, 1); add("shape $ph $size: fights / clean (0 deaths)", 1, if (minOf(cDeaths[0], cDeaths[1]) == 0) 1 else 0)
                    // Gear at the start: damage, effective health, form, levels and items of the winners (0) and the losers (1).
                    val gk = "gear $ph $bucket"
                    add("$gk: fights", 0, 1)
                    add("$gk: dmg x100", 0, cGear[0]); add("$gk: dmg x100", 1, cGear[1]); add("$gk: ehp x100", 0, cGear[2]); add("$gk: ehp x100", 1, cGear[3])
                    add("$gk: form %", 0, cGear[4]); add("$gk: levels x10", 0, cGear[5]); add("$gk: levels x10", 1, cGear[6]); add("$gk: items x10", 0, cGear[7]); add("$gk: items x10", 1, cGear[8])
                    cDeaths = IntArray(2); c0++
                }
                for (r in rows) {
                    val wl0 = if (teamOf[r[11]] == g.winner) 0 else 1
                    if (r[1] - last > 12) {
                        closeFight(); cLead = if (wl0 == 0) r[12] else -r[12]; cMin = r[1] / 60
                        // r[21..24]: victim side dmg, killers' dmg, victim ehp, killers' ehp; r[25] form %; r[26..29] levels, items.
                        val wDmg = if (wl0 == 0) r[21] else r[22]; val lDmg = if (wl0 == 0) r[22] else r[21]
                        val wE = if (wl0 == 0) r[23] else r[24]; val lE = if (wl0 == 0) r[24] else r[23]
                        val form = if (wl0 == 0) r[25] else 10000 / maxOf(1, r[25])
                        val wl = if (wl0 == 0) r[26] else r[27]; val ll = if (wl0 == 0) r[27] else r[26]
                        val wi = if (wl0 == 0) r[28] else r[29]; val li = if (wl0 == 0) r[29] else r[28]
                        cGear = intArrayOf(wDmg / 100, lDmg / 100, wE / 100, lE / 100, form, wl * 10, ll * 10, wi * 10, li * 10)
                    }
                    last = r[1]; cDeaths[wl0]++
                }
                closeFight()
                for (r in rows) {
                    val wl = if (teamOf[r[11]] == g.winner) 0 else 1
                    val m = r[1] / 60
                    val ph = if (m < 5) "a 0-5" else if (m < 12) "b 5-12" else if (m < 18) "c 12-18" else "d 18+"
                    add("phase $ph", wl)
                    add("all deaths", wl)
                    val left = g.duration - r[1]
                    if (left <= 90) add("end: last 90 s", wl) else if (left <= 240) add("end: 90-240 s before the end", wl)
                    if (left <= 240 && r[2] >= 65) add("end: last 4 min, deep", wl)
                    val gap = kotlin.math.abs(a.elo - bb.elo)
                    val favWon = (a.elo >= bb.elo) == (g.winner == 0)
                    add("elo gap ${if (gap < 60) "a <60" else if (gap < 150) "b 60-150" else "c 150+"} ${if (favWon) "fav won" else "upset"}", wl)
                    if (m < 12) continue
                    val depth = r[2]
                    val dz = if (depth < 35) "own third" else if (depth < 65) "middle" else "enemy third"
                    add("late depth $dz", wl)
                    add("late allies near ${minOf(r[3], 3)}${if (r[3] >= 3) "+" else ""}", wl)
                    add("late enemies on ${minOf(r[4], 4)}${if (r[4] >= 4) "+" else ""}", wl)
                    if (r[5] == 1) add("late under enemy tower", wl)
                    if (r[9] == 1) add("late hunted", wl)
                    add("late own plan ${listOf("farm", "group", "objective", "defend").getOrElse(r[6]) { "?" }}", wl)
                    add("late enemy plan ${listOf("farm", "group", "objective", "defend").getOrElse(r[7]) { "?" }}", wl)
                    add("late task ${listOf("lane", "jungle", "group", "objective", "recall", "roam").getOrElse(r[8]) { "?" }}", wl)
                    val gl = r[12]
                    add("late gold lead ${if (gl < -15) "a <-15%" else if (gl < -5) "b -15..-5%" else if (gl <= 5) "c even" else if (gl <= 15) "d +5..15%" else "e >+15%"}", wl)
                    add("late pos ${t.lineup.getOrElse(r[10]) { "?" }}", wl)
                    // Combined: alone (no ally near) in the enemy half
                    if (r[3] == 0 && depth >= 50) add("late alone in enemy half", wl)
                    if (r[3] == 0 && depth < 50) add("late alone in own half", wl)
                    if (r[3] >= 2 && depth >= 65) add("late with team in enemy third", wl)
                    if (r[3] >= 2 && depth < 35) add("late with team in own third", wl)
                    val lr = r[13]
                    add("late local ratio ${if (lr < 50) "a <0.5" else if (lr < 80) "b 0.5-0.8" else if (lr < 120) "c 0.8-1.2" else if (lr < 200) "d 1.2-2" else "e 2+"}", wl)
                    val tr = r[19]
                    add("late team power ${if (tr < 80) "a <0.8" else if (tr < 95) "b 0.8-0.95" else if (tr <= 105) "c even" else if (tr <= 125) "d 1.05-1.25" else "e 1.25+"}", wl)
                    if (r[14] in 0..30) add("late chasing (focus under 30% hp)", wl)
                    add(if (r[16] > r[17]) "late numbers up" else if (r[16] < r[17]) "late numbers down" else "late numbers even", wl)
                    if (r[20] == 1) add("late tower shot (4 s)", wl)
                    if (r[20] == 1 && r[4] <= 1) add("late tower shot + <=1 enemy hero", wl)
                    if (r[6] == 1) add("late own siege on ${if (r[18] == 1) "high ground" else "outer towers"}", wl)
                    if (depth >= 65) {
                        add("deep: local ratio ${if (lr < 50) "a <0.5" else if (lr < 80) "b 0.5-0.8" else if (lr < 120) "c 0.8-1.2" else if (lr < 200) "d 1.2-2" else "e 2+"}", wl)
                        add("deep: team power ${if (tr < 80) "a <0.8" else if (tr < 95) "b 0.8-0.95" else if (tr <= 105) "c even" else if (tr <= 125) "d 1.05-1.25" else "e 1.25+"}", wl)
                        add(if (r[16] > r[17]) "deep: numbers up" else if (r[16] < r[17]) "deep: numbers down" else "deep: numbers even", wl)
                        add("deep: engaged ${if (r[15] < 3) "a <3 s" else if (r[15] < 8) "b 3-8 s" else "c 8+ s"} ago", wl)
                        if (r[14] in 0..30) add("deep: chasing", wl)
                        if (r[20] == 1) add("deep: tower shot", wl)
                        add("deep: own plan ${listOf("farm", "group", "objective", "defend").getOrElse(r[6]) { "?" }}", wl)
                        add("deep: task ${listOf("lane", "jungle", "group", "objective", "recall", "roam").getOrElse(r[8]) { "?" }}", wl)
                        add("deep: allies near ${minOf(r[3], 3)}", wl)
                    }
                }
            }
            out.appendLine("${t.short}: $games games, %.1f min, higher Elo wins %d%%".format(mins / games, 100 * fav / maxOf(1, games)))
            for ((key, v) in b.toSortedMap()) out.appendLine("  %-36s winners %6.2f  losers %6.2f  ratio %.2f".format(key, v[0].toDouble() / games, v[1].toDouble() / games, v[0].toDouble() / maxOf(1, v[1])))
        }
        println(out); File("build/death-diag.txt").writeText(out.toString())
    }
}
