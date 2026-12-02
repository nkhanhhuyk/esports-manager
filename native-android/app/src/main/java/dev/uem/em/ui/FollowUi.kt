package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.model.Fixture
import dev.uem.em.model.World

/**
 * The schedule strip under the top bar (like Basketball GM's): the last results and next matches of one team you
 * follow (or manage), updated day by day while a simulation runs; tap a result for its match page. The team is
 * picked with the button at the bottom right ([FollowSwitch]), which lists only teams you follow, with a search.
 */
object Follow {
    /** Teams to choose from: yours, then the ones you follow. */
    fun choices(w: World): List<Int> = (w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().filter { w.teams.getOrNull(it)?.active == true } + w.followed).distinct().filter { it in w.teams.indices }

    fun current(vm: GameVm, w: World): Int? = vm.tickerTeam.takeIf { it in choices(w) } ?: choices(w).firstOrNull()

    /** Recent results (newest last) and upcoming fixtures of a team. */
    fun schedule(w: World, team: Int): Pair<List<Fixture>, List<Fixture>> {
        val next = ArrayList<Fixture>()
        for (d in w.day..(w.day + 45)) { for (id in w.schedule[d].orEmpty()) w.fixtures[id].let { if (!it.done && (it.a == team || it.b == team)) next.add(it) }; if (next.size >= 5) break }
        // Recent results: the newest fixtures are near the end of the list (scheduled with their events).
        val past = ArrayList<Fixture>()
        var i = w.fixtures.size - 1
        var scanned = 0
        while (i >= 0 && past.size < 4 && scanned < 40_000) {
            val f = w.fixtures[i]; i--; scanned++
            if (f.done && (f.a == team || f.b == team) && f.day >= w.day - 120) past.add(f)
        }
        return past.sortedBy { it.day }.takeLast(4) to next.sortedBy { it.day }
    }
}

@Composable
fun FollowTicker(vm: GameVm, w: World) {
    val team = Follow.current(vm, w) ?: return
    // Refreshed with the screens (about once a second while simulating), not after every simulated day.
    val (past, next) = remember(vm.version, team) { Follow.schedule(w, team) }
    if (past.isEmpty() && next.isEmpty()) return
    Row(Modifier.fillMaxWidth().background(Ui.card).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(w.teams[team].short, color = Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.go(Screen.Team(team)) })
        for (f in past) {
            val mine = if (f.a == team) 0 else 1
            val won = f.winner == team
            val opp = w.teams[if (mine == 0) f.b else f.a]
            val sc = if (mine == 0) "${f.scoreA}-${f.scoreB}" else "${f.scoreB}-${f.scoreA}"
            Column(Modifier.background(if (won) Ui.win.copy(alpha = 0.18f) else Ui.loss.copy(alpha = 0.18f), RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Match(f.id)) }.padding(horizontal = 7.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${if (won) "W" else "L"} $sc", color = if (won) Ui.win else Ui.loss, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("vs ${opp.short}", color = Ui.muted, fontSize = 9.sp, maxLines = 1)
            }
        }
        for (f in next) {
            val opp = w.teams[if (f.a == team) f.b else f.a]
            Column(Modifier.border(1.dp, Ui.line, RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Team(opp.id)) }.padding(horizontal = 7.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Dates.short(f.day), color = Ui.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("vs ${opp.short}", color = Ui.muted, fontSize = 9.sp, maxLines = 1)
            }
        }
    }
}

/** The button at the bottom right: which followed team the schedule strip shows (with a search). */
@Composable
fun FollowSwitch(vm: GameVm, w: World, modifier: Modifier) {
    val choices = Follow.choices(w)
    if (choices.isEmpty()) return
    val cur = Follow.current(vm, w) ?: return
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Row(modifier.background(Ui.card2, RoundedCornerShape(20.dp)).border(1.dp, Ui.line, RoundedCornerShape(20.dp)).clickable { open = true }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TeamPic(w.teams[cur], 20.dp)
        Spacer(Modifier.width(6.dp))
        Text(w.teams[cur].short, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(" ▾", color = Ui.muted, fontSize = 11.sp)
    }
    if (open) {
        var q by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
        AlertDialog(onDismissRequest = { open = false }, containerColor = Ui.card2,
            title = { Text("Schedule of…", fontSize = 16.sp) },
            text = {
                Column {
                    OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Search your teams and followed teams") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.padding(4.dp))
                    val list = choices.map { w.teams[it] }.filter { q.isBlank() || it.name.contains(q, true) || it.short.contains(q, true) || dev.uem.em.titles.Catalogue.get(it.titleId).short.contains(q, true) }
                    // A plain scrolling column (a lazy list inside a dialog's text never settled its layout).
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        for (t in list.take(150)) {
                            Row(Modifier.fillMaxWidth().clickable { vm.tickerTeam = t.id; open = false }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                TeamPic(t, 24.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(t.name, color = if (t.id == cur) Ui.accent else Ui.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(dev.uem.em.titles.Catalogue.get(t.titleId).short, color = Ui.muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close", color = Ui.accent) } })
    }
}
