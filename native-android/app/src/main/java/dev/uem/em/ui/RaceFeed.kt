package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.*

@Composable
internal fun RaceFeed(vm: GameVm,w: World) {
    if (!Market.inWindow(w)) return
    var show by rememberSaveable { mutableStateOf(false) }
    // Your clubs' own closing day (the last league's when you have none).
    val close = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it] }?.filter { it.active && it.nationalOf.isEmpty() && Market.inWindow(w, it) }?.minOfOrNull { dev.uem.em.comp.RegionalCalendar.closes(w, it) }
        ?: dev.uem.em.comp.RegionalCalendar.lastDay(w)
    Card(if (close == w.day) "Deadline day" else "Window closes ${Dates.short(close)}") {
        Pill(if (show) "Hide live feed" else "Live bids") { show = !show }
        if (!show) return@Card
        val races = report(vm,w,"races") {
            w.offers.filter { BidRace.active(it) && it.kind != "clause" && w.players[it.playerId].teamId == it.toTeam }
                .groupBy { it.playerId }.values.sortedBy { rows -> rows.minOf { it.expiresDay } }
                .map { rows ->
                    val p = w.players[rows.first().playerId]
                    val replacement = w.teams[p.teamId].roster.map { w.players[it] }
                        .filter { !it.retired && it.id != p.id && p.mainRole in it.roles }.maxByOrNull { it.ca }
                    rows to replacement
                }
        } ?: return@Card
        Instructions("Confirmed offers · Raise adds 10% or at least 1,000. Players compare club fit for fees within 7% of the best bid.")
        if (races.isEmpty()) Instructions("No active bids.")
        var page by rememberSaveable { mutableIntStateOf(0) }
        val start = minOf(page*4, ((races.size-1)/4)*4)
        for ((rows, cover) in races.drop(start).take(4)) {
            Gap(8)
            PlayerLink(w,rows.first().playerId,color=Ui.accent)
            TeamLink(w,rows.first().toTeam)
            rows.firstOrNull { it.kind == "race" }?.let { Instructions("Decision · ${Dates.short(it.expiresDay)}") }
            for (o in rows.sortedByDescending { it.fee }) {
                TeamLink(w,o.fromTeam,label=w.teams[o.fromTeam].name + " · " + formatMoney(o.fee),maxLines=2)
                if (w.isUserTeam(o.fromTeam) && Roles.can(w,"transfers"))
                    Pill("Raise") { vm.toast=BidRace.raise(w,o);vm.edit() }
            }
            if (cover != null) {
                Instructions("Possible replacement · speculative")
                PlayerLink(w,cover.id)
            } else Instructions("No cover in this position")
        }
        if (start>0) Pill("Previous") { page=start/4-1 }
        if (start+4<races.size) Pill("More bids") { page=start/4+1 }
        for (deal in w.transfers.asReversed().take(5)) if (deal.day == w.day && deal.toTeam >= 0) {
            Instructions("Completed today")
            PlayerLink(w,deal.playerId)
            TeamLink(w,deal.toTeam)
        }
    }
}
