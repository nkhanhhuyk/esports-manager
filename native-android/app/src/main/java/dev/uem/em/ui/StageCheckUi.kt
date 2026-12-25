package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.percent
import dev.uem.em.mgmt.Practice
import dev.uem.em.mgmt.Roles
import dev.uem.em.mgmt.StageCheck
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Scale
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

private const val FEW = 8
private const val MORE = 3

/** Practice and official games with the same pick, map or strategy side by side (see mgmt.StageCheck), and one of them to rehearse. */
@Composable
internal fun StageCheckCard(vm: GameVm, w: World, team: Team, locked: Boolean = false) {
    val t = Catalogue.get(team.titleId)
    var far by rememberSaveable(team.id) { mutableStateOf(false) }
    val v = steadyReport(vm, w, "stage-${team.id}-${team.practice.size}-$far") { StageCheck.read(w, team, if (far) MORE else 1) }
    Card("Scrims and stage", right = { if (v != null && v.version.isNotEmpty()) Muted("patch ${v.version}", 11) }) {
        if (v == null) { EmptyNote("Reading the box scores…"); return@Card }
        Pill(if (far) "The last $MORE patches" else "This patch") { far = !far }
        val kinds = listOf(StageCheck.PICK to (if (t.isMoba) "Picks" else "Agents"), StageCheck.MAP to "Maps", StageCheck.STYLE to "Strategies").filter { (k, _) -> v.rows.any { it.kind == k } }
        if (kinds.isEmpty()) { EmptyNote(if (far) "No scrim and no official game on these patches." else "No scrim and no official game on this patch yet."); return@Card }
        v.offer?.let { if (!locked) Rehearse(vm, w, t, team, it) }
        var tab by rememberSaveable(team.id) { mutableIntStateOf(0) }
        var all by rememberSaveable(team.id) { mutableStateOf(false) }
        val at = tab.coerceIn(kinds.indices)
        if (kinds.size > 1) Tabs(kinds.map { it.second }, at) { tab = it; all = false }
        val rows = v.rows.filter { it.kind == kinds[at].first }
        val seen = if (all) rows else rows.take(FEW)
        Table(listOf(Col(kinds[at].second.removeSuffix("s").replace("Strategie", "Strategy"), 104.dp, false), Col("Scrims", 54.dp), Col("vs", 32.dp), Col("Stage", 54.dp), Col("vs", 32.dp)), seen.size) { r, col ->
            val x = seen[r]
            when (col) {
                0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                    val name = StageCheck.name(t, x.kind, x.key)
                    if (x.kind == StageCheck.PICK) { CharPic(x.key, name, 22.dp); HGap(5) }
                    Text(name, color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                1 -> Score(x.scrims); 2 -> Num(if (x.scrims.games > 0) Scale.text(x.scrims.level) else "", Ui.muted)
                3 -> Score(x.stage); else -> Num(if (x.stage.games > 0) Scale.text(x.stage.level) else "", Ui.muted)
            }
        }
        if (rows.size > FEW) CardLink(if (all) "Fewer" else "All ${rows.size}") { all = !all }
        verdicts(t, rows).forEach { Facts(it) }
        val from = if (v.since > 0) "Since ${Dates.short(v.since)}" else "Since the first day"
        Facts("$from: ${counted(v.blocks, "scrim block")} and ${counted(v.series, "official series", "official series")}. \"vs\" is how strong the opponents' lineups are; a handful of games proves little." +
            (if (v.cut) " Older scrims are no longer on file." else "") + (if (v.unread > 0) " ${counted(v.unread, "series has", "series have")} no box score any more." else "") +
            (if (v.untold > 0 && kinds[at].first == StageCheck.STYLE) " Strategies of ${counted(v.untold, "older official game")} were not written down." else ""))
    }
}

@Composable
private fun Score(s: StageCheck.Side) = if (s.games == 0) Num("–", Ui.muted) else Num("${s.wins}–${s.games - s.wins}", if (s.games < 3) Ui.text else if (s.wins * 2 > s.games) Ui.win else if (s.wins * 2 < s.games) Ui.loss else Ui.text)

/** What differs between practice and stage, when there are games enough of both to say so. */
private fun verdicts(t: TitleDef, rows: List<StageCheck.Row>): List<String> {
    val both = rows.filter { it.scrims.games >= 4 && it.stage.games >= 3 }.map { it to it.stage.wins.toDouble() / it.stage.games - it.scrims.wins.toDouble() / it.scrims.games }
    val out = ArrayList<String>()
    both.minByOrNull { it.second }?.takeIf { it.second <= -0.3 }?.let { (r, _) -> out.add("${StageCheck.name(t, r.kind, r.key)}: ${percent(r.scrims.wins, r.scrims.games)}% in scrims, ${percent(r.stage.wins, r.stage.games)}% on stage. Practice flatters it.") }
    both.maxByOrNull { it.second }?.takeIf { it.second >= 0.3 }?.let { (r, _) -> out.add("${StageCheck.name(t, r.kind, r.key)}: ${percent(r.stage.wins, r.stage.games)}% on stage, ${percent(r.scrims.wins, r.scrims.games)}% in scrims. It is better than practice says.") }
    return out
}

@Composable
private fun Rehearse(vm: GameVm, w: World, t: TitleDef, team: Team, o: StageCheck.Offer) = Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
    val r = o.row; val name = StageCheck.name(t, r.kind, r.key)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (r.kind == StageCheck.PICK) { CharPic(r.key, name, 30.dp); HGap(8) }
        Column(Modifier.weight(1f)) {
            Text("Worth a rehearsal: $name", color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Facts("${r.scrims.wins}–${r.scrims.games - r.scrims.wins} in scrims" + (r.slots.firstOrNull()?.let { " (${t.lineupRoles[it].short})" } ?: "") + ", " + if (r.stage.games == 0) "not shown on stage yet" else "${counted(r.stage.games, "game")} on stage")
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) { Facts("${Dates.format(o.day)}, one block with "); TeamLink(w, o.partner, size = 12.sp, modifier = Modifier.weight(1f, fill = false)) }
    Gap(4)
    if (Roles.can(w, "tactics")) Pill("Rehearse it", Ui.accent) {
        vm.toast = if (Practice.rehearse(w, team, w.teams[o.partner], o.day, r.kind, r.key)) "$name is in the practice calendar for ${Dates.format(o.day)}." else "That day is taken."
        vm.edit()
    } else Facts(Roles.denyReason(w, "tactics"))
}
