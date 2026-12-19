package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.model.*
import kotlin.math.pow

object Generations {
    class Season(val team: Int,val year: Int,val elo: Double,val wins: Int,val losses: Int,
        val players: List<Int>,val ratings: List<Double>) {
        val strength get() = elo+(ratings.average().takeIf { it.isFinite() }?.minus(1.0) ?: 0.0)*300
    }
    fun lineups(w: World,title: String,through: Int,club: Int=-1): List<Season> {
        val size=dev.uem.em.titles.Catalogue.get(title).teamSize
        val rows=ArrayList<Season>()
        for (t in w.teams) {
            if (t.titleId!=title || t.nationalOf.isNotEmpty() || t.kind.isNotEmpty() || club>=0 && t.id!=club) continue
            for (season in t.history) {
                if (season.season>through || season.roster.size<size) continue
                val starters=season.roster.distinct().mapNotNull { id ->
                    w.players.getOrNull(id)?.stats?.ofSeason(season.season)?.firstOrNull { it.teamId==t.id && it.gp>0 }?.let { id to it }
                }.sortedByDescending { it.second.gp }.take(size)
                if (starters.size!=size) continue
                rows.add(Season(t.id,season.season,season.elo,season.w,season.l,starters.map { it.first },
                    starters.map { it.second.ratingSum/it.second.gp }))
            }
        }
        return rows.sortedByDescending { it.strength }
    }

    fun chance(a: Season,b: Season) = 1/(1+10.0.pow((b.strength-a.strength)/400))
    fun exhibition(a: Season,b: Season,seed: String,run: Int): Pair<Int,Int> {
        val rng=Rng.derive(seed,"exhibition",a.team,a.year,b.team,b.year,run)
        val probability=chance(a,b)
        var wins=0
        var losses=0
        while (wins<3 && losses<3) if (rng.chance(probability)) wins++ else losses++
        return wins to losses
    }
}
