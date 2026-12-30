package dev.uem.em.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.uem.em.comp.Fearless
import dev.uem.em.mgmt.FearlessPlan
import dev.uem.em.model.*
import dev.uem.em.sim.LiveSeries
import dev.uem.em.titles.TitleDef

@Composable
private fun Depth(w: World, t: TitleDef, mode: String, plan: FearlessPlan.Plan) {
    fun names(ids: List<String>) = ids.joinToString { t.charIndex[it]?.name ?: it }
    Instructions("${Fearless.LABEL[mode]} · ${Fearless.desc(mode, t)}")
    Instructions("Up to ${count(plan.remaining, "game")} left. Comfort picks fit the role and have 60+ proficiency. Pools are measured at draft start. New bans and picks can reduce them.", 11)
    if (plan.used.isNotEmpty()) Instructions("Played by this team · " + names(plan.used))
    for (row in plan.seats) {
        Gap(6)
        PlayerLink(w, row.player, label = "${row.role} · ${w.players[row.player].handle} · ${row.open.size} left", color = Ui.accent)
        val shortage = row.shortBy(plan.remaining)
        if (shortage > 0) Text("Short by $shortage if the series goes the distance", color = Ui.gold)
        if (row.open.isNotEmpty()) Instructions(names(row.open))
        if (row.blocked.isNotEmpty()) Instructions("Locked · " + names(row.blocked), 11)
    }
    if (plan.seats.size < t.teamSize) Instructions("Set a full lineup to see every position.")
}

@Composable
internal fun PrepDepth(w: World, f: Fixture, side: Int, version: Int) {
    val t = dev.uem.em.titles.Catalogue.get(f.titleId)
    val mode = Fearless.played(t, w.comps[f.compId])
    if (!Fearless.locksPicks(mode) || f.done) return
    val plan = remember(w, f.id, side, version, w.live, w.beside) { FearlessPlan.prepare(w, f, side) }
    Card("Fearless pool planner") { Depth(w, t, mode, plan) }
}

@Composable
internal fun LiveDepthButton(s: LiveSeries, side: Int) {
    if (s.done || side !in 0..1 || !Fearless.locksPicks(s.fearlessMode)) return
    var show by remember(s, s.gi) { mutableStateOf(false) }
    val plan = remember(s, s.gi, side, s.lineups[side].toList()) {
        FearlessPlan.plan(s.w, s.t, s.lineups[side], s.locked()[side], s.games, side, s.f.bestOf)
    }
    val risks = plan.seats.count { it.shortBy(plan.remaining) > 0 }
    Pill(if (risks == 0) "Fearless pool" else "Fearless pool · $risks at risk",
        fg = if (risks > 0) Ui.gold else Ui.accent) { show = true }
    if (show) AlertDialog(onDismissRequest = { show = false }, confirmButton = {
        Pill("Close") { show = false }
    }, title = { Text("Game ${s.gi + 1} · Fearless pool") }, text = {
        Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
            Depth(s.w, s.t, s.fearlessMode, plan)
        }
    }, containerColor = Ui.card)
}
