package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.model.*
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue

/** Independent alternatives. A displaced starter remains on payroll, no assumed transfer proceeds. */
object WindowPlan {
    enum class Choice { KEEP, PROMOTE, SIGN }
    data class Option(val player: Int, val wage: Double, val fee: Double, val bonus: Double,
        val tax: Double, val chemistry: Double, val imports: Int, val cap: Int,
        val cash: Double, val shortfall: Int?, val warnings: List<String>,
        /** The lineup's synergy with this player in the position, in percent of its play (null: not worked out yet). */
        val synergy: Double? = null)
    data class Plan(val months: Int, val options: List<List<Option>>)

    fun read(w: World, team: Team, slot: Int): Plan {
        val t = Catalogue.get(team.titleId)
        val role = t.lineup[slot]
        val org = w.orgs[team.orgId]
        val academy = Academies.of(w, team)
        val accounts = Economy.monthly(w, org)
        val months = (1..12).count { Dates.day(Dates.year(w.day) + (Dates.month(w.day) - 1 + it) / 12,
            (Dates.month(w.day) - 1 + it) % 12 + 1, 1) < Season.newYear(w.season) }
        val starters = List(t.teamSize) { team.lineup.getOrNull(it) ?: -1 }
        fun pool(ids: List<Int>) = ids.distinct().mapNotNull { w.players.getOrNull(it) }
            .filter { !it.retired && it.titleId == t.id && role in it.roles }.sortedByDescending { it.ca }
        fun preview(p: Player, choice: Choice): Option {
            val keep = choice == Choice.KEEP
            val sign = choice == Choice.SIGN
            val renew = !sign && p.contractEnd <= w.season && p.loanFrom < 0
            val wage = if (sign || renew) Market.asking(w, team, p) else p.salary
            val fee = if (!sign || p.teamId < 0) 0.0 else p.buyout.takeIf { it > 0 } ?: Economy.marketValue(w, p)
            val bonus = if (renew || sign && p.teamId < 0) Clauses.Terms.usual(wage).signing else 0.0
            val tax = SalaryCap.taxCost(w, team, wage, if (keep) p.salary else 0.0)
            val added = if (sign) wage else wage - p.salary
            var cash = org.balance - fee - bonus
            var shortfall: Int? = if (cash < 0) 0 else null
            for (i in 1..months) {
                cash += Economy.forecastNet(w, org, accounts.income - accounts.costs, i) - added / 12
                if (cash < 0 && shortfall == null) shortfall = i
            }
            cash -= tax
            if (cash < 0 && shortfall == null) shortfall = months
            val lineup = starters.toMutableList().also { it[slot] = p.id }
            val imports = lineup.count { it >= 0 && Imports.isImport(w, w.players[it], team) }
            val cap = Imports.lineupCap(w, team)
            val warnings = buildList {
                if (renew) add("Renewal needed")
                if (p.loanFrom >= 0) add("On loan · cover needed at return")
                if (p.callUpFrom >= 0) add("Temporary call-up")
                if (!Lineups.available(w, p)) add("Unavailable today")
                if (Dates.ageAt(p.birth, w.day) < t.minAge) add("Under minimum age")
                if (role !in p.roles) add("Out of position")
                if (!keep && team.roster.size >= Deals.maxRoster(t.id)) add("Full roster")
                if (!keep && Imports.blocks(w, team, p) != null || cap >= 0 && imports > cap) add("Import limit")
                if (SalaryCap.blocks(w, team, wage, if (keep) p.salary else 0.0) != null) add("Hard cap exceeded")
                if (sign && p.teamId >= 0 && p.buyout <= 0) add("Seller must agree")
                if (sign && p.teamId >= 0 && !Market.settled(w, p)) add("Recently joined or held")
                if (choice == Choice.PROMOTE && academy != null && academy.roster.none {
                        it != p.id && role in w.players[it].roles && Lineups.available(w, w.players[it])
                    }) add("Academy left uncovered")
                for ((i, id) in lineup.withIndex()) {
                    if (i == slot) continue
                    val other = w.players.getOrNull(id)
                    if ((other == null || other.contractEnd <= w.season || other.loanFrom >= 0 || other.callUpFrom >= 0) &&
                        team.roster.none { pid -> pid !in lineup && w.players[pid].let { sub ->
                            !sub.retired && sub.contractEnd > w.season && sub.loanFrom < 0 && t.lineup[i] in sub.roles
                        } }) add(t.lineupRoles[i].short + " uncovered next season")
                }
            }
            return Option(p.id, wage, fee, bonus, tax, Chemistry.lineup(w, team, lineup), imports, cap, cash, shortfall, warnings,
                dev.uem.em.sim.Composites.ofLineup(w, t, lineup)?.let { (it.second - 1) * 100 })
        }
        return Plan(months, listOf(
            listOfNotNull(w.players.getOrNull(starters[slot])?.let { preview(it, Choice.KEEP) }),
            pool(academy?.roster.orEmpty()).map { preview(it, Choice.PROMOTE) },
            pool(w.shortlist).filter { it.teamId < 0 || w.teams[it.teamId].orgId != team.orgId }.map { preview(it, Choice.SIGN) }
        ))
    }
}
