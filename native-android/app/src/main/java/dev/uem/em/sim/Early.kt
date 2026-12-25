package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.titles.TitleDef
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Early-game and objective numbers of a MOBA game: every player's gold, creep score and level at two marks (10 and 15
 * minutes in League of Legends and Dota 2, 5 and 10 in the shorter mobile games) and the game's firsts: first blood
 * (who killed whom, and when), the first lane tower and the first neutral objective.
 *
 * In a box score ([GameRecord.early]): [HEAD] numbers, then [PER] for each line, in the record's line order.
 * Head: version, mark A and mark B (seconds), first-blood team, its killer's line, its victim's line, its time (s),
 * first-tower team, its time, first-objective team, its time and its code (as in GameRecord.objs, without the side).
 * Per line: gold, creep score and level × 10 at mark A, then the same at mark B (-1: the game ended before the mark).
 * Teams are series teams in a record (map sides in an engine's outcome); -1 = nobody, or not known.
 *
 * Players' season lines and competition stats keep running totals right after the game's own statistics
 * ([TitleDef.stats]): the slots below, read with [at] (totals from before these numbers existed are shorter).
 */
object Early {
    const val VERSION = 1
    const val HEAD = 12
    const val PER = 6
    // Head positions.
    const val H_MA = 1; const val H_MB = 2
    const val H_FB = 3; const val H_FBK = 4; const val H_FBV = 5; const val H_FBT = 6
    const val H_FT = 7; const val H_FTT = 8
    const val H_FO = 9; const val H_FOT = 10; const val H_FOC = 11

    /** The two marks, in minutes. */
    fun marks(titleId: String): IntArray = if (titleId == "lol" || titleId == "dota2") intArrayOf(10, 15) else intArrayOf(5, 10)

    // Running-total slots after the game's statistics.
    /** Games that reached mark A with a lane opponent, and the sums of the differences to that opponent then. */
    const val G_A = 0; const val GD_A = 1; const val CSD_A = 2; const val LVD_A = 3
    /** The player's own gold and creep score at mark A (sums). */
    const val GOLD_A = 4; const val CS_A = 5
    const val G_B = 6; const val GD_B = 7; const val CSD_B = 8; const val LVD_B = 9
    /** First bloods drawn and given up. */
    const val FB_KILL = 10; const val FB_DEATH = 11
    /** Games in which the player's team drew first blood, took the first tower, took the first neutral objective. */
    const val T_FB = 12; const val T_FT = 13; const val T_FO = 14
    /** Games with early numbers. */
    const val G_E = 15
    /** The team's kills and damage in the player's games (kill participation, damage share). */
    const val T_K = 16; const val T_DMG = 17
    /** Neutral objectives the team took, and both teams took (objective control). */
    const val T_OBJ = 18; const val ALL_OBJ = 19
    const val N = 20

    /** A running total (0 when the totals predate it). */
    fun at(s: DoubleArray, t: TitleDef, slot: Int): Double = s.getOrElse(t.stats.size + slot) { 0.0 }

    /** True when a box score holds early numbers for all its lines. */
    fun has(g: GameRecord): Boolean = g.early.size >= HEAD + PER * g.lines.size && g.early.isNotEmpty() && g.early[0] == VERSION

    /** The other team's line of the same position (the lane opponent), or -1. */
    fun opponent(lines: List<Line>, li: Int): Int {
        val l = lines[li]
        for (i in lines.indices) if (lines[i].team != l.team && lines[i].roleId == l.roleId) return i
        return -1
    }

    /**
     * Game [g]'s numbers for line [li] added to running totals [s] (grown to hold the slots when they are shorter):
     * the returned array is the one to keep.
     */
    fun add(t: TitleDef, g: GameRecord, li: Int, s: DoubleArray): DoubleArray {
        if (!t.isMoba) return s
        val base = t.stats.size
        val a = if (s.size < base + N) s.copyOf(base + N) else s
        val l = g.lines[li]
        val ki = t.statIndex["k"] ?: -1; val di = t.statIndex["dmg"] ?: -1
        var tk = 0.0; var td = 0.0
        for (x in g.lines) if (x.team == l.team) { if (ki >= 0) tk += x.s.getOrElse(ki) { 0.0 }; if (di >= 0) td += x.s.getOrElse(di) { 0.0 } }
        a[base + T_K] += tk; a[base + T_DMG] += td
        var mine = 0; var all = 0
        for (c in g.objs) if (c / 2 < 1000) { all++; if (c % 2 == l.team) mine++ }
        a[base + T_OBJ] += mine.toDouble(); a[base + ALL_OBJ] += all.toDouble()
        if (!has(g)) return a
        val e = g.early
        a[base + G_E] += 1.0
        if (e[H_FB] == l.team) a[base + T_FB] += 1.0
        if (e[H_FT] == l.team) a[base + T_FT] += 1.0
        if (e[H_FO] == l.team) a[base + T_FO] += 1.0
        if (e[H_FBK] == li) a[base + FB_KILL] += 1.0
        if (e[H_FBV] == li) a[base + FB_DEATH] += 1.0
        val o = opponent(g.lines, li)
        if (o < 0) return a
        val p = HEAD + PER * li; val q = HEAD + PER * o
        if (e[p] >= 0 && e[q] >= 0) {
            a[base + G_A] += 1.0; a[base + GD_A] += (e[p] - e[q]).toDouble(); a[base + CSD_A] += (e[p + 1] - e[q + 1]).toDouble()
            a[base + LVD_A] += (e[p + 2] - e[q + 2]).toDouble(); a[base + GOLD_A] += e[p].toDouble(); a[base + CS_A] += e[p + 1].toDouble()
        }
        if (e[p + 3] >= 0 && e[q + 3] >= 0) {
            a[base + G_B] += 1.0; a[base + GD_B] += (e[p + 3] - e[q + 3]).toDouble(); a[base + CSD_B] += (e[p + 4] - e[q + 4]).toDouble()
            a[base + LVD_B] += (e[p + 5] - e[q + 5]).toDouble()
        }
        return a
    }

    /** An engine's early numbers with its sides mapped to series teams ([order]: map side → series team). */
    fun mapSides(e: IntArray, order: IntArray): IntArray {
        if (e.size < HEAD) return e
        val out = e.copyOf()
        for (h in intArrayOf(H_FB, H_FT, H_FO)) if (e[h] >= 0) out[h] = order[e[h]]
        return out
    }

    /**
     * Per-title numbers of the full engines (measured by EarlyStatsTest.probe, UEM_EARLY=1): the winner's chance of
     * first blood, the first tower and the first objective in a quick game where both teams had one (a first goes only to
     * a team that had a kill, tower or objective; the chance is set so that the quick model's share of firsts matches the
     * full engines', the probe's "quick-matched" line), the winner's team gold lead at each mark
     * (share of the average team's gold, mean and spread), how much gold and creep score a player has at each mark
     * against their game's average rate, the cores' level at each mark, and the usual times of the firsts (seconds:
     * mean, spread).
     */
    class Tab(val pFb: Double, val pFt: Double, val pFo: Double, val leadA: Double, val sdA: Double, val leadB: Double, val sdB: Double,
              val goldA: Double, val goldB: Double, val csA: Double, val csB: Double, val lvlA: Double, val lvlB: Double,
              val fbAt: Double, val fbSd: Double, val ftAt: Double, val ftSd: Double, val foAt: Double, val foSd: Double)

    val TABS: Map<String, Tab> = mapOf(
        "lol" to Tab(0.56, 0.63, 0.43, 0.027, 0.102, 0.032, 0.094, 0.84, 0.87, 1.29, 1.32, 8.0, 10.6, 310.0, 208.0, 778.0, 184.0, 520.0, 147.0),
        // (First blood: not the full engine's 423 ± 280 but that of professional matches, mean 2:07, a quarter by 0:44, three quarters by 3:08.)
        "dota2" to Tab(0.59, 0.73, 0.53, 0.057, 0.124, 0.090, 0.133, 0.95, 0.95, 1.54, 1.38, 9.7, 12.8, 135.0, 110.0, 1037.0, 252.0, 986.0, 46.0),
        "mlbb" to Tab(0.61, 0.74, 0.48, 0.098, 0.165, 0.234, 0.218, 0.84, 0.88, 1.35, 1.02, 7.7, 11.6, 101.0, 80.0, 459.0, 111.0, 270.0, 78.0),
        "hok" to Tab(0.63, 0.76, 0.61, 0.102, 0.174, 0.226, 0.215, 0.81, 0.88, 1.39, 1.08, 7.2, 11.1, 177.0, 91.0, 394.0, 58.0, 319.0, 44.0),
        "wildrift" to Tab(0.50, 0.67, 0.45, 0.022, 0.124, 0.121, 0.189, 0.79, 0.84, 1.46, 1.19, 6.3, 9.3, 224.0, 135.0, 533.0, 73.0, 434.0, 74.0),
    )

    /** Kills a minute in a usual quick game, both teams together (measured on the box scores of a career), and the earliest a first blood comes (s). */
    private val USUAL_KILLS = mapOf("lol" to 0.85, "dota2" to 1.33, "mlbb" to 1.49, "hok" to 1.24, "wildrift" to 1.25)
    private val EARLIEST = mapOf("lol" to 60.0, "dota2" to 12.0, "mlbb" to 35.0, "hok" to 35.0, "wildrift" to 40.0)

    /** The latest first blood (s) of a game with so many kills: one in two hundred would come later (three kills of four fall in the second half). */
    internal fun latestBlood(dur: Int, kills: Int): Double = dur * sqrt(1 - 0.005.pow(1.0 / kills.coerceAtLeast(1)))

    /**
     * When a first came (s): most often a little before the mean, now and then much later (a log-normal with this mean and spread). One draw.
     * What would fall before [earliest] or after [latest] is mirrored there: no minute comes up again and again.
     */
    private fun whenFirst(mean: Double, sd: Double, earliest: Double, latest: Double, rng: Rng): Int {
        val v = ln(1 + (sd / mean) * (sd / mean))
        val at = exp(ln(mean) - v / 2 + sqrt(v) * rng.normal(0.0, 1.0))
        val inside = if (at < earliest) 2 * earliest - at else if (at > latest) latest * latest / at else at
        return inside.coerceIn(minOf(earliest, latest), latest).roundToInt()
    }

    /**
     * Early numbers for a game the quick model played (no minute-by-minute play to read them from), consistent with
     * its box score: each player's gold and creep score at the marks from their game's own rates (income grows through
     * a game), the winner usually ahead by about as much as on the full engines, the firsts mostly the winner's.
     * [objs] are the quick model's objectives (code × 2 + side), [spawn] the minute from which one can be taken (by its code;
     * null: it does not count as one), [lines] the box score in side order.
     */
    fun quick(t: TitleDef, lines: List<Line>, winner: Int, dur: Int, objs: IntArray, spawn: (Int) -> Double?, killW: (Line) -> Double, deathW: (Line) -> Double, rng: Rng): IntArray {
        val tab = TABS[t.id] ?: return IntArray(0)
        val mk = marks(t.id)
        val out = IntArray(HEAD + PER * lines.size) { -1 }
        out[0] = VERSION; out[H_MA] = mk[0] * 60; out[H_MB] = mk[1] * 60
        val gi = t.statIndex["gold"] ?: return IntArray(0); val ci = t.statIndex["cs"] ?: return IntArray(0)
        val ki = t.statIndex["k"] ?: -1; val tw = t.statIndex["towers"] ?: -1
        // Each team's final gold against the other's: the early numbers take out that gap and put in the early one.
        val teamGold = DoubleArray(2); for (l in lines) teamGold[l.team] += l.s[gi]
        val teamCs = DoubleArray(2); for (l in lines) teamCs[l.team] += l.s[ci]
        val avgG = (teamGold[0] + teamGold[1]) / 2; val avgC = (teamCs[0] + teamCs[1]) / 2
        // The winner's lead at each mark (a share of the average team's gold): one draw per game, the second mark's lead
        // following the first (correlation 0.75), each with the full engines' mean and spread.
        val z = rng.normal(0.0, 1.0)
        val la = tab.leadA + tab.sdA * z
        val lb = tab.leadB + tab.sdB * (0.75 * z + 0.66 * rng.normal(0.0, 1.0))
        // A player's share of the farm lasts through the game: one draw each for gold and creep score (a little wobble
        // at the second mark), and nobody has less at the second mark than at the first.
        val ng = DoubleArray(lines.size) { rng.normal(1.0, 0.06) }
        val nc = DoubleArray(lines.size) { rng.normal(1.0, 0.07) }
        for ((m, sec) in listOf(0 to mk[0] * 60, 1 to mk[1] * 60)) {
            if (dur < sec) continue
            val lead = if (m == 0) la else lb
            val frac = sec.toDouble() / dur
            for ((li, l) in lines.withIndex()) {
                val sign = if (l.team == winner) 1 else -1
                // The player's share of an average team's gold and creep score: the final gap between the teams is taken out.
                val gRate = if (teamGold[l.team] > 0) l.s[gi] * avgG / teamGold[l.team] else 0.0
                val cRate = if (teamCs[l.team] > 0) l.s[ci] * avgC / teamCs[l.team] else 0.0
                val wob = if (m == 0) 1.0 else rng.normal(1.0, 0.02)
                val g = gRate * frac * (if (m == 0) tab.goldA else tab.goldB) * (1 + sign * lead / 2) * ng[li] * wob
                val c = cRate * frac * (if (m == 0) tab.csA else tab.csB) * (1 + sign * lead / 2 * 0.8) * nc[li] * wob
                // Level: the usual level at the mark, a support a level lower, more with a gold lead.
                val sup = if (t.role(l.roleId).isSupport) -1.0 else 0.0
                val lv = ((if (m == 0) tab.lvlA else tab.lvlB) + sup + sign * lead * 6 + rng.normal(0.0, 0.35)).coerceIn(1.0, (MobaEngine.RULES[t.id]?.cap ?: 18).toDouble())
                val p = HEAD + PER * li + m * 3
                out[p] = g.roundToInt().coerceAtLeast(0); out[p + 1] = c.roundToInt().coerceAtLeast(0); out[p + 2] = (lv * 10).roundToInt()
                if (m == 1 && out[p - 3] >= 0) for (k in 0..2) out[p + k] = maxOf(out[p + k], out[p - 3 + k])
            }
        }
        // First blood: a team with kills, mostly the winner's; the killer and victim as kills and deaths fall.
        val kills = IntArray(2); if (ki >= 0) for (l in lines) kills[l.team] += l.s[ki].roundToInt()
        val fbTeam = pick(winner, tab.pFb, kills[winner] > 0, kills[1 - winner] > 0, rng)
        if (fbTeam >= 0) {
            out[H_FB] = fbTeam
            out[H_FBK] = weighted(lines, rng) { if (it.team == fbTeam) killW(it) else 0.0 }
            out[H_FBV] = weighted(lines, rng) { if (it.team != fbTeam) deathW(it) else 0.0 }
            // Earlier in a game with more kills than usual, and never so late that all of them would have to come at the very end.
            val pace = USUAL_KILLS.getValue(t.id) * dur / 60 / (kills[0] + kills[1])
            out[H_FBT] = whenFirst(tab.fbAt * pace.pow(0.6).coerceIn(0.6, 1.6), tab.fbSd * pace.pow(0.6).coerceIn(0.6, 1.6), EARLIEST.getValue(t.id), latestBlood(dur, kills[0] + kills[1]), rng)
        }
        val towers = IntArray(2); if (tw >= 0) for (l in lines) towers[l.team] += l.s[tw].roundToInt()
        val ftTeam = pick(winner, tab.pFt, towers[winner] > 0, towers[1 - winner] > 0, rng)
        if (ftTeam >= 0) { out[H_FT] = ftTeam; out[H_FTT] = whenFirst(tab.ftAt, tab.ftSd, 120.0, dur * 0.9, rng) }
        // First objective: of the kinds the teams took, the one that is there first (a Turtle before a Lord); mostly the winner's when both took it.
        val takes = objs.filter { it / 2 < 1000 }.mapNotNull { x -> spawn(x / 2)?.let { x to it } }
        val from = takes.minOfOrNull { it.second }
        if (from != null) {
            val first = takes.filter { it.second == from }.map { it.first }
            val foTeam = pick(winner, tab.pFo, first.any { it % 2 == winner }, first.any { it % 2 != winner }, rng)
            out[H_FO] = foTeam; out[H_FOC] = first.first { it % 2 == foTeam } / 2
            // (Nobody took the usual first kind: as much later as the next one appears.)
            val usual = t.moba?.objectives?.filter { it.kind != "xp" }?.minOfOrNull { it.spawn } ?: from
            val earliest = minOf(from * 60 + 10, dur.toDouble())
            out[H_FOT] = whenFirst(tab.foAt + (from - usual) * 60, tab.foSd, earliest, maxOf(earliest, dur * 0.8), rng)
        }
        return out
    }

    /** The winner with probability [p] when both can, else the one that can (-1: neither). */
    private fun pick(winner: Int, p: Double, winnerCan: Boolean, loserCan: Boolean, rng: Rng): Int = when {
        winnerCan && loserCan -> if (rng.chance(p)) winner else 1 - winner
        winnerCan -> winner
        loserCan -> 1 - winner
        else -> -1
    }

    private fun weighted(lines: List<Line>, rng: Rng, w: (Line) -> Double): Int {
        var sum = 0.0; for (l in lines) sum += maxOf(0.0, w(l))
        if (sum <= 0) return -1
        var r = rng.next() * sum
        for ((i, l) in lines.withIndex()) { r -= maxOf(0.0, w(l)); if (r <= 0) return i }
        return lines.indices.last { w(lines[it]) > 0 }
    }
}
