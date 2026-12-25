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
    CLOSE("Transfer deadline day"),
    DRAW("Draw of an international your team is in"),
    SQUAD("National squad to name"),
    PICKS("World championship to call (Pick'em)"),
    TRIAL("Open trial held by your club")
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
    /** Internationals with a team of yours (or a followed one) whose draw is made. */
    private fun draws(): Set<Int> = if (StopEvent.DRAW !in selected) emptySet() else w.comps.asSequence().filter { c -> c.status == 1 && c.stages.firstOrNull()?.balls?.isNotEmpty() == true &&
        c.teamIds.any { if (w.userOrg >= 0) w.isMine(it) else it in w.followed } }.mapTo(HashSet()) { it.id }
    private val drawn = draws()
    private fun calls(): Set<Int> = if (StopEvent.PICKS !in selected) emptySet() else dev.uem.em.mgmt.Pickem.openNow(w).filter { dev.uem.em.mgmt.Pickem.entry(w, it) == null }.mapTo(HashSet()) { it.id }
    private val called = calls()
    private fun naming() = dev.uem.em.mgmt.NationalJobs.now(w)?.naming ?: -1
    private val named = naming()

    private val streak=if (StopEvent.RECORD in selected) StreakWatch(w) else null
    fun prepare() { streak?.prepare() }
    private fun importantTomorrow()=w.schedule[w.day+1].orEmpty().any { id ->
        val f=w.fixtures[id]
        val tracked=if (w.userOrg>=0) w.isMine(f.a)||w.isMine(f.b)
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
            StopEvent.SQUAD in selected && naming().let { it >= 0 && it != named } -> "National squad to name"
            StopEvent.DRAW in selected && draws().any { it !in drawn } -> "The draw is made · See the event's page"
            StopEvent.PICKS in selected && calls().any { it !in called } -> "A world championship can be called · Pick'em"
            StopEvent.TRIAL in selected && w.openTrials.any { it.day == w.day && it.guests.isNotEmpty() } -> "Your open trial was held · See who came"
            StopEvent.OPEN in selected && opening -> "Transfer window open"
            StopEvent.CLOSE in selected && now.any { (if (it < 0) RegionalCalendar.lastDay(w) else RegionalCalendar.closes(w, w.teams[it])) == w.day } -> "Transfer deadline today"
            else -> null
        }
    }
}
