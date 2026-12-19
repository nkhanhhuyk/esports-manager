package dev.uem.em.game

import dev.uem.em.comp.Season
import dev.uem.em.mgmt.BidRace
import dev.uem.em.mgmt.Market
import dev.uem.em.model.World

internal enum class StopEvent(val label: String) {
    BID("New bids and transfer replies"),
    CONTRACT("Starter contract ending in 30 days"),
    INJURY("Starter injured"),
    MATCH("Day before a match"),
    OPEN("Transfer window opens"),
    CLOSE("Transfer deadline day")
}

/** One watch per run. Baseline the current starters before injury cover changes the lineup. */
internal class SimStops(private val w: World, private val selected: Set<StopEvent>) {
    private fun starters() = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()
        .flatMap { w.teams[it].lineup }.mapNotNull { w.players.getOrNull(it) }
    private fun bids() = w.offers.asSequence().filter { it.kind in listOf("bid","race","clause") &&
        (w.isUserTeam(it.fromTeam) || w.isUserTeam(it.toTeam)) }.associate { it.id to it.status }
    private val initial = if (StopEvent.BID in selected) bids() else emptyMap()
    private fun managedOpen():Boolean {
        val ids=w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()
        return if(ids.isEmpty()) Market.inWindow(w) else ids.any { w.teams[it].active && Market.inWindow(w,w.teams[it]) }
    }
    private var open = managedOpen()
    private var healthy = emptyList<dev.uem.em.model.Player>()

    fun beforeDay() {
        if (StopEvent.INJURY in selected) healthy = starters().filter { it.injuryUntil <= w.day }
    }

    fun reason(): String? {
        val now = managedOpen()
        val opening = now && !open
        open = now
        return when {
            StopEvent.INJURY in selected && healthy.any { it.injuryUntil > w.day } -> "Starter injured · Check Squad"
            StopEvent.BID in selected && bids().any { (id, status) ->
                initial[id] != status && status != "withdrawn"
            } -> "Transfer update · Check Market"
            StopEvent.CONTRACT in selected && Season.endDay(w.season) - w.day in 1..30 &&
                starters().any { it.contractEnd == w.season && it.loanFrom < 0 } -> "Starter contract ending · Check Squad"
            StopEvent.MATCH in selected && Advance.userPlaysOn(w,w.day+1) -> "Match tomorrow"
            StopEvent.OPEN in selected && opening -> "Transfer window open"
            StopEvent.CLOSE in selected && now && BidRace.closes(w.day) == w.day -> "Transfer deadline today"
            else -> null
        }
    }
}
