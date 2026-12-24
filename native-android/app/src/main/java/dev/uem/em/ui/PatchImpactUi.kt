package dev.uem.em.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.PatchImpact
import dev.uem.em.model.*

@Composable
internal fun PatchImpactCard(vm: GameVm, w: World, teams: List<Team>) {
    if (teams.isEmpty() || w.patches.isEmpty()) return
    var index by rememberSaveable { mutableIntStateOf(0) }
    val team = teams.getOrElse(index) { teams.first() }
    var back by rememberSaveable(team.id, w.patches.size) { mutableIntStateOf(0) }
    var expanded by rememberSaveable(team.id, back) { mutableStateOf(false) }
    val reports = report(vm, w, team.id to back) { listOfNotNull(PatchImpact.read(w, team, back)) }
    val data = reports?.firstOrNull()
    Card("Patch impact", right = { CardLink("Notes") { vm.go(Screen.Patches) } }) {
        if (teams.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
            teams.forEachIndexed { i, tm ->
                Pill(dev.uem.em.titles.Catalogue.get(tm.titleId).short + if (tm.parentId >= 0) " · Academy" else "",
                    fg = if (team.id == tm.id) Ui.accent else Ui.muted) { index = i }
            }
        }
        TeamLink(w, team.id, color = Ui.accent)
        if (data == null) { Instructions(if (reports == null) "Loading patch report…" else "No patch recorded for this game."); return@Card }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            if (data.older) Pill("‹ Older") { back++ }
            if (back > 0) Pill("Newer ›") { back-- }
        }
        Instructions("${data.patch.version} · ${Dates.short(data.patch.day)}")
        for (shift in data.shifts) Instructions(shift)
        @Composable fun side(rows: List<PatchImpact.Change>) {
            if (rows.isEmpty()) Instructions("No signature picks affected.")
            for (change in rows.take(if (expanded) rows.size else 3)) {
                PlayerLink(w, change.player, label = w.players[change.player].handle + " · " +
                    change.name + "  " + dev.uem.em.core.plusMinus(change.delta), maxLines = 3,
                    color = if (change.delta > 0) Ui.win else Ui.loss)
            }
        }
        side(data.ours)
        Instructions("Next opponent")
        if (data.opponent != null) {
            TeamLink(w, data.opponent, color = Ui.accent)
            side(data.theirs)
        } else Instructions("Waiting for the draw.")
        if (maxOf(data.ours.size, data.theirs.size) > 3)
            Pill(if (expanded) "Show less" else "All changes") { expanded = !expanded }
        Instructions("Patch points for the current roster’s five strongest picks and top two weapon classes. Positive means buffed, negative means nerfed.", 11)
    }
}
