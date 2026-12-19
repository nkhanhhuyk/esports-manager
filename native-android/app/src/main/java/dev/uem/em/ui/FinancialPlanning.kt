package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.*

@Composable
internal fun IdentityCard(vm: GameVm,w: World,org: Org) {
    val labels=Identity.choices
    Card("Organisation identity") {
        KV("Approach",labels[org.strategy] ?: "Undecided")
        if (org.reaction.isNotEmpty()) {
            Muted(dev.uem.em.core.Dates.format(org.reactionDay))
            Muted(org.reaction)
            if (org.reactionPlayer>=0) PlayerLink(w,org.reactionPlayer)
        }
        if (Roles.can(w,"finance") && org.identitySeason!=w.season) {
            var choice by rememberSaveable(org.id) { mutableIntStateOf(0) }
            Select("Philosophy",labels.values.toList(),choice) { choice=it }
            Muted("Choose once per season. Your direction shapes supporter reactions to results and roster moves, and how delegated staff approach transfers.")
            Pill("Commit for the season") {
                Identity.choose(w,org,labels.keys.elementAt(choice))
                vm.edit()
            }
        }
    }
}

@Composable
internal fun BrandOffers(vm: GameVm,w: World,org: Org) {
    var show by rememberSaveable(org.id) { mutableStateOf(false) }
    Pill(if (show) "Close partnerships" else "Exclusive brand partnerships") { show=!show }
    if (!show) return
    Muted("Two seasons including this one. Exclusive categories block competing sponsors. Apparel adds 8% to merchandise sales. Naming rights require a venue.")
    for ((i,name) in Brands.categories.withIndex()) {
        val existing=org.sponsors.firstOrNull { it.untilSeason>=w.season && Brands.group(it.industry)==name }
        if (existing!=null) KV(name,"${existing.name} · through ${existing.untilSeason}")
        else if (Brands.available(w,org,i)) {
            val deal=Brands.offer(w,org,i)
            KV(name,"${deal.name} · ${formatMoney(deal.perMonth)}/month")
            if (Roles.can(w,"finance")) Pill("Sign ${deal.name}") { Brands.sign(w,org,i);vm.edit() }
        }
    }
}

@Composable
internal fun FinancialPlanning(vm: GameVm,w: World,org: Org) {
    var open by rememberSaveable(org.id) { mutableStateOf(false) }
    var tab by rememberSaveable(org.id) { mutableIntStateOf(0) }
    Card("Financial planning") {
        Pill(if (open) "Close" else "Budgets, forecasts and valuation") { open=!open }
        if (!open) return@Card
        Tabs(listOf("Allocate","Project","Values"),tab) { tab=it }
        when (tab) {
            0 -> {
                val teams=org.teams.map { w.teams[it] }.filter { it.active }
                if (teams.isEmpty()) return@Card
                var index by remember(teams) { mutableIntStateOf(0) }
                val team=teams[index]
                TeamLink(w,team.id)
                if (teams.size>1) Pill("Next division · ${index+1}/${teams.size}") { index=(index+1)%teams.size }
                val total=org.budgets.filter { it.division in org.teams }.sumOf { it.annual.toDouble() }
                KV("Annual allocations",formatMoney(total))
                Muted("Targets flag overspending. They never withhold wages or prevent signings. Scouting covers paid assignments for the game. Academy facility funds are separate in Club projects.")
                for (kind in Planning.departments) {
                    if (team.parentId>=0 && kind=="Scouting") continue
                    val used=Planning.annual(w,team,kind)
                    val target=org.budgets.find { it.division==team.id && it.department==kind }?.annual ?: 0
                    KV(kind,formatMoney(used)+" / "+if (target==0) "No target" else formatMoney(target.toDouble()),
                        if (target>0 && used>target) Ui.loss else Ui.text)
                    if (Roles.can(w,"finance")) {
                        val step=if (kind=="Scouting") 1500 else 10000
                        fun change(amount: Int) {
                            Planning.set(org,team,kind,amount.coerceAtLeast(0))
                            vm.edit()
                        }
                        androidx.compose.foundation.layout.Row {
                            Pill("−") { change(target-step) }
                            Pill("Set to spend") { change(used.toInt()) }
                            Pill("+") { change(target+step) }
                            Pill("Clear") { change(0) }
                        }
                    }
                }
            }
            1 -> {
                var horizon by rememberSaveable { mutableIntStateOf(2) }
                var wage by rememberSaveable { mutableIntStateOf(1) }
                var sponsor by rememberSaveable { mutableIntStateOf(2) }
                var prize by rememberSaveable { mutableIntStateOf(0) }
                val wages=listOf(90,100,110,125)
                val renew=listOf(0,50,100,125)
                val prizes=listOf(0,25000,100000,250000,500000,1000000)
                Select("Years",listOf("3","4","5"),horizon) { horizon=it }
                Select("Expiring wages",wages.map { "$it%" },wage) { wage=it }
                Select("Sponsor renewals",renew.map { "$it%" },sponsor) { sponsor=it }
                Select("Annual prize income",prizes.map { formatMoney(it.toDouble()) },prize) { prize=it }
                Muted("From today’s cash, project whole future seasons. Other monthly income and costs stay flat. Assumes no transfers or unexpected spending.")
                val rows=report(vm,w,"projection-${org.id}-$horizon-$wage-$sponsor-$prize") {
                    Planning.forecast(w,org,3+horizon,wages[wage],renew[sponsor],prizes[prize])
                }.orEmpty()
                for (r in rows) {
                    KV("${r.year} cash",formatMoney(r.cash),if (r.cash<0) Ui.loss else Ui.text)
                    Muted("Payroll ${formatMoney(r.wages)} · sponsors ${formatMoney(r.sponsors)} · net ${formatMoney(r.net)}")
                }
            }
            else -> {
                Muted("Season-end estimates use division scale, reputation, Elo, local interest and player values. Organisation value adds cash.")
                if (org.valuations.isEmpty()) { Muted("First snapshot at season close."); return@Card }
                var year by remember(org.id,org.valuations.size) { mutableIntStateOf(0) }
                val rows=org.valuations.asReversed()
                SearchSelect("Season",rows.map { it.season.toString() },year) { year=it }
                val row=rows[year]
                KV("Organisation",formatMoney(row.total))
                val previous=rows.getOrNull(year+1)
                if (previous!=null) KV("Change",formatMoney(row.total-previous.total))
                for ((i,id) in row.teams.withIndex()) {
                    TeamLink(w,id)
                    KV("Estimate",formatMoney(row.values[i]))
                }
            }
        }
    }
}
