package dev.uem.em.mgmt

import dev.uem.em.model.CompTier
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.model.forEachHead
import dev.uem.em.titles.Catalogue

/**
 * Honours and the legacy ("GOAT") score, as in the web version: prestige-weighted achievements,
 * peak ability, longevity and volume. Achievements stay with the title they were won in.
 */
object Legacy {
    /** [team] names the team for honours from before the save ([past]); in-game honours have [compId] / [teamId], and an award the name of its [event]. */
    class Honour(val season: Int, val titleId: String, val label: String, val compId: Int, val teamId: Int, val pts: Double, val trophy: Boolean, val team: String = "", val past: Boolean = false, private val event: String = "") {
        /** The year it was won in, for lists ("KeSPA Cup All-Pro First Team" at the KeSPA Cup 2026, which counts for the season 2027). */
        val year: Int get() = yearOf(event.ifEmpty { label }, season)
    }
    /** The year an event was played in: a cup of December counts for the next season in the records of real events and in a career's first one ("KeSPA Cup 2025", season 2026). */
    fun yearOf(name: String, season: Int): Int = if ("${season - 1}" in name && "$season" !in name) season - 1 else season
    /** Legacy needed for a player's Hall of Fame place (retired). */
    const val HOF = 60.0

    /** [pastPts]: the part of the achievements from real history before the save. */
    class Score(val achievements: Double, val peak: Double, val longevity: Double, val volume: Double, val total: Double, val byTitle: Map<String, Double>, val pastPts: Double = 0.0)

    internal fun trophyPts(tier: CompTier, prestige: Int) = when (tier) {
        CompTier.WORLDS -> 12.0
        CompTier.INTERNATIONAL -> 5.0 + prestige / 20.0
        CompTier.LEAGUE -> 2.0 + prestige / 40.0
        CompTier.CHALLENGER -> 0.8
        CompTier.CUSTOM -> 0.5 + prestige / 80.0 // user-created events count little toward legacy
    }

    /** An award's legacy points: a second division's or an academy league's award is worth a part of a top league's. */
    internal fun awardPts(w: World, a: dev.uem.em.model.Award): Double = awardPts(a.name) * Levels.weight(Levels.of(w, a))

    private fun awardPts(name: String) = SplitAwards.pts(name) ?: when {
        name.contains("Season MVP") -> 6.0
        name.contains("MVP") -> 5.0
        name.contains("Player of the Year") -> 3.0
        name.contains("All-Pro") -> 2.5
        name.contains("Rookie") -> 2.0
        else -> 1.0
    }

    /** Competitions won (with the player in the winning team's games) and individual awards, newest first. */
    fun honours(w: World, p: Player): List<Honour> {
        val out = ArrayList<Honour>()
        for (i in 0 until w.comps.size) {
            val c = w.comps[i]
            if (!c.done || c.placements.isEmpty() || c.defKey.endsWith(":playin")) continue
            val s = c.pstats[p.id] ?: continue
            if (s.gp > 0 && s.teamId == c.placements[0]) out.add(Honour(c.season, c.titleId, c.name, c.id, s.teamId, trophyPts(c.tier, c.prestige), true))
        }
        for (i in 0 until w.awards.size) { val a = w.awards[i]; if (a.playerId == p.id) out.add(Honour(a.season, a.titleId, a.name, a.compId, a.teamId, awardPts(w, a), false, event = w.comps.getOrNull(a.compId)?.name.orEmpty())) }
        // Real titles, finals and awards from before the save (HistoryBook): a legend's career counts from day one.
        val start = firstSeason(w)
        for (h in HistoryBook.of(w, p)) if (h.year < start)
            out.add(Honour(h.year, h.titleId, h.label, -1, -1, h.pts, h.trophy, h.team, past = true))
        return out.sortedWith(compareByDescending<Honour> { it.year }.thenByDescending { it.pts })
    }

    fun of(w: World, p: Player, honours: List<Honour>): Score {
        val past = honours.filter { it.past }
        return score(p, honours.sumOf { it.pts }, honours.groupBy { it.titleId }.mapValues { (_, v) -> v.sumOf { it.pts } },
            past.sumOf { it.pts }, past.minOfOrNull { it.season }, past.maxOfOrNull { it.season })
    }

    /** A player's legacy from the season's tally of every player's honours (one pass over the competitions, cached). */
    fun of(w: World, p: Player): Score {
        val ix = index(w)
        val t = ix.tallies[p.id]
        val past = HistoryBook.of(w, p).filter { it.year < ix.start }
        val by = HashMap<String, Double>()
        t?.byTitle?.let { by.putAll(it) }
        for (h in past) by.merge(h.titleId, h.pts, Double::plus)
        val pastPts = past.sumOf { it.pts }
        return score(p, (t?.ach ?: 0.0) + pastPts, by, pastPts, past.minOfOrNull { it.year }, past.maxOfOrNull { it.year })
    }

    /** Trophies and individual honours (runner-up finishes from before the save left out), as the legacy tables count them. */
    fun counts(w: World, p: Player): Pair<Int, Int> {
        val ix = index(w)
        val t = ix.tallies[p.id]
        val past = HistoryBook.of(w, p).filter { it.year < ix.start }
        return ((t?.trophies ?: 0) + past.count { it.trophy }) to ((t?.awards ?: 0) + past.count { !it.trophy && !it.final })
    }

    private fun score(p: Player, ach: Double, by: Map<String, Double>, pastPts: Double, pastFirst: Int?, pastLast: Int?): Score {
        val peakCa = (p.caHistory.maxOrNull()?.toDouble() ?: 0.0).coerceAtLeast(p.ca)
        val peak = ((peakCa - 55).coerceAtLeast(0.0)) * 0.6
        // Seasons played in the save, plus the real career before it (first to last year with a final reached).
        val pastYears = if (pastFirst == null || pastLast == null) 0 else (pastLast - pastFirst + 1).coerceAtMost(15)
        var played = 0; var last = Int.MIN_VALUE; var games = 0; var ordered = true
        // Season lines are kept in season order: count each season once (a set only if they are not).
        p.stats.forEachHead { season, _, _, gp -> games += gp; if (season < last) ordered = false; if (season != last) { played++; last = season } }
        if (!ordered) { val seen = HashSet<Int>(); p.stats.forEachHead { season, _, _, _ -> seen.add(season) }; played = seen.size }
        val seasons = pastYears + played
        val longevity = seasons * 1.5
        val volume = games / 40.0
        return Score(ach, peak, longevity, volume, ach + peak + longevity + volume, by, pastPts)
    }

    /** One player's in-save honours added up. */
    class Tally { var ach = 0.0; var trophies = 0; var awards = 0; val byTitle = HashMap<String, Double>(2) }
    class Index(val tallies: Map<Int, Tally>, val start: Int)
    private class Cached(val world: java.lang.ref.WeakReference<World>, val stamp: Long, val index: Index)
    @Volatile private var cached: Cached? = null

    private fun firstSeason(w: World): Int { var m = Int.MAX_VALUE; for (i in 0 until w.comps.size) m = minOf(m, w.comps[i].season); return m }

    /**
     * Every player's in-save trophies and awards, in one pass over the finished competitions (their packed stats read in
     * place) and the awards; kept until the day, the awards or the calendar change. Safe off the main thread.
     */
    fun index(w: World): Index {
        val stamp = w.day.toLong() * 1_000_003L + w.awards.size * 7_919L + w.comps.size
        cached?.let { if (it.world.get() === w && it.stamp == stamp) return it.index }
        val out = HashMap<Int, Tally>()
        for (i in 0 until w.comps.size) {
            val c = w.comps[i]
            if (!c.done || c.placements.isEmpty() || c.defKey.endsWith(":playin")) continue
            val win = c.placements[0]
            val pts = trophyPts(c.tier, c.prestige)
            c.pstats.forEachHead { pid, team, gp ->
                if (gp > 0 && team == win) { val t = out.getOrPut(pid) { Tally() }; t.ach += pts; t.trophies++; t.byTitle.merge(c.titleId, pts, Double::plus) }
            }
        }
        for (i in 0 until w.awards.size) {
            val a = w.awards[i]
            if (a.playerId < 0) continue
            val t = out.getOrPut(a.playerId) { Tally() }
            val pts = awardPts(w, a)
            t.ach += pts; if (!a.name.contains("runner-up")) t.awards++
            t.byTitle.merge(a.titleId, pts, Double::plus)
        }
        val ix = Index(out, firstSeason(w))
        cached = Cached(java.lang.ref.WeakReference(w), stamp, ix)
        return ix
    }

    /** Drop the cached tally (a world closed). */
    fun forget() { cached = null }

    private val CLOSE = listOf(Triple("lol", "wildrift", 0.9), Triple("mlbb", "hok", 0.82), Triple("mlbb", "wildrift", 0.8), Triple("hok", "wildrift", 0.8), Triple("lol", "dota2", 0.72), Triple("cs2", "valorant", 0.72))
    private val SUB = mapOf("mlbb" to "mobile-moba", "hok" to "mobile-moba", "wildrift" to "mobile-moba", "lol" to "pc-moba", "dota2" to "pc-moba", "valorant" to "tactical-fps", "cs2" to "tactical-fps")

    /** How closely two titles are related (familiarity transfers by this). */
    /** Legacy of a real-history player who is not in this world (retired before the save): achievements and career length only. */
    fun ofLegend(l: HistoryBook.Legend): Score {
        val ach = l.points
        val longevity = (l.lastYear - l.firstYear + 1).coerceIn(1, 15) * 1.5
        return Score(ach, 0.0, longevity, 0.0, ach + longevity, mapOf(l.titleId to ach), ach)
    }

    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        CLOSE.firstOrNull { (x, y, _) -> (x == a && y == b) || (x == b && y == a) }?.let { return it.third }
        if (SUB[a] == SUB[b]) return 0.75
        val ma = Catalogue.get(a).isMoba
        val mb = Catalogue.get(b).isMoba
        return if (ma == mb) 0.68 else 0.2
    }

    fun similarityLabel(s: Double) = when {
        s >= 1 -> "Same title"
        s >= 0.8 -> "Very closely related"
        s >= 0.65 -> "Same genre, similar subgenre"
        s >= 0.35 -> "Same genre, different subgenre"
        else -> "Different genres"
    }
}
