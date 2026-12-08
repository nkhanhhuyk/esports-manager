package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.sim.CompEval
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.Patch
import dev.uem.em.sim.QuickSim
import dev.uem.em.sim.TacticalEngine
import dev.uem.em.sim.TeamContexts
import dev.uem.em.sim.TimeoutPlan
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kills follow the hero as well as the position: in every game, each position gets a random hero that can play it, so
 * every class shows up in every position it can play (a tank in mid, a mage at support, a fighter in the bot lane...).
 * The same games are played on the full engines and the quick model. For each position and class: kills a game, the
 * share of the team's kills, how often the player is the team's top killer; and per class, its kills against what its
 * position gets on average (the class index). build/class-kills.txt. UEM_CLASS_N games per game title (default 160).
 *
 * Checked on both engines: a tank or an enchanter (a controller in Valorant) takes fewer kills than a damage dealer
 * (assassin, marksman, mage; duelist) in the same position and is rarely the team's top killer; a fighter does not take
 * more than the best damage dealer in its position; the quick model's class index is within reach of the full engine's (within 0.25, or
 * 0.35 kills a game for the classes that take few). With five random heroes a team can have no carry at all; the
 * quick model then shares the kills out a little more evenly than the full engine (the box scores of drafted games
 * are compared in QuickBoxScoreTest).
 */
class ClassKillsTest {
    private class Agg {
        var n = 0; var k = 0.0; var kk = 0.0; var d = 0.0; var a = 0.0; var teamK = 0.0; var top = 0.0; var exp = 0.0
        /** Variance of the mean kills (the square of its standard error). */
        fun meanVar() = if (n < 2) 0.0 else (kk - k * k / n) / (n - 1) / n
    }

    @Test
    fun killsFollowTheHeroClass() {
        TestData.init(); BoxStore.clear()
        val n = System.getenv("UEM_CLASS_N")?.toIntOrNull() ?: 320
        val only = System.getenv("UEM_TITLES")?.split(',')?.toSet()
        val w = WorldGen.create(TestData.source, TestData.seed("classkills"), "C", Dates.day(2026, 11, 21))
        val out = StringBuilder(); val bad = ArrayList<String>()
        for (id in w.titles) {
            if (only != null && id !in only) continue
            val t = Catalogue.get(id)
            if (!t.isMoba && id != "valorant") continue
            val ki = t.statIndex["k"]!!; val di = t.statIndex["d"]!!; val ai = t.statIndex["a"]!!
            val patch = Patch.of(w, t)
            val teams = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 && it.parentId < 0 && it.kind.isEmpty() }
                .sortedByDescending { it.elo }.take(16).filter { tm -> Lineups.auto(w, tm).let { l -> l.size == t.teamSize && l.all { it >= 0 } } }
            // engine -> (role|family) and engine -> family
            val byRoleCls = Array(2) { LinkedHashMap<String, Agg>() }
            val byCls = Array(2) { LinkedHashMap<String, Agg>() }
            val roleMean = Array(2) { HashMap<String, Agg>() }
            class L(val role: String, val fam: String, val k: Double, val d: Double, val a: Double, val teamK: Double, val top: Double)
            val lines = Array(2) { ArrayList<L>() }
            for (g in 0 until n) {
                val rng = Rng.of("cls|$id|$g")
                val a = teams[g % teams.size]; val b = teams[(g * 5 + 3) % teams.size].takeIf { it.id != a.id } ?: teams[(g + 1) % teams.size]
                val used = HashSet<String>()
                val ctxs = listOf(a, b).mapIndexed { side, team ->
                    val lineup = Lineups.auto(w, team)
                    val chars = HashMap<Int, String>()
                    lineup.forEachIndexed { k, pid ->
                        val opts = t.characters.filter { it.fits(t.lineupRoles[k]) && it.id !in used }
                        if (opts.isNotEmpty()) { val c = opts[rng.int(0, opts.size - 1)]; used.add(c.id); chars[pid] = c.id }
                    }
                    lineup to chars
                }
                for (eng in 0..1) {
                    val grng = Rng.of("clsg|$id|$g|$eng")
                    val mapId = if (t.isMoba) null else t.maps[g % t.maps.size].id
                    val tc = listOf(a, b).mapIndexed { side, team -> TeamContexts.build(w, team, ctxs[side].first, side, ctxs[side].second, mapId, 0.0, Rng.of("clsc|$id|$g|$side")) }
                    val evals = arrayOf(CompEval.NEUTRAL, CompEval.NEUTRAL)
                    val o = when {
                        t.isMoba && eng == 0 -> MobaEngine.simulate(t, tc, evals, grng, patch, null, MobaEngine.Opts(world = w))
                        t.isMoba -> QuickSim.moba(t, tc, evals, grng, w)
                        eng == 0 -> TacticalEngine.simulate(t, tc, evals, g % 2, grng, patch, null, mapId, TimeoutPlan(2), world = w)
                        else -> QuickSim.shooter(t, tc, evals, g % 2, grng, w)
                    }
                    for (side in 0..1) {
                        val ls = o.book.lines.filter { it.team == side }
                        val tk = ls.sumOf { it.s[ki] }; val mx = ls.maxOf { it.s[ki] }
                        val tops = ls.count { it.s[ki] == mx }
                        for (l in ls) {
                            val fam = RoleMeta.classFamily(t.charIndex[l.charId]?.cls ?: "")
                            lines[eng].add(L(l.roleId, fam, l.s[ki], l.s[di], l.s[ai], tk, if (tk >= 5 && l.s[ki] == mx) 1.0 / tops else 0.0))
                        }
                    }
                }
            }
            for (eng in 0..1) {
                for (l in lines[eng]) roleMean[eng].getOrPut(l.role) { Agg() }.let { it.n++; it.k += l.k }
                for (l in lines[eng]) {
                    val exp = roleMean[eng][l.role]!!.let { it.k / it.n }
                    for (m in listOf(byRoleCls[eng].getOrPut("${l.role}|${l.fam}") { Agg() }, byCls[eng].getOrPut(l.fam) { Agg() })) {
                        m.n++; m.k += l.k; m.kk += l.k * l.k; m.d += l.d; m.a += l.a; m.teamK += l.teamK; m.top += l.top; m.exp += exp
                    }
                }
            }
            out.appendLine("${t.short} ($n games, full / quick)")
            for (role in t.lineup) {
                val keys = byRoleCls[0].keys.filter { it.startsWith("$role|") }.sortedByDescending { byRoleCls[0][it]!!.k / byRoleCls[0][it]!!.n }
                out.appendLine("  ${t.role(role).short}: " + keys.joinToString("  ") { key ->
                    val f = byRoleCls[0][key]!!; val q = byRoleCls[1][key]
                    "${key.substringAfter('|')} %.1f/%.1f k (%d) share %.0f%% top %.0f%%".format(f.k / f.n, (q?.k ?: 0.0) / maxOf(1, q?.n ?: 0), f.n, 100 * f.k / f.teamK.coerceAtLeast(1.0), 100 * f.top / f.n)
                })
            }
            out.appendLine("  class index (kills against the position's average), full / quick: " + byCls[0].keys.sortedByDescending { byCls[0][it]!!.k / byCls[0][it]!!.exp }.joinToString("  ") { fam ->
                val f = byCls[0][fam]!!; val q = byCls[1][fam]
                "$fam %.2f/%.2f (%d)".format(f.k / f.exp, (q?.k ?: 0.0) / (q?.exp ?: 1.0).coerceAtLeast(1e-9), f.n)
            })
            // Checks, on both engines.
            val dmg = setOf("assassin", "marksman", "mage", "duelist")
            // Low-kill classes: tanks and enchanters; Valorant's controllers (its sentinels frag like anyone else).
            val low = setOf("tank", "support", "controller")
            for (eng in 0..1) {
                val tag = "${t.short} ${if (eng == 0) "full" else "quick"}"
                for (role in t.lineup) {
                    val here = byRoleCls[eng].filterKeys { it.startsWith("$role|") }.mapKeys { it.key.substringAfter('|') }.filterValues { it.n >= 30 }
                    val bestDmg = here.filterKeys { it in dmg }.values.maxOfOrNull { it.k / it.n } ?: continue
                    for ((fam, m) in here) if (fam in low && m.k / m.n >= bestDmg + 0.1) bad.add("$tag ${t.role(role).short}: $fam %.1f kills against a damage dealer's %.1f".format(m.k / m.n, bestDmg))
                }
                val idx = byCls[eng].filterValues { it.n >= 40 }.mapValues { it.value.k / it.value.exp }
                val dmgIdx = idx.filterKeys { it in dmg }.values
                if (dmgIdx.isNotEmpty()) {
                    for ((fam, v) in idx) if (fam in low && v >= dmgIdx.min()) bad.add("$tag: $fam class index %.2f not below the damage dealers' (%s)".format(v, dmgIdx.joinToString { "%.2f".format(it) }))
                }
                // Fighters take a fair share but, in a position where damage dealers play too, not the most: beyond two
                // standard errors of the difference (a position's damage dealers can be a rare pick of a few dozen games,
                // whose mean moves by a quarter of a kill from one sample to the next; HoK's Clash-lane mages measured
                // 2.4-2.5 kills against the fighters' 2.7-2.8 over 53 games on some seeds and level on others).
                for (role in t.lineup) {
                    val here = byRoleCls[eng].filterKeys { it.startsWith("$role|") }.mapKeys { it.key.substringAfter('|') }.filterValues { it.n >= 30 }
                    val f = here["fighter"] ?: continue
                    val best = here.filterKeys { it in dmg }.values.maxByOrNull { it.k / it.n } ?: continue
                    val bestDmg = best.k / best.n
                    val margin = 2 * kotlin.math.sqrt(f.meanVar() + best.meanVar())
                    if (f.k / f.n > bestDmg * 1.05 + margin) bad.add("$tag ${t.role(role).short}: fighters %.1f kills above the damage dealers' %.1f (± %.2f)".format(f.k / f.n, bestDmg, margin))
                }
                for (fam in low) byCls[eng][fam]?.takeIf { it.n >= 40 }?.let { m -> if (m.top / m.n > 0.2) bad.add("$tag: $fam is the team's top killer in %.0f%% of games".format(100 * m.top / m.n)) }
            }
            for ((fam, f) in byCls[0]) {
                val q = byCls[1][fam] ?: continue
                if (f.n < 60 || q.n < 60) continue
                // Within a quarter of the position's average, or (for classes that take few kills, where a ratio magnifies
                // little differences) within 0.35 kills a game.
                val fi = f.k / f.exp; val qi = q.k / q.exp
                if (kotlin.math.abs(fi - qi) > 0.25 && kotlin.math.abs(f.k / f.n - q.k / q.n) > 0.35) bad.add("${t.short}: $fam class index full %.2f, quick %.2f (%.2f against %.2f kills a game)".format(fi, qi, f.k / f.n, q.k / q.n))
            }
        }
        println(out); java.io.File("build/class-kills.txt").writeText(out.toString())
        assertTrue(bad.joinToString("\n"), System.getenv("UEM_CLASS_NOASSERT") != null || bad.isEmpty())
    }
}
