package dev.uem.em.mgmt

import dev.uem.em.model.Competition
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.model.forEachHead
import dev.uem.em.titles.Catalogue

/**
 * The players a competition was won with, in position order (the owner, 23 Dec 2026: the champions "and the roster that
 * won", for every league and competition since the save began as for the real history before it).
 */
object Champions {
    /** [starters]: who played most in each position, in the game's order; [subs]: everyone else who played, most games first. */
    class Squad(val starters: List<Int>, val subs: List<Int>) { val all get() = starters + subs }

    /** A player's positions in a game (before a change of game: the ones they had there). */
    fun rolesIn(p: Player, titleId: String): List<String> =
        if (p.titleId == titleId) p.roles else p.path?.gameChange?.let { if (it.from == titleId) it.roles else if (it.to == titleId) listOf(it.role) else null }.orEmpty()

    /** Everyone who played for [team] in the competition (the champion, unless another team is asked for). */
    fun squad(w: World, c: Competition, team: Int = c.placements.firstOrNull() ?: -1): Squad {
        val games = ArrayList<Pair<Int, Int>>()
        if (team >= 0) c.pstats.forEachHead { id, t, gp -> if (t == team && gp > 0 && id in w.players.indices) games.add(id to gp) }
        return arrange(w, c.titleId, games)
    }

    /** Players (with their games) in position order: first everyone in their main position, then whoever fills a gap. */
    fun arrange(w: World, titleId: String, games: List<Pair<Int, Int>>): Squad {
        val lineup = Catalogue.get(titleId).lineup
        val left = games.sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenBy { it.first }).toMutableList()
        fun roles(pid: Int) = rolesIn(w.players[pid], titleId)
        val slots = IntArray(lineup.size) { -1 }
        for ((k, role) in lineup.withIndex()) left.firstOrNull { roles(it.first).firstOrNull() == role }?.let { slots[k] = it.first; left.remove(it) }
        for ((k, role) in lineup.withIndex()) if (slots[k] < 0) (left.firstOrNull { role in roles(it.first) } ?: left.firstOrNull())?.let { slots[k] = it.first; left.remove(it) }
        return Squad(slots.filter { it >= 0 }, left.map { it.first })
    }

    /** The recorded winners of a real event in position order: the position in that year's roster, else the player's own. */
    fun ordered(e: HistoryBook.Event, people: Map<String, Player>): List<String> {
        val lineup = Catalogue.get(e.titleId).lineup
        val then = PastRosters.of(e.titleId, e.winner).firstOrNull { it.year == e.year }?.players.orEmpty().associate { HistoryBook.norm(it.handle) to it.role }
        fun place(h: String): Int {
            val k = HistoryBook.norm(h)
            val role = then[k]?.takeIf { it in lineup } ?: people[k]?.let { rolesIn(it, e.titleId).firstOrNull() }
            return lineup.indexOf(role).let { if (it < 0) lineup.size else it }
        }
        return e.winners.sortedBy { place(it) }
    }
}
