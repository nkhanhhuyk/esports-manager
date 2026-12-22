package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.core.formatMoney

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
        if(offers.isEmpty()) Muted("No eligible divisions for sale here. Choose a game outside your current portfolio.")
        else {
            var index by rememberSaveable(title) { mutableIntStateOf(0) }
            val t=offers.getOrElse(index) { offers.first() }
            Select("For sale",offers.map { it.name },offers.indexOf(t)) { index=it }
            TeamLink(w,t.id)
            val price=Divisions.reserve(w,t)
            KV("Minimum",formatMoney(price))
            KV("Annual player wages",formatMoney(t.roster.sumOf { w.players[it].salary }))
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
