package dev.uem.em.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.mgmt.PioneerMoment
import dev.uem.em.mgmt.Pioneers
import dev.uem.em.model.Team
import dev.uem.em.model.World

private fun title(kind: String) = when (kind) { Pioneers.WIN -> "First win as professionals"; Pioneers.TITLE -> "First title in a top league"; else -> "First world championship" }

/** A club that came out of the amateur leagues: the squad that won its place, and who of them was there for its firsts (see mgmt.Pioneers). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PioneerCard(vm: GameVm, w: World, team: Team) {
    val v = report(vm, w, "pioneers|${team.id}|${w.covered.size}") { listOfNotNull(Pioneers.read(w, team)) }?.firstOrNull() ?: return
    Card("The squad that went up", right = { Muted("${v.season}", 11) }) {
        if (v.event >= 0) FlowRow { Facts("They won the place in "); CompLink(w, v.event, size = 12.sp, maxLines = 2) }
        when (v.source) {
            Pioneers.Source.NONE -> Note(if (v.event >= 0) "Who played there is not on record." else "Who played for the place is not on record: it was won before the career kept it, or the whole country's league turned professional.")
            Pioneers.Source.LINEUP -> Facts("The lineup of the day the club went up; no match of its own decided the place.")
            else -> {}
        }
        if (v.squad.isNotEmpty()) { Gap(6); FlowRow(Modifier.fillMaxWidth()) { for (id in v.squad) Pioneer(vm, w, team, id) } }
        for (kind in Pioneers.KINDS) {
            HorizontalDivider(color = Ui.line, modifier = Modifier.padding(vertical = 8.dp))
            val m = v.moments.firstOrNull { it.kind == kind }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title(kind), color = if (m != null) Ui.gold else Ui.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Muted(if (m == null) "still to come" else Dates.format(m.day), 11)
            }
            if (m != null) MomentLines(vm, w, team, m, v.squad)
        }
    }
}

/** Somebody of the squad: the picture, the name and where they are today. */
@Composable
private fun Pioneer(vm: GameVm, w: World, team: Team, id: Int) {
    val p = w.players[id]
    Column(Modifier.width(74.dp).padding(end = 6.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.clickable { vm.go(Screen.Player(id)) }) { PlayerPic(p, 44.dp) }
        PlayerLink(w, id, size = 12.sp, weight = FontWeight.SemiBold)
        if (p.retired) Facts("retired", 10) else if (p.teamId == team.id) Text("still here", color = Ui.win, fontSize = 10.sp)
        else if (p.teamId >= 0) TeamLink(w, p.teamId, short = true, color = Ui.muted, size = 10.sp) else Facts("no club", 10)
    }
}

/** What happened at one of the firsts and who of the squad that went up played in it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MomentLines(vm: GameVm, w: World, team: Team, m: PioneerMoment, squad: List<Int>) {
    val f = w.fixtures.getOrNull(m.fixtureId)
    CompLink(w, m.compId, size = 12.sp, maxLines = 2)
    if (f != null) FlowRow(Modifier.clickable { vm.go(Screen.Match(f.id)) }) {
        val mine = f.a == team.id
        Facts((if (m.kind == Pioneers.WORLDS) "first match " else if (m.kind == Pioneers.TITLE) "last match " else "") + "${if (mine) f.scoreA else f.scoreB}–${if (mine) f.scoreB else f.scoreA} against ")
        TeamLink(w, if (mine) f.b else f.a, size = 12.sp)
    }
    if (squad.isNotEmpty()) {
        if (m.played.isEmpty()) Facts("Nobody of the squad that went up played.")
        else PlayerNames(w, m.played, label = "${m.played.size} of the ${counted(squad.size, "player")} played: ", color = Ui.text, size = 12.sp)
    }
    if (m.kind == Pioneers.TITLE && m.lifted.isNotEmpty()) PlayerNames(w, m.lifted, label = "Lifted the trophy: ", color = Ui.gold, size = 12.sp)
    if (!m.counted) Facts("The box score is gone: these are the players of the whole event.")
}

/** Home, for some days after one of these firsts. */
@Composable
internal fun PioneerHomeCard(vm: GameVm, w: World, team: Team) {
    val m = Pioneers.fresh(w, team) ?: return
    val squad = w.wentUp.lastOrNull { it.teamId == team.id && it.amateur }?.players ?: return
    Card(title(m.kind), onTitle = { vm.go(Screen.Team(team.id, TEAM_HISTORY)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) { TeamPic(team, 20.dp); HGap(6); TeamLink(w, team.id, weight = FontWeight.Bold) }
        MomentLines(vm, w, team, m, squad)
        CardLink("The squad that went up") { vm.go(Screen.Team(team.id, TEAM_HISTORY)) }
    }
}
