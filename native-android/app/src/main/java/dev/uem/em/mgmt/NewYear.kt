package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.LineupFit
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue

/**
 * A club's squad as it will stand on 1 January (idea NF124, approved 25 Dec 2026): who stays, who comes back from a loan, who has
 * agreed to join and who leaves are facts; what the manager wants to try on top (a renewal, a signing, somebody from the academy,
 * somebody let go) are guesses, kept apart from them. Nothing here makes an offer or changes the world.
 */
object NewYear {
    /** What is certain today. [out]: who leaves and why. */
    class Facts(val stay: List<Int>, val back: List<Int>, val join: List<Int>, val out: List<Pair<Int, String>>) {
        val there: List<Int> get() = stay + back + join
        val ending: List<Int> get() = out.filter { it.second == ENDS }.map { it.first }
    }
    const val ENDS = "contract ends"

    /** The things tried out: contracts renewed, players signed or promoted, and players let go. */
    class Tries(val renew: Set<Int> = emptySet(), val sign: Set<Int> = emptySet(), val promote: Set<Int> = emptySet(), val go: Set<Int> = emptySet()) {
        val any: Boolean get() = renew.isNotEmpty() || sign.isNotEmpty() || promote.isNotEmpty() || go.isNotEmpty()
        /** Whether somebody would be there only by a guess. */
        fun guess(id: Int) = id in renew || id in sign || id in promote
    }

    /**
     * A squad: the lineup the coach would make of it, what it costs a year, its imports and what it lacks. [holes]: positions
     * nobody of the squad plays; [gaps]: skills nobody in the lineup stands out at.
     */
    class Squad(val players: List<Int>, val lineup: List<Int>, val wages: Double, val imports: Int, val strength: Double, val synergy: Double?, val chemistry: Double, val holes: List<Int>, val gaps: List<String>)

    /** Both squads side by side, with the limits of the coming season. */
    class View(val facts: Facts, val today: Squad, val then: Squad, val importCap: Int, val rosterCap: Int, val cap: Double, val hard: Boolean, val warnings: List<String>)

    fun facts(w: World, team: Team): Facts {
        val stay = ArrayList<Int>(); val out = ArrayList<Pair<Int, String>>()
        for (id in team.roster) {
            val p = w.players[id]
            when {
                p.retired -> {}
                p.loanFrom >= 0 -> out.add(id to "loan ends")
                p.callUpFrom >= 0 -> out.add(id to "back to the academy")
                p.contractEnd > w.season -> stay.add(id)
                p.preContractTeam >= 0 && p.preContractTeam != team.id -> out.add(id to "joins ${w.teams[p.preContractTeam].name}")
                else -> out.add(id to ENDS)
            }
        }
        val back = ArrayList<Int>(); val join = ArrayList<Int>()
        for (p in w.players) {
            if (p.retired || p.titleId != team.titleId) continue
            if (p.loanFrom == team.id && p.contractEnd > w.season) back.add(p.id)
            if (p.preContractTeam == team.id && p.teamId != team.id) join.add(p.id)
        }
        return Facts(stay, back, join, out)
    }

    /** What a player would cost a year in the new season. */
    fun wage(w: World, team: Team, p: Player, tries: Tries): Double = when {
        p.id in tries.renew || p.id in tries.sign -> Market.asking(w, team, p)
        p.preContractTeam == team.id -> p.preContractSalary
        else -> p.salary
    }

    private fun squad(w: World, team: Team, ids: List<Int>, day: Int, lineup: List<Int>?, wage: (Player) -> Double): Squad {
        val t = Catalogue.get(team.titleId)
        val ps = ids.map { w.players[it] }
        val line = lineup ?: Lineups.choose(w, team, ps.filter { Dates.ageAt(it.birth, day) >= t.minAge })
        val play = line.mapIndexedNotNull { i, id -> w.players.getOrNull(id)?.let { Ratings.effectiveness(it, t, t.lineupRoles[i]) } }
        val fit = if (line.count { it >= 0 } >= 2) LineupFit.of(w, team, line) else null
        return Squad(ids, line, ps.sumOf(wage), ps.count { Imports.isImport(w, it, team) }, if (play.isEmpty()) 0.0 else play.sum() / t.teamSize, fit?.synergy,
            if (line.count { it >= 0 } >= 2) Chemistry.lineup(w, team, line) else 0.0, t.lineup.indices.filter { i -> ps.none { t.lineup[i] in it.roles } }, fit?.gaps.orEmpty())
    }

    fun read(w: World, team: Team, tries: Tries): View {
        val t = Catalogue.get(team.titleId)
        val f = facts(w, team)
        val then = ((f.there - tries.go) + tries.renew.filter { it in f.ending } + tries.sign + tries.promote).distinct()
        val now = squad(w, team, team.roster.filter { !w.players[it].retired }, w.day, team.lineup.takeIf { it.size == t.teamSize }?.toList(), { it.salary })
        val next = squad(w, team, then, Season.newYear(w.season), null) { wage(w, team, it, tries) }
        // (The league's rules of the coming season when they have been announced, else this season's.)
        val rules = if (team.leagueId >= 0) SalaryCap.rules(w, team.leagueId, w.season + 1) ?: SalaryCap.current(w, team) else null
        val cap = if (Imports.cap(w, team) < 0 && rules == null) -1 else rules?.imports ?: Imports.cap(w, team)
        val most = Deals.maxRoster(t.id)
        val hard = rules?.cap == SalaryCap.HARD && rules.capAmount > 0; val soft = rules != null && !hard && rules.taxRate > 0 && rules.taxLine > 0
        val limit = if (hard) rules!!.capAmount else if (soft) rules!!.taxLine else 0.0
        val warn = buildList {
            for (i in next.holes) add("Nobody plays ${t.lineupRoles[i].spot}.")
            val short = next.lineup.count { it < 0 } - next.holes.size
            if (short > 0) add("Not enough players for a lineup.")
            val outOf = next.lineup.withIndex().filter { (i, id) -> id >= 0 && t.lineup[i] !in w.players[id].roles && i !in next.holes }
            if (outOf.isNotEmpty()) add("Somebody plays out of position: ${outOf.joinToString { t.lineupRoles[it.index].name }}.")
            if (then.size > most) add("${then.size} players: the limit is $most.")
            if (cap >= 0 && next.imports > cap) add("${dev.uem.em.core.counted(next.imports, "import")}: the limit is $cap.")
            if (hard && next.wages > limit) add("The wages are ${dev.uem.em.core.formatMoney(next.wages - limit)} over the hard cap.")
            if (soft && next.wages > limit) add("About ${dev.uem.em.core.formatMoney((next.wages - limit) * rules!!.taxRate)} of luxury tax a year.")
        }
        return View(f, now, next, cap, most, limit, hard, warn)
    }
}
