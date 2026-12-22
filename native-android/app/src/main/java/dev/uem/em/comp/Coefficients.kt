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
 * Places go out by D'Hondt on the coefficient (smoothed a little toward the average and by the game's following in the
 * region, so one lucky run is not everything): leagues of similar standing end up with the same number — the top three
 * on three each, or the top two on four, the next three on two and the last on one — the most and the fewest at most
 * three apart, every league at least one place when there are places enough (the event's size, set by its format,
 * decides how many there are). The game's ranking of its leagues (which seeds go straight to the main event, which to
 * a play-in) follows the same order.
 */
object Coefficients {
    const val YEARS = 2

    /** The internationals that count and their weight (a play-in counts with its main event). */
    fun weight(c: Competition): Double? = when (c.defKey.substringAfter(':', "").removeSuffix(":playin")) {
        "fs" -> 1.0; "msi" -> 1.25; "worlds" -> 1.5; else -> null
    }

    /** The event family a competition belongs to ("fs", "msi", "worlds"), or null. */
    private fun family(c: Competition): String? = c.defKey.substringAfter(':', "").removeSuffix(":playin").takeIf { it == "fs" || it == "msi" || it == "worlds" }

    /**
     * One season's points per top league of a game (league id → points per team sent), from the internationals played
     * so far that season.
     */
    fun season(w: World, titleId: String, season: Int): Map<Int, Double> {
        val pts = HashMap<Int, Double>()
        val entries = HashMap<Int, MutableSet<String>>()
        fun leagueOf(c: Competition, tid: Int): Int {
            val e = c.entries.firstOrNull { it.teamId == tid && it.status == "in" }
            val l = (if (e != null) Ecosystem.entryLeague(w, e) else -1).takeIf { it >= 0 } ?: w.teams.getOrNull(tid)?.leagueId ?: -1
            val lg = w.leagues.getOrNull(l) ?: return -1
            // A lower league's team counts for the top league above it.
            return if (lg.tier == 1) lg.id else w.leagues.getOrNull(lg.upperId)?.takeIf { it.tier == 1 }?.id ?: -1
        }
        for (c in w.comps) {
            if (c.titleId != titleId || c.season != season || c.status == 0) continue
            val wt = weight(c) ?: continue
            val fam = family(c) ?: continue
            val playIn = c.defKey.endsWith(":playin")
            val teams = c.teamIds.toList()
            if (teams.isEmpty()) continue
            val league = teams.associateWith { leagueOf(c, it) }
            for ((tid, l) in league) if (l >= 0) entries.getOrPut(l) { HashSet() }.add("$fam|$tid")
            fun add(tid: Int, v: Double) { val l = league[tid] ?: leagueOf(c, tid); if (l >= 0) pts.merge(l, v * wt, Double::plus) }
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
        // A season with no international results is kept as zero for every top league (so it is not read again).
        val tier1 = Formats.tier1(w, titleId)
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

    /** The leagues' standing for places: the coefficient, smoothed toward the average and by the game's following in the region. */
    fun scores(w: World, titleId: String, tier1: List<League>, season: Int): DoubleArray {
        val coef = DoubleArray(tier1.size) { coefficient(w, titleId, tier1[it].id, season) }
        val avg = coef.average().takeIf { it > 0 } ?: 1.0
        val str = tier1.map { Season.leagueStrength(it) }
        val lo = str.minOrNull() ?: 0.0; val hi = str.maxOrNull() ?: 1.0
        return DoubleArray(tier1.size) { i -> coef[i] + 0.35 * avg + 0.25 * avg * (if (hi > lo) (str[i] - lo) / (hi - lo) else 0.5) }
    }

    /** Scores for next season's places as the coefficient stands now (last season and this season so far). */
    fun nextScores(w: World, titleId: String, tier1: List<League>): DoubleArray {
        val coef = DoubleArray(tier1.size) { (points(w, titleId, tier1[it].id, w.season - 1) ?: 0.0) + (points(w, titleId, tier1[it].id, w.season) ?: 0.0) }
        val avg = coef.average().takeIf { it > 0 } ?: 1.0
        val str = tier1.map { Season.leagueStrength(it) }
        val lo = str.minOrNull() ?: 0.0; val hi = str.maxOrNull() ?: 1.0
        return DoubleArray(tier1.size) { i -> coef[i] + 0.35 * avg + 0.25 * avg * (if (hi > lo) (str[i] - lo) / (hi - lo) else 0.5) }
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
        if (total < n * maxOf(1, min)) { for (i in order.take(total)) s[i] = 1; return s }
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
        val score = scores(w, titleId, tier1, season)
        tf.rank = tier1.indices.sortedWith(compareByDescending<Int> { score[it] }.thenBy { it }).map { tier1[it].id }
        val lines = ArrayList<String>()
        val gain = ArrayList<Int>(); val lose = ArrayList<Int>()
        for (key in Formats.KEYS) {
            val before = Formats.seeds(w, titleId, key, tier1)
            val total = before.sum()
            if (total <= 0) continue
            val min = if (key == "fs" && total < tier1.size) 0 else 1
            val after = seats(w, titleId, key, tier1, season, total, min) { Formats.cap(key, it) } ?: continue
            tier1.forEachIndexed { i, l -> tf.seeds["$key:${l.id}"] = after[i]; tf.seats["$season:$key:${l.id}"] = after[i] }
            val moved = tier1.indices.filter { before[it] != after[it] }
            if (moved.isEmpty()) continue
            for (i in moved) if (after[i] > before[i]) gain.add(tier1[i].id) else lose.add(tier1[i].id)
            lines.add("${Formats.eventName(titleId, key)}: " + tier1.indices.sortedByDescending { after[it] }.joinToString(", ") { i ->
                val d = after[i] - before[i]
                "${tier1[i].short} ${after[i]}" + (if (d > 0) " (+$d)" else if (d < 0) " ($d)" else "")
            })
        }
        val t = Catalogue.get(titleId)
        val table = tf.rank.mapNotNull { id -> tier1.firstOrNull { it.id == id } }.mapIndexed { r, l ->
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
