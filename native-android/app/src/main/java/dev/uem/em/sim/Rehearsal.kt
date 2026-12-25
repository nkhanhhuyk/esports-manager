package dev.uem.em.sim

import dev.uem.em.comp.Fearless
import dev.uem.em.core.Rng
import dev.uem.em.core.logistic
import dev.uem.em.mgmt.FearlessPlan
import dev.uem.em.mgmt.Prep
import dev.uem.em.mgmt.Scrims
import dev.uem.em.model.Fixture
import dev.uem.em.model.PrepPlan
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import dev.uem.em.titles.TitleDef
import kotlin.math.pow

/**
 * Practice for a series that changes nothing (the owner's list of 25 Dec 2026): a mock draft ([Room]), the map veto ([veto]) and
 * the pool of a Fearless series ([path]). Everything runs on a series that exists only here, with the teams' real players, habits,
 * style and patch and the rules of a real event, but with a number no match of the career has. So a rehearsal shows what such an
 * opponent usually does, never what the real match will bring.
 */
object Rehearsal {
    private const val NUMBER = -3_000_000

    /** Two teams under an event's rules. */
    data class Match(val compId: Int, val a: Int, val b: Int, val bestOf: Int, val stage: Int = 0)

    /** A team's series to come against known opponents, the nearest first. */
    private fun ahead(w: World, teamId: Int): Sequence<Fixture> = (w.day..w.day + 200).asSequence().flatMap { w.schedule[it].orEmpty().asSequence() }.map { w.fixtures[it] }
        .filter { !it.done && it.a >= 0 && it.b >= 0 && (it.a == teamId || it.b == teamId) }

    /** The clubs a team meets next, the nearest first. */
    fun opponents(w: World, teamId: Int, n: Int = 5): List<Int> = ahead(w, teamId).map { if (it.a == teamId) it.b else it.a }.distinct().take(n).toList()

    /** A series between a team and an opponent: the next one of the calendar when there is one, else one under the rules of the team's latest event. */
    fun match(w: World, teamId: Int, opponent: Int): Match? {
        ahead(w, teamId).firstOrNull { it.a == opponent || it.b == opponent }?.let { return Match(it.compId, it.a, it.b, it.bestOf, it.stageIdx) }
        val team = w.teams[teamId]
        val c = w.comps.lastOrNull { teamId in it.teamIds } ?: w.comps.firstOrNull { !it.done && it.leagueId >= 0 && it.leagueId == team.leagueId } ?: w.comps.lastOrNull { it.titleId == team.titleId } ?: return null
        return Match(c.id, teamId, opponent, 3)
    }

    /** The team's plan for this very match as it would count if it were locked today; null: none made yet. */
    fun plan(w: World, m: Match, me: Int): PrepPlan? {
        val team = w.teams[if (me == 0) m.a else m.b]
        val f = ahead(w, team.id).firstOrNull { it.compId == m.compId && it.a == m.a && it.b == m.b } ?: return null
        val p = Prep.planFor(w, f.id, team.id) ?: return null
        return if (p.locked) p else PrepPlan(p.fixtureId, p.teamId, p.emphasis, p.style, p.map, "practice", true, w.day, Prep.expectedEffect(w, team, p.emphasis), "", p.starters, p.board, p.change, p.calls)
    }

    fun series(w: World, m: Match, k: Int = 0, plans: Array<PrepPlan?> = arrayOfNulls(2)): LiveSeries {
        val f = Fixture(NUMBER - k, m.compId, m.stage, w.teams[m.a].titleId, w.day, m.a, m.b, m.bestOf)
        fun lineup(side: Int): List<Int> {
            val team = w.teams[if (side == 0) m.a else m.b]
            fun whole(l: List<Int>) = l.size == Catalogue.get(team.titleId).teamSize && l.all { it >= 0 && !w.players[it].retired }
            return plans[side]?.starters?.takeIf(::whole) ?: team.lineup.takeIf(::whole)?.toList() ?: Lineups.auto(w, team).toList()
        }
        return LiveSeries(w, f, arrayOf(lineup(0), lineup(1)), plans)
    }

    // ------------------------------------------------------------------ the chance of a game

    /**
     * How likely [side] is to win a game with these drafts: the teams' strength with these picks and what the two compositions do to
     * each other, as the quick engine weighs them ([QuickSim.moba]), without anybody's form on the day.
     */
    fun odds(s: LiveSeries, d: Draft.Result, side: Int, mapId: String = s.t.maps[0].id): Double {
        val (diff, _) = gap(s, d, mapId)
        val p = logistic(diff / 5.46)
        return if (side == 0) p else 1 - p
    }

    /** The first team's lead over the second in the engines' own measure. */
    private fun gap(s: LiveSeries, d: Draft.Result, mapId: String): Pair<Double, Double> {
        val t = s.t
        val evals = Array(2) { si ->
            val mine = s.lineups[si].filter { it >= 0 }.mapNotNull { pid -> d.assign[si][pid]?.let { t.charIndex[it] } }
            Draft.evaluate(t, s.patch, mine, d.picks[1 - si].mapNotNull { t.charIndex[it] }, s.players[si], s.styleOf(si))
        }
        val ctx = Array(2) { si -> TeamContexts.build(s.w, s.teams[si], s.lineups[si], si, d.assign[si], mapId, s.pressure, null, 1.0 + dev.uem.em.mgmt.Study.bonus(s.teams[si], d.picks[si], s.styleOf(si), s.gi == 0), s.calls[si]) }
        val strength = ctx[0].overall - ctx[1].overall; val comp = evals[0].total - evals[1].total
        return (if (t.isMoba) (strength + comp * 8) * QuickSim.slope(t.id) else strength + comp * 6) to comp
    }

    // ------------------------------------------------------------------ a mock draft

    /** One ban or pick of a mock draft, with your chance of winning after it; for yours ([own]) also what your analyst would have done ("" the same). */
    class Step(val side: Int, val ban: Boolean, val id: String, val player: Int, val chance: Double, val other: String = "", val otherChance: Double = 0.0, val why: String = "", val own: Boolean = false) {
        val code: String get() = if (ban) "b|$side|$id" else "p|$side|$id|$player"
    }

    /** The picks and bans of a finished practice game: under a Fearless rule the next one locks them. */
    class Finished(val picks: Array<List<String>>, val bans: List<String>)

    /**
     * A mock draft against the opponent's habits, or against your analyst in the opponent's seat ([analyst]: your staff's reading of
     * the patch, none of the opponent's ban habits). [first] picks first; [seed] makes every practice another one.
     */
    class Room(val w: World, val match: Match, val me: Int, val analyst: Boolean, val first: Int, val seed: Int, val before: List<Finished> = emptyList(), plan: PrepPlan? = null) {
        val s = series(w, match, plans = Array(2) { if (it == me) plan else null })
        val t: TitleDef = s.t
        val blind = s.fearlessMode == Fearless.BLIND
        val locked: Array<Set<String>> = Fearless.locks(s.fearlessMode, before.flatMap { it.picks[0] }.toSet(), before.flatMap { it.picks[1] }.toSet(), before.flatMap { it.bans }.toSet())

        /** The draft as it stands after [steps]; [salt]: another way it could go on from there. */
        fun session(steps: List<String>, salt: Int = 0): DraftSession {
            val know = DoubleArray(2) { i ->
                if (analyst && i != me) Draft.knowledge(w, s.teams[me]) else (Draft.knowledge(w, s.teams[i]) + Prep.knowledgeBonus(s.prep[i])).coerceIn(0.0, 1.0)
            }
            val d = DraftSession(t, s.patch, s.players, arrayOf(s.styleOf(0), s.styleOf(1)), first, locked, Rng.derive(w.seed, "practice", seed, salt), know,
                IntArray(2) { i -> if (analyst && i != me) -1 else Draft.banTendency(w, s.teams[i]) },
                Array(2) { i -> Prep.comfort(s.prep[i], s.players[i], Scrims.bonus(w, s.teams[i])) }, RoleMeta.bot(w, t.id),
                if (analyst) SeriesIntel.NONE else s.intel(), RoleMeta.drafting(w, t.id), s.t.maps[0].id, null, s.calls, blind)
            for (x in steps) { val p = x.split('|'); if (p[0] == "b") d.ban(p[2]) else d.pick(p[2], d.lineups[p[1].toInt()].indexOfFirst { it.id == p[3].toInt() }) }
            return d
        }

        /** Your chance with the draft as it stands: the mean over a few ways both sides would finish it. */
        fun chance(steps: List<String>): Double {
            var sum = 0.0; var n = 0
            for (k in 1..RUNS) {
                val d = session(steps, k); val whole = d.done
                if (!whole) d.runAll()
                sum += odds(s, d.result(), me); n++
                if (whole) break
            }
            return sum / n
        }

        /** Whose turn it is (side, ban), or null when the draft is over. */
        fun turn(steps: List<String>): Pair<Int, Boolean>? = session(steps).current()

        private fun step(d: DraftSession, steps: List<String>, own: Boolean, other: String = "", otherChance: Double = 0.0, why: String = ""): Step? {
            if (d.order.size <= steps.size) return null
            val code = d.order.last(); val p = code.split('|')
            return Step(p[1].toInt(), p[0] == "b", p[2], p.getOrNull(3)?.toInt() ?: -1, chance(steps + code), other, otherChance, why, own)
        }

        /** Your ban or pick, beside what your analyst would have done. Null: not allowed. */
        fun mine(steps: List<String>, id: String, slot: Int = -1): Step? {
            val d = session(steps); val turn = d.current() ?: return null
            if (turn.first != me) return null
            val tip = d.suggest(me, turn.second, 1).firstOrNull()
            if (!(if (turn.second) d.ban(id) else d.pick(id, slot))) return null
            if (tip == null || tip.first.id == id) return step(d, steps, true, "", 0.0, tip?.second?.joinToString(" · ").orEmpty())
            val x = session(steps); if (turn.second) x.ban(tip.first.id) else x.pick(tip.first.id)
            return step(d, steps, true, tip.first.id, if (x.order.size > steps.size) chance(steps + x.order.last()) else 0.0, tip.second.joinToString(" · "))
        }

        /** The next ban or pick as the staff of the side on the move make it ([both]: yours too). Null: it is your turn, or the draft is over. */
        fun auto(steps: List<String>, both: Boolean = false): Step? {
            val d = session(steps, steps.size); val turn = d.current() ?: return null
            if (turn.first == me && !both) return null
            d.aiStep()
            return step(d, steps, false)
        }

        fun finished(steps: List<String>): Finished = session(steps).let { d -> Finished(Array(2) { d.picks[it].toList() }, d.bans.toList()) }
    }
    private const val RUNS = 5

    // ------------------------------------------------------------------ the pool of a Fearless series

    /** A seat of the lineup before each game of a series that goes the distance: how many comfortable picks are still open, and the comfort of the best of them (the means of the runs). */
    class Seat(val player: Int, val slot: Int, val left: DoubleArray, val best: DoubleArray)
    /** A series after [opener] was spent in game one: your chance in that game, how often the opener was banned first, and every seat's pool game by game. */
    class Path(val opener: String, val chance: Double, val banned: Double, val seats: List<Seat>) {
        /** The seats with less than one comfortable pick left before the last game. */
        val empty: List<Seat> get() = seats.filter { it.left.last() < 1.0 }
    }

    /** The comfortable picks of a lineup slot that is not locked (60 and more, see [FearlessPlan]). */
    fun comfort(w: World, t: TitleDef, player: Int, slot: Int): List<String> {
        val lanes = dev.uem.em.titles.LaneFit.now(w, t); val p = w.players[player]
        return p.profChar.keys.filter { (p.profChar[it] ?: 0.0) >= 60 && t.charIndex[it]?.let { c -> lanes.plays(c, t.lineupRoles[slot]) } == true }.sortedByDescending { p.profChar[it] }
    }

    /** The whole series drafted by both staffs a few times, with [opener] picked by [slot] in game one ("" whatever your staff would pick). */
    fun path(w: World, m: Match, me: Int, slot: Int, opener: String, runs: Int = 4, plan: PrepPlan? = null): Path {
        val games = m.bestOf
        val s = series(w, m, plans = Array(2) { if (it == me) plan else null })
        val slots = s.lineups[me].indices.filter { s.lineups[me][it] >= 0 }
        val left = Array(slots.size) { DoubleArray(games) }; val best = Array(slots.size) { DoubleArray(games) }
        var chance = 0.0; var banned = 0
        for (k in 0 until runs) {
            val past = ArrayList<Finished>()
            for (g in 0 until games) {
                val room = Room(w, m, me, false, (k + g) % 2, 7_000 + k * 10 + g, past.toList(), plan)
                val seats = FearlessPlan.plan(w, s.t, s.lineups[me], room.locked[me], emptyList(), me, games).seats
                for ((i, seat) in seats.withIndex()) if (i < left.size) { left[i][g] += seat.open.size.toDouble(); best[i][g] += seat.open.maxOfOrNull { w.players[seat.player].profChar[it] ?: 0.0 } ?: 0.0 }
                val d = room.session(emptyList(), k)
                var open = g == 0 && opener.isNotEmpty()
                var guard = 0
                while (!d.done && guard++ < 80) {
                    val turn = d.current()
                    if (open && turn != null && turn.first == me && !turn.second) { open = false; if (d.pick(opener, slot)) continue else banned++ }
                    d.aiStep()
                }
                if (g == 0) chance += odds(room.s, d.result(), me)
                past.add(Finished(Array(2) { d.picks[it].toList() }, d.bans.toList()))
            }
        }
        for (a in left + best) for (g in a.indices) a[g] /= runs.toDouble()
        return Path(opener, chance / runs, banned.toDouble() / runs, slots.mapIndexed { i, sl -> Seat(s.lineups[me][sl], sl, left[i], best[i]) })
    }

    // ------------------------------------------------------------------ the map veto

    /** What follows from a first ban: the other side's next step, the maps the series is played on, the decider, and your chance in the series. */
    class Route(val ban: String, val taken: Double, val replies: List<Pair<String, Double>>, val maps: List<Pair<String, Double>>, val deciders: List<Pair<String, Double>>, val chance: Double)

    /** Your chance on each map of the pool, with the agents both sides would play there. */
    fun mapOdds(w: World, m: Match, me: Int, plan: PrepPlan? = null): Map<String, Double> {
        val s = series(w, m, plans = Array(2) { if (it == me) plan else null })
        return s.t.maps.associate { map ->
            val d = DraftSession(s.t, s.patch, s.players, arrayOf(s.styleOf(0), s.styleOf(1)), 0, s.locked(), Rng.derive(w.seed, "practice-map", map.id), mapId = map.id)
            map.id to mapChance(s.t, gap(s, d.runAll(), map.id).first).let { if (me == 0) it else 1 - it }
        }
    }

    /** The first team's chance to win a map with this lead: round by round as the quick engine plays them, over the form of the day. */
    private fun mapChance(t: TitleDef, lead: Double): Double {
        val cfg = t.tactical ?: return logistic(lead / 5.46)
        val edge = if (t.id == "cs2") 0.08 else 0.0
        var sum = 0.0; var weight = 0.0
        for ((z, wt) in NORMAL) {
            // (The day's form of both teams and of their players, and the map's own luck.)
            val x = (lead + z * 3.75) / 6.0 * QuickSim.slope(t.id)
            val attack = logistic(x - edge); val defend = 1 - logistic(-x - edge)
            sum += wt * (race(cfg.roundsToWin, cfg.half, attack, defend) + race(cfg.roundsToWin, cfg.half, defend, attack)) / 2; weight += wt
        }
        return sum / weight
    }
    private val NORMAL = listOf(-1.8 to 0.09, -0.9 to 0.24, 0.0 to 0.34, 0.9 to 0.24, 1.8 to 0.09)

    /** First to [n] rounds, the sides changing after [half]: [p] a round won before the change, [q] after it; overtime by both. */
    private fun race(n: Int, half: Int, p: Double, q: Double): Double {
        var at = HashMap<Int, Double>().apply { put(0, 1.0) }
        var won = 0.0
        val mean = (p + q) / 2
        for (r in 0 until 2 * n - 2) {
            val x = if (r < half) p else q
            val next = HashMap<Int, Double>()
            for ((k, v) in at) {
                val a = k / 64; val b = k % 64
                if (a + 1 == n) won += v * x else next.merge((a + 1) * 64 + b, v * x) { i, j -> i + j }
                if (b + 1 < n) next.merge(a * 64 + b + 1, v * (1 - x)) { i, j -> i + j }
            }
            at = next
        }
        // Level at n-1 each: whoever gets two ahead.
        val level = at.values.sum()
        return won + level * (mean.pow(2) / (mean.pow(2) + (1 - mean).pow(2)))
    }

    /** The chance to win a series when the maps are won with these chances, in this order. */
    fun seriesChance(maps: List<Double>, bestOf: Int): Double {
        val need = bestOf / 2 + 1
        fun go(i: Int, a: Int, b: Int): Double = when { a == need -> 1.0; b == need -> 0.0; i >= maps.size -> if (a > b) 1.0 else if (a < b) 0.0 else 0.5; else -> maps[i] * go(i + 1, a + 1, b) + (1 - maps[i]) * go(i + 1, a, b + 1) }
        return go(0, 0, 0)
    }

    /**
     * The veto after your first ban, played [n] times with small changes of mind on both sides: a club that rates two maps about the
     * same does not always reply the same way.
     */
    fun veto(w: World, m: Match, me: Int, ban: String, odds: Map<String, Double>, n: Int = 34, plan: PrepPlan? = null): Route {
        val replies = HashMap<String, Int>(); val deciders = HashMap<String, Int>(); val maps = HashMap<String, Int>()
        var chance = 0.0; var taken = 0; var answered = 0
        for (k in 0 until n) {
            val v = VetoSession(series(w, m, k, Array(2) { if (it == me) plan else null }))
            var mine = false; var guard = 0
            while (!v.done && guard++ < 40) {
                val turn = v.current() ?: break
                if (turn.first == me && turn.second && !mine) {
                    mine = true
                    // (The other side can have banned it already.)
                    if (v.act(ban)) {
                        taken++
                        v.current()?.takeIf { it.first != me }?.let { val before = v.pool.toList(); v.aiAct(); (before - v.pool.toSet()).firstOrNull()?.let { r -> replies.merge(r, 1, Int::plus); answered++ } }
                        continue
                    }
                }
                v.aiAct()
            }
            val played = v.s.maps.take(m.bestOf)
            for (x in played) maps.merge(x, 1, Int::plus)
            played.lastOrNull()?.let { deciders.merge(it, 1, Int::plus) }
            chance += seriesChance(played.map { odds[it] ?: 0.5 }, m.bestOf)
        }
        fun shares(x: Map<String, Int>, of: Int) = x.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key to it.value.toDouble() / maxOf(1, of) }
        return Route(ban, taken.toDouble() / n, shares(replies, answered), shares(maps, n), shares(deciders, n), chance / n)
    }

    /** Maps a club has played this season (0: nothing to go by). */
    fun played(w: World, teamId: Int, mapId: String): IntArray = w.mapStats["${w.season}|$mapId|$teamId"] ?: IntArray(4)
}
