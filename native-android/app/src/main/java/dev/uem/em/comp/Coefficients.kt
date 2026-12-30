package dev.uem.em.comp

import dev.uem.em.model.Competition
import dev.uem.em.model.FormatChange
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import java.util.Locale

/**
 * League coefficients (the owner, 22 Dec 2026: "maybe u can implement a coefficient system like uefa to give the seeds.
 * it shld be a 2 yr coefficient"). Every game's international places — First Stand, MSI and the world championship, and
 * their equivalents — are shared out again before every season on the leagues' two-year coefficient, so they change
 * from year to year with the regions' results instead of staying as the calendar first set them.
 *
 * A league's season points are what its teams earned at that year's internationals (the play-ins included), weighted
 * by the event, divided by the number of teams it sent (UEFA style, so sending more teams is no advantage in itself):
 * 2 for each series won, half a point for each game won in a series lost, 1 for getting through a play-in, 1 for each
 * later stage reached, and 3 / 2 / 1 more for the champion / the runner-up / the other semi-finalists. The coefficient
 * is the sum of the last two seasons'.
 *
 * Places go out by D'Hondt. The top divisions still define the event sizes. Independent professional
 * leagues compete for those places too. The domestic estimate affects seeding only, never the results ledger.
 *
 * The leagues without a place at the world championship play for points of their own at the season's second international
 * (see [Wildcard], from 30 Dec 2026), so any league can come up and any league can drop out.
 */
object Coefficients {
    const val YEARS = 2

    /** Domestic promotion, all-star teams and format reforms still use the existing top divisions. */
    fun field(w: World, title: String, top: List<League> = Formats.tier1(w, title)): List<League> =
        top + w.leagues.filter { l ->
            l.titleId == title && l.tier == 2 && l.until == 0 && l.since <= w.season && !l.academy &&
                l.teamIds.any { senior(w, it) }
        }

    internal fun senior(w: World, id: Int) = w.teams.getOrNull(id)?.let {
        it.active && it.parentId < 0 && it.nationalOf.isEmpty() && it.kind.isEmpty()
    } == true

    /** Prefer the recorded qualifying league over the team's current home after promotion. */
    internal fun origin(w: World, c: Competition, tid: Int): Int {
        val e = c.entries.firstOrNull { it.teamId == tid && it.status == "in" }
        if (e != null && e.route.startsWith("qual:")) {
            val pi = w.comps.getOrNull(e.src)
            if (pi != null && pi.defKey == c.defKey + ":playin") return origin(w, pi, tid)
        }
        val id = if (e != null) Ecosystem.entryLeague(w, e) else w.teams.getOrNull(tid)?.leagueId ?: -1
        return w.leagues.getOrNull(id)?.takeIf { !it.academy && it.titleId == c.titleId }?.id ?: -1
    }

    /** The internationals that count and their weight (a play-in counts with its main event). */
    fun weight(c: Competition): Double? = weight(c.defKey.substringAfter(':', "").removeSuffix(":playin"))
    fun weight(event: String): Double? = when (event) {
        "fs" -> 1.0; "msi" -> 1.25; "worlds" -> 1.5; Wildcard.KEY -> Wildcard.WEIGHT; else -> null
    }

    /** The event family a competition belongs to ("fs", "msi", "worlds", "iwc"), or null. */
    private fun family(c: Competition): String? = c.defKey.substringAfter(':', "").removeSuffix(":playin").takeIf { it == "fs" || it == "msi" || it == "worlds" || it == Wildcard.KEY }

    /**
     * One season's points per pro league of a game (league id → points per team sent), from the internationals played
     * so far that season. [place]: the league a club's points count for, given the club and the league it played in ([Unions]).
     */
    fun season(w: World, titleId: String, season: Int, place: (Int, Int) -> Int = { _, l -> l }): Map<Int, Double> {
        val pts = HashMap<Int, Double>()
        val entries = HashMap<Int, MutableSet<String>>()
        for (c in w.comps) {
            if (c.titleId != titleId || c.season != season || c.status == 0) continue
            val wt = weight(c) ?: continue
            val fam = family(c) ?: continue
            val playIn = c.defKey.endsWith(":playin")
            val teams = c.teamIds.toList()
            if (teams.isEmpty()) continue
            val league = teams.associateWith { place(it, origin(w, c, it)) }
            for ((tid, l) in league) if (l >= 0) entries.getOrPut(l) { HashSet() }.add("$fam|$tid")
            fun add(tid: Int, v: Double) { val l = league[tid] ?: place(tid, origin(w, c, tid)); if (l >= 0) pts.merge(l, v * wt, Double::plus) }
            // Series: 2 a win, half a point a game won in a loss.
            for ((si, st) in c.stages.withIndex()) {
                for (fid in st.fixtureIds) {
                    val f = w.fixtures.getOrNull(fid) ?: continue
                    if (!f.done || f.winner < 0) continue
                    add(f.winner, 2.0)
                    val loser = if (f.winner == f.a) f.b else f.a
                    val lostGames = if (f.winner == f.a) f.scoreB else f.scoreA
                    if (lostGames > 0) add(loser, 0.5 * lostGames)
                }
                // Each later stage reached.
                if (si > 0) for (tid in st.teamIds) add(tid, 1.0)
            }
            if (!c.done || c.placements.isEmpty()) continue
            if (playIn) {
                // Through to the main event.
                val adv = w.comps.firstOrNull { it.season == c.season && it.defKey == c.defKey.removeSuffix(":playin") }
                    ?.entrants?.firstOrNull { it.startsWith("qual:${c.id}:") }?.substringAfterLast(':')?.toIntOrNull() ?: 1
                for (tid in c.placements.take(adv)) add(tid, 1.0)
            } else {
                c.placements.getOrNull(0)?.let { add(it, 3.0) }
                c.placements.getOrNull(1)?.let { add(it, 2.0) }
                if (c.placements.size >= 6) for (tid in c.placements.subList(2, 4)) add(tid, 1.0)
            }
        }
        return pts.mapValues { (l, p) -> p / maxOf(1, entries[l]?.size ?: 1) }
    }

    /** A finished season's points kept with the game's formats (so the coefficient never has to read old events again). */
    fun record(w: World, titleId: String, season: Int) {
        if (season < w.firstSeason) return
        val tf = Formats.of(w, titleId)
        if (tf.coef.keys.any { it.startsWith("$season:") }) return
        val pts = season(w, titleId, season)
        // A season with no international results is kept as zero for every eligible league (so it is not read again).
        val tier1 = field(w, titleId)
        for (l in tier1) tf.coef["$season:${l.id}"] = pts[l.id] ?: 0.0
        for ((l, p) in pts) tf.coef["$season:$l"] = p
    }

    /** A league's points in a season (as recorded, else counted now for the season being played). */
    fun points(w: World, titleId: String, leagueId: Int, season: Int): Double? {
        w.formats[titleId]?.coef?.get("$season:$leagueId")?.let { return it }
        return if (season >= w.season) season(w, titleId, season)[leagueId] else null
    }

    /** The two-year coefficient a league takes into [season]: the two seasons before it. */
    fun coefficient(w: World, titleId: String, leagueId: Int, season: Int): Double =
        (1..YEARS).sumOf { points(w, titleId, leagueId, season - it) ?: 0.0 }

    /** Whether any league of the game has international results to go on before [season]. */
    fun hasResults(w: World, titleId: String, season: Int): Boolean {
        val tf = w.formats[titleId] ?: return false
        return (1..YEARS).any { y -> tf.coef.any { (k, v) -> k.startsWith("${season - y}:") && v > 0 } }
    }

    /** One live pass for the whole report. Never add projection points to the two-year ledger. */
    fun live(w: World, title: String): Map<Int, Double> {
        val current = season(w, title, w.season).toMutableMap()
        val prefix = "${w.season}:"
        w.formats[title]?.coef?.forEach { (k, v) ->
            if (k.startsWith(prefix)) k.removePrefix(prefix).toIntOrNull()?.let { current[it] = v }
        }
        return current
    }

    fun scores(w: World, titleId: String, leagues: List<League>, season: Int): DoubleArray =
        seedScores(w, leagues, DoubleArray(leagues.size) { coefficient(w, titleId, leagues[it].id, season) })

    fun nextScores(w: World, titleId: String, leagues: List<League>, live: Map<Int, Double> = live(w, titleId)): DoubleArray =
        seedScores(w, leagues, DoubleArray(leagues.size) {
            (points(w, titleId, leagues[it].id, w.season - 1) ?: 0.0) + (live[leagues[it].id] ?: 0.0)
        })

    /**
     * What a league is worth when the places go out: its coefficient, and on top of it a part of the average coefficient (of as many leagues as the game
     * has top divisions) for how strong its four best clubs are now and how well known they are, so that a league's skill and reputation count as well as
     * its results ([Wildcard]: the same goes for the clubs it sends there).
     *
     * In a career whose lower leagues have never had an event to score at (saves of builds before [Wildcard]), the strongest of them still contests a
     * first seed at 95% of the average coefficient. Without it only leagues already invited could score.
     */
    private fun seedScores(w: World, leagues: List<League>, coef: DoubleArray): DoubleArray {
        val top = leagues.count { it.tier == 1 }.coerceAtLeast(1)
        val avg = coef.filter { it > 0 }.sortedDescending().take(top).average().takeIf { it > 0 } ?: 1.0
        fun rated(of: (Int) -> Double): List<Double> {
            val v = leagues.map { l -> l.teamIds.filter { senior(w, it) }.map(of).sortedDescending().take(4).average().takeIf { it.isFinite() } ?: 0.0 }
            val lo = v.minOrNull() ?: 0.0; val hi = v.maxOrNull() ?: 1.0
            return v.map { if (hi > lo) (it - lo) / (hi - lo) else 0.5 }
        }
        val strength = rated { w.teams[it].elo }
        val known = rated { w.orgs.getOrNull(w.teams[it].orgId)?.rep ?: 0.0 }
        val debut = if (leagues.indices.any { leagues[it].tier > 1 && coef[it] > 0 }) null else leagues.indices.filter { coef[it] == 0.0 }.maxByOrNull { strength[it] }
        return DoubleArray(leagues.size) { i ->
            if (i == debut) 0.95 * avg else coef[i] + avg * (0.20 + 0.20 * strength[i] + 0.10 * known[i])
        }
    }

    /** A zero floor allows a second seed to beat a first. No vacant club or academy takes a place. */
    internal fun share(w: World, leagues: List<League>, score: DoubleArray, total: Int, cap: (League) -> Int): IntArray =
        allocate(score, total, 0, IntArray(leagues.size) { i ->
            minOf(cap(leagues[i]), leagues[i].teamIds.count { senior(w, it) })
        })

    /** Annual places are separate from the top-division format budget. Older plans have no lower seeds. */
    fun actual(w: World, title: String, key: String, leagues: List<League>, year: Int): IntArray {
        val top = leagues.filter { it.tier == 1 }
        val fallback = Formats.seeds(w, title, key, top)
        return IntArray(leagues.size) { i -> seatsOf(w, title, key, leagues[i].id, year)
            ?: fallback.getOrNull(top.indexOf(leagues[i])) ?: 0 }
    }

    /**
     * [total] places over the leagues by [score] (D'Hondt: each place to the league with the best score per place it
     * would then hold), each at least [min] when there are places enough, at most its cap, the most and the fewest at
     * most [spread] apart. Too few places for everyone: the best-placed leagues get one each.
     */
    fun allocate(score: DoubleArray, total: Int, min: Int, caps: IntArray, spread: Int = 3): IntArray {
        val n = score.size
        val s = IntArray(n)
        if (n == 0 || total <= 0) return s
        val order = score.indices.sortedWith(compareByDescending<Int> { score[it] }.thenBy { it })
        if (min > 0 && total < caps.count { it > 0 } * min) { for (i in order.filter { caps[it] > 0 }.take(total)) s[i] = 1; return s }
        for (i in 0 until n) s[i] = minOf(maxOf(min, 0), caps[i])
        var left = total - s.sum()
        fun spreadOk(i: Int): Boolean {
            val t = s.copyOf().also { it[i]++ }
            val pos = t.filter { it > 0 }
            return pos.max() - pos.min() <= spread
        }
        while (left > 0) {
            var best = -1; var q = Double.NEGATIVE_INFINITY
            for (i in order) {
                if (s[i] >= caps[i] || !spreadOk(i)) continue
                val v = score[i] / (s[i] + 1)
                if (v > q) { q = v; best = i }
            }
            if (best < 0) break
            s[best]++; left--
        }
        // Places no league could take within the spread: the best-placed leagues with room.
        while (left > 0) { val i = order.firstOrNull { s[it] < caps[it] } ?: break; s[i]++; left-- }
        return s
    }

    /**
     * Places for one of a game's events this season from the coefficient: [total] places, at least [min] and at most
     * [cap] a league; null before the leagues have any international results (the calendar's allocation stands).
     */
    fun seats(w: World, titleId: String, key: String, tier1: List<League>, season: Int, total: Int, min: Int, cap: (League) -> Int): IntArray? {
        if (tier1.size < 2 || !hasResults(w, titleId, season)) return null
        val caps = IntArray(tier1.size) { minOf(cap(tier1[it]), tier1[it].teamIds.size).coerceAtLeast(0) }
        return allocate(scores(w, titleId, tier1, season), total, min, caps)
    }

    /** A league's places at an event in a season, as they were shared out (null: before coefficients, or not kept). */
    fun seatsOf(w: World, titleId: String, key: String, leagueId: Int, season: Int): Int? = w.formats[titleId]?.seats?.get("$season:$key:$leagueId")

    /**
     * Before an evolving game's calendar (LoL, MLBB, HoK, Wild Rift) is drawn up: the last season's points are kept, the
     * leagues are ranked on the coefficient and every event's places are shared out again (each event keeps its size).
     * Changes are announced in the news and listed in the Rule changes tab.
     */
    fun reseat(w: World, titleId: String, season: Int, tier1: List<League>) {
        record(w, titleId, season - 2)
        record(w, titleId, season - 1)
        if (tier1.size < 2 || !hasResults(w, titleId, season)) return
        val tf = Formats.of(w, titleId)
        val leagues = field(w, titleId, tier1)
        val score = scores(w, titleId, leagues, season)
        val order = leagues.indices.sortedByDescending { score[it] }
        tf.rank = order.filter { it < tier1.size }.map { leagues[it].id }
        val lines = ArrayList<String>()
        val gain = ArrayList<Int>(); val lose = ArrayList<Int>()
        for (key in Formats.KEYS) {
            val budget = Formats.seeds(w, titleId, key, tier1)
            val total = budget.sum()
            if (total <= 0) continue
            val before = actual(w, titleId, key, leagues, season - 1)
            val after = share(w, leagues, score, total) { Formats.cap(key, it) }.let { if (key == "worlds") Wildcard.seat(it, leagues, score, Wildcard.promoted(w, titleId, season - 1)) else it }
            // Keep the format-review template whole across merges, splits and repeated reseating.
            val template = allocate(score.copyOf(tier1.size), total, 1, IntArray(tier1.size) {
                minOf(Formats.cap(key, tier1[it]), tier1[it].teamIds.size)
            })
            if (template.sum() == total) tier1.forEachIndexed { i, l -> tf.seeds["$key:${l.id}"] = template[i] }
            leagues.forEachIndexed { i, l -> tf.seats["$season:$key:${l.id}"] = after[i] }
            val moved = leagues.indices.filter { before[it] != after[it] }
            if (moved.isEmpty()) continue
            for (i in moved) if (after[i] > before[i]) gain.add(leagues[i].id) else lose.add(leagues[i].id)
            lines.add("${Formats.eventName(titleId, key)}: " + moved.sortedByDescending { after[it] }.joinToString(", ") { i ->
                val d = after[i] - before[i]
                "${leagues[i].short} ${after[i]} (" + (if (d > 0) "+$d" else "$d") + ")"
            })
        }
        val t = Catalogue.get(titleId)
        val table = order.map { leagues[it] }.filter { l -> coefficient(w, titleId, l.id, season) > 0 || Formats.KEYS.any { (seatsOf(w, titleId, it, l.id, season) ?: 0) > 0 } }.mapIndexed { r, l ->
            "${r + 1}. ${l.short} " + String.format(Locale.ROOT, "%.1f", coefficient(w, titleId, l.id, season))
        }.joinToString(", ")
        if (lines.isEmpty()) {
            w.news.add(News(w.day, "${t.short} international places for $season unchanged", "The two-year league coefficient ($table) leaves every league's places at the internationals as they were."))
            return
        }
        val text = "International places for $season from the two-year league coefficient: " + lines.joinToString("; ")
        val id = "${titleId}-${w.season}-coef"
        if (tf.log.none { it.id == id }) tf.log.add(FormatChange(w.season, w.day, "coef", "", text, "Coefficient (the last two seasons' international results per team sent): $table", (gain + lose).distinct(), gain.distinct(), id, season, "effective"))
        w.news.add(News(w.day, "${t.short}: international places for $season", "$text.\nCoefficient: $table.", tier1.flatMap { l -> l.teamIds.take(1) }))
    }
}
