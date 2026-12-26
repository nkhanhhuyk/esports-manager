package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.core.ordinal
import dev.uem.em.mgmt.FirstPro
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.LineupFit
import dev.uem.em.sim.Scale
import dev.uem.em.titles.Catalogue

/** Home, while the first window after going up is open: the way to [FirstProScreen]. */
@Composable
internal fun FirstProCard(vm: GameVm, w: World, team: Team) {
    val up = FirstPro.open(w, team) ?: return
    Card(if (up.amateur) "First pro season" else "One division up", onTitle = { vm.go(Screen.FirstPro(team.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) { TeamPic(team, 20.dp); HGap(6); TeamLink(w, team.id, weight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false)); Facts("  now in"); }
        LeagueLink(w, w.leagues[up.leagueId])
        Facts("Keep the squad that won the place, or rebuild with what the club can pay?")
        CardLink("Compare both") { vm.go(Screen.FirstPro(team.id)) }
    }
}

/** The squad that went up beside a rebuild the club can pay for (see mgmt.FirstPro). */
@Composable
internal fun FirstProScreen(vm: GameVm, w: World, teamId: Int) {
    val team = w.teams.getOrNull(teamId); val up = team?.let { FirstPro.open(w, it) }
    if (team == null || up == null) {
        DetailPage(summary = { item { Card { EmptyNote("No first season to plan at the moment. This page opens on 1 January when a club of yours has gone up, and closes with the transfer window.") } } }) {}
        return
    }
    val t = Catalogue.get(team.titleId)
    var held by rememberSaveable(teamId, up.season) { mutableStateOf("") }
    var no by rememberSaveable(teamId, up.season) { mutableStateOf("") }
    val v = steadyReport(vm, w, "first-pro-$teamId-$held-$no") { FirstPro.read(w, team, up, ids(held), ids(no)) }
    Workspace(vm, if (up.amateur) "First pro season" else "One division up", "Side by side", listOf(Screen.Market, Screen.Squad), .4f, summary = {
        item(key = "money") {
            Card("The money", right = { Muted("window to ${Dates.short(RegionalCalendar.closes(w, team).coerceAtLeast(w.day))}", 11) }) {
                Row(verticalAlignment = Alignment.CenterVertically) { TeamPic(team, 22.dp); HGap(6); TeamLink(w, team.id, weight = FontWeight.Bold) }
                LeagueLink(w, w.leagues[up.leagueId])
                Gap(4)
                if (up.grant > 0) KV("Backing from the league", formatMoney(up.grant), Ui.win)
                if (v == null) { EmptyNote("Counting…"); return@Card }
                KV("In the bank today", formatMoney(v.balance), if (v.balance >= 0) Ui.text else Ui.loss)
                KV("Rest of the year, before players", formatMoney(v.income), if (v.income >= 0) Ui.text else Ui.loss)
                KV("Agreements that run on", formatMoney(v.running * v.months / 12))
                KV("Left for new players", formatMoney(v.free), if (v.free > 0) Ui.win else Ui.loss)
                Facts("The backing is in the bank already. A month of the other costs stays there. Prize money and new sponsors would come on top.")
            }
        }
        if (v != null && v.next.isNotEmpty()) item(key = "next") {
            Card("Agreements ending in ${up.season}") {
                Facts("They ask for a professional's pay from now on.")
                for ((id, ask) in v.next) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerLink(w, id, size = 13.sp, modifier = Modifier.weight(1f)); Text("${formatMoney(w.players[id].salary)} → ${formatMoney(ask)}", color = Ui.muted, fontSize = 12.sp)
                }
            }
        }
    }) {
        item(key = "both") {
            Card("Keep them or rebuild") {
                if (v == null) { EmptyNote("Looking for players the club can pay…"); return@Card }
                Facts("Tap a star to keep somebody whatever happens, or the cross to rule a suggestion out. The rest is worked out again.")
                Gap(6)
                Row(Modifier.fillMaxWidth()) { Spacer(Modifier.width(36.dp)); Head("Squad that went up"); Head("Rebuild") }
                for (i in t.lineupRoles.indices) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                    Text(t.lineupRoles[i].short, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(36.dp).padding(top = 3.dp))
                    Old(w, v.keep.picks[i], held) { held = flip(held, it) }
                    val r = v.rebuild?.picks?.get(i)
                    if (r == null || r.from == -1) Text(if (v.rebuild == null) "–" else "stays", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(top = 3.dp)) else New(w, r) { no = flip(no, it) }
                }
                Gap(4)
                val a = v.keep; val b = v.rebuild
                Total("Strength", Scale.text(a.level), b?.let { Scale.text(it.level) }, b != null && b.level > a.level)
                if (a.synergy != null) Total("Synergy", LineupFit.percent(a.synergy), b?.synergy?.let { LineupFit.percent(it) }, (b?.synergy ?: 0.0) > a.synergy)
                Total("Chemistry", "%.0f".format(a.chemistry), b?.let { "%.0f".format(it.chemistry) }, b != null && b.chemistry > a.chemistry)
                Total("Place by strength", "${ordinal(a.place)} of ${v.clubs}", b?.let { "${ordinal(it.place)} of ${v.clubs}" }, b != null && b.place < a.place)
                Total("Wages a year", formatMoney(a.wages), b?.let { formatMoney(it.wages) }, false)
                Total("Fees and bonuses", formatMoney(a.once), b?.let { formatMoney(it.once) }, false)
                Total("In the bank, 31 Dec", formatMoney(a.left), b?.let { formatMoney(it.left) }, b != null && b.left > a.left)
                Gap(4)
                if (b == null) Facts("Nobody better would come for the money the club has. This squad is the best it can field.")
                else {
                    val new = b.picks.filter { it.from != -1 }.map { it.player }
                    val open = new.filter { it !in w.shortlist }
                    Facts("Whoever makes room goes to the bench: their agreement runs on.")
                    if (open.isNotEmpty()) Pill("Shortlist the new ones", Ui.accent) { w.shortlist.addAll(open); vm.toast = "On the shortlist. Make your offers from their pages or in Market."; vm.edit() } else Muted("All on your shortlist: make your offers in Market.", 12)
                }
                if (no.isNotEmpty() || held.isNotEmpty()) CardLink("Start again") { no = ""; held = "" }
            }
        }
        item(key = "bar") {
            Card("The league they join") {
                if (v == null) { EmptyNote("Counting…"); return@Card }
                Facts("The average starter of the other clubs, and yours.")
                for (i in t.lineupRoles.indices) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.lineupRoles[i].name, color = Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(Scale.text(v.bar[i]), color = Ui.muted, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                    val mine = v.keep.picks[i].level
                    Text(Scale.text(mine), color = if (mine >= v.bar[i]) Ui.win else Ui.loss, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                }
            }
        }
    }
}

@Composable
private fun RowScope.Head(text: String) = Text(text, color = Ui.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))

@Composable
private fun RowScope.Old(w: World, p: FirstPro.Pick, held: String, hold: (Int) -> Unit) {
    if (p.player < 0) { Text("No player", color = Ui.loss, fontSize = 13.sp, modifier = Modifier.weight(1f)); return }
    val on = p.player in ids(held); val x = w.players[p.player]
    Row(Modifier.weight(1f)) {
        Column(Modifier.weight(1f)) {
            PlayerLink(w, p.player, size = 13.sp, weight = FontWeight.SemiBold)
            Muted("${Scale.text(p.level)} · to ${x.contractEnd}", 11); Muted("${formatMoney(p.wage)} a year", 11)
        }
        Text(if (on) "★" else "☆", color = if (on) Ui.gold else Ui.muted, fontSize = 18.sp, modifier = Modifier.clickable { hold(p.player) }.testTag("hold:${p.player}").padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
private fun RowScope.New(w: World, p: FirstPro.Pick, no: (Int) -> Unit) = Row(Modifier.weight(1f)) {
    Column(Modifier.weight(1f)) {
        PlayerLink(w, p.player, color = Ui.accent, size = 13.sp, weight = FontWeight.SemiBold)
        if (p.from == -2) Muted("${Scale.text(p.level)} · free agent", 11)
        else Row(verticalAlignment = Alignment.CenterVertically) { Muted("${Scale.text(p.level)} · from ", 11); TeamLink(w, p.from, short = true, color = Ui.muted, size = 11.sp, modifier = Modifier.weight(1f, fill = false)) }
        Muted("${formatMoney(p.wage)} a year", 11)
        if (p.fee > 0) Muted("+ ${formatMoney(p.fee)} fee", 11) else if (p.bonus > 0) Muted("+ ${formatMoney(p.bonus)} bonus", 11)
    }
    Text("✕", color = Ui.muted, fontSize = 14.sp, modifier = Modifier.clickable { no(p.player) }.testTag("no:${p.player}").padding(horizontal = 8.dp, vertical = 6.dp))
}

@Composable
private fun Total(label: String, a: String, b: String?, better: Boolean) = Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1.25f))
    Text(a, color = Ui.text, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    val color: Color = if (b == null) Ui.muted else if (better) Ui.win else Ui.text
    Text(b ?: "–", color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
}
