package dev.uem.em.mgmt

import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

/**
 * What keeps one club from winning its league for ever (30 Dec 2026). In a career played to 2034 the best club had won 43 % of a first league's titles,
 * about as in real leagues, but some small leagues had one winner for seven years (20 of 21 titles in one, 17 of 21 in another): their champions kept
 * stars eleven points better than the rest of the league. Nobody could sign them, because the clubs of the league above were taken for weaker: a club
 * that beats the same six opponents every week climbs the ratings as far as a world champion.
 *
 *  - a club of a higher league can always ask for a lower league's players ([above]);
 *  - a player far too good for the league he plays in ([outgrown]) wants to win in a better one, and lets his contract run out more often;
 *  - when one club has won the last three titles, its rivals look for better players more often ([chase]);
 *  - a win everybody expected lifts a team less than one nobody did (Development.weekly).
 */
object LeagueBalance {
    /** Points of ability above a league's average starter from which a lower league becomes too small for a player; [FULL] and more: far too small. */
    private const val START = 5.0
    private const val FULL = 10.0

    /** What was worked out today (about a hundred leagues; asked for by every player every week). */
    private class Today(w: World) {
        val world = WeakReference(w)
        val day = w.day
        val level = ConcurrentHashMap<Int, Double>()
        val ruler = ConcurrentHashMap<Int, Int>()
    }
    @Volatile private var memo: Today? = null
    private fun today(w: World): Today = memo?.takeIf { it.day == w.day && it.world.get() === w } ?: Today(w).also { memo = it }

    /** Average ability of the players in a league's lineups (0: nobody yet). */
    fun level(w: World, leagueId: Int): Double = today(w).level.getOrPut(leagueId) {
        var sum = 0.0; var n = 0
        for (id in w.leagues.getOrNull(leagueId)?.teamIds.orEmpty()) {
            val t = w.teams.getOrNull(id) ?: continue
            if (t.active) for (pid in t.lineup) w.players.getOrNull(pid)?.let { sum += it.ca; n++ }
        }
        if (n == 0) 0.0 else sum / n
    }

    /** The club that won a league's last three titles (-1: nobody did). */
    fun ruler(w: World, leagueId: Int): Int = today(w).ruler.getOrPut(leagueId) {
        var club = -1; var n = 0
        for (c in w.comps.asReversed()) {
            if (c.leagueId != leagueId || !c.done || c.placements.isEmpty()) continue
            val first = c.placements.first()
            if (n == 0) club = first else if (first != club) return@getOrPut -1
            if (++n == 3) return@getOrPut club
        }
        -1
    }

    /** Whether [a] plays in a higher league than [b] (academy leagues are nobody's step up). */
    fun above(w: World, a: Team, b: Team): Boolean {
        val x = w.leagues.getOrNull(a.leagueId) ?: return false
        val y = w.leagues.getOrNull(b.leagueId) ?: return false
        return a.parentId < 0 && !x.academy && x.tier < y.tier
    }

    /** How far a player has outgrown the lower league [team] plays in: 0 (belongs there, or it is a first league) to 1. */
    fun outgrown(w: World, p: Player, team: Team): Double {
        val l = w.leagues.getOrNull(team.leagueId) ?: return 0.0
        if (l.tier < 2 || l.academy || team.parentId >= 0) return 0.0
        val level = level(w, l.id)
        return if (level <= 0) 0.0 else ((p.ca - level - START) / (FULL - START)).coerceIn(0.0, 1.0)
    }

    /** How much more often a club looks for better players because another one keeps winning its league. */
    fun chase(w: World, team: Team): Double = if (team.leagueId >= 0 && ruler(w, team.leagueId).let { it >= 0 && it != team.id }) 1.6 else 1.0

    /** Share of a result's effect on the mood that depends on how surprising it was. */
    const val SURPRISE = 0.6

    /** What a result does to a team's mood, in wins between equals (+1 / -1): a favourite's win less, a lost one more. [chance]: its chance of winning beforehand. */
    fun mood(won: Boolean, chance: Double): Double = (if (won) 1.0 else -1.0) * (1 - SURPRISE) + ((if (won) 1.0 else 0.0) - chance) * 2 * SURPRISE
}
