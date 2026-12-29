package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.PickCall
import dev.uem.em.mgmt.Pickem
import dev.uem.em.mgmt.PickemEntry
import dev.uem.em.model.Competition
import dev.uem.em.model.World

/** Championships you could call today and have not. */
internal fun pickemWaiting(w: World): Int = if (w.titles.isEmpty()) 0 else Pickem.openNow(w).count { Pickem.entry(w, it) == null }

/** Pick'em (see mgmt.Pickem): the call of one world championship, or the overview of what is open and how your years went. */
@Composable
internal fun PickemScreen(vm: GameVm, w: World, id: Int) {
    val open = remember(w, w.day, vm.version) { Pickem.openNow(w) }
    val c = w.comps.getOrNull(id)?.takeIf { Pickem.championship(it) } ?: open.firstOrNull()
    val e = c?.let { Pickem.entry(w, it) }
    Workspace(vm, "Pick'em", "Your years", listOfNotNull(c?.let { Screen.Comp(it.id) }, Screen.Comps), .5f, summary = {
        item(key = "how") {
            Card("Call the world championship") {
                Facts("Before a world championship starts, say who reaches the knockout stage, the top four and the final, and who wins. The fans, the experts and your own staff call it too. Every round is worth eight points in all.", 13)
                val others = open.filter { it.id != c?.id }
                if (others.isNotEmpty()) { Gap(6); SectionLabel("Also open"); for (x in others) Row(Modifier.fillMaxWidth().clickable { vm.replace(Screen.Pickem(x.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { TitleTag(x.titleId); HGap(8); Box(Modifier.weight(1f)) { Facts(x.name, 13) }; Text(if (Pickem.entry(w, x) == null) "Call it" else "Change", color = Ui.accent, fontSize = 13.sp) } }
                if (c == null) { Gap(6); EmptyNote("No world championship is open now. It opens when its field is known, three days before the first match.") }
            }
        }
        if (c != null && dev.uem.em.mgmt.Spoilers.inComp(w, c.id).isNotEmpty()) item(key = "covered") { CoveredList(vm, w, dev.uem.em.mgmt.Spoilers.inComp(w, c.id), "Results covered", "The points of your calls wait until you have seen these.") }
        else if (c != null) {
            if (Pickem.open(w, c)) item(key = "edit${c.id}") { CallEditor(vm, w, c) }
            if (e != null) item(key = "four${c.id}") { FourCalls(w, c, e) }
            else if (!Pickem.open(w, c)) item(key = "none") { Card(null) { CompLink(w, c.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2); Facts(if (c.status == 0) "The call opens when the field is known, about ${Dates.format(c.startDay - 3)}." else "You made no call for this championship.", 13) } }
        }
    }) { years(vm, w) }
}

private fun encode(rounds: List<Collection<Int>>) = rounds.joinToString("|") { it.joinToString(",") }
private fun decode(s: String, n: Int): List<List<Int>> = s.split('|').map { r -> r.split(',').mapNotNull { it.toIntOrNull() } }.let { l -> List(n) { l.getOrNull(it).orEmpty() } }

/** Your call: a line for every team, and how far it goes. A tap on a round takes the team there (and through the rounds before it); a second tap takes it back out. */
@Composable
private fun CallEditor(vm: GameVm, w: World, c: Competition) {
    val sizes = Pickem.sizes(c)
    var text by rememberSaveable(c.id) { mutableStateOf(Pickem.entry(w, c)?.let { e -> encode(e.yours.rounds.map { it.teams }) } ?: "") }
    val rounds = decode(text, sizes.size)
    val group = remember(c.id) { Pickem.groupOf(c) }
    fun tap(team: Int, i: Int) {
        val now = rounds.map { it.toMutableList() }
        if (team in now[i]) { for (k in i until sizes.size) now[k].remove(team) }
        else for (k in 0..i) if (team !in now[k]) {
            if (now[k].size >= sizes[k]) { vm.toast = "\"${Pickem.label(c, k)}\" is full: take a team out first"; return }
            if (k == 0 && group.isNotEmpty() && now[0].count { group[it] == group[team] } >= c.stages[0].advance) { vm.toast = "Only ${c.stages[0].advance} teams of a group go through: take one out first"; return }
            now[k].add(team)
        }
        text = encode(now)
    }
    Card("Your call", right = { Facts("until the first match", 11) }) {
        CompLink(w, c.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2)
        Gap(6)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f)) { Facts("Team · rating", 11) }
            for (i in sizes.indices) Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(short(c, i), color = Ui.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("${rounds[i].size}/${sizes[i]}", color = if (rounds[i].size == sizes[i]) Ui.win else Ui.muted, fontSize = 11.sp)
            }
        }
        val order = c.stages.first().teamIds.ifEmpty { c.teamIds }.sortedWith(compareBy<Int> { group[it] ?: 0 }.thenByDescending { w.teams[it].elo })
        var last = -1
        for (id in order) {
            val g = group[id] ?: -1
            if (g != last) { last = g; Text("Group ${'A' + g}", color = Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f, fill = false)) { TeamChip(w, id, vm, 18.dp) }; HGap(6); Facts("${w.teams[id].elo.toInt()}", 11) }
                for (i in sizes.indices) {
                    val on = id in rounds[i]
                    Box(Modifier.width(46.dp).height(34.dp).padding(3.dp).background(if (on) (if (i == sizes.size - 1) Ui.gold else Ui.accent) else Ui.card2, RoundedCornerShape(8.dp)).clickable { tap(id, i) }
                        .testTag("pick:$id:$i").semantics { contentDescription = "${w.teams[id].name}: ${Pickem.label(c, i)}" }, contentAlignment = Alignment.Center) {
                        if (on) Text("✓", color = Ui.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Gap(8)
        val problem = Pickem.problem(c, rounds)
        Row {
            TextButton(onClick = { text = encode(Pickem.byRating(w, c).rounds.map { it.teams }) }) { Text("Fill in by rating", color = Ui.accent, fontSize = 13.sp) }
            TextButton(onClick = { text = "" }) { Text("Clear", color = Ui.accent, fontSize = 13.sp) }
        }
        if (problem != null) Facts(problem, 12)
        else PrimaryButton(if (Pickem.entry(w, c) == null) "Save my call" else "Change my call", Icons.Rounded.Done, Modifier.fillMaxWidth()) {
            if (Pickem.call(w, c, rounds)) { vm.edit(); vm.toast = "Your call is in" } else vm.toast = "The championship has begun: calls are closed"
        }
    }
}

/** A round in a few letters, for a narrow column. */
private fun short(c: Competition, i: Int) = when (val n = Pickem.sizes(c)[i]) { 1 -> "Winner"; 2 -> "Final"; else -> if (i == 0 && c.stages.size > 1) "Playoffs" else "Top $n" }

/** The four calls side by side, right ones in green as the rounds are settled. */
@Composable
private fun FourCalls(w: World, c: Competition, e: PickemEntry) {
    val reached = Pickem.reached(w, c)
    val calls = Pickem.calls(e)
    Card(if (c.done) "How it went" else "The four calls", right = { Facts(if (c.done) "of ${Pickem.most(c)} points" else "so far, of ${Pickem.most(c)} points", 11) }) {
        CompLink(w, c.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2)
        Gap(6)
        val points = calls.map { if (it.points >= 0) it.points else Pickem.points(c, it, reached) }
        Row(Modifier.fillMaxWidth()) {
            for ((k, who) in Pickem.WHO.withIndex()) Column(Modifier.weight(1f)) {
                Text(who, color = Ui.muted, fontSize = 11.sp, maxLines = 1)
                Text("${points[k]}", color = if (points[k] == points.max() && points[k] > 0) Ui.gold else Ui.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        for (i in Pickem.sizes(c).indices.reversed()) {
            Text(Pickem.label(c, i), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            val known = reached[i]
            // (Who it was in the end, whether anybody called it or not.)
            if (!known.isNullOrEmpty()) FlowRow(Modifier.padding(bottom = 3.dp)) {
                Facts(if (Pickem.sizes(c)[i] == 1) "Won it: " else "Reached it: ", 11)
                for ((j, id) in known.withIndex()) { TeamLink(w, id, short = true, size = 11.sp, weight = FontWeight.SemiBold); if (j < known.size - 1) Facts(", ", 11) }
            }
            Row(Modifier.fillMaxWidth()) { for (x in calls) Column(Modifier.weight(1f).padding(end = 4.dp)) { Called(w, x, i, known) } }
        }
    }
}

@Composable
private fun Called(w: World, call: PickCall, i: Int, known: Set<Int>?) {
    for (id in call.rounds.getOrNull(i)?.teams.orEmpty()) TeamLink(w, id, short = true, color = if (known == null) Ui.text else if (id in known) Ui.win else Ui.muted, size = 12.sp, weight = if (known != null && id in known) FontWeight.Bold else FontWeight.Normal)
}

/** Year after year: the points of the four, and how often you were the best of them. */
private fun LazyListScope.years(vm: GameVm, w: World) {
    val past = Pickem.history(w)
    item(key = "years") {
        Card("Your years") {
            if (past.isEmpty()) { EmptyNote("No championship you called is over yet."); return@Card }
            val best = past.count { e -> e.yours.points >= Pickem.calls(e).drop(1).maxOf { it.points } }
            Facts("You were the best of the four, or level with the best, in $best of ${dev.uem.em.core.counted(past.size, "championship")}. On average you made ${"%.1f".format(past.map { it.yours.points }.average())} points; the fans ${"%.1f".format(past.map { it.fans.points }.average())}, the experts ${"%.1f".format(past.map { it.experts.points }.average())}, your staff ${"%.1f".format(past.map { it.staff.points }.average())}.", 13)
            Gap(4)
            Table(listOf(Col("Year", 38.dp, false), Col("Event", 84.dp, false), Col("You", 34.dp), Col("Fans", 38.dp), Col("Experts", 52.dp), Col("Staff", 40.dp)), past.size, onRow = { vm.go(Screen.Pickem(past[it].compId)) }) { r, k ->
                val e = past[r]; val top = Pickem.calls(e).maxOf { it.points }
                @Composable fun n(p: Int) = Num("$p", if (p == top) Ui.gold else Ui.text, p == top)
                when (k) { 0 -> Num("${e.season}", Ui.muted); 1 -> CompLink(w, e.compId, w.comps.getOrNull(e.compId)?.short); 2 -> n(e.yours.points); 3 -> n(e.fans.points); 4 -> n(e.experts.points); else -> n(e.staff.points) }
            }
        }
    }
}

/** On the home page while a championship of your games can be called, and on the championship's own page. */
@Composable
internal fun PickemCard(vm: GameVm, w: World, c: Competition?) {
    val x = c ?: Pickem.openNow(w).firstOrNull { Pickem.entry(w, it) == null } ?: return
    if (!Pickem.championship(x)) return
    val e = Pickem.entry(w, x)
    val open = Pickem.open(w, x)
    if (!open && e == null) return
    Card("Pick'em", onTitle = { vm.go(Screen.Pickem(x.id)) }) {
        Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Pickem(x.id)) }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                LinkedText(if (open && e == null) "Who wins ${x.short}? Make your call before the first match." else if (open) "Your call for ${x.short} is in. You can change it until the first match."
                    else if (dev.uem.em.mgmt.Spoilers.inComp(w, x.id).isNotEmpty()) "Your call for ${x.short} is in. Its points wait until you have seen the results you covered." else {
                    val r = Pickem.reached(w, x); val p = Pickem.calls(e!!).map { if (it.points >= 0) it.points else Pickem.points(x, it, r) }
                    "Your call: ${p[0]} points${if (x.done) "" else " so far"}. Fans ${p[1]}, experts ${p[2]}, your staff ${p[3]}." }, Ui.muted, 13.sp)
            }
            Text(if (open && e == null) "Call it" else "See it", color = Ui.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
        }
    }
}
