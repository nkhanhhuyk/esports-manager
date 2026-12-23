package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.model.*

/** Store the actual pre-match order in the article. Later Elo changes cannot rewrite a prediction. */
internal object Expectations {
    const val PREVIEW="Season expectations"
    const val REVIEW="Expectations vs results"

    fun preview(w: World,c:Competition) {
        if (c.leagueId < 0 || c.teamIds.size < 2 || c.tier !in listOf(CompTier.LEAGUE,CompTier.CHALLENGER)) return
        val forecast = c.teamIds.sortedByDescending { w.teams[it].elo }
        w.news.add(News(w.day,PREVIEW,"Predicted finish by opening Elo. Equal ratings keep the entry order.",
            forecast,forecastComp=c.id))
    }

    fun review(w:World,c:Competition) {
        if (c.leagueId < 0 || c.placements.isEmpty()) return
        val forecast = w.news.asReversed().firstOrNull { it.forecastComp == c.id && it.title==PREVIEW } ?: return
        val shifts = forecast.teamIds.mapIndexedNotNull { i,id ->
            val pos = c.placements.indexOf(id)
            if (pos<0) null else i-pos
        }
        val rise=shifts.maxOrNull() ?: return
        val copy = if (rise>0) "Biggest climb · +${counted(rise,"place")} against the opening forecast."
            else "No team finished higher than predicted."
        w.news.add(News(w.day,REVIEW,copy,forecast.teamIds,forecastComp=c.id))
    }
}
