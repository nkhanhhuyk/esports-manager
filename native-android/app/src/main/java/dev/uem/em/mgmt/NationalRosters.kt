package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.SquadArchive
import dev.uem.em.model.Team
import dev.uem.em.model.World

/**
 * Everyone a national team (or an all-star or select squad) called up, season by season: the players of every squad
 * its selectors named (kept or packed: [SquadArchive]), everyone on its roster at each event it played (stand-ins
 * included), the squad of an event under way, and anyone who played for it. The team page's past rosters list them all
 * (the owner, 17 Dec 2026: "put all the players that were called up for each yr, not just the final roster"); before,
 * a season showed the roster of its last event only.
 */
object NationalRosters {
    /** A player's season with the team: squads that named them, events they were on the roster for, and whether they played. */
    class Line(val playerId: Int, val named: Int, val events: Int, val played: Boolean)

    /** The season a squad counts for: its event's season (a squad named in December can be for next season's event). */
    fun season(w: World, compId: Int, day: Int) = w.comps.getOrNull(compId)?.season ?: Dates.year(day)

    /**
     * Season → the players called up that season (in the order they were first called up). [played]: season → the
     * players with games for the team that season (from their stats; the page has them already).
     */
    fun bySeason(w: World, team: Team, played: Map<Int, Collection<Int>> = emptyMap()): Map<Int, List<Line>> {
        class Acc { var named = 0; var events = 0; var played = false }
        val out = HashMap<Int, LinkedHashMap<Int, Acc>>()
        fun at(season: Int, pid: Int) = out.getOrPut(season) { LinkedHashMap() }.getOrPut(pid) { Acc() }
        // Squads named, oldest first.
        for (sp in SquadArchive.all(w, team.id)) { val s = season(w, sp.compId, sp.day); for (pid in sp.players) at(s, pid).named++ }
        // Each event's roster (who was in the squad when it ended, stand-ins included).
        for (h in team.history) if (h.compId >= 0) for (pid in h.roster) at(h.season, pid).events++
        // An event under way.
        if (team.roster.isNotEmpty()) {
            val s = w.comps.getOrNull(team.squadFor)?.season ?: w.season
            for (pid in team.roster) { val a = at(s, pid); if (a.events == 0 && a.named == 0) a.named = 1 }
        }
        for ((s, ids) in played) for (pid in ids) at(s, pid).played = true
        return out.mapValues { (_, m) -> m.map { (pid, a) -> Line(pid, a.named, a.events, a.played) } }
    }

    /** The events a team played in [season] (its history lines, in order). */
    fun events(team: Team, season: Int) = team.history.filter { it.compId >= 0 && it.season == season }
}
