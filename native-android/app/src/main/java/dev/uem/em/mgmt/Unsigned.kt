package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable

@Serializable
class Breakout(
    var audience: Int = 0, var sponsorship: Int = 0, var offers: List<Int> = emptyList(),
    var lastSeason: Int = 0,
)

object Unsigned {
    fun weekly(w: World, ladder: List<Player>) {
        for (p in ladder.asSequence().filter { it.teamId<0 && !it.retired && it.soloGames>=30 &&
            it.soloWins*2 >= it.soloGames && it.soloMmr >= 2200 }.take(3)) {
            val state = p.path ?: PlayerPath().also { p.path=it }
            val star = state.breakout ?: Breakout().also { state.breakout=it }
            star.audience += (p.soloMmr-2000).toInt()/2
            if (star.audience >= 1000 && star.lastSeason != w.season) {
                star.sponsorship = 500 + star.audience/4
                star.lastSeason = w.season
                w.news.add(News(w.day,"An unsigned player lands an equipment deal",
                    "They drew ${star.audience} followers on the ranked ladder. A personal equipment sponsor is backing them this season.",
                    milestonePlayer=p.id))
            }
        }
    }

    /** Additional offers only from clubs with a real vacancy, open window and enough money. */
    fun contest(w: World,p: Player,first: Team,base: Double): Pair<Team,Double> {
        val star=p.path?.breakout ?: return first to base
        val t=Catalogue.get(p.titleId)
        if (star.audience<1000 || p.teamId>=0 || p.preContractTeam>=0 || p.retired ||
            !Market.inWindow(w,first) || Dates.ageAt(p.birth,w.day)<t.minAge) return first to base
        val bids=mutableListOf(first to base)
        for (club in w.teams) {
            if (!club.active || club.titleId!=p.titleId || club.orgId==first.orgId ||
                club.kind.isNotEmpty() || club.nationalOf.isNotEmpty() || club.parentId >= 0 ||
                w.isUserTeam(club.id) || club.roster.size >= t.teamSize+2 || !Market.inWindow(w,club) ||
                club.roster.any { w.players[it].mainRole==p.mainRole } || !Imports.room(w,club,p)) continue
            val org=w.orgs[club.orgId]
            val salary=Market.asking(w,club,p)*1.05
            if (SalaryCap.blocks(w,club,salary)!=null ||
                salary*1.2 + SalaryCap.taxCost(w,club,salary)>org.balance*Ambitions.budgetShare(w,club) ||
                !Ambitions.acceptsOffer(w,p,club,salary)) continue
            bids.add(club to salary)
        }
        if (bids.size>1) {
            star.offers=bids.map { it.first.id }
            w.news.add(News(w.day,"Clubs compete for a ladder standout",
                "They have ${bids.size} professional offers to weigh.",star.offers,p.id))
        }
        return bids.maxBy { it.second * (1+w.orgs[it.first.orgId].rep/500) }
    }
}
