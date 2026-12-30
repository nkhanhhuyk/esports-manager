package dev.uem.em.mgmt

import dev.uem.em.core.NumberedFrom
import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.Line
import dev.uem.em.model.Player
import dev.uem.em.model.SoloLog
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.CompEval
import dev.uem.em.sim.Draft
import dev.uem.em.sim.Patch
import dev.uem.em.sim.PlayerCtx
import dev.uem.em.sim.QuickSim
import dev.uem.em.sim.Ratings
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.LaneFit
import dev.uem.em.titles.TitleDef
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * The single ranked games behind the solo queue ladder (the owner, 30 Dec 2026: "show the recent solo queue matches the player was on, so i can see
 * the matches, his kda, and if he was teammates or opponents with which other players", with the whole box score, the 20 most played heroes and the
 * positions).
 *
 * About 25,000 players queue 15 to 20 times a week: that many games would fill the phone. Kept is one small record a week ([SoloLog]: how often
 * everybody played and won, for the last [WEEKS] weeks); the games are told from it when somebody looks. Every draw comes from the career's seed, the
 * week and the player, so a game looks the same whoever's list it is opened from: the known players of a server who queued at the same time, with
 * similar ratings and on positions and heroes that fit together, meet; the other seats belong to players nobody has heard of.
 *
 * What somebody plays follows from why they queue ([Why]): their best heroes to climb, a hero that is strong on the patch, one they practise for
 * the stage, a mechanically hard one, a few weeks in another position to understand it, or just for fun. Nobody has to follow the tier list in a
 * ranked game (the owner, 30 Dec 2026: "players can just be experimenting or trying random shit in solo queue"): a good part of the games are
 * experiments (heroes from the "Unplayable" tier, the own hero in another lane), tries of what a patch changed for better or worse, and picks at
 * random; how many is a matter of character ([Habits.curious]).
 */
object SoloMatches {
    /** Weeks whose games can be opened one by one. */
    const val WEEKS = 3
    /** Players nobody knows have numbers no list of the career reaches. */
    const val UNKNOWN = 1_000_000

    /** Why a player picked what they played. */
    enum class Why(val text: String) {
        MAIN("main pick"), PATCH("strong on this patch"), PRACTICE("practising this pick"), MICRO("training mechanics"),
        ROLE("learning the position"), FUN("just for fun"), FILLED("filled"),
        CHANGED("trying what the patch changed"), AGAINST("learning to play against it"), TRY("experimenting"), RANDOM("a random pick")
    }
    /** What a block of games can be about ([Habits.reasons] in this order); the other reasons come up in single games. */
    private val THEMES = listOf(Why.MAIN, Why.PATCH, Why.PRACTICE, Why.MICRO, Why.ROLE, Why.FUN, Why.CHANGED, Why.AGAINST, Why.TRY)

    /** One player's game: the [n]-th of their season. [hero]: a character, in Counter-Strike the map. */
    class Pick(val pid: Int, val n: Int, val role: Int, val hero: String, val why: Why) {
        var won = false; internal set
        internal var round = 0
        internal var mmr = 0
    }

    /** A game: five seats a side in the order of the line-up (null: somebody unknown), the winners first. */
    class Match internal constructor(val titleId: String, val server: String, val day: Int, /** Minutes after midnight (after 24:00: the night that follows). */ val minute: Int, /** Its name in the pages that open it. */ val key: String, val map: String) {
        val seats = arrayOfNulls<Pick>(10)
        var mmr = 0; internal set
        fun side(pid: Int): Int = seats.indexOfFirst { it?.pid == pid }.let { if (it < 0) -1 else it / 5 }
    }

    /** What happened in a game. [blue]: the side (0 the winners, 1 the losers) on the blue half of the map. */
    class Box(val lines: List<Line>, val score: IntArray, val seconds: Int, val blue: Int, val bans: List<String>, val map: String, val unknown: Map<Int, Player>) {
        fun player(w: World, id: Int): Player = unknown[id] ?: w.players[id]
        fun line(pid: Int): Line? = lines.firstOrNull { it.playerId == pid }
    }

    class Row(val id: String, val games: Int, val wins: Int, /** Positions the hero was played in, the most games first. */ val roles: List<Pair<Int, Int>> = emptyList(), val why: Why? = null)
    class Sheet(val season: Int, val games: Int, val wins: Int, val heroes: List<Row>, val roles: List<Row>)

    // ------------------------------------------------------------------ the weekly record

    /** This week's record of every game from what [SoloQueue] counted ([games] and [wins] by player); the oldest one goes. */
    internal fun note(w: World, games: ByteArray, wins: ByteArray) {
        if (w.soloLogs.isEmpty()) w.soloLogs.addAll(w.titles.flatMap { guess(w, it, w.day - 7, games, wins) })
        for (id in w.titles) {
            val list = ArrayList<Player>()
            for (i in games.indices) if (games[i] > 0) { val p = w.players[i]; if (p.titleId == id) list.add(p) }
            w.soloLogs.add(log(w, id, w.day, list) { intArrayOf(games[it.id].toInt(), wins[it.id].toInt(), it.soloGames) })
        }
        val days = w.soloLogs.map { it.day }.distinct().sortedDescending().take(WEEKS)
        w.soloLogs.removeAll { it.day !in days }
    }

    private fun log(w: World, titleId: String, day: Int, players: List<Player>, of: (Player) -> IntArray): SoloLog {
        val order = players.sortedWith(compareByDescending<Player> { it.soloMmr.roundToInt() }.thenBy { it.id })
        val servers = ArrayList<String>(); val at = HashMap<String, Int>()
        val who = IntArray(order.size); val did = IntArray(order.size)
        for ((k, p) in order.withIndex()) {
            val s = at.getOrPut(SoloQueue.server(w, p)) { servers.add(SoloQueue.server(w, p)); servers.size - 1 }
            val (g, v, total) = of(p)
            who[k] = SoloLog.who(p.id, p.soloMmr.roundToInt()); did[k] = SoloLog.did(g, v, total, s)
        }
        return SoloLog(titleId, w.season, day, servers, who, did)
    }

    /**
     * A career from before 30 Dec 2026 has no records yet: the weeks up to [until] as the season's totals make them likely ([now] and [won]: the
     * present week's games and wins by player, already in the totals). Newest last.
     */
    private fun guess(w: World, titleId: String, until: Int, now: ByteArray? = null, won: ByteArray? = null): List<SoloLog> {
        val begin = dev.uem.em.comp.Season.turn(w, w.season)
        val weeks = ((until - begin) / 7 + 1).coerceIn(0, 60)
        if (weeks == 0) return emptyList()
        val left = HashMap<Int, IntArray>()
        for (p in w.players) if (p.titleId == titleId && !p.retired) {
            val g = p.soloGames - (now?.getOrNull(p.id)?.toInt() ?: 0)
            if (g > 0) left[p.id] = intArrayOf(g, (p.soloWins - (won?.getOrNull(p.id)?.toInt() ?: 0)).coerceIn(0, g))
        }
        val all = left.keys.sorted().map { w.players[it] }
        val out = ArrayList<SoloLog>()
        for (k in 0 until minOf(WEEKS, weeks)) {
            val day = until - 7 * k; val rest = weeks - k
            out.add(log(w, titleId, day, all.filter { left.getValue(it.id)[0] > 0 }) { p ->
                val l = left.getValue(p.id); val rng = Rng.derive(w.seed, "solo-guess", p.id, day)
                val total = l[0]
                val g = if (rest <= 1) minOf(total, 60) else (total.toDouble() / rest * rng.float(0.75, 1.25)).roundToInt().coerceIn(0, minOf(total, 60))
                val v = (g * (l[1].toDouble() / total).coerceIn(0.0, 1.0) + rng.normal(0.0, 0.8)).roundToInt().coerceIn(maxOf(0, g - (total - l[1])), minOf(g, l[1]))
                l[0] -= g; l[1] -= v
                intArrayOf(g, v, total)
            })
        }
        return out.reversed()
    }

    /** The last weeks of a game, newest first. */
    fun logs(w: World, titleId: String): List<SoloLog> {
        if (w.soloLogs.isNotEmpty()) return w.soloLogs.filter { it.titleId == titleId }.sortedByDescending { it.day }
        // (The last Monday the ladder moved: the newest snapshot knows it.)
        val last = w.soloWeeks.lastOrNull { it.titleId == titleId && it.season == w.season }?.day ?: return emptyList()
        return guess(w, titleId, last).reversed()
    }

    // ------------------------------------------------------------------ what somebody plays

    /** A game on its patches: how strong the heroes were on a day and who could be played where. */
    private class Then(val w: World, val t: TitleDef) {
        private val patches = w.patches.filter { it.titleId == t.id }
        private val made = HashMap<Int, State>()
        /** The state on a day. */
        fun on(day: Int): State {
            var k = patches.size
            while (k > 0 && patches[k - 1].day > day) k--
            return made.getOrPut(k) { State(k) }
        }
        inner class State(k: Int) {
            val view: TierList.View? = if (k == patches.size) null else if (k == 0) TierList.View(PatchState.patchAt(w, t, 0), emptyMap(), 0, 0, 0) else TierList.view(w, t, patches[k - 1])
            val patch: Patch = view?.patch ?: Patch.of(w, t)
            private val lanes = if (t.isMoba) TierList.lanes(w, t, view) else null
            /** The heroes of every position, by name: a fixed order, so that a small change of the weights moves few draws. */
            val pools: List<List<CharDef>> = t.lineupRoles.map { r -> (lanes?.pool(r) ?: t.characters.filter { it.fits(r) }.ifEmpty { t.characters }).sortedBy { it.id } }
            /** Every hero of the game, in a fixed order. */
            val all: List<CharDef> = t.characters.sortedBy { it.id }
            fun meta(id: String) = patch.charMeta[id] ?: 0.0
            /** What the patch in force changed, for better or worse, with how much. */
            val changed: List<Pair<String, Double>> = if (k == 0) emptyList() else patches[k - 1].charDelta.filter { it.value != 0.0 && it.key in t.charIndex }.map { it.key to kotlin.math.abs(it.value) }.sortedBy { it.first }
            private val fits = HashMap<Int, Map<String, Double>>()
            fun fit(c: CharDef, role: Int): Double = fits.getOrPut(role) { t.characters.associate { it.id to (lanes?.of(it, t.lineupRoles[role]) ?: 1.0) } }[c.id] ?: 1.0
        }
    }

    /** What a player likes in a season: how many heroes they play, their second position, the ones for fun. */
    private class Habits(w: World, val p: Player, val t: TitleDef, season: Int) {
        private val rng = Rng.derive(w.seed, "solo-habits", p.id, season)
        val main = t.lineup.indexOf(p.mainRole).let { if (it < 0) 0 else it }
        private val width = rng.next().let { if (it < 0.10) 0.8 else if (it < 0.40) 1.8 else if (it < 0.8) 3.0 else 4.6 }
        val second: Int = p.roles.drop(1).map { t.lineup.indexOf(it) }.firstOrNull { it >= 0 && it != main } ?: (main + 1 + rng.int(0, t.lineup.size - 2)) % t.lineup.size
        /** Chance of each reason ([THEMES]) in a block of games: professionals work on something more often, everyone else climbs. */
        val reasons: DoubleArray = (if (p.teamId >= 0) doubleArrayOf(0.30, 0.10, 0.13, 0.07, 0.13, 0.05, 0.06, 0.05, 0.11) else doubleArrayOf(0.42, 0.10, 0.07, 0.06, 0.10, 0.06, 0.06, 0.03, 0.10))
            .also { r -> for (i in r.indices) r[i] *= rng.float(0.5, 1.5) }
        /** How much they like to try things: some never leave what they know, others hardly play the same twice. */
        val curious: Double = rng.next().let { 0.3 + 1.5 * it * it }
        init { for ((i, y) in THEMES.withIndex()) if (y == Why.TRY || y == Why.FUN || y == Why.CHANGED) reasons[i] *= curious }
        /** Chance that a single game is a pick at random. */
        val random: Double = 0.02 + 0.05 * curious
        private val lists = HashMap<Pair<Then.State, Int>, List<Pair<String, Double>>>()

        /** The heroes they play best in a position, with how often each comes up. */
        fun best(state: Then.State, role: Int): List<Pair<String, Double>> = lists.getOrPut(state to role) {
            val pool = state.pools[role]
            val byClass = HashMap<String, Double>()
            for ((id, v) in p.profChar) t.charIndex[id]?.let { c -> if (v > (byClass[c.cls] ?: 0.0)) byClass[c.cls] = v }
            pool.map { c -> c.id to (p.profChar[c.id] ?: (byClass[c.cls] ?: 0.0) * 0.45) }.sortedWith(compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first })
                .take(12).mapIndexed { k, x -> x.first to exp(-k / (if (role == main) width else width * 0.7)) }
        }
    }

    private const val BLOCK = 8

    /** One player's season game by game: the picks of their games number [from] to [to] ([day]: when the n-th was played). */
    private fun picks(then: Then, p: Player, season: Int, from: Int, to: Int, day: (Int) -> Int): List<Pick> {
        val w = then.w; val t = then.t; val h = Habits(w, p, t, season); val n = t.lineup.size
        val out = ArrayList<Pick>(to - from + 1)
        var block = -1; var why = Why.MAIN; var role = h.main; var theme = emptyList<Pair<String, Double>>()
        lateinit var state: Then.State; lateinit var each: Rng
        for (k in from..to) {
            val b = (k - 1) / BLOCK
            if (b != block) {
                block = b
                val rng = Rng.derive(w.seed, "solo-picks", p.id, season, b)
                each = Rng.derive(w.seed, "solo-each", p.id, season, b)
                state = then.on(day(b * BLOCK + 1))
                why = THEMES[rng.weightedIndex(h.reasons)]
                role = h.main
                theme = if (t.characters.isEmpty()) emptyList() else theme(state, h, why, rng)
                // Their own hero where it does not belong: the marksman in the mid lane, the tank on top.
                if (why == Why.TRY && t.characters.isNotEmpty() && rng.chance(0.25)) { role = (h.main + rng.int(1, n - 1)) % n; theme = h.best(state, h.main).take(2).map { it.first to 1.0 } }
                if (why == Why.ROLE) role = if (rng.chance(0.55)) h.second else (h.main + rng.int(1, n - 1)) % n
                if (why == Why.ROLE && t.characters.isNotEmpty()) theme = other(state, h, role, rng)
                // (Every game of a block has its own numbers: those before [from] are drawn and left.)
                repeat(((from - 1) - b * BLOCK).coerceAtLeast(0)) { each.next(); each.next(); each.next() }
            }
            val a = each.next(); val c = each.next(); val u = each.next()
            var r = h.main; var reason = Why.MAIN; var list = emptyList<Pair<String, Double>>()
            if (a < 0.05) { reason = Why.FILLED; r = (h.main + 1 + (c * (n - 1)).toInt().coerceAtMost(n - 2)) % n }
            else if (a < 0.05 + h.random) { reason = Why.RANDOM; if (t.characters.isNotEmpty()) list = listOf(t.characters[(c * t.characters.size).toInt().coerceAtMost(t.characters.size - 1)].id to 1.0) }
            else if (a < 0.80 + h.random && why != Why.MAIN) { reason = why; r = role; list = theme }
            // Counter-Strike has no heroes: the map they queued for.
            if (t.characters.isEmpty()) { out.add(Pick(p.id, k, r, mapOf(p, t, u), if (reason in HEROES) Why.MAIN else reason)); continue }
            if (list.isEmpty()) list = h.best(state, r)
            out.add(Pick(p.id, k, r, draw(list, u), reason))
        }
        return out
    }

    /** Reasons that are about a hero: nothing in a game without them. */
    private val HEROES = setOf(Why.PATCH, Why.PRACTICE, Why.CHANGED, Why.AGAINST, Why.TRY, Why.RANDOM)

    private fun draw(list: List<Pair<String, Double>>, u: Double): String {
        var x = u * list.sumOf { it.second }
        for ((id, v) in list) { x -= v; if (x <= 0) return id }
        return list.last().first
    }

    private fun mapOf(p: Player, t: TitleDef, u: Double): String = draw(t.maps.map { it.id to 0.4 + ((p.profMap[it.id] ?: 40.0) / 100) }, u)

    /** The heroes of a block of games with a reason other than climbing. */
    private fun theme(s: Then.State, h: Habits, why: Why, rng: Rng): List<Pair<String, Double>> {
        val pool = s.pools[h.main]
        fun some(n: Int, from: List<CharDef> = pool, weight: (CharDef) -> Double): List<Pair<String, Double>> {
            val left = from.toMutableList(); val out = ArrayList<Pair<String, Double>>()
            while (out.size < n && left.isNotEmpty()) { val c = rng.weighted(left, weight); left.remove(c); out.add(c.id to 1.0 / (1 + 0.6 * out.size)) }
            return out
        }
        return when (why) {
            Why.PATCH -> some(3) { c -> exp(s.meta(c.id) / 1.6) * s.fit(c, h.main) }
            Why.PRACTICE -> { val best = h.best(s, h.main).take(3).map { it.first }; some(1) { c -> if (c.id in best) 0.0 else (0.6 + (h.p.profChar[c.id] ?: 0.0) / 60) * exp(s.meta(c.id) / 4.5) } }
            Why.MICRO -> {
                // The hardest quarter of the position's heroes; where the data gives all the same difficulty, the kinds that live from their hands.
                val levels = pool.map { it.difficulty }.sorted(); val hard = levels[levels.size * 3 / 4]
                some(2) { c -> if (if (levels.first() == levels.last()) HANDS.containsMatchIn(c.cls.lowercase()) else c.difficulty >= hard) 1.0 + (h.p.profChar[c.id] ?: 0.0) / 50 else 0.0 }
            }
            Why.FUN -> { val r = Rng.derive("solo-fun", h.p.id, h.p.titleId); val all = s.all; List(4) { all[r.int(0, all.size - 1)].id to 1.0 } }
            // Whatever the patch touched is tried, the heroes it made worse as well; mostly those of the own position.
            Why.CHANGED -> { val now = s.changed.toMap(); some(3, s.all.filter { it.id in now }) { c -> (0.1 + s.fit(c, h.main)) * (0.5 + now.getValue(c.id)) }.ifEmpty { some(2) { 1.0 } } }
            // What the others keep winning with and they do not play themselves.
            Why.AGAINST -> { val own = h.best(s, h.main).take(6).map { it.first }; some(2) { c -> if (c.id in own) 0.0 else exp(s.meta(c.id) / 2.0) } }
            // An idea of their own: any hero of the game, the tier list does not matter, what nobody plays there least of all impossible.
            Why.TRY -> { val own = h.best(s, h.main).take(4).map { it.first }; some(1 + rng.int(0, 2), s.all) { c -> if (c.id in own) 0.0 else 0.25 + s.fit(c, h.main) } }
            else -> emptyList()
        }
    }

    private val HANDS = Regex("assassin|marksman|carry|nuker|escape|duelist|hunter")

    /** A few heroes of another position: what is easy to start with, strong, or already known from their own. */
    private fun other(s: Then.State, h: Habits, role: Int, rng: Rng): List<Pair<String, Double>> {
        val best = h.best(s, role).take(2)
        val left = s.pools[role].filter { c -> best.none { it.first == c.id } }.toMutableList()
        val more = List(2) { if (left.isEmpty()) null else rng.weighted(left) { c -> exp(s.meta(c.id) / 5.0) * (1.4 - c.difficulty / 14.0).coerceAtLeast(0.2) }.also { left.remove(it) }.id to 0.7 }
        return best.map { it.first to 1.0 } + more.filterNotNull()
    }

    /** How much more often than usual a game is lost (below 0: won) for the reason it was played. */
    private fun cost(why: Why) = when (why) { Why.MAIN -> -0.10; Why.PATCH -> -0.08; Why.CHANGED -> 0.04; Why.PRACTICE, Why.MICRO, Why.AGAINST -> 0.08; Why.ROLE, Why.FILLED, Why.TRY -> 0.14; Why.FUN, Why.RANDOM -> 0.16 }

    /** Which of these games were the [wins] they won: any, those on their best heroes more often. */
    private fun settle(w: World, list: List<Pick>, wins: Int, season: Int) {
        if (list.isEmpty()) return
        val rng = Rng.derive(w.seed, "solo-won", list[0].pid, season, list[0].n)
        val u = list.map { it to rng.next() + 1.6 * cost(it.why) }.sortedBy { it.second }
        for ((k, x) in u.withIndex()) x.first.won = k < wins
    }

    // ------------------------------------------------------------------ who meets whom

    /** Queue times: from 2 pm, a game every 40 minutes, until 2 at night; most sessions are in the evening. */
    private const val SLOTS = 18
    private const val EVENING = 9
    private const val ROUNDS = 7 * SLOTS

    /** From here on few are in the queue: the ladder's best meet each other again and again, and players a good deal below them. */
    private const val TOP = 2750

    private class Open(val map: String) { val seats = arrayOfNulls<Pick>(10); val heroes = HashSet<String>(); var known = 0; var room = 0; var mmr = 0 }

    /** Every game of a server in the week of [log] with somebody the career knows. */
    private fun week(then: Then, log: SoloLog, server: Int): List<Match> {
        val w = then.w; val t = then.t; val cs = t.characters.isEmpty()
        val rounds = Array(ROUNDS) { ArrayList<Pick>() }
        for (i in 0 until log.size) if (log.server(i) == server) {
            val p = w.players.getOrNull(log.id(i)) ?: continue
            val g = log.games(i); if (g == 0 || p.titleId != t.id) continue
            val last = log.total(i)
            val list = picks(then, p, log.season, last - g + 1, last) { log.day }
            settle(w, list, log.wins(i), log.season)
            // Two to six games in a row, a few evenings a week.
            val used = java.util.BitSet(ROUNDS); val rng = Rng.derive(w.seed, "solo-times", p.id, log.day)
            var left = g; var tries = 0
            while (left > 0 && tries++ < 400) {
                val len = minOf(left, rng.int(2, 6)); val at = rng.int(0, 6) * SLOTS + rng.int(if (rng.chance(0.75)) EVENING else 0, SLOTS - len)
                for (s in at until at + len) if (left > 0 && !used[s]) { used.set(s); left-- }
            }
            var k = 0; var s = used.nextSetBit(0)
            while (s >= 0 && k < list.size) { list[k].round = s; list[k].mmr = log.mmr(i); rounds[s].add(list[k]); k++; s = used.nextSetBit(s + 1) }
        }
        val out = ArrayList<Match>()
        for ((r, queue) in rounds.withIndex()) {
            if (queue.isEmpty()) continue
            val rng = Rng.derive(w.seed, "solo-queue", t.id, log.servers[server], log.day, r)
            val open = ArrayList<Open>()
            fun start(o: Open, first: Pick) { o.mmr = first.mmr; o.room = if (first.mmr >= TOP) rng.int(5, 9) else if (first.mmr >= 2400) rng.int(3, 8) else rng.int(1, 6) }
            fun close(o: Open) {
                val m = Match(t.id, log.servers[server], log.day - 7 + r / SLOTS, 14 * 60 + r % SLOTS * 40 + rng.int(0, 9), "${t.id}|${log.servers[server]}|${log.day}|$r|${out.size}", o.map)
                for (k in 0 until 10) m.seats[k] = o.seats[k]
                m.mmr = o.seats.filterNotNull().map { it.mmr }.average().roundToInt()
                out.add(m)
            }
            for (x in queue.sortedWith(compareByDescending<Pick> { it.mmr }.thenBy { it.pid })) {
                val side = if (x.won) 0 else 5
                fun fits(o: Open) = o.known < o.room && o.mmr - x.mmr < (if (o.mmr >= TOP) 450 else 260) && (!cs || o.map == x.hero) && (cs || x.hero !in o.heroes)
                // In Counter-Strike anybody can take any place; elsewhere the position has to be free.
                fun seat(o: Open): Int = if (o.seats[side + x.role] == null) side + x.role else if (cs) (side until side + 5).firstOrNull { o.seats[it] == null } ?: -1 else -1
                var o = open.firstOrNull { fits(it) && seat(it) >= 0 }
                if (o == null) {
                    o = Open(if (cs) x.hero else ""); start(o, x); open.add(o)
                    if (open.size > (if (cs) 14 else 6)) close(open.removeAt(0))
                }
                o.seats[seat(o)] = x; o.known++; if (!cs) o.heroes.add(x.hero)
            }
            open.forEach { close(it) }
        }
        return out
    }

    // ------------------------------------------------------------------ what the pages ask for

    private class Kept(val world: Int, val key: String, val games: List<Match>)
    private val kept = object : LinkedHashMap<String, Kept>(8, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Kept>?) = size > 6 }

    /** The latest [n] games of a player that can be opened, newest first. Not on the main thread, and not while a simulation runs. */
    fun recent(w: World, p: Player, n: Int = 10): List<Match> {
        val t = game(p.titleId); val then = Then(w, t); val out = ArrayList<Match>()
        for (log in logs(w, p.titleId)) {
            if (out.size >= n) break
            val at = (0 until log.size).firstOrNull { log.id(it) == p.id } ?: continue
            val key = "${t.id}|${log.servers[log.server(at)]}|${log.day}|${log.size}"
            val world = System.identityHashCode(w)
            val games = synchronized(kept) { kept[key]?.takeIf { it.world == world }?.games } ?: week(then, log, log.server(at)).also { g -> synchronized(kept) { kept[key] = Kept(world, key, g) } }
            out.addAll(games.filter { it.side(p.id) >= 0 }.asReversed())
        }
        return out.take(n)
    }

    private fun game(id: String) = dev.uem.em.titles.Catalogue.get(id)

    /** The seasons a player's heroes can be told of: this one and the last, when they queued. */
    fun seasons(w: World, p: Player): List<Int> = listOfNotNull(w.season.takeIf { p.soloGames > 0 },
        (w.season - 1).takeIf { s -> past(p, s) != null && (p.path?.gameChange?.let { maxOf(it.day, it.back) } ?: 0) <= dev.uem.em.comp.Season.turn(w, s) })

    private fun past(p: Player, season: Int): IntArray? = p.soloHistory.lastOrNull { it.startsWith("$season|") }?.split('|')?.takeIf { it.size >= 4 }
        ?.let { intArrayOf(it[2].toIntOrNull() ?: 0, it[3].toIntOrNull() ?: 0) }?.takeIf { it[0] > 0 }

    /** A season in heroes and positions: how often each was played and won. */
    fun sheet(w: World, p: Player, season: Int = w.season): Sheet {
        val t = game(p.titleId)
        val (games, wins) = if (season == w.season) intArrayOf(p.soloGames, p.soloWins) else past(p, season) ?: intArrayOf(0, 0)
        val then = Then(w, t)
        val begin = dev.uem.em.comp.Season.turn(w, season); val end = if (season == w.season) w.day else dev.uem.em.comp.Season.turn(w, season + 1) - 1
        // The weeks on record are exact, the time of earlier games follows from how many there were.
        val known = if (season == w.season) logs(w, p.titleId).filter { it.season == season }.mapNotNull { l -> (0 until l.size).firstOrNull { l.id(it) == p.id }?.let { i -> intArrayOf(l.total(i) - l.games(i), l.games(i), l.wins(i), l.day) } } else emptyList()
        val before = known.minOfOrNull { it[0] } ?: games; val until = known.minOfOrNull { it[3] - 7 } ?: end
        val list = ArrayList<Pick>()
        if (before > 0) list += picks(then, p, season, 1, before) { n -> begin + ((until - begin).coerceAtLeast(0) * (n - 1L) / before).toInt() }.also { settle(w, it, (wins - known.sumOf { k -> k[2] }).coerceIn(0, before), season) }
        for (k in known.sortedBy { it[0] }) if (k[1] > 0) list += picks(then, p, season, k[0] + 1, k[0] + k[1]) { k[3] }.also { settle(w, it, k[2], season) }
        val heroes = list.groupBy { it.hero }.map { (id, l) ->
            Row(id, l.size, l.count { it.won }, l.groupingBy { it.role }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }, l.groupingBy { it.why }.eachCount().maxByOrNull { it.value }?.key)
        }.sortedWith(compareByDescending<Row> { it.games }.thenByDescending { it.wins }.thenBy { it.id })
        val roles = t.lineup.indices.map { r -> val l = list.filter { it.role == r }; Row(t.lineup[r], l.size, l.count { it.won }) }.sortedByDescending { it.games }
        return Sheet(season, list.size, list.count { it.won }, heroes, roles)
    }

    private class Names(val world: Int, val players: Int, val all: Set<String>)
    @Volatile private var names: Names? = null
    private fun names(w: World): Set<String> { val id = System.identityHashCode(w); val n = w.players.size
        return names?.takeIf { it.world == id && it.players == n }?.all ?: HashSet<String>(n * 2).also { s -> for (i in 0 until n) s.add(w.players[i].handle.lowercase()); names = Names(id, n, s) } }

    // ------------------------------------------------------------------ a game with everything

    /** Kills of a ranked game, both teams: about twice as many as when professionals play each other (as [SoloQueue] counts them). */
    private fun bloody(t: TitleDef) = if (t.id == "dota2") 78.0 else 58.0

    /** The game played through on the quick model, the known side winning: everybody's numbers, items, the bans. The same every time. */
    fun play(w: World, m: Match): Box {
        val t = game(m.titleId); val then = Then(w, t).on(m.day); val rng = Rng.derive(w.seed, "solo-game", m.key)
        // The people nobody knows: the same few dozen at a server's level all season.
        val small = World("${w.seed}|ladder|${m.key}", "", m.day, w.season, w.titles, players = NumberedFrom(UNKNOWN))
        val unknown = HashMap<Int, Player>()
        val homes = GameData.countries.values.filter { it.region == m.server }.map { it.code }.ifEmpty { listOf("KR") }
        val taken = m.seats.mapNotNullTo(HashSet()) { it?.hero }
        val level = 66 + (m.mmr - 2750) / 60.0
        val picks = ArrayList<Pick>(10); val people = ArrayList<Player>(10); val seen = HashSet<Int>()
        for (k in 0 until 10) {
            val x = m.seats[k]
            if (x != null) { picks.add(x); people.add(w.players[x.pid]); continue }
            var nr = rng.int(0, 23); while (!seen.add(k % 5 * 100 + nr)) nr = (nr + 1) % 24
            val who = Rng.derive(w.seed, "solo-unknown", m.titleId, m.server, w.season, m.mmr / 250, k % 5, nr)
            val p = PlayerGen.generate(GenCtx(small, who), t.id, t.lineup[k % 5], homes[who.int(0, homes.size - 1)], who.int(16, 27), (level + who.normal(0.0, 3.0)).coerceIn(30.0, 84.0))
            // Nobody in the crowd carries the name of somebody the career knows.
            if (p.handle.lowercase() in names(w)) p.handle += "${who.int(10, 99)}"
            unknown[p.id] = p
            val hero = if (t.characters.isEmpty()) m.map else {
                // (They experiment as well: one in eight takes anything.)
                val pool = then.pools[k % 5].filter { it.id !in taken }.takeIf { it.isNotEmpty() && !rng.chance(0.12) } ?: then.all.filter { it.id !in taken }
                rng.weighted(pool) { c -> exp(then.meta(c.id) / 4.0) * (0.4 + (p.profChar[c.id] ?: 0.0) / 30) }.id.also { taken.add(it) }
            }
            picks.add(Pick(p.id, 0, k % 5, hero, Why.MAIN)); people.add(p)
        }
        val map = if (t.isMoba) null else if (t.characters.isEmpty()) m.map else t.maps[rng.int(0, t.maps.size - 1)].id
        val teams = List(2) { s -> Team(-1 - s, -1, t.id, if (s == 0) "Winners" else "Losers", if (s == 0) "W" else "L", m.server) }
        val sides = List(2) { s ->
            TeamContexts.strangers(t, teams[s], s, List(5) { k ->
                val x = picks[s * 5 + k]; val c = if (t.characters.isEmpty()) null else t.charIndex[x.hero]
                TeamContexts.player(people[s * 5 + k], m.day, t, t.lineupRoles[k], c?.id, map, 0.0, rng, c?.let { then.fit(it, k) } ?: 1.0)
            })
        }
        val evals = Array(2) { s ->
            val mine = sides[s].players.mapNotNull { it.char }; val theirs = sides[1 - s].players.mapNotNull { it.char }
            Draft.evaluate(t, then.patch, mine, theirs, List(5) { people[s * 5 + it] }, "balanced")
        }
        val blue = rng.int(0, 1)
        if (!t.isMoba) {
            val out = QuickSim.shooter(t, sides, evals, rng.int(0, 1), rng, w, 0)
            return Box(out.book.lines, out.score, out.duration, blue, emptyList(), map.orEmpty(), unknown)
        }
        val order = if (blue == 0) intArrayOf(0, 1) else intArrayOf(1, 0)
        val out = QuickSim.moba(t, order.map { sides[it] }, Array(2) { evals[order[it]] }, rng, w, order.indexOf(0), bloody(t))
        val lines = out.book.lines.map { l -> Line(l.playerId, order[l.team], l.roleId, l.charId, l.rating, l.s, l.items, l.runes, l.spells) }
        // Ten bans: mostly what is strongest on the patch, now and then what somebody simply cannot stand.
        val free = t.characters.filter { it.id !in taken }.sortedBy { it.id }.toMutableList(); val bans = ArrayList<String>()
        while (bans.size < 10 && free.isNotEmpty()) { val own = rng.chance(0.25); val c = rng.weighted(free) { if (own) 1.0 else exp(then.meta(it.id) / 1.4) }; free.remove(c); bans.add(c.id) }
        return Box(lines, if (blue == 0) out.score else intArrayOf(out.score[1], out.score[0]), out.duration, blue, bans, "", unknown)
    }
}
