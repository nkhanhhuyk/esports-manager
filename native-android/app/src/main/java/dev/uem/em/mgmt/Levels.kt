package dev.uem.em.mgmt

import dev.uem.em.model.Award
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.World

/**
 * The level clubs and competitions play at. Since 22 December 2026 every region of a game can have a second division (and
 * every nation an amateur league), whose best clubs win most of their games: leaderboards, season awards and legacy
 * points tell a top league from a lower one, an academy league and the rest.
 */
object Levels {
    /** A top league and the events above it. */
    const val TOP = 0
    /** A second division or a qualifier. */
    const val LOWER = 1
    const val ACADEMY = 2
    /** Circuits, national teams, clubs without a league. */
    const val NONE = 3

    fun of(w: World, c: Competition): Int = when {
        c.leagueId >= 0 && w.leagues.getOrNull(c.leagueId)?.academy == true -> ACADEMY
        c.leagueId < 0 && c.circuit.isNotBlank() -> NONE
        c.tier == CompTier.CHALLENGER -> LOWER
        else -> TOP
    }

    /** A club's level today, by its league. */
    fun now(w: World, teamId: Int): Int {
        val lg = w.teams.getOrNull(teamId)?.let { w.leagues.getOrNull(it.leagueId) } ?: return NONE
        return if (lg.academy) ACADEMY else if (lg.tier <= 1) TOP else LOWER
    }

    /**
     * Every club's level in a [season] of a game, by the league splits it played then (a club that has gone up or down
     * since keeps the level it had); a club that played none stands at its level today.
     */
    fun clubs(w: World, titleId: String, season: Int): IntArray {
        val out = IntArray(w.teams.size) { -1 }
        for (i in 0 until w.comps.size) {
            val c = w.comps[i]
            if (c.season != season || c.titleId != titleId || c.leagueId < 0 || c.split <= 0) continue
            val l = of(w, c)
            for (tid in c.teamIds) if (tid in out.indices && (out[tid] < 0 || l < out[tid])) out[tid] = l
        }
        for (i in out.indices) if (out[i] < 0) out[i] = now(w, i)
        return out
    }

    /**
     * The level an award was won at: its competition's; the game's season awards are the top level's. Academy awards
     * from before 22 December 2026 name no competition and are known by their names.
     */
    fun of(w: World, a: Award): Int = w.comps.getOrNull(a.compId)?.let { of(w, it) }
        ?: if (a.name.contains("Academy MVP") || a.name.contains("Rookie of the Season") || a.name.contains("Team of the Season")) ACADEMY else TOP

    /** What an award of a level is worth against a top league's, for a player's standing and legacy. */
    fun weight(level: Int) = when (level) { TOP -> 1.0; LOWER -> 0.35; else -> 0.2 }
}
