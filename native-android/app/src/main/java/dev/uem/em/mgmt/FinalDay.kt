package dev.uem.em.mgmt

import dev.uem.em.comp.Stages
import dev.uem.em.core.Rng
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.StageType
import dev.uem.em.model.Standing
import dev.uem.em.model.World
import kotlin.math.abs
import kotlin.math.pow

/**
 * Final-day scenarios (idea NF127, approved 25 Dec 2026): the last matches of a table with scores you make up. Who goes through, who goes down, and
 * which teams nothing separates: level on wins, maps won and lost they stay open here (the real table then falls back on the
 * ratings). Also which of the other matches matter to a club. Everything is worked out on copies: nothing is written to the world.
 */
object FinalDay {
    /** Matches a team may still have to play for the page to open. */
    const val ROUNDS = 3
    private const val TRIALS = 3000
    /** Orders worked out to tell what each undecided match changes, both ways, all matches together. */
    private const val FLIPS = 24_000
    /** Combinations of scores of a table's undecided matches up to which every one is tried; above, only the wins count. */
    private const val ALL = 1500

    /** What some places of a table are worth: [good]: a way on, else a way down. [pick]: who gets it, from the final order; [top]: the first so many of it. */
    class Prize(val label: String, val good: Boolean, val comp: Int, internal val top: Int = 0, internal val pick: (List<Int>) -> List<Int> = { it.take(top) })
    class Group(val index: Int, val rows: List<Standing>, val left: List<Fixture>)
    class Desk(val comp: Int, val stage: Int, val groups: List<Group>, val prizes: List<Prize>)

    /** Certain either way; level: only a tiebreak could tell; open: matches without a score yet can change it. */
    enum class Fate { IN, OUT, LEVEL, OPEN }
    /** A team in the table as it stands with the scores given: the places it can have among the teams it is [level] with. */
    class Row(val team: Int, val w: Int, val l: Int, val gw: Int, val gl: Int, val from: Int, val to: Int, val level: List<Int>, val fates: List<Fate>, val chances: DoubleArray)
    class Outlook(val tables: List<List<Row>>, private val swing: Map<Int, Map<Int, Array<DoubleArray>>>) {
        fun row(team: Int): Row? = tables.firstNotNullOfOrNull { t -> t.firstOrNull { it.team == team } }
        /** A team's chance of prize [k] if the first team of an undecided match wins it, and if the second does. Null: the match is in another table. */
        fun swing(fixture: Int, team: Int, k: Int): Pair<Double, Double>? = swing[fixture]?.get(team)?.let { it[0][k] to it[1][k] }
        /** How much an undecided match can move anybody's chance of anything. */
        fun stake(fixture: Int): Double = swing[fixture]?.values?.maxOfOrNull { x -> x[0].indices.maxOf { abs(x[0][it] - x[1][it]) } } ?: 0.0
    }

    /** Score lines of a best-of-n for the first team: 2–0, 2–1, 1–2, 0–2. A series of an even number of maps can end level. */
    fun scores(bestOf: Int): List<Pair<Int, Int>> { val n = bestOf / 2 + 1; return (0 until n).map { n to it } + (n - 1 downTo 0).map { it to n } }

    /** The table of a stage under way whose last matches are left, or null. */
    fun read(w: World, c: Competition, si: Int = c.current): Desk? {
        val st = c.stages.getOrNull(si) ?: return null
        if (c.done || st.status != 1 || st.type !in setOf(StageType.RR, StageType.DRR, StageType.GROUPS) || st.standings.isEmpty()) return null
        val left = st.fixtureIds.map { w.fixtures[it] }.filter { !it.done }.sortedWith(compareBy({ it.day }, { it.id }))
        if (left.isEmpty()) return null
        val many = HashMap<Int, Int>(); for (f in left) { many.merge(f.a, 1, Int::plus); many.merge(f.b, 1, Int::plus) }
        if (many.values.max() > ROUNDS) return null
        val prizes = prizes(w, c, si)
        if (prizes.isEmpty()) return null
        val groups = (if (st.type == StageType.GROUPS) st.standings.groupBy { it.group }.toSortedMap().entries.map { it.key to it.value } else listOf(0 to st.standings.toList()))
            // (Copies: the season may go on while the page is open.)
            .map { (g, rows) -> val ids = rows.mapTo(HashSet()) { it.teamId }; Group(g, rows.map { Standing(it.teamId, it.w, it.l, it.gw, it.gl, it.group) }, left.filter { it.a in ids && it.b in ids }) }
        return Desk(c.id, si, groups, prizes)
    }

    private fun prizes(w: World, c: Competition, si: Int): List<Prize> {
        val st = c.stages[si]
        val next = c.stages.getOrNull(si + 1)
        val out = ArrayList<Prize>()
        val scene = w.amScenes.firstOrNull { it.live == c.id && c.season == w.season }
        val size = if (st.type == StageType.GROUPS) st.standings.groupingBy { it.group }.eachCount().values.max() else st.standings.size
        // (Where everybody goes on, only the places down below are at stake.)
        if (next != null) { if (st.advance in 1 until size) out.add(Prize(next.name, true, -1, st.advance)) }
        else if (st.type != StageType.GROUPS) out.add(Prize("First place", true, -1, 1))
        if (scene != null) {
            val n = Amateur.divisions(scene)
            if (scene.liveDiv > 0) out.add(Prize("Promotion to Division ${scene.liveDiv}", true, -1, Amateur.MOVES))
            if (scene.liveDiv < n - 1) out.add(Prize("Relegation to Division ${scene.liveDiv + 2}", false, -1) { l -> l.takeLast(Amateur.MOVES) })
        }
        // The last places of a league: those that play for their place, and a second league's last independent club.
        if (si == 0 && c.leagueId >= 0) {
            fun still(id: Int) = w.teams[id].active && w.teams[id].leagueId == c.leagueId
            for (o in w.comps) if (o.season == c.season && o.status == 0) for (r in o.entrants) {
                val p = r.split(':'); if (p.getOrNull(1) != "${c.id}") continue
                if (p[0] == "bottom") p[2].toInt().let { n -> out.add(Prize(o.short, false, o.id) { l -> l.filter(::still).takeLast(n) }) }
                if (p[0] == "bottomnth") p[2].toInt().let { n -> out.add(Prize(o.short, false, o.id) { l -> l.filter(::still).reversed().getOrNull(n - 1)?.let { listOf(it) }.orEmpty() }) }
            }
            val league = w.leagues.getOrNull(c.leagueId)
            if (league != null && league.tier == 2 && !league.academy && w.comps.none { it.season == c.season && it.leagueId == c.leagueId && it.startDay > c.startDay } &&
                w.comps.any { it.season == c.season && it.titleId == c.titleId && it.defKey == "${c.titleId}:L${league.upperId}:amchamp" })
                out.add(Prize("Amateur circuit", false, -1) { l -> l.lastOrNull { w.teams[it].parentId < 0 && w.teams[it].kind.isEmpty() && w.teams[it].leagueId == c.leagueId }?.let { listOf(it) }.orEmpty() })
        }
        return out
    }

    private class Sum(val team: Int, var w: Int, var l: Int, var gw: Int, var gl: Int, val elo: Double) {
        fun add(x: Int, y: Int) { if (x > y) w++ else l++; gw += x; gl += y }
        val key: Long get() = key(w, l, gw, gl)
    }

    /** What the table looks at before the ratings, in one number: wins, then the difference of maps, maps won and fewer losses. Equal keys are level. */
    private fun key(w: Int, l: Int, gw: Int, gl: Int): Long = ((w * 1000L + (gw - gl + 500)) * 1000L + gw) * 1000L + (999 - l)

    /** A match by the ratings: the first team wins a map with chance [m], so the series with [p], and each score line of a win has its share. */
    private class Lines(m: Double, bestOf: Int) {
        private val need = bestOf / 2 + 1
        private fun shares(m: Double) = DoubleArray(need) { k -> var c = 1.0; for (i in 1..k) c = c * (need - 1 + i) / i; c * m.pow(need) * (1 - m).pow(k) }
        private val won = shares(m); private val lost = shares(1 - m)
        val p = won.sum() / (won.sum() + lost.sum())
        /** A score of a series that the first team wins ([a]) or loses. */
        fun draw(rng: Rng, a: Boolean, x: IntArray, y: IntArray, i: Int) {
            val s = if (a) won else lost
            var r = rng.next() * s.sum(); var k = 0
            while (k < need - 1 && r >= s[k]) { r -= s[k]; k++ }
            if (a) { x[i] = need; y[i] = k } else { x[i] = k; y[i] = need }
        }
    }

    /** The table with [given] scores (fixture → first team's maps, second team's maps). */
    fun outlook(w: World, d: Desk, given: Map<Int, Pair<Int, Int>>): Outlook {
        val swing = HashMap<Int, Map<Int, Array<DoubleArray>>>()
        val tables = d.groups.map { g -> table(w, d, g, given, swing) }
        return Outlook(tables, swing)
    }

    private fun order(l: List<Sum>) = l.sortedWith(compareByDescending<Sum> { it.key }.thenByDescending { it.elo }.thenBy { it.team })

    private fun table(w: World, d: Desk, g: Group, given: Map<Int, Pair<Int, Int>>, swing: HashMap<Int, Map<Int, Array<DoubleArray>>>): List<Row> {
        val n = d.prizes.size
        fun fresh() = g.rows.map { Sum(it.teamId, it.w, it.l, it.gw, it.gl, w.teams[it.teamId].elo) }
        fun play(l: List<Sum>, f: Fixture, s: Pair<Int, Int>) { l.first { it.team == f.a }.add(s.first, s.second); l.first { it.team == f.b }.add(s.second, s.first) }
        val now = fresh(); for (f in g.left) given[f.id]?.let { play(now, f, it) }
        val open = g.left.filter { it.id !in given }

        // What is certain: over every combination of scores when they are few, over wins alone when they are many.
        val may = now.associate { it.team to Array(n) { BooleanArray(2) } }
        fun note(l: List<Sum>) {
            val sorted = order(l)
            for (s in sorted) {
                val level = sorted.filter { it.key == s.key }
                val fates = may.getValue(s.team)
                if (level.size == 1) { val ids = sorted.map { it.team }; for (k in 0 until n) fates[k][if (s.team in d.prizes[k].pick(ids)) 1 else 0] = true }
                else for (first in listOf(true, false)) {
                    // (Level teams: first and last among them.)
                    val at = sorted.indexOf(level.first()); val rest = level.filter { it !== s }
                    val ids = (sorted.take(at) + (if (first) listOf(s) + rest else rest + s) + sorted.drop(at + level.size)).map { it.team }
                    for (k in 0 until n) fates[k][if (s.team in d.prizes[k].pick(ids)) 1 else 0] = true
                }
            }
        }
        if (open.fold(1) { n, f -> minOf(n * scores(f.bestOf).size, ALL + 1) } <= ALL) {
            fun go(i: Int, l: List<Sum>) {
                if (i == open.size) { note(l); return }
                for (s in scores(open[i].bestOf)) { val c = l.map { Sum(it.team, it.w, it.l, it.gw, it.gl, it.elo) }; play(c, open[i], s); go(i + 1, c) }
            }
            go(0, now)
        } else {
            val most = now.associate { s -> s.team to s.w + open.count { it.a == s.team || it.b == s.team } }
            for (s in now) for (best in listOf(true, false)) {
                // Best: it wins everything and nobody else anything; worst: the other way round. Level counts against it, and for it.
                val ids = (if (best) now.sortedByDescending { if (it === s) most.getValue(s.team) * 2 + 1 else it.w * 2 } else now.sortedByDescending { if (it === s) it.w * 2 - 1 else most.getValue(it.team) * 2 }).map { it.team }
                for (k in 0 until n) may.getValue(s.team)[k][if (s.team in d.prizes[k].pick(ids)) 1 else 0] = true
            }
        }

        // How likely: the open matches played many times on the ratings. What each of them changes: the same draws with its result turned.
        val hit = now.associate { it.team to IntArray(n) }
        if (open.isNotEmpty()) {
            val rng = Rng.derive(w.seed, "final-day", d.comp, d.stage, w.day, g.index)
            val size = now.size; val at = HashMap<Int, Int>(); for ((i, s) in now.withIndex()) at[s.team] = i
            // The order in one number per team: what the table looks at, then the ratings, then who it is.
            val byElo = now.indices.sortedWith(compareByDescending<Int> { now[it].elo }.thenBy { now[it].team })
            val last = LongArray(size); for ((r, i) in byElo.withIndex()) last[i] = ((size - r).toLong() shl 8) or i.toLong()
            val lines = open.map { Lines(1 / (1 + 10.0.pow((w.teams[it.b].elo - w.teams[it.a].elo) / 400)), it.bestOf) }
            val ia = IntArray(open.size) { at.getValue(open[it].a) }; val ib = IntArray(open.size) { at.getValue(open[it].b) }
            val x = IntArray(open.size); val y = IntArray(open.size)
            val rw = IntArray(size); val rl = IntArray(size); val gw = IntArray(size); val gl = IntArray(size); val keys = LongArray(size)
            fun ranked(into: (team: Int, prize: Int) -> Unit) {
                for (i in 0 until size) { val s = now[i]; rw[i] = s.w; rl[i] = s.l; gw[i] = s.gw; gl[i] = s.gl }
                for (i in open.indices) { val a = ia[i]; val b = ib[i]; if (x[i] > y[i]) { rw[a]++; rl[b]++ } else { rw[b]++; rl[a]++ }; gw[a] += x[i]; gl[a] += y[i]; gw[b] += y[i]; gl[b] += x[i] }
                for (i in 0 until size) keys[i] = (key(rw[i], rl[i], gw[i], gl[i]) shl 16) or last[i]
                keys.sort()
                var ids: List<Int>? = null
                for (k in 0 until n) { val p = d.prizes[k]
                    if (p.top > 0) for (r in 0 until minOf(p.top, size)) into((keys[size - 1 - r] and 255).toInt(), k)
                    else for (team in p.pick(ids ?: List(size) { now[(keys[size - 1 - it] and 255).toInt()].team }.also { ids = it })) into(at.getValue(team), k)
                }
            }
            val hits = Array(size) { IntArray(n) }
            val flips = (FLIPS / (2 * open.size)).coerceIn(200, TRIALS)
            val both = Array(open.size) { Array(2) { Array(size) { IntArray(n) } } }
            repeat(TRIALS) { trial ->
                for (i in open.indices) lines[i].draw(rng, rng.chance(lines[i].p), x, y, i)
                ranked { team, k -> hits[team][k]++ }
                if (trial < flips) for (i in open.indices) {
                    val a = x[i]; val b = y[i]; val side = if (a > b) 0 else 1
                    ranked { team, k -> both[i][side][team][k]++ }
                    lines[i].draw(rng, side == 1, x, y, i)
                    ranked { team, k -> both[i][1 - side][team][k]++ }
                    x[i] = a; y[i] = b
                }
            }
            for ((i, s) in now.withIndex()) hits[i].copyInto(hit.getValue(s.team))
            for ((i, f) in open.withIndex()) swing[f.id] = now.withIndex().associate { (j, s) -> s.team to Array(2) { side -> DoubleArray(n) { k -> both[i][side][j][k].toDouble() / flips } } }
        }

        val sorted = order(now)
        return sorted.map { s ->
            val level = sorted.filter { it.key == s.key }
            val from = sorted.indexOf(level.first()) + 1
            val fates = List(n) { k ->
                val (no, yes) = may.getValue(s.team)[k].let { it[0] to it[1] }
                if (yes && !no) Fate.IN else if (no && !yes) Fate.OUT else if (open.isEmpty()) Fate.LEVEL else Fate.OPEN
            }
            Row(s.team, s.w, s.l, s.gw, s.gl, from, from + level.size - 1, level.filter { it !== s }.map { it.team }, fates,
                DoubleArray(n) { k -> when (fates[k]) { Fate.IN -> 1.0; Fate.OUT -> 0.0; else -> if (open.isEmpty()) 0.5 else hit.getValue(s.team)[k].toDouble() / TRIALS } })
        }
    }

    /** The other undecided matches that move a team's chance of prize [k] most: the match, the chance if its first team wins, and if its second does. */
    fun matters(d: Desk, o: Outlook, team: Int, k: Int, given: Map<Int, Pair<Int, Int>>): List<Triple<Fixture, Double, Double>> =
        d.groups.flatMap { it.left }.filter { it.id !in given && it.a != team && it.b != team }.mapNotNull { f -> o.swing(f.id, team, k)?.let { Triple(f, it.first, it.second) } }
            .filter { abs(it.second - it.third) >= 0.03 }.sortedByDescending { abs(it.second - it.third) }

    /** The most likely score of an undecided match, by the ratings. */
    fun likely(w: World, f: Fixture): Pair<Int, Int> {
        val p = 1 / (1 + 10.0.pow((w.teams[f.b].elo - w.teams[f.a].elo) / 400)); val n = f.bestOf / 2 + 1
        fun ways(k: Int): Double { var x = 1.0; for (i in 1..k) x = x * (n - 1 + i) / i; return x }
        val best = (0 until n).maxByOrNull { k -> ways(k) * maxOf(p, 1 - p).pow(n) * minOf(p, 1 - p).pow(k) }!!
        return if (p >= 0.5) n to best else best to n
    }

    /** The order the real table would have: for tests. */
    internal fun real(w: World, rows: List<Standing>): List<Int> = Stages.sortStandings(w, rows).map { it.teamId }
}
