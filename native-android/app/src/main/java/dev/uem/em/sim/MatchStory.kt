package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.core.counted
import dev.uem.em.core.whose
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.model.World
import dev.uem.em.titles.Neutrals
import dev.uem.em.titles.TitleDef
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A played game told in writing (the owner, 30 Dec 2026: "it can just be a written one in a tab on the match page to know whats happening").
 *
 * A match watched live keeps its events and is told from them (ui.Commentary). Every other game keeps its box score, and this tells it from that. True to the
 * box score: who drew first blood on whom and when, the first tower and objective, the gold at the two marks, every objective, everybody's kills, deaths and
 * assists, the end; of a shooter's map every round with its buys, its winner, how and where it ended, and everybody's opening kills, clutches, plants and
 * defuses. What no box score says (the minute of the seventh kill, who opened round nine) is drawn from random numbers of the game's own, so it reads the
 * same every time and always adds up to the box score.
 */
object MatchStory {
    /** One thing told. [at]: seconds, or the round; [mark]: what stands before it ("12:41", "5–3"); [side]: the series team it is good for (-1: neither). */
    class Told(val at: Int, val mark: String, text: String, val side: Int = -1, val big: Boolean = false) {
        /** (A name that ends with a full stop also ends the sentence: "JamesPangks.") */
        val text: String = if (".." in text) TWICE.replace(text, ".") else text
    }
    private val TWICE = Regex("(?<!\\.)\\.\\.(?!\\.)")
    class Chapter(val title: String, val lines: List<Told>)

    fun clock(s: Int) = "%d:%02d".format(s.coerceAtLeast(0) / 60, s.coerceAtLeast(0) % 60)

    fun tell(w: World, t: TitleDef, f: Fixture, gi: Int, games: List<GameRecord>): List<Chapter> {
        val g = games[gi]
        val s = Teller(w, t, f, gi, games, g)
        return listOf(Chapter("Before the ${if (t.isMoba) "game" else "map"}", s.before())) +
            (if (t.isMoba) s.moba() else s.shooter()) + Chapter("After the ${if (t.isMoba) "game" else "map"}", s.after())
    }

    /** What opens and closes a game that is told from its recorded events. */
    fun frame(w: World, t: TitleDef, f: Fixture, gi: Int, games: List<GameRecord>): Pair<Chapter, Chapter> {
        val s = Teller(w, t, f, gi, games, games[gi])
        return Chapter("Before the ${if (t.isMoba) "game" else "map"}", s.before()) to Chapter("After the ${if (t.isMoba) "game" else "map"}", s.after())
    }

    /** A kill of a game told from its box score: the lines of who got it and who died (-1: not told). */
    internal class Kill(val t: Int, val side: Int, val k: Int, val v: Int, val fight: Int)

    private class Teller(val w: World, val t: TitleDef, val f: Fixture, val gi: Int, val games: List<GameRecord>, val g: GameRecord) {
        val rng = Rng.derive(w.seed, "story", f.id, gi)
        val ids = intArrayOf(f.a, f.b)
        val names = Array(2) { w.teams[ids[it]].short }
        fun line(i: Int) = g.lines[i]
        fun stat(l: Line, key: String) = t.statIndex[key]?.let { l.s.getOrElse(it) { 0.0 } } ?: 0.0
        fun who(i: Int) = w.players.getOrNull(line(i).playerId)?.handle ?: "a player"
        fun hero(i: Int) = t.charIndex[line(i).charId]?.name
        fun full(i: Int) = hero(i)?.let { "${who(i)} (${it})" } ?: who(i)
        fun side(s: Int) = g.lines.indices.filter { line(it).team == s }.sortedBy { t.lineup.indexOf(line(it).roleId).let { r -> if (r < 0) 9 else r } }
        fun score(l: Line) = "%.0f/%.0f/%.0f".format(stat(l, "k"), stat(l, "d"), stat(l, "a"))
        fun k(v: Double) = "%.1fk".format(v / 1000)

        // ---- before and after -------------------------------------------------------------------------------------------------------------------

        fun before(): List<Told> {
            val out = ArrayList<Told>()
            fun say(text: String, side: Int = -1) { out.add(Told(-1, "", text, side)) }
            val won = IntArray(2); for (x in 0 until gi) won[games[x].winner]++
            val what = if (t.isMoba) "Game ${gi + 1}" else "Map ${gi + 1}, ${t.mapName(g.mapId)}"
            say("$what. " + when {
                f.bestOf == 1 -> "One ${if (t.isMoba) "game" else "map"} decides."
                won[0] == won[1] && won[0] == f.bestOf / 2 -> "${won[0]}–${won[1]} in the series: this one decides it."
                won[0] == won[1] -> if (gi == 0) "Best of ${f.bestOf}." else "The series is level at ${won[0]}–${won[1]}."
                else -> (if (won[0] > won[1]) 0 else 1).let { up -> "${names[up]} lead the series ${won[up]}–${won[1 - up]}" + if (won[up] == f.bestOf / 2) " and can finish it here." else "." }
            } + if (t.isMoba) " ${names[g.blue]} play the ${if (t.id == "dota2") "Radiant" else "blue"} side." else " ${names[g.blue]} start on ${attackName()}.")
            for (s in intArrayOf(g.blue, 1 - g.blue)) {
                val cast = side(s).filter { hero(it) != null }
                if (cast.isNotEmpty()) say("${names[s]}: " + cast.joinToString { "${who(it)} on ${hero(it)}" } + ".", s)
            }
            for (x in g.subs) Subs.parse(x)?.let { sub ->
                val inn = w.players.getOrNull(sub.inPid)?.handle; val gone = w.players.getOrNull(sub.out)?.handle
                if (inn != null && gone != null && sub.side in 0..1) say("$inn plays for ${names[sub.side]} instead of $gone.", sub.side)
            }
            return out
        }

        fun after(): List<Told> {
            val out = ArrayList<Told>()
            fun say(text: String, side: Int = -1, big: Boolean = false) { out.add(Told(Int.MAX_VALUE, "", text, side, big)) }
            val win = g.winner; val lose = 1 - win
            if (t.isMoba) {
                val kills = IntArray(2) { s -> g.lines.filter { it.team == s }.sumOf { stat(it, "k") }.roundToInt() }
                val gold = DoubleArray(2) { s -> g.lines.filter { it.team == s }.sumOf { stat(it, "gold") } }
                say("${names[win]} win in ${clock(g.duration)}, ${kills[win]} kills to ${kills[lose]}, ${k(gold[win])} gold to ${k(gold[lose])}.", win, true)
                val mark = goldAt(true) ?: goldAt(false)
                if (mark != null && mark.second * (if (win == 0) 1 else -1) < -900) say("They were ${k(abs(mark.second).toDouble())} gold behind after ${mark.first} minutes.", win)
            } else {
                say("${names[win]} take ${t.mapName(g.mapId)} ${g.score[win]}–${g.score[lose]}.", win, true)
                val fk = IntArray(2) { s -> g.lines.filter { it.team == s }.sumOf { stat(it, "fk") }.roundToInt() }
                if (fk.sum() > 0) say("Opening kills: ${names[win]} ${fk[win]}, ${names[lose]} ${fk[lose]}.")
            }
            val best = side(win).maxByOrNull { line(it).rating }
            val worthy = side(lose).maxByOrNull { line(it).rating }
            if (best != null) say("Best player: ${full(best)} with ${score(line(best))}" + (stat(line(best), "dmg").takeIf { it > 0 }?.let { " and ${if (it >= 10000) k(it) else "%,.0f".format(it)} damage" } ?: "") + ".", win)
            if (worthy != null && best != null && line(worthy).rating > line(best).rating * .92) say("${full(worthy)} was the best of ${names[lose]}: ${score(line(worthy))}.", lose)
            val won = IntArray(2); for (x in 0..gi) won[games[x].winner]++
            if (f.bestOf > 1) say(if (gi == games.size - 1) "${names[win]} win the series ${won[win]}–${won[lose]}." else if (won[0] == won[1]) "The series is level at ${won[0]}–${won[1]}." else (if (won[0] > won[1]) 0 else 1).let { up -> "${names[up]} lead the series ${won[up]}–${won[1 - up]}." }, if (gi == games.size - 1) win else -1)
            return out
        }

        fun attackName() = if (t.id == "cs2") "the T side" else "attack"

        // ---- a MOBA game -----------------------------------------------------------------------------------------------------------------------

        /** The gold difference (first team minus second) at a mark, with its minute; null when the game ended before it or has no early numbers. */
        fun goldAt(late: Boolean): Pair<Int, Int>? {
            if (!Early.has(g)) return null
            val e = g.early; var d = 0
            for (i in g.lines.indices) { val v = e[Early.HEAD + Early.PER * i + if (late) 3 else 0]; if (v < 0) return null; d += if (line(i).team == 0) v else -v }
            return e[if (late) Early.H_MB else Early.H_MA] / 60 to d
        }

        private class Take(val t: Int, val side: Int, val name: String, val major: Boolean, val soul: Boolean)

        /** Every neutral objective of the box score with a time it can have fallen at: after it appears, one after the other, the first one when the box score says. */
        private fun takes(): List<Take> {
            val cfg = t.moba ?: return emptyList()
            val kinds = Neutrals.of(w, t.id)
            class Raw(val code: Int, val side: Int, val id: String, val name: String, val major: Boolean, val spawn: Double, val again: Double, val gone: Double)
            val raw = g.objs.toList().mapNotNull { x ->
                val code = x shr 1
                if (code >= 1000) kinds.getOrNull(code - 1001)?.let { Raw(code, x and 1, "soul", it.soulName.ifBlank { "the soul" }, true, 0.0, 0.0, 0.0) }
                else {
                    val kind = if (code < 500) kinds.getOrNull(code - 1) ?: return@mapNotNull null else null
                    val o = (if (kind != null) cfg.objectives.firstOrNull { it.id == kind.objId } else cfg.objectives.getOrNull(code - 500)) ?: return@mapNotNull null
                    Raw(code, x and 1, o.id, (kind?.name ?: o.name).removeSuffix(" (Aegis)"), o.major || o.id in BIG, o.spawn * 60, o.respawn * 60, o.until?.let { it * 60 } ?: 1e9)
                }
            }.toMutableList()
            // The quick model writes one team's objectives after the other's: they are shuffled together, each team's own order kept.
            val switches = raw.zipWithNext().count { (a, b) -> a.side != b.side }
            if (switches <= 1 && raw.size > 2) {
                val q = Array(2) { s -> ArrayDeque(raw.filter { it.side == s }) }
                raw.clear()
                while (q[0].isNotEmpty() || q[1].isNotEmpty()) { val s = if (rng.chance(q[0].size.toDouble() / (q[0].size + q[1].size))) 0 else 1; raw.add(q[s].removeFirst()) }
            }
            val first = if (Early.has(g) && g.early[Early.H_FO] >= 0) raw.indexOfFirst { it.code == g.early[Early.H_FOC] && it.side == g.early[Early.H_FO] } else -1
            if (first > 0) raw.add(0, raw.removeAt(first))
            val end = g.duration - 40.0
            val out = ArrayList<Take>()
            for ((_, list) in raw.withIndex().filter { it.value.id != "soul" }.groupBy { it.value.id }) {
                // Early enough for all of them to fit in before the end, or before it leaves the map.
                var from = list[0].value.spawn
                val end = minOf(end, maxOf(from + 20, list[0].value.gone - 20))
                for ((n, x) in list.withIndex()) {
                    val left = list.size - n - 1
                    val latest = maxOf(from, end - left * list[0].value.again)
                    val wait = minOf(latest - from, if (n == 0) 40 + 160 * rng.next() * rng.next() else 15 + 120 * rng.next())
                    val at = if (x.index == 0 && first >= 0) g.early[Early.H_FOT].toDouble() else (from + maxOf(0.0, wait)).coerceAtMost(maxOf(end, from))
                    out.add(Take(minOf(at, end).toInt().coerceAtLeast(20), x.value.side, x.value.name, x.value.major, false))
                    from = minOf(at, end) + x.value.again.coerceAtLeast(20.0)
                }
            }
            // A soul comes with the drake that completes it: the last one of that team.
            for (x in raw) if (x.id == "soul") {
                val by = out.filter { it.side == x.side && ("rake" in it.name || "rag" in it.name) }.sortedBy { it.t }
                val at = (by.getOrNull(3) ?: by.lastOrNull())?.t ?: (g.duration * 3 / 4)
                out.add(Take(at + 2, x.side, x.name, true, true))
            }
            return out.sortedBy { it.t }
        }

        /** The kills of the box score as fights and single kills over the game: everybody has as many as in the box score, and the first is the first blood it names. */
        fun kills(): List<Kill> {
            val n = g.lines.size
            val ks = IntArray(n) { stat(line(it), "k").roundToInt() }
            val ds = IntArray(n) { stat(line(it), "d").roundToInt() }
            val left = IntArray(2); for (i in 0 until n) left[line(i).team] += ks[i]
            if (left.sum() == 0) return emptyList()
            val dur = g.duration
            val out = ArrayList<Kill>()
            val deadUntil = IntArray(n) { -1 }
            var fight = 0
            fun away(at: Int) = 8 + (at / 60.0 * (if (t.id == "lol" || t.id == "dota2") 1.5 else 2.0)).toInt()
            fun add(at: Int, s: Int, killer: Int = -1, victim: Int = -1) {
                val k = if (killer >= 0) killer else choose(side(s).filter { ks[it] > 0 }, { deadUntil[it] < at }) { ks[it].toDouble() } ?: return
                val fallen = out.takeLastWhile { it.fight == fight }.mapTo(HashSet()) { it.v }
                val v = if (victim >= 0) victim else choose(side(1 - s).filter { ds[it] > 0 }, { deadUntil[it] < at && it !in fallen }) { ds[it].toDouble() } ?: -1
                ks[k]--; left[s]--
                if (v >= 0) { ds[v]--; deadUntil[v] = at + away(at) }
                out.add(Kill(at, s, k, v, fight))
            }
            val e = g.early
            var from = 45
            if (Early.has(g) && e[Early.H_FB] in 0..1) {
                val k = e[Early.H_FBK]; val v = e[Early.H_FBV]
                from = e[Early.H_FBT].coerceIn(10, maxOf(10, dur - 60))
                add(from, e[Early.H_FB], k.takeIf { it in 0 until n && ks[it] > 0 && line(it).team == e[Early.H_FB] } ?: -1, v.takeIf { it in 0 until n && ds[it] > 0 && line(it).team != e[Early.H_FB] } ?: -1)
                fight++
            }
            // The last fight belongs to the winners: it ends the game.
            val win = g.winner
            val lastW = if (left[win] >= 2) minOf(left[win], rng.int(2, 4)) else left[win]
            val lastL = if (left[1 - win] > 2) minOf(left[1 - win], rng.int(0, 2)) else 0
            left[win] -= lastW; left[1 - win] -= lastL
            val lead = goldAt(false)?.second ?: 0
            val sizes = ArrayList<Int>(); var rest = left.sum()
            while (rest > 0) { val z = minOf(rest, rng.weighted(listOf(1, 2, 3, 4, 5)) { doubleArrayOf(0.0, .5, .22, .14, .09, .05)[it] }); sizes.add(z); rest -= z }
            val mark = (goldAt(false)?.first ?: 8) * 60
            val span = maxOf(from + 20.0, dur - 95.0)
            // (Three kills in four fall in the second half of a game, see Early.latestBlood; the difference stays the same between the marks.)
            val times = DoubleArray(sizes.size) { sqrt(from.toDouble() * from + rng.next() * (span * span - from.toDouble() * from)) }.also { it.sort() }
            val saved = intArrayOf(if (win == 0) lastW else lastL, if (win == 0) lastL else lastW)
            for ((i, z) in sizes.withIndex()) {
                val at = maxOf(times[i].toInt(), (out.lastOrNull()?.t ?: 0) + 12)
                val free = IntArray(2) { left[it] }
                fun weight(s: Int): Double {
                    val late = at.toDouble() / dur
                    return free[s] * (if (s == win) .8 + .7 * late else 1.2 - .4 * late) * (if (at < mark && lead != 0) (if ((lead > 0) == (s == 0)) 1.5 else .7) else 1.0)
                }
                val better = if (weight(0) + weight(1) <= 0) win else if (rng.chance(weight(0) / (weight(0) + weight(1)))) 0 else 1
                var tick = at; val count = IntArray(2)
                repeat(z) {
                    var s = if (rng.chance(.76)) better else 1 - better
                    if (left[s] <= 0 || count[s] >= 5) s = 1 - s
                    if (left[s] <= 0) return@repeat
                    count[s]++; add(minOf(tick, dur - 60), s); tick += rng.int(2, 6)
                }
                fight++
            }
            left[0] += saved[0]; left[1] += saved[1]
            var tick = maxOf(dur - rng.int(45, 70), (out.lastOrNull()?.t ?: 0) + 8)
            val order = (List(lastW) { win } + List(lastL) { 1 - win }).toMutableList().also { rng.shuffle(it) }
            for (s in order) { if (left[s] > 0) add(minOf(tick, dur - 8), s); tick += rng.int(2, 6) }
            // Kills no fight had room for.
            fight++
            for (s in 0..1) while (left[s] > 0 && side(s).any { ks[it] > 0 }) { add((from + rng.next() * (dur - from - 60)).toInt().coerceAtLeast(from + 5), s); fight++ }
            // Deaths nobody was credited with: a tower or the jungle.
            for (i in 0 until n) repeat(ds[i].coerceAtLeast(0)) { out.add(Kill((from + rng.next() * (dur - from - 40)).toInt().coerceAtLeast(from + 5), -1, -1, i, fight++)) }
            return out.sortedBy { it.t }
        }

        private fun choose(all: List<Int>, best: (Int) -> Boolean, weight: (Int) -> Double): Int? {
            if (all.isEmpty()) return null
            return rng.weighted(all.filter(best).ifEmpty { all }, weight)
        }

        fun moba(): List<Chapter> {
            val out = ArrayList<Told>()
            fun say(at: Int, text: String, side: Int = -1, big: Boolean = false) { out.add(Told(at, clock(at), text, side, big)) }
            fun pick(vararg s: String) = rng.pick(s.asList())
            val kills = kills(); val takes = takes(); val dur = g.duration
            val run = IntArray(g.lines.size)
            for ((_, all) in kills.groupBy { it.fight }) {
                val a = all.filter { it.side >= 0 }
                for (x in all) if (x.side < 0) { run[x.v] = 0; say(x.t, "${full(x.v)} dies to ${pick("a tower", "the tower", "a tower's fire")}: nobody gets the kill.", 1 - line(x.v).team) }
                if (a.isEmpty()) continue
                val by = IntArray(2); for (x in a) by[x.side]++
                val last = a.last().t; val first = a.first()
                val streaks = ArrayList<String>(); var big = false
                for (x in a) {
                    if (x.v >= 0) { if (run[x.v] >= 4) streaks.add("${whose(who(x.v))} run of ${run[x.v]} kills is over."); run[x.v] = 0 }
                    run[x.k]++
                    if (run[x.k] == 5 || run[x.k] == 8) { streaks.add("${who(x.k)} has ${run[x.k]} in a row without dying."); big = big || run[x.k] == 8 }
                }
                val more = if (streaks.isEmpty()) "" else " " + streaks.joinToString(" ")
                if (first === kills.firstOrNull { it.side >= 0 }) {
                    say(first.t, "First blood! ${full(first.k)} ${pick("gets", "takes down", "catches")} ${if (first.v >= 0) full(first.v) else "the first kill"} for ${names[first.side]}.", first.side, true)
                    continue
                }
                val helper = { x: Kill -> side(x.side).filter { it != x.k && stat(line(it), "a") >= 3 }.takeIf { it.isNotEmpty() && rng.chance(.35) }?.let { c -> who(rng.weighted(c) { stat(line(it), "a") }) } }
                val end = dur - last < 75
                if (a.size == 1) {
                    val h = helper(first)
                    val v = if (first.v >= 0) full(first.v) else "an enemy"
                    say(first.t, (if (h != null) pick("${full(first.k)} and $h ${pick("bring down", "collapse on", "catch")} $v.", "$h sets it up, ${full(first.k)} finishes $v.")
                        else pick("${full(first.k)} takes down $v.", "${full(first.k)} ${pick("finds", "catches", "picks off")} $v.", "$v falls to ${full(first.k)}.")) + more, first.side, big)
                } else {
                    val won = if (by[0] == by[1]) -1 else if (by[0] > by[1]) 0 else 1
                    val top = a.groupBy { it.k }.maxByOrNull { it.value.size }!!
                    val star = if (top.value.size >= 2) " ${who(top.key)} gets ${listOf("", "", "two", "three", "four", "five").getOrElse(top.value.size) { "${top.value.size}" }}." else ""
                    val near = takes.firstOrNull { !it.soul && it.t in last - 40..last + 60 }
                    val where = near?.let { " around ${the(it.name)}" } ?: ""
                    say(first.t, when {
                        won < 0 -> pick("An even trade$where, ${by[0]} for ${by[1]}.", "They trade ${by[0]} for ${by[1]}$where.")
                        end && won == g.winner -> pick("The last fight: ${names[won]} win it ${by[won]} for ${by[1 - won]}.", "${names[won]} win the deciding fight ${by[won]} for ${by[1 - won]}.")
                        by[1 - won] == 0 && by[won] >= 4 -> "${names[won]} win a fight$where ${by[won]} for nothing!"
                        a.size >= 4 -> pick("Big fight$where: ${names[won]} win it ${by[won]} for ${by[1 - won]}.", "${names[won]} come out ahead$where, ${by[won]} for ${by[1 - won]}.")
                        by[1 - won] == 0 -> pick("${names[won]} catch two$where and lose nobody.", "${names[won]} get two for free$where.").replace("two", listOf("", "one", "two", "three").getOrElse(by[won]) { "${by[won]}" })
                        else -> pick("${names[won]} win the exchange$where ${by[won]} for ${by[1 - won]}.", "A scrap$where goes to ${names[won]}, ${by[won]} for ${by[1 - won]}.")
                    } + star + more, won, big || a.size >= 5 || top.value.size >= 4)
                }
            }
            // Objectives, with the fight that opened them.
            val count = HashMap<String, Int>()
            for (x in takes) {
                val fight = kills.filter { it.side >= 0 && it.t in x.t - 70..x.t }.groupBy { it.fight }.values.lastOrNull { it.size >= 2 }
                val open = fight != null && fight.count { it.side == x.side } > fight.count { it.side != x.side }
                val stolen = fight != null && !open && fight.count { it.side == x.side } < fight.count { it.side != x.side }
                val nth = count.merge(x.name + x.side, 1, Int::plus)!!
                say(x.t, when {
                    x.soul -> "${names[x.side]} have ${the(x.name)}!"
                    open && x.major -> "The way is free, and ${names[x.side]} take ${the(x.name)}."
                    open -> pick("${names[x.side]} add ${the(x.name)}.", "${names[x.side]} turn it into ${the(x.name)}.")
                    stolen -> "${names[x.side]} still get ${the(x.name)}."
                    nth > 1 -> pick("${names[x.side]} take ${the(x.name)} again.", "${numeral(nth)} ${bare(x.name)} for ${names[x.side]}.")
                    else -> pick("${names[x.side]} take ${the(x.name)}.", "${names[x.side]} secure ${the(x.name)}.")
                }, x.side, x.major)
            }
            // Towers: the first when the box score says, the others with the kills that made room for them.
            val towers = IntArray(2) { s -> g.lines.filter { it.team == s }.sumOf { stat(it, "towers") }.roundToInt() }
            val e = g.early
            var from = dur * 2 / 5
            if (Early.has(g) && e[Early.H_FT] in 0..1) { from = e[Early.H_FTT]; say(from, "${names[e[Early.H_FT]]} destroy the first tower.", e[Early.H_FT]) }
            for (s in 0..1) {
                val total = towers[s] - (if (s == g.winner) 1 else 0)
                val marks = listOf(total / 3, total * 2 / 3).filter { it >= 3 }.distinct()
                for ((j, m) in marks.withIndex()) {
                    val at = from + (dur - 90 - from) * (j + 1) / (marks.size + 1) + rng.int(-30, 30)
                    if (at in from + 30..dur - 60) say(at, pick("${names[s]} take their ${dev.uem.em.core.ordinal(m)} structure.", "${names[s]} have $m structures by now."), s)
                }
            }
            if (dur > 600 || t.id != "lol") say(dur - rng.int(18, 40), pick("${names[g.winner]} are in the base.", "${names[g.winner]} break the base open."), g.winner)
            // The gold at the two marks, and the lane that is furthest ahead.
            for (late in booleanArrayOf(false, true)) goldAt(late)?.let { (min, d) ->
                val up = if (d >= 0) 0 else 1
                val lanes = g.lines.indices.filter { line(it).team == 0 }.mapNotNull { i ->
                    val o = Early.opponent(g.lines, i); if (o < 0) return@mapNotNull null
                    val at = Early.HEAD + if (late) 3 else 0
                    Triple(i, o, e[at + Early.PER * i] - e[at + Early.PER * o])
                }
                val wide = lanes.maxByOrNull { abs(it.third) }
                val lane = wide?.takeIf { abs(it.third) >= 350 }?.let { (a, b, x) -> val (p, q) = if (x > 0) a to b else b to a; " Furthest ahead of the direct opponent: ${who(p)}, ${"%,d".format(abs(x))} gold more than ${who(q)}." } ?: ""
                say(min * 60, (if (abs(d) < 500) "$min minutes played, and the gold is level." else "$min minutes played: ${names[up]} lead by ${k(abs(d).toDouble())} gold.") + lane, if (abs(d) < 500) -1 else up)
            }
            say(dur, pick("${names[g.winner]} destroy ${the(t.moba!!.structures.coreName)}. It is over!", "${the(t.moba.structures.coreName).replaceFirstChar { it.uppercase() }} falls. ${names[g.winner]} win!"), g.winner, true)
            val told = out.sortedBy { it.at }
            val (a, b) = if (t.id == "lol" || t.id == "dota2") 15 * 60 to 27 * 60 else 6 * 60 to 12 * 60
            return listOf("Early game" to told.filter { it.at <= a }, "Middle game" to told.filter { it.at in a + 1..b }, "Late game" to told.filter { it.at > b }).filter { it.second.isNotEmpty() }.map { Chapter(it.first, it.second) }
        }

        private fun bare(name: String) = name.removePrefix("the ").removePrefix("The ")
        /** "the Infernal Drake", "Baron Nashor", "Roshan". */
        private fun the(name: String) = if (name.startsWith("the ", true)) name.replaceFirstChar { it.lowercase() } else if (name.substringBefore(' ') in PROPER) name else "the $name"
        private fun numeral(n: Int) = listOf("", "One", "Two", "Three", "Four", "Five", "Six").getOrElse(n) { "$n" }.let { if (n == 2) "The second" else if (n == 3) "The third" else if (n == 4) "The fourth" else "Another" }

        // ---- a shooter's map -------------------------------------------------------------------------------------------------------------------

        /** What a round of the box score had besides its winner: indexes of lines, -1 for nobody. */
        inner class Round(val n: Int, val r: ShooterEconomy.EconLog.Round) { var fk = -1; var fd = -1; var clutch = -1; var multi = -1; var plant = -1; var defuse = -1 }

        /** Everybody's opening kills, clutches, plants and defuses given to rounds that can have had them; the numbers add up to the box score. */
        fun rounds(log: ShooterEconomy.EconLog): List<Round> {
            val all = log.rounds.mapIndexed { i, r -> Round(i, r) }
            fun bag(s: Int, key: String): MutableList<Int> = side(s).flatMap { i -> List(stat(line(i), key).roundToInt()) { i } }.toMutableList().also { rng.shuffle(it) }
            fun draw(from: List<Round>, n: Int, weight: (Round) -> Double): List<Round> {
                val pool = from.toMutableList(); val got = ArrayList<Round>()
                repeat(minOf(n, pool.size)) { val x = rng.weighted(pool, weight); pool.remove(x); got.add(x) }
                return got
            }
            // Opening kills: the side that opens a round wins it in about seven of ten.
            val open0 = bag(0, "fk"); val open1 = bag(1, "fk"); val lost0 = bag(0, "fd"); val lost1 = bag(1, "fd")
            val zero = draw(all, open0.size) { if (it.r.winner == 0) 7.0 else 3.0 }
            for (x in zero) { x.fk = open0.removeLastOrNull() ?: -1; x.fd = lost1.removeLastOrNull() ?: -1 }
            for (x in draw(all - zero.toSet(), open1.size) { if (it.r.winner == 1) 7.0 else 3.0 }) { x.fk = open1.removeLastOrNull() ?: -1; x.fd = lost0.removeLastOrNull() ?: -1 }
            /** Everybody in [who] gets one of the rounds in [from]: not one they were the first to fall in, while there is another. */
            fun give(who: List<Int>, from: List<Round>, free: (Round) -> Boolean, weight: (Round) -> Double, set: (Round, Int) -> Unit) {
                for (i in who) { val open = from.filter(free); if (open.isEmpty()) return; set(rng.weighted(open.filter { it.fd != i }.ifEmpty { open }, weight), i) }
            }
            for (s in 0..1) {
                give(bag(s, "clutch"), all.filter { it.r.winner == s }, { it.clutch < 0 }, { if (it.fk >= 0 && line(it.fk).team == s) 1.0 else 2.0 }) { x, i -> x.clutch = i }
                give(bag(s, "mk"), all, { it.multi < 0 }, { if (it.r.winner == s) 6.0 else 1.0 }) { x, i -> x.multi = i }
                // A spike that went off or was defused was planted; the other plants are in rounds that ended before either.
                val plants = bag(s, "plant"); val attack = all.filter { it.r.attack == s }
                for (x in attack) if (x.r.how == 1 || x.r.how == 2) { val i = plants.firstOrNull { it != x.fd } ?: plants.firstOrNull() ?: break; plants.remove(i); x.plant = i }
                give(plants, attack.filter { it.r.how != 1 && it.r.how != 2 }, { it.plant < 0 }, { if (it.r.winner == s) 3.0 else 1.0 }) { x, i -> x.plant = i }
                val defuses = bag(s, "defuse")
                for (x in all) if (x.r.attack != s && x.r.how == 2) { val i = defuses.firstOrNull { it != x.fd } ?: defuses.firstOrNull() ?: break; defuses.remove(i); x.defuse = i }
            }
            // (The last one left alive defuses alone.)
            for (x in all) if (x.clutch >= 0 && x.defuse >= 0 && x.defuse != x.clutch) all.firstOrNull { it !== x && it.defuse == x.clutch && it.clutch < 0 && it.fd != x.defuse }?.let { val d = it.defuse; it.defuse = x.defuse; x.defuse = d }
            return all
        }

        fun shooter(): List<Chapter> {
            val log = ShooterEconomy.EconLog.parse(g.econ) ?: return emptyList()
            val cfg = t.tactical ?: return emptyList()
            val spike = cfg.objectiveName.lowercase().ifBlank { "bomb" }
            val sites = dev.uem.em.ui.Maps.shooter(g.mapId)?.sites
            val weapons = Weapons.of(t.id)
            val at = IntArray(2)
            var row = 0; var rowSide = -1
            val out = ArrayList<Pair<String, Told>>()
            val index = Array(2) { s -> g.lines.indices.filter { line(it).team == s } }
            for (x in rounds(log)) {
                val r = x.r; val win = r.winner.coerceIn(0, 1); val lose = 1 - win; val atk = r.attack.coerceIn(0, 1)
                at[win]++
                if (rowSide == win) row++ else { row = 1; rowSide = win }
                val over = x.n >= (cfg.roundsToWin - 1) * 2
                val buys = arrayOf(ShooterEconomy.Bank.BUYS.getOrElse(r.buyA) { "" }, ShooterEconomy.Bank.BUYS.getOrElse(r.buyB) { "" })
                val parts = ArrayList<String>(); var big = false
                when {
                    x.n == 0 -> parts.add("Pistol round.")
                    x.n == cfg.half && !over -> parts.add("The sides change: ${names[atk]} attack now. Second pistol round.")
                    buys[win] == "eco" && buys[lose] == "full" -> { parts.add("${names[win]} have no money for rifles and win it anyway!"); big = true }
                    buys[win] == "force" && buys[lose] == "full" -> parts.add("${names[win]} force with what they have, and it works.")
                    buys[lose] == "eco" && buys[win] == "full" -> parts.add(rng.pick(listOf("${names[lose]} save.", "${names[lose]} are on an eco.")))
                    buys[lose] == "force" && buys[win] == "full" -> parts.add("${names[lose]} force.")
                    buys[0] == "eco" && buys[1] == "eco" -> parts.add("Neither team has money.")
                }
                val opened = if (x.fk >= 0) line(x.fk).team else -1
                if (x.fk >= 0) {
                    val gun = index[opened].indexOf(x.fk).let { k -> r.players[opened].getOrNull(k)?.weapon }?.let { weapons.getOrNull(it)?.name }
                    val with = if (gun == "Operator" || gun == "AWP") " with the $gun" else ""
                    val v = x.fd.takeIf { it >= 0 }?.let { who(it) }
                    parts.add(if (v == null) "${who(x.fk)} gets the first kill$with." else rng.pick(listOf("${who(x.fk)} opens on $v$with.", "${who(x.fk)} gets $v first$with.", "First kill for ${who(x.fk)}$with, $v is down.")))
                }
                if (x.multi >= 0 && x.multi != x.clutch) parts.add(if (line(x.multi).team == win) rng.pick(listOf("${who(x.multi)} takes at least three.", "Three or more for ${who(x.multi)}.")) else "At least three kills for ${who(x.multi)} are not enough.")
                val site = sites?.getOrNull(r.site)?.id
                val on = if (site != null) " on $site" else ""
                val planter = x.plant.takeIf { it >= 0 }?.let { who(it) }
                val alone = if (x.clutch >= 0) { big = true; "Clutch! ${who(x.clutch)} is the last one left" } else null
                when (r.how) {
                    1 -> parts.add((if (planter != null) "$planter plants$on" else "The $spike is planted$on") + (if (alone != null) ". $alone, and the $spike goes off." else " and the $spike goes off."))
                    2 -> parts.add((if (planter != null) "$planter plants$on" else "The $spike is planted$on") + when {
                        alone != null && (x.defuse == x.clutch || x.defuse < 0) -> ". $alone and defuses."
                        alone != null -> ". $alone and wins the round, ${who(x.defuse)} defused."
                        x.defuse >= 0 -> ", ${who(x.defuse)} defuses."
                        else -> ", ${names[win]} defuse."
                    })
                    3 -> parts.add(if (alone != null) "$alone, and time runs out on ${names[atk]}." else "Time runs out on ${names[atk]}.")
                    else -> parts.add((if (planter != null) "$planter plants$on. " else "") + if (alone != null) "$alone and wins the round." else rng.pick(listOf("${names[win]} win the round$on.", "${names[win]} clean up.", "${names[win]} take it.")))
                }
                if (row >= 4 && row % 2 == 0) parts.add("${listOf("Four", "", "Six", "", "Eight", "", "Ten").getOrElse(row - 4) { "$row" }} in a row for ${names[win]}.")
                if (!over && at[win] == cfg.roundsToWin - 1 && at[lose] < cfg.roundsToWin - 1) parts.add("${if (gameWins(win) + 1 > f.bestOf / 2) "Match point" else "Map point"} for ${names[win]}.")
                if (!over && at[0] == cfg.roundsToWin - 1 && at[1] == cfg.roundsToWin - 1) { parts.add("Overtime!"); big = true }
                if (x.n == cfg.half - 1) parts.add("${maxOf(at[0], at[1])}–${minOf(at[0], at[1])} at half-time${if (at[0] == at[1]) "" else " for ${names[if (at[0] > at[1]) 0 else 1]}"}.")
                val done = x.n == log.rounds.size - 1
                val head = if (over) "Overtime" else if (x.n < cfg.half) "First half" else "Second half"
                out.add(head to Told(x.n + 1, "${at[0]}–${at[1]}", parts.joinToString(" ").let { if (done) "$it That is the map." else it }, win, big || done))
            }
            return out.groupBy { it.first }.map { (h, l) -> Chapter("$h · ${attackers(h, log, cfg.half)}", l.map { it.second }) }
        }

        private fun attackers(head: String, log: ShooterEconomy.EconLog, half: Int): String = when (head) {
            "First half" -> "${names[log.rounds[0].attack.coerceIn(0, 1)]} on ${attackName()}"
            "Second half" -> "${names[log.rounds.getOrNull(half)?.attack?.coerceIn(0, 1) ?: 0]} on ${attackName()}"
            else -> counted(log.rounds.size - 2 * half.coerceAtMost(log.rounds.size / 2), "extra round")
        }

        private fun gameWins(s: Int): Int = (0 until gi).count { games[it].winner == s }
    }

    private val BIG = setOf("baron", "lord", "roshan", "elder", "overlord", "tempest", "shadowtyrant")
    private val PROPER = setOf("Baron", "Roshan")

    /** What a shooter's rounds are told with (the lines of the opening kill, its victim, the clutch, the three kills, the plant and the defuse), for tests. */
    internal fun rounds(w: World, t: TitleDef, f: Fixture, gi: Int, games: List<GameRecord>): List<IntArray> {
        val log = ShooterEconomy.EconLog.parse(games[gi].econ) ?: return emptyList()
        return Teller(w, t, f, gi, games, games[gi]).rounds(log).map { intArrayOf(it.fk, it.fd, it.clutch, it.multi, it.plant, it.defuse) }
    }

    /** The kills a game's story tells, for tests. */
    internal fun kills(w: World, t: TitleDef, f: Fixture, gi: Int, games: List<GameRecord>): List<Kill> = Teller(w, t, f, gi, games, games[gi]).kills()
}
