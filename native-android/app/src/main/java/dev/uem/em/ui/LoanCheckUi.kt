package dev.uem.em.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.percent
import dev.uem.em.core.plusMinus
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.LoanCheck
import dev.uem.em.mgmt.Roles
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Scale
import dev.uem.em.titles.Catalogue

private const val FIRST = 5

/** The colour of a share of games started. */
private fun shareColor(started: Int, games: Int) = if (games < 4) Ui.text else if (started * 3 < games) Ui.loss else if (started * 3 >= games * 2) Ui.win else Ui.text

private fun gained(from: Double, to: Double) = Scale.delta(from, to)
private fun gainColor(d: Double) = if (d >= 0.05) Ui.win else if (d <= -0.05) Ui.loss else Ui.muted

/** The players a team has out on loan in one table (on the squad page). */
@Composable
internal fun LoanCard(vm: GameVm, w: World, team: Team) {
    val views = steadyReport(vm, w, "loans-${team.id}") { LoanCheck.out(w).filter { it.loanFrom == team.id }.map { LoanCheck.read(w, it) } } ?: return
    if (views.isEmpty()) return
    Card("Out on loan", onTitle = { vm.go(Screen.Loans()) }) {
        Table(listOf(Col("Player", 118.dp, false), Col("Club", 58.dp, false), Col("Started", 60.dp), Col("Ability", 48.dp)), views.size, onRow = { vm.go(Screen.Loans()) }) { r, col ->
            val v = views[r]
            when (col) {
                0 -> PlayerChip(w.players[v.player], vm, 20.dp)
                1 -> TeamLink(w, v.club, short = true, size = 12.sp)
                2 -> Num("${v.started} / ${v.games}", shareColor(v.started, v.games))
                else -> gained(v.from, v.now.ca).let { Num(plusMinus(it), gainColor(it)) }
            }
        }
        CardLink("Month by month") { vm.go(Screen.Loans()) }
    }
}

/** Every player out on loan: how much they play, where, how they get on, and in a window a better place. [player]: one of yours to send out. */
@Composable
fun LoansScreen(vm: GameVm, w: World, player: Int) {
    val sending = w.players.getOrNull(player)?.takeIf { it.loanFrom < 0 && w.isUserTeam(it.teamId) && !it.retired }
    val views = steadyReport(vm, w, "loans") { LoanCheck.out(w).map { LoanCheck.read(w, it) } }
    Workspace(vm, "Team operations", "Out on loan", listOf(Screen.Squad, Screen.Market), .36f, summary = {
        item(key = "loans-head") {
            val v = views.orEmpty()
            Tiles(listOf(
                Tile("Out on loan", if (views == null) "…" else "${v.size}"),
                Tile("Games started", if (v.isEmpty()) "–" else "${v.sumOf { it.started }} / ${v.sumOf { it.games }}", if (v.isEmpty()) "" else "${percent(v.sumOf { it.started }, v.sumOf { it.games })}% of their clubs' games"),
                Tile("On the bench", "${v.count { it.benched >= 2 }}", "for two months or longer", color = if (v.any { it.benched >= 2 }) Ui.loss else Ui.text),
            ))
        }
        item(key = "loans-how") { Card { Note("Your staff write one report for all of them on the first of every month. A loan ends on 31 December, or earlier when you end it in a transfer window.") } }
    }) {
        if (sending != null) item(key = "send") {
            Card("A loan for ${sending.handle}", onTitle = { vm.go(Screen.Player(sending.id)) }) {
                var option by rememberSaveable(sending.id) { mutableStateOf(false) }
                val home = w.teams[sending.teamId]
                Pill(if (option) "With an option to buy for ${dev.uem.em.core.formatMoney(Economy.marketValue(w, sending) * 1.1)}" else "Without an option to buy") { option = !option }
                Gap(4)
                Places(vm, w, sending, home) { to -> vm.toast = Deals.loanOut(w, sending.id, option, to).text; vm.edit() }
            }
        }
        if (views == null) item(key = "loans-wait") { Card { EmptyNote("Reading the box scores…") } }
        else if (views.isEmpty() && sending == null) item(key = "loans-none") { Card { EmptyNote("Nobody is out on loan. Players aged 22 or younger can go on loan from their own page.") } }
        else for (v in views) item(key = "loan-${v.player}") { LoanOf(vm, w, v) }
        item { Gap(16) }
    }
}

@Composable
private fun LoanOf(vm: GameVm, w: World, v: LoanCheck.View) {
    val p = w.players[v.player]; val t = Catalogue.get(p.titleId)
    fun role(id: String) = t.roles.firstOrNull { it.id == id }?.name ?: id
    Card(p.handle, onTitle = { vm.go(Screen.Player(p.id)) }, right = { if (v.benched >= 2) Tag("On the bench", Ui.loss.copy(alpha = 0.25f)) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PlayerPic(p, 40.dp); HGap(10)
            Column(Modifier.weight(1f)) {
                TeamChip(w, v.club, vm, 20.dp)
                Facts(if (v.whole) "On loan since ${Dates.format(v.since)}, until 31 December ${p.loanUntil}" else "Until 31 December ${p.loanUntil}")
            }
        }
        Gap(4)
        KV("Games started") { Text(if (v.games == 0) "no games yet" else "${v.started} of ${v.games} (${percent(v.started, v.games)}%)", color = shareColor(v.started, v.games), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        if (v.roles.isNotEmpty()) KV("Positions", v.roles.joinToString(", ") { (r, n) -> "${role(r)} $n" })
        KV("Ability") { gained(v.from, v.now.ca).let { d -> Text("${Scale.text(v.from, 1)} → ${Scale.text(v.now.ca, 1)}  (${plusMinus(d)})", color = gainColor(d), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) } }
        // (The months as the reports counted them; the running one at the end.)
        val months = v.months + v.now
        if (v.months.isNotEmpty()) {
            Gap(4)
            Table(listOf(Col("Until", 92.dp, false), Col("Games", 48.dp), Col("Started", 56.dp), Col("Ability", 56.dp)), months.size) { r, col ->
                val m = months[r]; val before = if (r == 0) v.from else months[r - 1].ca
                when (col) {
                    0 -> Text(if (r == months.lastIndex) "today" else Dates.short(m.day - 1), color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    1 -> Num("${m.games}")
                    2 -> Num("${m.started}", shareColor(m.started, m.games))
                    else -> gained(before, m.ca).let { Num(plusMinus(it), gainColor(it)) }
                }
            }
        }
        if (v.benched >= 2) Text("Hardly played for ${counted(v.benched, "month")} in a row.", color = Ui.loss, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        if (!Roles.can(w, "transfers")) { Facts(Roles.denyReason(w, "transfers")); return@Card }
        val held = LoanCheck.held(w, p)
        if (held != null) { Facts(held); return@Card }
        var looking by rememberSaveable(p.id) { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(if (looking) "Close" else "Find another club", Ui.accent) { looking = !looking }
            HGap(8)
            Pill("End the loan") { vm.toast = LoanCheck.recall(w, p).text; vm.edit() }
        }
        if (looking) { Gap(6); Places(vm, w, p, w.teams[p.loanFrom]) { to -> vm.toast = LoanCheck.move(w, p, to).text; vm.edit() } }
    }
}

/** Clubs that would take a player on loan, those where they would start first. */
@Composable
private fun Places(vm: GameVm, w: World, p: Player, home: Team, send: (Int) -> Unit) {
    val places = report(vm, w, "loan-places-${p.id}-${p.teamId}") { LoanCheck.places(w, p, home).let { l -> l.count { it.starts } to l.take(30).map { it to Lineups.strength(w, w.teams[it.team]) } } } ?: return EmptyNote("Asking the clubs…")
    val (starts, list) = places
    if (list.isEmpty()) { LinkedText("No club can take ${p.handle} on loan now.", Ui.muted, 13.sp, people = listOf(p.id)); return }
    var shown by rememberSaveable(p.id) { mutableIntStateOf(FIRST) }
    LinkedText(if (starts == 0) "${p.handle} would start at none of the clubs that can take them." else "${p.handle} would start at ${counted(starts, "club")} that can take them. The strongest come first.", Ui.muted, 12.sp, people = listOf(p.id))
    for ((x, level) in list.take(shown)) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("place:${x.team}"), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            TeamChip(w, x.team, vm, 18.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Muted((w.leagues.getOrNull(w.teams[x.team].leagueId)?.short?.let { "$it · " } ?: "") + "strength ${Scale.text(level)} · " + (if (!x.starts) "behind " else if (x.rival >= 0) "ahead of " else "the position is free"), 11)
                if (x.rival >= 0) PlayerLink(w, x.rival, size = 11.sp)
            }
        }
        HGap(8)
        Pill("Send there", if (x.starts) Ui.accent else Ui.card2) { send(x.team) }
    }
    if (list.size > shown) CardLink("More clubs") { shown += 10 }
}
