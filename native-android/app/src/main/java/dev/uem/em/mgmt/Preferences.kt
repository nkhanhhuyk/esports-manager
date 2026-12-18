package dev.uem.em.mgmt

import dev.uem.em.data.GameData
import dev.uem.em.model.*

/** Save-local preferences, inferred from play. No extra schedule or relationship state. */
object Preferences {
    fun favourite(w: World, p: Player): Team? {
        // Most appearances in a single club season, keeping the earlier row on a tie.
        var best: Team? = null
        var games = 0
        p.stats.forEachHead { _, title, team, gp ->
            val t = w.teams.getOrNull(team)
            if (title == p.titleId && gp > games && t != null && t.nationalOf.isEmpty() && t.kind.isEmpty()) {
                games = gp
                best = t
            }
        }
        return best
    }

    fun region(p: Player, favourite: Team?, priorities: IntArray): String =
        if (favourite != null && priorities[2] > priorities[8]) favourite.region else GameData.regionOf(p.nat)

    /** A familiar face from the same archived squad, with no relationship management. */
    fun familiar(w: World, p: Player, club: Team?): Player? {
        val season = club?.history?.lastOrNull { p.id in it.roster } ?: return null
        for (id in season.roster) {
            val other = w.players.getOrNull(id) ?: continue
            if (other.id != p.id && !other.retired && other.titleId == p.titleId) return other
        }
        return null
    }

    fun adjust(w: World, p: Player, team: Team, priorities: IntArray, parts: DoubleArray) {
        val fav = favourite(w, p) ?: return
        if (fav.id == team.id) parts[2] = minOf(100.0, parts[2] + 12)
        if (team.region == region(p, fav, priorities)) parts[8] = maxOf(parts[8], 70.0)
        val familiar = familiar(w,p,fav) ?: return
        if (familiar.teamId == team.id) parts[7] = minOf(100.0, parts[7] + 6)
    }
}
