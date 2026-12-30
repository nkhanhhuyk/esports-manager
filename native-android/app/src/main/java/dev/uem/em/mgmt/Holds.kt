package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World

/**
 * One season with a new club before another move. A player who joins a club from outside (a free-agent signing,
 * a transfer, a trade, a pre-contract, a cover signing) cannot be sold or traded on until [HOLD_DAYS] have passed:
 * a whole season, so a player signed in a window can move again at the same window a year later, and anyone
 * signed in between waits for the first window after that. AI clubs also keep such a player rather than release
 * them (no sign-and-release loops).
 *
 * Not held: academy products. Youth intake, and young players (21 or under) who join an academy without ever
 * having played for a professional senior team, can be sold straight from the academy or right after a
 * promotion. Moves inside an organisation (promotion, demotion, call-ups, loans and their return) neither start
 * nor end a hold, so a senior player parked in the academy keeps the hold of the original signing.
 *
 * This is a rule of the simulation only: the game does not explain it to the player (a club simply does not sell).
 */
object Holds {
    const val HOLD_DAYS = 330

    fun held(w: World, p: Player) = p.lockUntil > w.day

    /** Has the player ever been on a senior professional (not academy, development or national) team in this save? */
    private fun playedSenior(w: World, p: Player): Boolean = p.career.any { e ->
        val t = w.teams.getOrNull(e.teamId) ?: return@any false
        t.kind.isEmpty() && t.nationalOf.isEmpty() && !Academies.isAcademy(t)
    }

    /** A player joins [team] from outside its organisation (call before the joining career entry is added). */
    fun onJoin(w: World, p: Player, team: Team) {
        p.joinedDay = w.day
        val prospect = Academies.isAcademy(team) && Dates.ageAt(p.birth, w.day) <= 21 && !playedSenior(w, p)
        p.lockUntil = if (prospect) 0 else w.day + HOLD_DAYS
    }

    /** Joining types that bring a player in from outside the organisation (career entries). */
    private val JOINS = setOf("signed", "transferred", "traded", "pre-contract", "signed after trial", "free agent", ExpansionDraft.TAKEN)

    /**
     * Older saves (before holds): players who joined their club from outside less than a season ago get the
     * hold they would have had, from the day of that signing. Run on every load; already-set holds are kept.
     */
    fun migrate(w: World) {
        for (p in w.players) {
            if (p.lockUntil != 0 || p.teamId < 0 || p.retired) continue
            val team = w.teams.getOrNull(p.teamId) ?: continue
            if (team.kind.isNotEmpty() || team.nationalOf.isNotEmpty()) continue
            val e = p.career.lastOrNull { it.teamId == p.teamId } ?: continue
            if (e.type !in JOINS || w.day - e.day >= HOLD_DAYS) continue
            val before = p.career.subList(0, p.career.lastIndexOf(e))
            val prospect = Academies.isAcademy(team) && Dates.ageAt(p.birth, e.day) <= 21 && before.none { x -> w.teams.getOrNull(x.teamId)?.let { it.kind.isEmpty() && it.nationalOf.isEmpty() && !Academies.isAcademy(it) } == true }
            if (!prospect) p.lockUntil = e.day + HOLD_DAYS
        }
    }
}
