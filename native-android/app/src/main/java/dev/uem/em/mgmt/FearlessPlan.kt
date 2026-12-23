package dev.uem.em.mgmt

import dev.uem.em.comp.Fearless
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

object FearlessPlan {
    data class Seat(val player: Int, val role: String, val open: List<String>, val blocked: List<String>) {
        fun shortBy(remaining: Int) = (remaining - open.size).coerceAtLeast(0)
    }
    data class Plan(val seats: List<Seat>, val used: List<String>, val remaining: Int)

    fun plan(w: World, t: TitleDef, lineup: List<Int>, locked: Set<String>, games: List<GameRecord>,
             side: Int, bestOf: Int): Plan {
        val lanes = dev.uem.em.titles.LaneFit.now(w, t)
        val seats = t.lineupRoles.mapIndexedNotNull { i, role ->
            val p = w.players.getOrNull(lineup.getOrNull(i) ?: -1) ?: return@mapIndexedNotNull null
            val best = p.profChar.keys.filter { (p.profChar[it] ?: 0.0) >= 60 && t.charIndex[it]?.let { c -> lanes.plays(c, role) } == true }
                .sortedByDescending { p.profChar[it] }
            Seat(p.id, role.short, best.filterNot { it in locked }, best.filter { it in locked })
        }
        val used = games.flatMap { it.lines }.filter { it.team == side }.map { it.charId }.filter { it.isNotEmpty() }.distinct()
        return Plan(seats, used, (bestOf - games.size).coerceAtLeast(0))
    }

    fun prepare(w: World, f: Fixture, side: Int): Plan {
        val t = Catalogue.get(f.titleId)
        val state = w.live?.takeIf { it.fixtureId == f.id }
        val games = state?.games.orEmpty()
        val played = Array(2) { HashSet<String>() }
        for (g in games) for (line in g.lines) if (line.charId.isNotEmpty()) played[line.team].add(line.charId)
        val mode = Fearless.played(t, w.comps[f.compId])
        val locked = Fearless.locks(mode, played[0], played[1], games.flatMap { it.bans }.toSet())
        val team = w.teams[if (side == 0) f.a else f.b]
        val lineup = state?.lineups?.takeIf { it.size == 2 * t.teamSize }
            ?.drop(side * t.teamSize)?.take(t.teamSize) ?: team.lineup
        return plan(w, t, lineup, locked[side], games, side, f.bestOf)
    }
}
