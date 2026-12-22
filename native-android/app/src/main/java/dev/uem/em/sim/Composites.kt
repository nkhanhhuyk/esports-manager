package dev.uem.em.sim

import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.titles.Phase
import dev.uem.em.titles.TitleDef

/**
 * Composite skills (the owner, 22 Dec 2026, after ZenGM's composite ratings): a player's attributes combined into the
 * skills a game is played with — for the MOBAs laning phase, teamfighting, objective control, late-game macro,
 * skirmishing and enabling allies; for the shooters firepower, entry, utility, clutch, shot-calling and discipline.
 * Each is a weighted mix of the phase ratings the engines play from (see [Ratings.phaseRating]), in the player's main
 * position with their comfort picks. A speciality is a composite clearly above what players of the same position
 * usually have.
 */
object Composites {
    class Skill(val name: String, val parts: List<Pair<Phase, Double>>, val what: String)

    val MOBA = listOf(
        Skill("Laning phase", listOf(Phase.LANING to 0.7, Phase.SKIRMISH to 0.2, Phase.ECONOMY to 0.1), "wins lanes, trades and farms"),
        Skill("Teamfighting", listOf(Phase.TEAMFIGHT to 0.65, Phase.SURVIVAL to 0.2, Phase.CLUTCH to 0.15), "positions and executes in five-versus-five fights"),
        Skill("Objective control", listOf(Phase.OBJECTIVE to 0.5, Phase.JUNGLE to 0.25, Phase.VISION to 0.25), "sets up and secures the map's neutral objectives"),
        Skill("Late-game macro", listOf(Phase.MACRO to 0.6, Phase.IGL to 0.25, Phase.ECONOMY to 0.15), "rotates, splits the map and closes games"),
        Skill("Skirmishing", listOf(Phase.SKIRMISH to 0.6, Phase.MOVEMENT to 0.2, Phase.CLUTCH to 0.2), "picks fights and wins small engagements"),
        Skill("Enabling", listOf(Phase.SUPPORT to 0.6, Phase.VISION to 0.4), "protects carries, wards and enables allies"),
    )
    val SHOOTER = listOf(
        Skill("Firepower", listOf(Phase.AIM to 0.7, Phase.MOVEMENT to 0.3), "wins duels"),
        Skill("Entry", listOf(Phase.ENTRY to 0.7, Phase.AIM to 0.3), "opens sites and takes first contact"),
        Skill("Utility", listOf(Phase.UTILITY to 0.7, Phase.SUPPORT to 0.3), "lands smokes, flashes and abilities for the team"),
        Skill("Clutch", listOf(Phase.CLUTCH to 0.7, Phase.SURVIVAL to 0.3), "wins rounds alone"),
        Skill("Shot-calling", listOf(Phase.IGL to 0.7, Phase.MACRO to 0.3), "reads the opponent and calls the round"),
        Skill("Discipline", listOf(Phase.ECONOMY to 0.5, Phase.VISION to 0.5), "manages money, holds angles and keeps information"),
    )

    fun skills(t: TitleDef) = if (t.isMoba) MOBA else SHOOTER

    /** The player's composite skills in a position (default: their main one), 1..99 like the attributes. */
    fun of(p: Player, t: TitleDef, roleId: String = p.roles.firstOrNull() ?: t.lineup.first()): DoubleArray {
        val role = t.role(roleId)
        val b = Ratings.base(p, t, role)
        val (tt, r) = Ratings.familiarity(p, t, role)
        val pp = Ratings.charProf(p, t, role)
        return skills(t).map { s -> s.parts.sumOf { (ph, wt) -> wt * Ratings.phaseRating(b, ph.ordinal, tt, r, pp) } / s.parts.sumOf { it.second } }.toDoubleArray()
    }

    /** What the players of a position in a game usually have: the mean composites of the active league players there. */
    fun peers(w: World, t: TitleDef, roleId: String): DoubleArray {
        val n = skills(t).size
        val sum = DoubleArray(n)
        var count = 0
        for (team in w.teams) {
            if (team.titleId != t.id || team.nationalOf.isNotEmpty() || team.leagueId < 0) continue
            for (pid in team.roster) {
                val p = w.players.getOrNull(pid) ?: continue
                if (p.retired || p.roles.firstOrNull() != roleId) continue
                val c = of(p, t, roleId)
                for (i in 0 until n) sum[i] += c[i]
                count++
            }
        }
        return DoubleArray(n) { if (count > 0) sum[it] / count else 0.0 }
    }

    /**
     * The player's specialities: composites at least four points above the position's usual level (up to three, the
     * clearest first), and the composites well below it.
     */
    fun specialities(mine: DoubleArray, peers: DoubleArray, t: TitleDef): Pair<List<String>, List<String>> {
        val sk = skills(t)
        val diff = mine.indices.map { it to mine[it] - peers[it] }
        val strong = diff.filter { it.second >= 4.0 && peers[it.first] > 0 }.sortedByDescending { it.second }.take(3).map { sk[it.first].name }
        val weak = diff.filter { it.second <= -6.0 && peers[it.first] > 0 }.sortedBy { it.second }.take(2).map { sk[it.first].name }
        return strong to weak
    }
}
