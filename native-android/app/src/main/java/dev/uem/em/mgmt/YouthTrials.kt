package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.model.*
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/** Results of open individual trials, separate from official team fixtures. */
@Serializable
class TrialResult(val season: Int, val title: String, val region: String, val role: String,
    @ProtoPacked val podium: IntArray, @ProtoPacked val scores: IntArray)

object YouthTrials {
    fun evaluate(w: World): List<TrialResult> {
        if (w.trials.lastOrNull()?.season == w.season) return emptyList()
        val rows=ArrayList<TrialResult>()
        val rng = Rng.derive(w.seed,"youth-trials",w.season)
        val pool = w.players.asSequence().filter {
            !it.retired && it.teamId < 0 && it.preContractTeam < 0 && it.injuryUntil <= w.day &&
                Dates.ageAt(it.birth,w.day) in 15..20 && it.titleId in w.titles
        }.groupBy { it.titleId }
        for ((title,players) in pool) {
            val t = Catalogue.get(title)
            fun compete(group: List<Player>, region: String, role: String): Player {
                val r = t.role(role)
                val results = group.map { p ->
                    val strength = Ratings.effectiveness(p,t,r)
                    val points = List(3) { rng.normal(strength,6.0).coerceIn(1.0,100.0).toInt() }.sum()
                    p to points
                }.sortedByDescending { it.second }.take(3)
                rows.add(TrialResult(w.season,title,region,role,
                    results.map { it.first.id }.toIntArray(), results.map { it.second }.toIntArray()))
                return results.first().first
            }
            for ((role,field) in players.groupBy { it.mainRole }) {
                val winners = field.groupBy { GameData.regionOf(it.nat).ifEmpty { it.nat } }.mapNotNull { (region,local) ->
                    if (local.size >= 2) compete(local,region,role) else local.firstOrNull()
                }
                if (winners.size >= 2) {
                    compete(winners,"",role)
                }
            }
        }
        return rows
    }

    fun publish(w: World, rows: List<TrialResult>) {
        if (w.trials.lastOrNull()?.season == w.season) return
        for (row in rows) {
            w.trials.add(row)
            val global = row.region.isEmpty()
            for (pid in row.podium) if (w.userOrg >= 0)
                w.scouting[pid] = maxOf(w.scouting[pid] ?: 0,if (global) 70 else 45)
            if (global) {
                val t = Catalogue.get(row.title)
                w.news.add(News(w.day,"International youth trials · ${t.short}",
                    "They led the unsigned ${t.role(row.role).name} field across three skill tests.",milestonePlayer=row.podium.first()))
            }
        }
    }
}
