package dev.uem.em.mgmt

import dev.uem.em.model.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

@Serializable
class Budget(val division: Int, val department: String, var annual: Int)

@Serializable
class Valuation(val season: Int,val total: Double,@ProtoPacked val teams: IntArray,
    @ProtoPacked val values: DoubleArray)

object Planning {
    val departments=listOf("Players","Staff","Scouting")
    fun annual(w: World,team: Team,kind: String): Double = when(kind) {
        "Players" -> team.roster.sumOf { w.players[it].takeIf { p -> p.teamId==team.id }?.salary ?: 0.0 }
        "Staff" -> team.staffIds.sumOf { w.staff[it].salary }
        else -> w.missions.filter { it.title==team.titleId && it.org==team.orgId &&
            dev.uem.em.comp.Season.holds(w,w.season,it.due-Missions.days[Missions.costs.indexOf(it.cost).coerceAtLeast(0)]) }.sumOf { it.cost }.toDouble()
    }

    /** Allocations are planning targets. Existing employment contracts are always paid. */
    fun set(org: Org,team: Team,kind: String,amount: Int): Boolean {
        if (team.orgId!=org.id || team.id !in org.teams || kind !in departments || amount<0 ||
            kind=="Scouting" && team.parentId>=0) return false
        org.budgets.removeAll { it.division==team.id && it.department==kind }
        if (amount>0) org.budgets.add(Budget(team.id,kind,amount))
        return true
    }

    fun capture(w: World) {
        for (org in w.orgs) {
            if (org.valuations.lastOrNull()?.season==w.season) continue
            val teams=org.teams.map { w.teams[it] }.filter { it.active && it.nationalOf.isEmpty() && (it.kind.isEmpty() || AmateurJobs.runs(w, it)) }
            if (teams.isEmpty()) continue
            val values=teams.map { team ->
                Economy.divisionValue(w,team) * (.5+org.rep/100) * (team.elo/1500).coerceIn(.5,1.8) *
                    Audience.team(w,team) + team.roster.sumOf { w.players[it].value.coerceAtLeast(0.0) }
            }.toDoubleArray()
            org.valuations.add(Valuation(w.season,values.sum()+org.balance,teams.map { it.id }.toIntArray(),values))
        }
    }

    class Forecast(val year: Int,val wages: Double,val sponsors: Double,val prizes: Double,val net: Double,val cash: Double)

    fun forecast(w: World,org: Org,years: Int,wagePct: Int,renewPct: Int,prizes: Int): List<Forecast> {
        val b=Economy.monthly(w,org)
        val other=b.income-(b.revenue["Sponsorship"] ?: 0.0)-b.costs+
            (b.expenses["Player salaries"] ?: 0.0)+(b.expenses["Staff salaries"] ?: 0.0)
        val current=(b.expenses["Player salaries"] ?: 0.0)+(b.expenses["Staff salaries"] ?: 0.0)
        val starts=org.sponsors.filter { it.untilSeason>=w.season }
        val teams=org.teams.map { w.teams[it] }.filter { it.active }
        val contracts=teams.flatMap { t ->
            t.roster.map { w.players[it] }.map { it.contractEnd to it.salary*(if (it.loanFrom>=0) .5 else 1.0) } +
                t.staffIds.map { w.staff[it] }.map { it.contractEnd to it.salary }
        }
        var cash=org.balance
        return (1..years.coerceIn(3,5)).map { i ->
            val y=w.season+i
            val expired=contracts.filter { it.first<y }.sumOf { it.second }
            val wages=current*12+expired*(wagePct-100)/100
            val sponsors=starts.sumOf { it.perMonth*12*(if (it.untilSeason>=y) 1.0 else renewPct/100.0) }
            val net=other*12+sponsors+prizes-wages
            cash+=net
            Forecast(y,wages,sponsors,prizes.toDouble(),net,cash)
        }
    }
}
