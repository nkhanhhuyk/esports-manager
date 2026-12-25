package dev.uem.em.mgmt

import dev.uem.em.model.*
import dev.uem.em.sim.Lineups

/** Pure selection against the players actually playing, including mid-series substitutions. */
object Leadership {
    private val leadership = Attrs.idx("leadership")
    private val calling = Attrs.idx("shotcalling")
    private val communication = Attrs.idx("communication")

    fun skill(p: Player, captain: Boolean): Double {
        val primary = if (captain) leadership else calling
        val secondary = if (captain) Attrs.COMPOSURE else communication
        return .7 * p.attrs[primary] + .3 * p.attrs[secondary]
    }

    fun pick(w: World, team: Team, lineup: List<Int>, captain: Boolean): Player? {
        val chosen = if (captain) team.captain else team.caller
        var best: Player? = null
        var high = -1.0
        for (id in lineup) {
            val p = w.players.getOrNull(id) ?: continue
            if (!Lineups.available(w, p, team)) continue
            if (id == chosen) return p
            val rating = skill(p,captain)
            if (rating > high) { best=p; high=rating }
        }
        return best
    }

    fun assign(w: World, team: Team, captain: Boolean, id: Int): Boolean {
        if (!w.isUserTeam(team.id) || !Roles.handles(w,"lineups")) return false
        if (id != -1 && (id !in team.roster || w.players[id].retired)) return false
        if (captain) team.captain = id else team.caller = id
        return true
    }

    /** A captain cushions a losing week, never turning it into a win. */
    fun support(w: World, team: Team, losses: Int): Double {
        if (losses <= 0) return 0.0
        val p = pick(w,team,team.lineup,true) ?: return 0.0
        return minOf(2,losses) * .30 * skill(p,true).coerceIn(0.0,100.0) / 100
    }

    fun coordination(w: World, team: Team, lineup: List<Int>): Double {
        val p = pick(w,team,lineup,false) ?: return 1.0
        return 1.0 + ((skill(p,false) - 65) * .00012).coerceIn(-.005,.005)
    }
}
