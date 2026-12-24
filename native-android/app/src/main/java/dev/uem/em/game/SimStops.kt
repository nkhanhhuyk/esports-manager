package dev.uem.em.game

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.comp.Season
import dev.uem.em.mgmt.Market
import dev.uem.em.model.World

internal enum class StopEvent(val label: String) {
    BID("New bids and transfer replies"),
    CONTRACT("Starter contract ending in 30 days"),
    INJURY("Starter injured"),
    MATCH("Day before a match"),
    MAJOR("Day before a bracket or international match"),
    RECORD("Club record win streak (3+ series)"),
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
    private fun managedOpen(): Set<Int> {
        if (!Market.inWindow(w) || (StopEvent.OPEN !in selected && StopEvent.CLOSE !in selected)) return emptySet()
        val ids = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()
        // Spectators follow the global calendar. Managers can have several different opening days.
        if (ids.isEmpty()) return setOf(-1)
        return ids.filterTo(mutableSetOf()) { w.teams[it].active && Market.inWindow(w, w.teams[it]) }
    }
    private var open = managedOpen()
    private var healthy = emptyList<dev.uem.em.model.Player>()

    private val streak=if (StopEvent.RECORD in selected) StreakWatch(w) else null
    fun prepare() { streak?.prepare() }
    private fun importantTomorrow()=w.schedule[w.day+1].orEmpty().any { id ->
        val f=w.fixtures[id]
        val tracked=if (w.userOrg>=0) w.isUserTeam(f.a)||w.isUserTeam(f.b)
            else w.stopForFollowed && (f.a in w.followed || f.b in w.followed)
        tracked && !f.done && (f.nodeId.isNotEmpty() || when (w.comps.getOrNull(f.compId)?.tier) {
            dev.uem.em.model.CompTier.WORLDS,dev.uem.em.model.CompTier.INTERNATIONAL -> true
            else -> false
        })
    }

    fun beforeDay() {
        if (StopEvent.INJURY in selected) healthy = starters().filter { it.injuryUntil <= w.day }
    }

    fun reason(): String? {
        val now = managedOpen()
        val opening = now.any { it !in open }
        open = now
        return when {
            StopEvent.INJURY in selected && healthy.any { it.injuryUntil > w.day } -> "Starter injured · Check Squad"
            StopEvent.BID in selected && bids().any { (id, status) ->
                initial[id] != status && status != "withdrawn"
            } -> "Transfer update · Check Market"
            StopEvent.CONTRACT in selected && Season.newYear(w.season) - w.day in 1..30 &&
                starters().any { it.contractEnd == w.season && it.loanFrom < 0 } -> "Starter contract ending · Check Squad"
            streak?.broken()==true -> "New club record win streak"
            StopEvent.MAJOR in selected && importantTomorrow() -> "Important match tomorrow"
            StopEvent.MATCH in selected && Advance.userPlaysOn(w,w.day+1) -> "Match tomorrow"
            StopEvent.OPEN in selected && opening -> "Transfer window open"
            StopEvent.CLOSE in selected && now.any { (if (it < 0) RegionalCalendar.lastDay(w) else RegionalCalendar.closes(w, w.teams[it])) == w.day } -> "Transfer deadline today"
            else -> null
        }
    }
}
