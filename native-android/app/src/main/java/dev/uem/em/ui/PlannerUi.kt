package dev.uem.em.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

@Composable
internal fun PlannerScreen(vm: GameVm, w: World) {
    val teams = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().map { w.teams[it] }.filter { it.active && it.parentId < 0 }
    if (teams.isEmpty()) { EmptyNote("Manage a senior team to compare options."); return }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val team = teams.getOrElse(index) { teams.first() }
    val t = Catalogue.get(team.titleId)
    var view by rememberSaveable { mutableIntStateOf(0) }
    val top: @Composable () -> Unit = { Tabs(listOf("1 January", "One position"), view) { view = it } }
    if (view == 0) { JanuaryPlan(vm, w, teams, index, { index = it }, top); return }
    var slot by rememberSaveable(team.id) { mutableIntStateOf(0) }
    val plan = report(vm, w, team.id to slot) { WindowPlan.read(w, team, slot) }
    Workspace(vm, "Transfer planner", "Compare options", listOf(Screen.Market, Screen.Finances), summary = {
        item { top() }
        item {
            Card("Position") {
                Tabs(teams.map { Catalogue.get(it.titleId).short }, index) { index = it }
                TeamLink(w, team.id, color = Ui.accent, weight = FontWeight.Bold)
                Tabs(t.lineupRoles.map { it.short }, slot) { slot = it }
                Muted(Market.windowLabel(w, team))
                Note("Preview only. Each column changes one starter. Displaced players stay on payroll. Expiring deals assume renewal at the asking wage. Signing uses the release price or estimated market value, subject to the window and player agreement.")
                Muted((if ((plan?.months ?: 0) > 0) "Cash after ${dev.uem.em.core.counted(plan!!.months, "monthly forecast")} includes expiring sponsors," else "Cash at the end of the year includes") + " signing costs and extra luxury tax. Assumes no other roster moves or prizes.")
                CardLink("Edit shortlist in Market") { vm.go(Screen.Market) }
            }
        }
    }) {
        item {
            if (plan == null) EmptyNote("Preparing forecast…")
            else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
                for ((i, pool) in plan.options.withIndex()) {
                    var chosen by rememberSaveable(team.id, slot, i) { mutableIntStateOf(0) }
                    val pos = chosen.coerceIn(0, maxOf(0, pool.lastIndex))
                    Column(Modifier.width(202.dp).padding(3.dp).background(Ui.card, Ui.shape).padding(10.dp)) {
                        Text(listOf("Keep", "Promote", "Sign")[i], color = Ui.text, fontWeight = FontWeight.Bold)
                        if (pool.isEmpty()) {
                            Muted(listOf("Position uncovered", "No academy cover", "No matching shortlist entry")[i])
                        } else {
                            val option = pool[pos]
                            val p = w.players[option.player]
                            Row {
                                if (pool.size > 1) {
                                    Pill("‹") { chosen = (pos + pool.size - 1) % pool.size }
                                    Muted("${pos + 1} / ${pool.size}  ")
                                    Pill("›") { chosen = (pos + 1) % pool.size }
                                }
                            }
                            PlayerPic(p, 38.dp)
                            PlayerLink(w, p.id, color = Ui.accent, weight = FontWeight.Bold, maxLines = 2)
                            if (p.teamId >= 0) TeamLink(w, p.teamId, maxLines = 2) else Muted("Free agent")
                            KV("Ability", dev.uem.em.sim.Scale.text(p.ca, 1))
                            KV("Chemistry", "%.1f".format(option.chemistry))
                            option.synergy?.let { KV("Synergy", dev.uem.em.sim.LineupFit.percent(it), color = fitColor(it)) }
                            KV("Imports", "${option.imports} / " + if (option.cap < 0) "∞" else option.cap.toString())
                            KV("Current end", if (p.teamId >= 0) p.contractEnd.toString() else "—")
                            KV("Release", if (p.buyout > 0) formatMoney(p.buyout) else "—")
                            KV("Yearly pay", formatMoney(option.wage))
                            KV("Fee", formatMoney(option.fee))
                            KV("Signing", formatMoney(option.bonus))
                            KV("Extra tax", formatMoney(option.tax))
                            KV("Cash left", formatMoney(option.cash), if (option.cash < 0) Ui.loss else Ui.text)
                            option.shortfall?.let { Text(if (it == 0) "Shortfall now" else "Shortfall in month $it", color = Ui.loss, fontSize = 12.sp) }
                            for (warning in option.warnings) Text(warning, color = Ui.gold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
