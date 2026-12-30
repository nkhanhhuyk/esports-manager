package dev.uem.em.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.core.formatMoney
import dev.uem.em.titles.Catalogue

@Composable
internal fun DivisionBids(vm:GameVm,w:World,o:Org,title:String) {
    val offers=report(vm,w,"offers-$title") { Divisions.offers(w,o,title) } ?: return
    Card("Division market") {
        if(o.distress>0) Muted("Cash risk · ${o.distress}/12. Keep three months of costs in reserve to recover.")
        w.teams.getOrNull(o.slotTarget)?.let {
            TeamLink(w,it.id)
            KV("Your bid",formatMoney(o.slotBid))
            Pill("Withdraw bid") { Divisions.withdraw(o); vm.edit() }
        }
        if(offers.isEmpty()) Note("No eligible divisions for sale here. Choose a game outside your current portfolio.")
        else {
            var index by rememberSaveable(title) { mutableIntStateOf(0) }
            val t=offers.getOrElse(index) { offers.first() }
            Select("For sale",offers.map { it.name },offers.indexOf(t)) { index=it }
            TeamLink(w,t.id)
            val price=Divisions.reserve(w,t)
            KV("Minimum",formatMoney(price))
            KV("Annual player wages",formatMoney(dev.uem.em.mgmt.Economy.wages(w, t)))
            var level by rememberSaveable(t.id) { mutableIntStateOf(0) }
            val levels=listOf(1.0,1.25,1.5,2.0)
            Select("Bid",levels.map { formatMoney(price*it) },level) { level=it }
            Instructions("One bid at a time. Highest affordable bid at season close wins the division and its academy. Pay only on winning.")
            Pill(if (o.slotTarget<0) "Submit bid" else "Replace bid") {
                if (Divisions.submit(w,o,t,price*levels[level])) { vm.edit(); vm.toast="Bid submitted" }
                else vm.toast="Check available funds and eligibility."
            }
        }
    }
}

/** On your organisation's page: the games it is not in yet; a tap on one shows what a team there would take ([NewTeamCard]). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NewTeamDesk(vm: GameVm, w: World, o: Org) {
    val open = w.titles.filter { Expansion.free(w, o, it) }
    if (open.isEmpty()) return
    var game by rememberSaveable(o.id) { mutableStateOf(o.newTeam?.titleId ?: "") }
    Card("Start a team in another game") {
        FlowRow { for (id in open) Pill(Catalogue.get(id).short, if (id == game) Ui.accent else Ui.card2) { game = if (game == id) "" else id } }
        if (game.isEmpty()) Muted("Tap a game to see what a team there would take.")
    }
    if (game in open) NewTeamCard(vm, w, o, game)
}

/** A team of yours in a game your organisation is not in ([Expansion]): arranged at any time of the year, paid and started on 1 January. */
@Composable
internal fun NewTeamCard(vm: GameVm, w: World, o: Org, title: String) {
    val plan = o.newTeam
    val offers = steadyReport(vm, w, "new-team-$title") { Expansion.offers(w, o, title) } ?: return
    if (offers.isEmpty() && plan?.titleId != title) return
    val game = Catalogue.get(title)
    Card("Start a team in ${game.short}") {
        if (plan != null) {
            KV("Arranged from 1 January", Catalogue.get(plan.titleId).name)
            Muted(Expansion.Way.entries[plan.way].label)
            w.teams.getOrNull(plan.clubId)?.let { TeamLink(w, it.id) }
            w.leagues.getOrNull(plan.leagueId)?.let { LeagueLink(w, it) }
            KV("Price", formatMoney(plan.cost))
            Pill("Call it off") { o.newTeam = null; vm.edit() }
            if (plan.titleId != title) Note("One new team at a time.")
            return@Card
        }
        val ways = Expansion.Way.entries.filter { x -> offers.any { it.way == x } }
        var way by rememberSaveable(title) { mutableIntStateOf(0) }
        Tabs(ways.map { when (it) { Expansion.Way.CLUB -> "Take over a club"; Expansion.Way.PLACE -> "New place"; Expansion.Way.AMATEUR -> "From the bottom" } }, way.coerceIn(ways.indices)) { way = it }
        val pick = ways[way.coerceIn(ways.indices)]
        val list = offers.filter { it.way == pick }.sortedByDescending { it.cost }
        var index by rememberSaveable(title, pick) { mutableIntStateOf(0) }
        val x = list.getOrElse(index) { list.first() }
        when (pick) {
            Expansion.Way.CLUB -> {
                SearchSelect("Club", list.map { "${it.club!!.name} · ${it.league!!.short}" }, list.indexOf(x)) { index = it }
                TeamLink(w, x.club!!.id)
                LeagueLink(w, x.league!!)
                x.club.history.lastOrNull()?.takeIf { it.position > 0 }?.let { KV("Last season", "${dev.uem.em.core.ordinal(it.position)}, ${it.w}–${it.l}") }
                KV("Players' wages a year", formatMoney(x.wages))
                Instructions("You get its league place, players, staff and second team, and the team takes your name. ${if (x.club.real) "${x.club.name} play on in the amateur leagues." else "The old club closes."}")
            }
            Expansion.Way.PLACE -> {
                Select("League", list.map { it.league!!.name }, list.indexOf(x)) { index = it }
                LeagueLink(w, x.league!!)
                KV("Usual wages a year", formatMoney(x.wages))
                Instructions("The league takes one more club. You start without players: sign them in January, or the staff fill the gaps with free agents.")
            }
            Expansion.Way.AMATEUR -> Instructions("A team of unsigned players in the amateur league of ${dev.uem.em.data.GameData.countryInText(x.country)}. They cost next to nothing; winning the Amateur Championship takes them up.")
        }
        KV("Price", formatMoney(x.cost), if (x.cost > o.balance) Ui.loss else Ui.text)
        KV("Your balance", formatMoney(o.balance))
        Pill("Arrange for 1 January") { vm.toast = Expansion.plan(w, o, x); vm.edit() }
    }
}
