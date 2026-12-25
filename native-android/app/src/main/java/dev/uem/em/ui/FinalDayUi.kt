package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.ordinal
import dev.uem.em.mgmt.FinalDay
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import kotlin.math.roundToInt

/** The chance of something that is neither certain nor out of reach (it can have happened in every one of the runs, or in none). */
private fun chance(p: Double) = pct(p.coerceIn(1e-6, 1 - 1e-6))
private fun pct(p: Double) = (p * 100).roundToInt().let { if (it <= 0 && p > 0) "under 1%" else if (it >= 100 && p < 1) "over 99%" else "$it%" }

/** The competition page, while the last matches of a table are left: the way to [FinalDayScreen]. */
@Composable
internal fun FinalDayCard(vm: GameVm, w: World, c: Competition) {
    if (dev.uem.em.mgmt.Spoilers.inComp(w, c.id).isNotEmpty()) return
    val d = remember(w, vm.version, w.day, c.id) { FinalDay.read(w, c) } ?: return
    val n = d.groups.sumOf { it.left.size }
    Card("Final-day scenarios", onTitle = { vm.go(Screen.FinalDay(c.id, d.stage)) }) {
        Facts("${counted(n, "match is", "matches are")} left before the table is final. Make up the scores and see who goes through, who goes down and what your club needs.")
        CardLink("Try the scores") { vm.go(Screen.FinalDay(c.id, d.stage)) }
    }
}

/** The last matches of a table with made-up scores (see mgmt.FinalDay): the table they would give, what is certain, what is level, and which other matches matter. */
@Composable
internal fun FinalDayScreen(vm: GameVm, w: World, compId: Int, stage: Int) {
    val c = w.comps.getOrNull(compId)
    val d = remember(w, vm.version, w.day, compId, stage) { c?.let { FinalDay.read(w, it, stage) } }
    if (c == null || d == null) { DetailPage(summary = { item { Card { EmptyNote("This table is final, or its last matches are still to come."); if (c != null) CardLink("The competition") { vm.replace(Screen.Comp(c.id)) } } } }) {}; return }
    // (Fixture, maps of the first team, maps of the second: a flat list, so that it survives a turn of the phone.)
    var made by rememberSaveable(compId, stage) { mutableStateOf(listOf<Int>()) }
    val left = remember(d) { d.groups.flatMap { it.left }.sortedWith(compareBy({ it.day }, { it.id })) }
    val given = remember(made, d) { val ids = left.mapTo(HashSet()) { it.id }; made.chunked(3).filter { it.size == 3 && it[0] in ids }.associate { it[0] to (it[1] to it[2]) } }
    fun set(m: Map<Int, Pair<Int, Int>>) { made = m.flatMap { (id, s) -> listOf(id, s.first, s.second) } }
    val o = rememberOffMain(d, given) { FinalDay.outlook(w, d, given) }
    val teams = remember(d) { d.groups.flatMap { g -> FinalDay.real(w, g.rows) } }
    var focus by rememberSaveable(compId, stage) { mutableIntStateOf(teams.firstOrNull { w.isMine(it) } ?: teams.firstOrNull { it in w.followed } ?: teams.first()) }
    Workspace(vm, "Final-day scenarios", "Last matches", listOf(Screen.Comp(c.id)), .5f, summary = {
        item(key = "about") {
            Card("What if?", right = { CompLink(w, c.id, c.short, Ui.accent, 12.sp) }) {
                Facts("Tap a score for each match. Nothing here touches the real table. Teams level on wins, maps won and maps lost stay open.")
                Gap(6)
                Row {
                    Pill("Likely results") { set(left.associate { f -> f.id to (given[f.id] ?: FinalDay.likely(w, f)) }) }
                    if (given.isNotEmpty()) Pill("Clear all") { set(emptyMap()) }
                }
            }
        }
        if (o != null) item(key = "focus") { FocusCard(w, d, o, teams, focus, given) { focus = it } }
        if (o != null) for ((i, t) in o.tables.withIndex()) item(key = "table-$i") { WhatIfTable(w, d, t, if (d.groups.size > 1) "Group ${'A' + d.groups[i].index}" else "The table would be", focus) { focus = it } }
    }) {
        val (alive, dead) = left.partition { it.id in given || o == null || o.stake(it.id) >= 0.03 }
        for ((day, list) in alive.groupBy { it.day }) item(key = "day-$day") {
            Card(Dates.format(day)) { for (f in list) Match(w, f, given[f.id], focus) { s -> set(if (s == null) given - f.id else given + (f.id to s)) } }
        }
        if (dead.isNotEmpty()) item(key = "dead") {
            var open by rememberSaveable(compId, stage) { mutableStateOf(false) }
            Card("Nothing hangs on these") {
                if (open) for (f in dead) Match(w, f, null, focus) { s -> if (s != null) set(given + (f.id to s)) }
                CardLink(if (open) "Hide them" else counted(dead.size, "match", "matches")) { open = !open }
            }
        }
    }
}

/** A match and its possible scores as one row of small buttons. */
@Composable
private fun Match(w: World, f: Fixture, given: Pair<Int, Int>?, focus: Int, pick: (Pair<Int, Int>?) -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamLink(w, f.a, color = if (f.a == focus) Ui.gold else Ui.text, size = 13.sp, weight = if (given != null && given.first > given.second) FontWeight.Bold else null, modifier = Modifier.weight(1f))
        HGap(8)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { TeamLink(w, f.b, color = if (f.b == focus) Ui.gold else Ui.text, size = 13.sp, weight = if (given != null && given.second > given.first) FontWeight.Bold else null) }
    }
    Gap(4)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (s in FinalDay.scores(f.bestOf)) {
            val on = given == s
            Text("${s.first}–${s.second}", color = if (on) Ui.onAccent else Ui.text, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else null, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) Ui.accent else Ui.card2).clickable { pick(if (on) null else s) }.testTag("score:${f.id}:${s.first}-${s.second}").padding(vertical = 9.dp))
        }
    }
}

@Composable
private fun FocusCard(w: World, d: FinalDay.Desk, o: FinalDay.Outlook, teams: List<Int>, focus: Int, given: Map<Int, Pair<Int, Int>>, pick: (Int) -> Unit) {
    val r = o.row(focus) ?: return
    Card("What it means for") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Select("Team", teams.map { w.teams[it].name }, teams.indexOf(focus).coerceAtLeast(0)) { pick(teams[it]) }
        }
        val place = if (r.from == r.to) ordinal(r.from) else "${ordinal(r.from)} to ${ordinal(r.to)}"
        KV(if (d.groups.flatMap { it.left }.all { it.id in given }) "Place" else "Place so far") { Row(verticalAlignment = Alignment.CenterVertically) { TeamLink(w, focus, short = true, weight = FontWeight.Bold); Text("  $place", color = Ui.text, fontSize = 13.sp) } }
        for ((k, p) in d.prizes.withIndex()) {
            val (text, color) = when (r.fates[k]) {
                FinalDay.Fate.IN -> (if (p.good) "certain" else "certain, sadly") to (if (p.good) Ui.win else Ui.loss)
                FinalDay.Fate.OUT -> (if (p.good) "out of reach" else "safe from it") to (if (p.good) Ui.loss else Ui.win)
                FinalDay.Fate.LEVEL -> "a tiebreak decides" to Ui.gold
                FinalDay.Fate.OPEN -> chance(r.chances[k]) to Ui.text
            }
            KV(p.label, text, color)
        }
        if (r.level.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) { Facts("Level on everything with "); for ((i, id) in r.level.withIndex()) { TeamLink(w, id, short = true, size = 12.sp); if (i < r.level.size - 1) Facts(", ") } }
        // The first prize that is still open: what the club's own match and the others mean for it.
        val k = r.fates.indexOfFirst { it == FinalDay.Fate.OPEN }.takeIf { it >= 0 } ?: return@Card
        val p = d.prizes[k]
        fun better(a: Double, b: Double) = if (p.good) a > b else a < b
        for (f in d.groups.flatMap { it.left }.filter { it.id !in given && (it.a == focus || it.b == focus) }) {
            val (x, y) = o.swing(f.id, focus, k) ?: continue
            val (win, loss) = if (f.a == focus) x to y else y to x
            Gap(4)
            Row(verticalAlignment = Alignment.CenterVertically) { Facts("Own match against "); TeamLink(w, if (f.a == focus) f.b else f.a, size = 12.sp, modifier = Modifier.weight(1f, fill = false)) }
            Text("${p.label}: " + if (pct(win) == pct(loss)) "${pct(win)} with a win or a loss" else "${pct(win)} with a win, ${pct(loss)} with a loss", color = Ui.text, fontSize = 13.sp)
        }
        val others = remember(o, focus, k) { FinalDay.matters(d, o, focus, k, given).take(3) }
        if (others.isNotEmpty()) SectionLabel("Other results that matter")
        for ((f, a, b) in others) {
            val best = if (better(a, b)) f.a else f.b
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                TeamLink(w, best, short = true, color = Ui.win, weight = FontWeight.Bold); Facts(" to beat "); TeamLink(w, if (best == f.a) f.b else f.a, short = true, modifier = Modifier.weight(1f))
                Text("${pct(if (best == f.a) a else b)}, else ${pct(if (best == f.a) b else a)}", color = Ui.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun WhatIfTable(w: World, d: FinalDay.Desk, rows: List<FinalDay.Row>, title: String, focus: Int, pick: (Int) -> Unit) = Card(title) {
    val moba = dev.uem.em.titles.Catalogue.get(w.comps[d.comp].titleId).isMoba
    Table(listOf(Col("#", 38.dp), Col("Team", 92.dp, false), Col("W-L", 40.dp), Col(if (moba) "Games" else "Maps", 40.dp), Col("", 92.dp)), rows.size, onRow = { pick(rows[it].team) }, highlight = { rows[it].team == focus }) { i, col ->
        val r = rows[i]
        when (col) {
            0 -> Num(if (r.from == r.to) "${r.from}" else "${r.from}–${r.to}", if (r.from == r.to) Ui.muted else Ui.gold)
            1 -> TeamLink(w, r.team, short = true, weight = if (w.isMine(r.team)) FontWeight.Bold else null)
            2 -> Num("${r.w}-${r.l}", bold = true)
            3 -> Num(dev.uem.em.core.plusMinus((r.gw - r.gl).toDouble(), 0), Ui.muted)
            else -> { val (text, color) = verdict(d, r); Text(text, color = color, fontSize = 11.sp, maxLines = 1) }
        }
    }
}

/** A team's lot in a word: the way on when it has it, the way down when that is certain, a tiebreak, or its chance. */
private fun verdict(d: FinalDay.Desk, r: FinalDay.Row): Pair<String, Color> {
    for ((k, p) in d.prizes.withIndex()) if (r.fates[k] == FinalDay.Fate.IN) return p.label to (if (p.good) Ui.win else Ui.loss)
    if (r.fates.any { it == FinalDay.Fate.LEVEL }) return "tiebreak" to Ui.gold
    val k = d.prizes.indices.filter { r.fates[it] == FinalDay.Fate.OPEN }.maxByOrNull { r.chances[it] } ?: return (if (d.prizes.any { it.good }) "out" else "safe") to Ui.muted
    return (if (d.prizes[k].good) chance(r.chances[k]) else "down: ${chance(r.chances[k])}") to (if (d.prizes[k].good) Ui.text else Ui.loss)
}
