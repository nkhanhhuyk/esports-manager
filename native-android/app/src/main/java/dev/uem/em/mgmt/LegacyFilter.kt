package dev.uem.em.mgmt

import dev.uem.em.comp.Ecosystem
import dev.uem.em.core.Dates
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Player
import dev.uem.em.model.Staff
import dev.uem.em.model.World
import dev.uem.em.model.anyLine
import dev.uem.em.titles.Catalogue

/**
 * The Filter of the GOAT rankings and the Halls of Fame (players and coaches): a league, a nation and a competition,
 * each optional ("None") and combinable.
 *
 * * **League**: only what was won and played in that league's own competitions (its splits, playoffs and the events
 *   it runs) counts: trophies, awards, games, seasons and so the legacy score.
 * * **Competition**: every edition of one competition (its play-in counted with it), and only that.
 * * **League and competition**: that competition while playing for a club of that league that season (e.g. LCK
 *   players at Worlds). Real titles before the save count when the club's name is one of the league's clubs.
 * * **Nation**: players from that country (born there or by family, not naturalised) with their whole careers; with a
 *   league or competition, their records there.
 *
 * Membership of a Hall of Fame does not change: the filter narrows its members and ranks them by the filtered score.
 * Real legends who retired before the save have no recorded nationality, so a nation filter leaves them out.
 */
object LegacyFilter {
    /** -1 / blank: that part of the filter is not used. */
    class Filter(val leagueId: Int = -1, val nation: String = "", val series: String = "") {
        val scoped get() = leagueId >= 0 || series.isNotEmpty()
        val active get() = scoped || nation.isNotEmpty()
    }

    /** One choice of a dropdown: [key] the series key (competitions) or the league id; [name] without the game's tag. */
    class Option(val key: String, val label: String, val titleId: String, val name: String = label)

    /** A row of the players' tables: a player of this world, or a real legend who retired before the save. */
    class Row(val p: Player?, val legend: HistoryBook.Legend?, val name: String, val titleId: String, val score: Legacy.Score,
              val trophies: Int, val awards: Int, val games: Int, val wins: Int, val ratingSum: Double, val status: String) {
        val rating get() = if (games > 0) ratingSum / games else 0.0
        val winPct get() = if (games > 0) wins * 100.0 / games else 0.0
    }

    /**
     * A row of the coaches' tables: [titles] won (as head coach or other coaching staff); [seasons] in the filter's scope:
     * coaching a club that took part (in the save) or reaching a final there (real careers before the save).
     */
    class CoachRow(val s: Staff, val score: Legacy.Score, val titles: Int, val seasons: Int)

    // ------------------------------------------------------------------------------------------- choices

    /** The competition a filter names: every edition across seasons, the play-in counted with its main event. */
    fun series(c: Competition): String = Ecosystem.defKey(c).removeSuffix(":playin")

    /** A league's own season competition (the League filter covers those, so the Competition list leaves them out). */
    private fun isSplit(c: Competition) = c.tier == CompTier.LEAGUE && c.leagueId >= 0

    /** A league's own competitions: its splits and playoffs, and its regional finals (the last road to the world championship). */
    private fun ofLeague(c: Competition, leagueId: Int) = c.leagueId == leagueId || (c.leagueId < 0 && Ecosystem.defKey(c).endsWith(":rf:L$leagueId"))

    private fun cancelled(c: Competition) = c.name.endsWith("(cancelled)")

    /** Competitions to choose from (newest edition's name without its year), the biggest first. */
    fun competitions(w: World, titleId: String?): List<Option> {
        val latest = LinkedHashMap<String, Competition>()
        for (c in w.comps) {
            if ((titleId != null && c.titleId != titleId) || cancelled(c) || isSplit(c)) continue
            val k = series(c)
            val cur = latest[k]
            // Name the series after its newest main event (not its play-in).
            if (cur == null || c.season > cur.season || (c.season == cur.season && cur.defKey.endsWith(":playin") && !c.defKey.endsWith(":playin"))) latest[k] = c
        }
        fun tierRank(t: CompTier) = when (t) { CompTier.WORLDS -> 0; CompTier.INTERNATIONAL -> 1; CompTier.LEAGUE -> 2; CompTier.CHALLENGER -> 3; CompTier.CUSTOM -> 4 }
        val sorted = latest.entries.sortedWith(compareBy<Map.Entry<String, Competition>> { if (titleId == null) Catalogue.IDS.indexOf(it.value.titleId) else 0 }
            .thenBy { tierRank(it.value.tier) }.thenBy { if (it.value.circuit.isNotBlank()) 1 else 0 }.thenByDescending { it.value.prestige }.thenBy { it.value.name })
        val labels = sorted.map { (_, c) -> label(c) }
        val counts = labels.groupingBy { it }.eachCount()
        return sorted.mapIndexed { i, (k, c) ->
            var l = labels[i]
            if ((counts[l] ?: 0) > 1) l += " (${w.leagues.getOrNull(c.leagueId)?.short ?: c.region.ifBlank { k.substringAfter(':') }})"
            Option(k, if (titleId == null) "${Catalogue.get(c.titleId).short} · $l" else l, c.titleId, l)
        }
    }

    private fun label(c: Competition): String {
        val n = c.name.removeSuffix(" (cancelled)").replace(Regex("\\b(19|20)\\d\\d\\b"), "").replace(Regex("\\s+"), " ").trim().trim('-', '·', ' ')
        return if (c.defKey.endsWith(":playin")) "$n (with play-in)" else n.ifBlank { c.short }
    }

    /** Leagues to choose from (top tier first, academies last). */
    fun leagues(w: World, titleId: String?): List<Option> =
        w.leagues.filter { titleId == null || it.titleId == titleId }
            .sortedWith(compareBy<dev.uem.em.model.League> { if (titleId == null) Catalogue.IDS.indexOf(it.titleId) else 0 }.thenBy { if (it.academy) 1 else 0 }.thenBy { it.tier }.thenBy { it.name })
            .map { Option("${it.id}", if (titleId == null) "${Catalogue.get(it.titleId).short} · ${it.name}" else it.name, it.titleId, it.name) }

    /** Nations with at least one player or coach of these games (codes), sorted by the country's name. */
    fun nations(w: World, titleId: String?): List<String> {
        val set = HashSet<String>()
        for (p in w.players) if (titleId == null || p.titleId == titleId) set.addAll(origins(p))
        for (s in w.staff) if ((titleId == null || s.titleId == titleId) && s.nat.isNotBlank()) set.add(s.nat)
        return set.filter { it.isNotBlank() }.sortedBy { dev.uem.em.data.GameData.countries[it]?.name ?: it }
    }

    /** The countries a player is from: the first nationality and any held by birth or family (naturalised ones left out). */
    fun origins(p: Player): List<String> {
        val nats = p.nats()
        if (nats.size <= 1) return nats
        val naturalised = p.natVia.split(',').mapNotNull { e -> e.trim().takeIf { it.contains(":n") }?.substringBefore(':') }.toSet()
        return nats.filterIndexed { i, cc -> i == 0 || cc !in naturalised }
    }

    fun fromNation(p: Player, nation: String) = nation.isEmpty() || nation in origins(p)

    /** "Best Vietnamese players in the LCK", "Best LCK players at Worlds" and the like, or null with no filter. */
    fun describe(w: World, f: Filter, compLabel: String?, coaches: Boolean): String? {
        if (!f.active) return null
        val who = if (coaches) "coaches" else "players"
        val nation = f.nation.takeIf { it.isNotEmpty() }?.let { dev.uem.em.data.GameData.countries[it]?.name ?: it }
        val league = w.leagues.getOrNull(f.leagueId)?.short
        val sb = StringBuilder("Best ")
        if (nation != null) sb.append("$who from $nation") else if (league != null && compLabel != null) sb.append("$league $who") else sb.append(who)
        if (league != null && (compLabel == null || nation != null)) sb.append(if (compLabel == null) " in the $league" else " of $league clubs")
        if (compLabel != null) sb.append(" at $compLabel")
        return sb.toString()
    }

    // ------------------------------------------------------------------------------------------- scope

    /**
     * What counts under a league / competition filter: the competitions in scope, each club's league by season (from
     * the leagues' own competitions), and the real events before the save that match.
     */
    class Scope(val w: World, val f: Filter) {
        private val league = w.leagues.getOrNull(f.leagueId)
        /** (season, club) → league, from the clubs that played the leagues' own competitions that season. */
        private val clubLeague = HashMap<Long, Int>()
        val comps: List<Competition>
        /** Real events (before the save) in scope, and the club names of the league for league + competition. */
        private val pastEvents: Set<HistoryBook.Event>
        private val leagueClubKeys: Set<String>

        init {
            if (f.leagueId >= 0 && f.series.isNotEmpty())
                for (c in w.comps) if (c.tier == CompTier.LEAGUE && c.leagueId >= 0) for (t in c.teamIds) clubLeague[key(c.season, t)] = c.leagueId
            comps = if (!f.scoped) emptyList() else w.comps.filter { c ->
                !cancelled(c) && (f.series.isEmpty() || series(c) == f.series) && (f.series.isNotEmpty() || ofLeague(c, f.leagueId))
            }
            pastEvents = if (!f.scoped || w.fictional) emptySet() else {
                // A competition's real past: world championships and the internationals the records name (MSI, Masters...);
                // a league's: its own titles. Other competitions have none on record.
                val rep = if (f.series.isNotEmpty()) (comps.filter { !it.defKey.endsWith(":playin") }.maxByOrNull { it.season } ?: comps.maxByOrNull { it.season })
                        ?.takeIf { it.tier == CompTier.WORLDS || it.tier == CompTier.INTERNATIONAL }
                    else w.comps.filter { it.leagueId == f.leagueId && it.tier == CompTier.LEAGUE }.maxByOrNull { it.season }
                if (rep == null) emptySet()
                else java.util.Collections.newSetFromMap(java.util.IdentityHashMap<HistoryBook.Event, Boolean>()).also { s ->
                    s.addAll(HistoryBook.forComp(rep, w.leagues.getOrNull(rep.leagueId)?.short ?: league?.short))
                }
            }
            leagueClubKeys = if (league == null || f.series.isEmpty() || w.fictional) emptySet() else {
                val ids = HashSet<Int>(league.teamIds)
                for ((k, lg) in clubLeague) if (lg == league.id) ids.add((k and 0xFFFFFFFFL).toInt())
                for (t in w.teams) if (t.leagueId == league.id) ids.add(t.id)
                HistoryBook.teamKeys(ids.mapNotNull { w.teams.getOrNull(it) }.flatMap { t -> listOf(t.name, t.short) + (w.orgs.getOrNull(t.orgId)?.let { listOf(it.name, it.short) } ?: emptyList()) })
            }
        }

        private val compIds: java.util.BitSet = java.util.BitSet().also { b -> comps.forEach { b.set(it.id) } }

        /** Whether [c] is one of the scope's competitions. */
        fun inScope(c: Competition) = c.id >= 0 && compIds.get(c.id)

        private fun key(season: Int, team: Int) = (season.toLong() shl 32) or (team.toLong() and 0xFFFFFFFFL)

        /** A club's league in a season (its current league when it played no league that season). */
        fun leagueOf(season: Int, team: Int): Int = clubLeague[key(season, team)] ?: (w.teams.getOrNull(team)?.leagueId ?: -1)

        /** Whether [team]'s result in [c] counts (c already one of [comps]). */
        fun counts(c: Competition, team: Int): Boolean =
            f.leagueId < 0 || f.series.isEmpty() || (if (c.leagueId >= 0) c.leagueId == f.leagueId else leagueOf(c.season, team) == f.leagueId)

        /** Whether an award counts: one tied to a competition in scope; with a league only, also that league's season awards. */
        fun award(a: dev.uem.em.model.Award): Boolean {
            val c = w.comps.getOrNull(a.compId)
            if (c != null) return inScope(c) && counts(c, a.teamId)
            // Awards without a competition: the game's season awards (no league), or an academy league's by its name.
            val lg = league ?: return false
            if (f.series.isNotEmpty() || !lg.academy || a.titleId != lg.titleId) return false
            val label = if (lg.short.contains("Academy")) lg.short else "${lg.short} Academy"
            return a.name.startsWith("${lg.short} ") || a.name.startsWith("$label ")
        }

        /** Whether a real honour before the save counts (titles and finals of matching events; awards never). */
        fun past(h: HistoryBook.Past): Boolean = h.ev != null && pastEvent(h.ev, h.team)

        fun pastEvent(ev: HistoryBook.Event, team: String): Boolean =
            ev in pastEvents && (f.leagueId < 0 || f.series.isEmpty() || HistoryBook.teamMatch(leagueClubKeys, team))
    }

    /** One player's record in scope. */
    private class Tally { var games = 0; var wins = 0; var rating = 0.0; var ach = 0.0; var trophies = 0; var awards = 0; val seasons = HashSet<Int>(4); val byTitle = HashMap<String, Double>(2) }

    private fun tallies(sc: Scope): HashMap<Int, Tally> {
        val out = HashMap<Int, Tally>()
        val w = sc.w
        for (c in sc.comps) {
            val win = if (c.done && c.placements.isNotEmpty()) c.placements[0] else -1
            val main = !c.defKey.endsWith(":playin")
            val pts = Legacy.trophyPts(c.tier, c.prestige)
            for ((pid, st) in c.pstats) {
                if (st.gp <= 0 || !sc.counts(c, st.teamId)) continue
                val t = out.getOrPut(pid) { Tally() }
                t.games += st.gp; t.wins += st.w; t.rating += st.r; t.seasons.add(c.season)
                if (main && st.teamId == win) { t.ach += pts; t.trophies++; t.byTitle.merge(c.titleId, pts, Double::plus) }
            }
        }
        for (i in 0 until w.awards.size) {
            val a = w.awards[i]
            if (a.playerId < 0 || !sc.award(a)) continue
            val t = out.getOrPut(a.playerId) { Tally() }
            val pts = Legacy.awardPts(a.name)
            t.ach += pts; if (!a.name.contains("runner-up")) t.awards++
            t.byTitle.merge(a.titleId, pts, Double::plus)
        }
        return out
    }

    // ------------------------------------------------------------------------------------------- players

    /**
     * The players' GOAT ranking ([hofMin] null) or Hall of Fame (members with a legacy of [hofMin]+, retired), filtered.
     * At most [limit] rows, best first.
     */
    fun players(w: World, titleId: String?, f: Filter, hofMin: Double?, limit: Int = 200): List<Row> {
        val hof = hofMin != null
        val start = Legacy.index(w).start
        val sc = if (f.scoped) Scope(w, f) else null
        val tal = if (sc != null) tallies(sc) else null
        val rows = ArrayList<Row>()
        for (i in 0 until w.players.size) {
            val p = w.players[i]
            if (titleId != null && p.titleId != titleId && !p.stats.anyLine { _, ti, _ -> ti == titleId }) continue
            if (!fromNation(p, f.nation)) continue
            val past = HistoryBook.of(w, p)
            if (p.stats.isEmpty() && p.awards.isEmpty() && past.isEmpty()) continue
            if (hof && !(p.retired || (p.teamId < 0 && p.stats.isEmpty()))) continue
            val full = if (hof || sc == null) Legacy.of(w, p) else null
            if (hof && full!!.total < hofMin!!) continue
            if (sc == null) {
                // Trophy and award counts, games and ratings are filled in below for the rows shown only.
                rows.add(Row(p, null, p.handle, p.titleId, full!!, 0, 0, 0, 0, 0.0, ""))
            } else {
                val t = tal!![p.id]
                val pastIn = past.filter { it.year < start && sc.past(it) }
                if (t == null && pastIn.isEmpty()) continue
                rows.add(Row(p, null, p.handle, p.titleId, scoped(p, t, pastIn), (t?.trophies ?: 0) + pastIn.count { it.trophy }, t?.awards ?: 0,
                    t?.games ?: 0, t?.wins ?: 0, t?.rating ?: 0.0, status(w, p)))
            }
        }
        // Real legends who retired before the save (no nationality on record: left out by a nation filter).
        if (!w.fictional && f.nation.isEmpty()) for (l in HistoryBook.absent(w, titleId)) {
            val full = Legacy.ofLegend(l)
            if (hof && full.total < hofMin!!) continue
            val status = "retired before the save (${l.firstYear}–${l.lastYear})"
            if (sc == null) rows.add(Row(null, l, l.handle, l.titleId, full, l.titles, l.honours.count { !it.trophy && !it.final }, 0, 0, 0.0, status))
            else {
                val pastIn = l.honours.filter { sc.past(it) }
                if (pastIn.isEmpty()) continue
                val ach = pastIn.sumOf { it.pts }
                val longevity = (pastIn.maxOf { it.year } - pastIn.minOf { it.year } + 1).coerceIn(1, 15) * 1.5
                rows.add(Row(null, l, l.handle, l.titleId, Legacy.Score(ach, 0.0, longevity, 0.0, ach + longevity, mapOf(l.titleId to ach), ach),
                    pastIn.count { it.trophy }, 0, 0, 0, 0.0, status))
            }
        }
        rows.sortByDescending { it.score.total }
        val top = if (rows.size > limit) ArrayList(rows.subList(0, limit)) else rows
        // Whole careers' trophies, awards, games and ratings for the unscoped tables (only for the rows shown).
        return if (sc != null) top else top.map { r ->
            val p = r.p ?: return@map r
            val (tr, aw) = Legacy.counts(w, p)
            var g = 0; var wins = 0; var rs = 0.0
            for (l in p.stats) { g += l.gp; wins += l.w; rs += l.ratingSum }
            Row(p, null, r.name, r.titleId, r.score, tr, aw, g, wins, rs, status(w, p))
        }
    }

    /** The legacy score of a player's record in scope, made the way [Legacy] makes a whole career's. */
    private fun scoped(p: Player, t: Tally?, past: List<HistoryBook.Past>): Legacy.Score {
        val pastPts = past.sumOf { it.pts }
        val ach = (t?.ach ?: 0.0) + pastPts
        val by = HashMap<String, Double>()
        t?.byTitle?.let { by.putAll(it) }
        for (h in past) by.merge(h.titleId, h.pts, Double::plus)
        // Peak: the best season peak among the seasons in scope (recorded from the season it was first kept).
        var peakCa = 0
        t?.seasons?.forEach { s -> Peaks.of(p, s)?.let { if (it > peakCa) peakCa = it } }
        val peak = ((peakCa - 55).coerceAtLeast(0)) * 0.6
        val pastYears = if (past.isEmpty()) 0 else (past.maxOf { it.year } - past.minOf { it.year } + 1).coerceAtMost(15)
        val longevity = ((t?.seasons?.size ?: 0) + pastYears) * 1.5
        val volume = (t?.games ?: 0) / 40.0
        return Legacy.Score(ach, peak, longevity, volume, ach + peak + longevity + volume, by, pastPts)
    }

    fun status(w: World, p: Player): String =
        if (p.retired) "retired ${p.retiredSeason}" else p.teamId.takeIf { it >= 0 }?.let { w.teams[it].short } ?: if (p.stats.isEmpty()) "retired before the save" else "free agent"

    // ------------------------------------------------------------------------------------------- coaches

    /**
     * The coaches' GOAT ranking ([hofMin] null) or Hall of Fame (retired with a legacy of [hofMin]+), filtered. A coach
     * counts in a league or competition with the titles won there and the seasons coaching a club that took part.
     */
    fun coaches(w: World, titleId: String?, f: Filter, hofMin: Double?, limit: Int = 200): List<CoachRow> {
        val idx = Staffing.titles(w)
        val sc = if (f.scoped) Scope(w, f) else null
        // Clubs that took part in the scope: club → (season, first day, last day) of each edition (with league +
        // competition, only the league's clubs).
        val played = HashMap<Int, ArrayList<IntArray>>()
        if (sc != null) for (c in sc.comps) {
            val end = maxOf(c.endDay, c.startDay)
            for (t in c.teamIds) if (sc.counts(c, t)) played.getOrPut(t) { ArrayList(2) }.add(intArrayOf(c.season, c.startDay, end))
        }
        val out = ArrayList<CoachRow>()
        for (s in Staffing.coaches(w, titleId)) {
            if (f.nation.isNotEmpty() && s.nat != f.nation) continue
            val hs = Staffing.honours(w, s, idx)
            val full = Staffing.legacy(w, s, hs)
            if (hofMin != null && !(full.total >= hofMin && (s.retired || (s.teamId < 0 && s.spells.isEmpty() && s.past.isNotEmpty())))) continue
            if (sc == null) { out.add(CoachRow(s, full, hs.count { it.trophy }, 0)); continue }
            val mine = hs.filter { h ->
                if (h.past) HistoryBook.eventNamed(h.titleId, h.season, h.label.substringBefore(" (runner-up)").substringBefore(" (coaching staff)"))?.let { sc.pastEvent(it, h.team) } == true
                else w.comps.getOrNull(h.compId)?.let { c -> sc.inScope(c) && sc.counts(c, h.teamId) } == true
            }
            // Seasons coaching a club while it played in the scope.
            val seasons = HashSet<Int>()
            for (sp in s.spells) {
                if (sp.role !in Staffing.COACHING) continue
                val to = if (sp.to < 0) Int.MAX_VALUE else sp.to
                for (e in played[sp.teamId] ?: continue) if (sp.from <= e[2] && to >= e[1]) seasons.add(e[0])
            }
            if (mine.isEmpty() && seasons.isEmpty()) continue
            val ach = mine.sumOf { it.pts }
            val past = mine.filter { it.past }
            val pastYears = if (past.isEmpty()) 0 else (past.maxOf { it.season } - past.minOf { it.season } + 1).coerceAtMost(15)
            val longevity = (seasons.size + pastYears) * 1.2
            val peak = ((s.quality - 60).coerceAtLeast(0.0)) * 0.4
            // Shown: seasons with a record there (in the save, coaching a club that took part; before it, a final reached).
            out.add(CoachRow(s, Legacy.Score(ach, peak, longevity, 0.0, ach + peak + longevity, mine.groupBy { it.titleId }.mapValues { (_, v) -> v.sumOf { it.pts } }, past.sumOf { it.pts }),
                mine.count { it.trophy }, seasons.size + past.map { it.season }.filter { it !in seasons }.distinct().size))
        }
        out.sortByDescending { it.score.total }
        return if (out.size > limit) out.subList(0, limit).toList() else out
    }
}
