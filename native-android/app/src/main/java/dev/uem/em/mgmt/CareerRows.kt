package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.Player
import dev.uem.em.model.World

/**
 * A player's career timeline in the save: the recorded moves, plus a row for every club, academy or amateur side they
 * played for without joining it. A day's stand-in (an unsigned player who fills a seat for one match, see
 * sim.Subs.standIns) records no move, so such teams were in the player's Clubs table but missing from the timeline.
 * National, all-star and select squads are not clubs and stay out (they have their own pages).
 */
object CareerRows {
    /** A timeline row: a move ([games] 0), or a season's stand-in games for a team (dated by its first event that season). */
    class Row(val season: Int, val day: Int, val teamId: Int, val type: String, val games: Int = 0)

    const val STAND_IN = "stand-in"

    /** Moves whose entry names the club left: afterwards the player belongs to no club. */
    private val LEAVES = setOf("released", "contract ended", "retired")

    fun of(w: World, p: Player): List<Row> {
        // The moves in the order they happened (several on a day keep their order).
        val moves = p.career.withIndex().sortedWith(compareBy({ it.value.day }, { it.index })).map { it.value }
        val rows = moves.mapTo(ArrayList()) { Row(it.season, it.day, it.teamId, it.type) }
        val first = moves.minOfOrNull { it.season }
        val members = HashMap<Int, Set<Int>>()
        for (line in p.stats) {
            if (line.gp <= 0 || line.teamId < 0) continue
            if (first != null && line.season < first) continue
            val team = w.teams.getOrNull(line.teamId) ?: continue
            if (team.nationalOf.isNotEmpty()) continue
            if (line.teamId in members.getOrPut(line.season) { teamsIn(w, p, moves, line.season) }) continue
            rows.add(Row(line.season, firstDay(w, p, line.season, line.teamId), line.teamId, STAND_IN, line.gp))
        }
        return rows.withIndex().sortedWith(compareBy({ it.value.day }, { it.index })).map { it.value }
    }

    /**
     * The teams the player belonged to in a season: the one they started it at (after the moves of earlier seasons), every
     * team a move of the season names, and their team now for the current season. A move to a club makes it theirs; a
     * release, a contract's end, a retirement or a move to no team leaves them without one.
     */
    private fun teamsIn(w: World, p: Player, moves: List<dev.uem.em.model.CareerEntry>, season: Int): Set<Int> {
        var cur = -1
        for (e in moves) if (e.season < season) cur = if (e.teamId < 0 || e.type in LEAVES) -1 else e.teamId
        val out = HashSet<Int>()
        if (cur >= 0) out.add(cur)
        for (e in moves) if (e.season == season && e.teamId >= 0) out.add(e.teamId)
        if (season == w.season && p.teamId >= 0) out.add(p.teamId)
        return out
    }

    /** The day of the first event of the season in which the player played for the team (else 1 January). */
    private fun firstDay(w: World, p: Player, season: Int, teamId: Int): Int =
        w.comps.asSequence().filter { it.season == season && it.pstats[p.id]?.teamId == teamId }.minOfOrNull { it.startDay }
            ?: Dates.day(season, 1, 1)
}
