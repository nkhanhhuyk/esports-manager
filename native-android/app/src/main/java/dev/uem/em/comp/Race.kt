package dev.uem.em.comp

import dev.uem.em.model.Competition
import dev.uem.em.model.League
import dev.uem.em.model.World

/**
 * The qualification race of a league toward its game's world championship, read from the season's actual
 * routes (the Worlds entry rules, regional finals, play-in and the best-of-the-rest invitational) and the
 * circuit points, not from a second set of standings. Statuses are distinct: a berth earned, a route still
 * open, a projection (labelled as one) or out. Points mode has a clinch / elimination check against the
 * most points still available; placings mode waits for the last split's playoffs.
 */
object Race {
    class Row(val teamId: Int, val points: Int, val status: String, val detail: String, val good: Boolean?)

    private fun comp(w: World, season: Int, key: String) = w.comps.firstOrNull { it.season == season && it.defKey == key }

    /** Most circuit points a team can still earn this season (events not finished yet). */
    fun maxRemaining(w: World, league: League, season: Int): Int {
        var r = 0.0
        for (c in w.comps) {
            if (c.season != season || c.titleId != league.titleId || c.done || c.circuitPoints.isEmpty()) continue
            if (c.leagueId >= 0 && c.leagueId != league.id) continue
            r += (c.circuitPoints.firstOrNull() ?: 0) * Season.splitWeight(c.split)
        }
        return r.toInt()
    }

    /** The next event that awards this league's teams circuit points, and its points for 1st, 2nd and last place. */
    fun nextEvent(w: World, league: League, season: Int): Triple<Competition, Double, Double>? {
        val c = w.comps.filter { it.season == season && it.titleId == league.titleId && !it.done && it.circuitPoints.isNotEmpty() && (it.leagueId == league.id || it.leagueId < 0) }.minByOrNull { it.startDay } ?: return null
        val wt = Season.splitWeight(c.split)
        return Triple(c, (c.circuitPoints.firstOrNull() ?: 0) * wt, (c.circuitPoints.getOrNull(1) ?: 0) * wt)
    }

    /**
     * The race, optionally under a what-if: [bonus] adds circuit points to teams (a hypothetical result, computed
     * here only — nothing is written to the world). Results already decided are not changed by it.
     */
    fun league(w: World, league: League, season: Int, bonus: Map<Int, Double> = emptyMap()): List<Row> {
        val t = league.titleId
        val worlds = comp(w, season, "$t:worlds") ?: return emptyList()
        val pi = comp(w, season, "$t:worlds:playin")
        val rf = comp(w, season, "$t:rf:L${league.id}")?.takeIf { !it.name.endsWith("(cancelled)") }
        val rest = comp(w, season, "$t:dcgi")
        val pts = HashMap(Progress.circuitPoints(w, season, t)).also { m -> for ((k, v) in bonus) m[k] = (m[k] ?: 0.0) + v }
        val teams = league.teamIds.filter { w.teams[it].active }.sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo })
        val rule = worlds.entrants.firstOrNull { it.startsWith("circuit:${league.id}:") }
            ?: pi?.entrants?.firstOrNull { it.startsWith("pseed:${worlds.id}:${league.id}:") }?.split(':')?.let { "circuit:${league.id}:${it[4]}:0:99:${it.getOrElse(5) { "placings" }}" }
            ?: return wild(w, league, season, teams) { (pts[it] ?: 0.0).toInt() } ?: teams.map { Row(it, (pts[it] ?: 0.0).toInt(), "No Worlds route", "${league.short} has no place at ${worlds.short} this season", false) }
        val places = rule.split(':')[2].toInt()
        val points = rule.split(':').getOrNull(5) == "points"
        fun p(tid: Int) = (pts[tid] ?: 0.0).toInt()
        if (places == 0 && league.id !in Season.bonusLeagues(w, worlds)) wild(w, league, season, teams, ::p)?.let { return it }
        // Worlds (or its play-in) has its entrants: the ledger says it all.
        val started = worlds.status != 0 || (pi != null && pi.status != 0)
        // The coefficient gave this league nothing: only a team that wins one of the year's internationals earns it a place.
        if (!started && places == 0 && league.id !in Season.bonusLeagues(w, worlds)) {
            val left = worlds.entrants.mapNotNull { r -> r.split(':').takeIf { it[0] == "winregion" }?.getOrNull(1)?.toIntOrNull()?.let { w.comps.getOrNull(it) } }.filter { !it.done }
            val none = "${league.short} has no place of its own at ${worlds.short} this season"
            return teams.map { if (left.isEmpty()) Row(it, p(it), "No Worlds route", none, false)
                else Row(it, p(it), "No place yet", "$none. One of its teams winning ${left.joinToString(" or ") { c -> c.short }} would earn it one", null) }
        }
        if (started) return teams.map { tid ->
            val main = worlds.entries.firstOrNull { it.teamId == tid && it.status == "in" }
            val play = pi?.entries?.firstOrNull { it.teamId == tid && it.status == "in" }
            when {
                main != null -> Row(tid, p(tid), "Main-stage berth", Ecosystem.whyText(w, main), true)
                play != null -> Row(tid, p(tid), "Play-In berth", Ecosystem.whyText(w, play) + if (pi?.done == true) (if (tid in worlds.teamIds) " — through to the main event" else " — out in the play-in") else "", true)
                rest != null && tid in rest.teamIds -> Row(tid, p(tid), "Best of the Rest", "Plays ${rest.short}", null)
                rf != null && tid in rf.teamIds -> Row(tid, p(tid), "Eliminated", "Lost in ${rf.short}", false)
                rest != null && rest.status == 0 -> Row(tid, p(tid), "Best-of-the-Rest eligible", "Missed ${worlds.short}; ${rest.short} places go by circuit points", null)
                else -> Row(tid, p(tid), "Eliminated", "Did not reach ${worlds.short}", false)
            }
        }
        // Splits over: the direct places are known; regional finals may still be running.
        val order = Progress.leagueOrder(w, worlds, league, rule)
        val direct = order ?: Progress.leagueOrder(w, worlds, league, rule, directOnly = true)
        if (direct != null) return teams.map { tid ->
            val e = direct.firstOrNull { it.teamId == tid }
            when {
                e != null && (e.src < 0 || e.src != rf?.id) -> Row(tid, p(tid), "Locked", e.how, true)
                e != null -> Row(tid, p(tid), "LCQ-qualified", e.how, true)
                rf != null && tid in rf.teamIds -> Row(tid, p(tid), if (rf.done) "Eliminated" else "LCQ eligible", if (rf.done) "Out in ${rf.short}" else "Plays ${rf.short} for a remaining place", if (rf.done) false else null)
                rf != null && rf.status == 0 -> Row(tid, p(tid), "Awaiting decisions", "${rf.short} entrants are the next teams on circuit points after the direct places", null)
                else -> Row(tid, p(tid), "Best-of-the-Rest eligible", "Missed the Worlds places", null)
            }
        }
        // Season running: projections from today's points table (labelled), and a clinch / elimination check in points mode.
        val rem = maxOf(0, maxRemaining(w, league, season) - (if (bonus.isNotEmpty()) (nextEvent(w, league, season)?.second ?: 0.0).toInt() else 0))
        val d = Formats.direct(places)
        val lcqN = if (rf != null || places - d > 0) minOf(w.formats[league.titleId]?.rfTeams?.takeIf { it > 0 } ?: 6, teams.size - d) else 0
        return teams.mapIndexed { i, tid ->
            val mine = p(tid)
            val cut = teams.getOrNull(places)?.let { p(it) } ?: 0          // first team outside the places
            val lastIn = teams.getOrNull(places - 1)?.let { p(it) } ?: 0
            when {
                points && i < places && mine - cut > rem -> Row(tid, mine, "Locked", "Clinched on points: ${mine - cut} ahead of the cut with at most $rem still available", true)
                points && i >= places && lastIn - mine > rem && i >= places + lcqN -> Row(tid, mine, "Eliminated", "${lastIn - mine} behind the cut with at most $rem still available", false)
                !points && i < d -> Row(tid, mine, "Awaiting decisions", "The last split's playoffs decide the direct places (projected in the race)", null)
                i < places -> Row(tid, mine, if (points) "Direct berth (projected)" else "Conditional", if (points) "Inside the top $places on points today" else "In range for a place beyond the playoff ones", null)
                i < places + lcqN -> Row(tid, mine, "LCQ eligible (projected)", "The next ${lcqN} on points after the direct places play the regional finals", null)
                else -> Row(tid, mine, "Still mathematically alive", "${dev.uem.em.core.counted(rem, "point")} still available; best of the rest if they miss out", null)
            }
        }
    }

    /** The race of a league without a place at the world championship, for its places at the Wildcard Championship (null: it has none there either). */
    private fun wild(w: World, league: League, season: Int, teams: List<Int>, p: (Int) -> Int): List<Row>? {
        val c = Wildcard.of(w, league.titleId, season) ?: return null
        val n = Wildcard.seats(w, league.titleId, season)[league.id] ?: return null
        if (c.status != 0) return teams.map { tid ->
            val e = c.entries.firstOrNull { it.teamId == tid && it.status == "in" }
            if (e != null) Row(tid, p(tid), "${c.short} place", Ecosystem.whyText(w, e), true) else Row(tid, p(tid), "Eliminated", "Did not reach ${c.short}", false)
        }
        val direct = Formats.direct(n)
        val what = "${Formats.directText(direct)} of the last split" + if (n > direct) ", then the best on circuit points" else ""
        val last = w.comps.filter { it.season == season && it.leagueId == league.id && it.split > 0 }.maxByOrNull { it.split }
        if (last == null || !last.done) return teams.map { Row(it, p(it), "Still open", "${league.short} sends ${dev.uem.em.core.counted(n, "club")} to ${c.short}: $what", null) }
        val order = (last.placements.toList() + teams).distinct().filter { it in teams && w.teams[it].parentId < 0 }
        return teams.map { tid ->
            val i = order.indexOf(tid)
            val place = last.placements.indexOf(tid)
            val how = if (place >= 0) "${dev.uem.em.core.ordinal(place + 1)} in ${last.short}" else "Not in ${last.short}"
            if (i in 0 until direct) Row(tid, p(tid), "In line", "$how: ${c.short} starts ${dev.uem.em.core.Dates.short(c.startDay)}", true)
            else if (n > direct && i >= 0) Row(tid, p(tid), "Still open", "$how: the last place goes by circuit points", null)
            else Row(tid, p(tid), "Eliminated", "$how: outside the places for ${c.short}", false)
        }
    }

    /** The leagues with a place at a season's Wildcard Championship. */
    fun wildLeagues(w: World, titleId: String, season: Int): List<League> =
        Wildcard.of(w, titleId, season)?.let { Wildcard.seats(w, titleId, season).keys.mapNotNull { id -> w.leagues.getOrNull(id) } }.orEmpty()

    /** The leagues below the top division that have a place of their own at a season's world championship (its play-in counts). */
    fun below(w: World, titleId: String, season: Int): List<League> {
        val worlds = comp(w, season, "$titleId:worlds") ?: return emptyList()
        val ids = LinkedHashSet<Int>()
        for (r in worlds.entrants + comp(w, season, "$titleId:worlds:playin")?.entrants.orEmpty()) {
            val p = r.split(':')
            val (id, places) = when (p[0]) { "circuit" -> p[1] to p[2]; "pseed" -> p[2] to p[4]; else -> continue }
            if ((places.toIntOrNull() ?: 0) > 0) id.toIntOrNull()?.let { ids.add(it) }
        }
        ids.addAll(Season.bonusLeagues(w, worlds))
        return ids.mapNotNull { w.leagues.getOrNull(it) }.filter { it.tier > 1 }
    }

    /** The league's world championship and its routes, for headings. */
    fun worldsOf(w: World, titleId: String, season: Int): Competition? = comp(w, season, "$titleId:worlds")
}
