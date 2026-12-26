package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.LineupFit
import dev.uem.em.sim.Scale
import dev.uem.em.titles.Catalogue

internal fun ids(s: String): Set<Int> = s.split(',').mapNotNull { it.toIntOrNull() }.toSet()
internal fun flip(s: String, id: Int): String = ids(s).let { if (id in it) it - id else it + id }.joinToString(",")

/** The squad on 1 January beside today's (see mgmt.NewYear): what is certain, and what you try on top of it. */
@Composable
internal fun JanuaryPlan(vm: GameVm, w: World, teams: List<Team>, index: Int, pick: (Int) -> Unit, top: @Composable () -> Unit) {
    val team = teams.getOrElse(index) { teams.first() }
    val t = Catalogue.get(team.titleId)
    var renew by rememberSaveable(team.id, w.season) { mutableStateOf("") }
    var sign by rememberSaveable(team.id, w.season) { mutableStateOf("") }
    var promote by rememberSaveable(team.id, w.season) { mutableStateOf("") }
    var go by rememberSaveable(team.id, w.season) { mutableStateOf("") }
    var then by rememberSaveable { mutableStateOf(true) }
    var group by rememberSaveable { mutableIntStateOf(0) }
    val tries = remember(renew, sign, promote, go) { NewYear.Tries(ids(renew), ids(sign), ids(promote), ids(go)) }
    val v = steadyReport(vm, w, "january-${team.id}-$renew-$sign-$promote-$go") { NewYear.read(w, team, tries) }
    val year = Dates.year(Season.newYear(w.season))
    Workspace(vm, "1 January $year", "Squad", listOf(Screen.Market, Screen.Squad), .44f, summary = {
        item(key = "top") { top() }
        item(key = "line") {
            Card(if (then) "Your lineup on 1 January $year" else "Your lineup today") {
                if (teams.size > 1) Tabs(teams.map { Catalogue.get(it.titleId).short }, index) { pick(it) }
                TeamLink(w, team.id, color = Ui.accent, weight = FontWeight.Bold)
                Tabs(listOf("Today", "1 January"), if (then) 1 else 0) { then = it == 1 }
                if (v == null) { EmptyNote("Putting the squad together…"); return@Card }
                val s = if (then) v.then else v.today
                for (i in t.lineupRoles.indices) {
                    val id = s.lineup.getOrElse(i) { -1 }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.lineupRoles[i].short, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(38.dp))
                        if (id < 0) { Text("No player", color = Ui.loss, fontSize = 13.sp, modifier = Modifier.weight(1f)); return@Row }
                        val p = w.players[id]
                        PlayerPic(p, 26.dp); HGap(8)
                        PlayerLink(w, id, color = if (then && id !in v.today.lineup) Ui.accent else Ui.text, size = 14.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (then) Status(v.facts, tries, id)
                        Ovr(p.ca, 0)
                    }
                }
                if (then) Facts("The lineup your coach would pick from everybody who is there. Highlighted: not in today's lineup.", 11)
            }
        }
        if (v != null) item(key = "numbers") {
            Card("Side by side") {
                val a = v.today; val b = v.then
                @Composable fun row(label: String, x: String, y: String, better: Double = 0.0) = Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(label, color = Ui.muted, fontSize = 13.sp, modifier = Modifier.weight(1.3f))
                    Text(x, color = Ui.text, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text(y, color = if (better > 0) Ui.win else if (better < 0) Ui.loss else Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
                row("", "today", "1 January")
                row("Strength", Scale.text(a.strength, 1), Scale.text(b.strength, 1), change(b.strength - a.strength, 0.2))
                if (a.synergy != null && b.synergy != null) row("Synergy", LineupFit.percent(a.synergy), LineupFit.percent(b.synergy), change(b.synergy - a.synergy, 0.1))
                row("Chemistry", "%.0f".format(a.chemistry), "%.0f".format(b.chemistry), change(b.chemistry - a.chemistry, 1.0))
                row("Players", "${a.players.size}", "${b.players.size}", if (b.players.size > v.rosterCap) -1.0 else 0.0)
                row("Imports", "${a.imports}", "${b.imports}" + if (v.importCap >= 0) " of ${v.importCap}" else "", if (v.importCap >= 0 && b.imports > v.importCap) -1.0 else 0.0)
                row("Wages a year", formatMoney(a.wages), formatMoney(b.wages), change(a.wages - b.wages, a.wages * 0.02))
                if (v.cap > 0) row(if (v.hard) "Hard cap" else "Luxury tax above", "", formatMoney(v.cap), if (b.wages > v.cap) -1.0 else 0.0)
                if (b.gaps.isNotEmpty()) Facts("Nobody would stand out at: ${b.gaps.take(3).joinToString(", ") { it.lowercase() }}.")
                for (x in v.warnings) Text(x, color = Ui.gold, fontSize = 13.sp)
                if (tries.any) { Gap(4); Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Facts("Your guesses are in these numbers.", 11) }; Pill("Clear my guesses") { renew = ""; sign = ""; promote = ""; go = "" } } }
            }
        }
    }) {
        if (v == null) { item(key = "wait") { Card { EmptyNote("Putting the squad together…") } }; return@Workspace }
        item(key = "certain") {
            Card("Certain today") {
                val f = v.facts
                if (f.out.isEmpty() && f.back.isEmpty() && f.join.isEmpty()) Facts("Everybody on the roster is under contract beyond the season, and nobody has agreed to come.")
                @Composable fun line(p: Player, what: String, color: androidx.compose.ui.graphics.Color, tail: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerPic(p, 24.dp); HGap(8)
                    Column(Modifier.weight(1f)) { PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.SemiBold); LinkedText(what, color, 12.sp) }
                    tail()
                }
                for (id in f.join) line(w.players[id], "Joins: agreed, ${formatMoney(w.players[id].preContractSalary)} a year", Ui.win)
                for (id in f.back) line(w.players[id], if (w.players[id].loanPrice > 0) "Back from ${w.teams[w.players[id].teamId].name}, unless they buy for ${formatMoney(w.players[id].loanPrice)}" else "Back from ${w.teams[w.players[id].teamId].name}", Ui.win)
                for ((id, why) in f.out) line(w.players[id], "Leaves: $why", Ui.loss) {
                    if (why == NewYear.ENDS) Pill(if (id in tries.renew) "Renewed ✓" else "What if we renew?", if (id in tries.renew) Ui.accent else Ui.card2, if (id in tries.renew) Ui.onAccent else Ui.text) { renew = flip(renew, id) }
                }
                if (f.ending.isNotEmpty()) { Gap(4); CardLink("Squad and contracts") { vm.go(Screen.Squad) } }
            }
        }
        item(key = "try") {
            Card("Try something") {
                Facts("Guesses for this page only: nobody is asked, and nothing is paid.")
                Tabs(listOf("Shortlist", "Academy", "Let go"), group) { group = it }
                val academy = Academies.of(w, team)
                val list = when (group) {
                    0 -> w.shortlist.distinct().mapNotNull { w.players.getOrNull(it) }.filter { !it.retired && it.titleId == t.id && it.id !in team.roster && it.preContractTeam != team.id && it.loanFrom != team.id }
                    1 -> academy?.roster.orEmpty().map { w.players[it] }.filter { !it.retired && it.loanFrom < 0 && it.contractEnd > w.season }
                    else -> v.facts.there.map { w.players[it] }
                }.sortedWith(compareBy<Player> { t.lineup.indexOf(it.mainRole).let { i -> if (i < 0) 9 else i } }.thenByDescending { it.ca })
                if (list.isEmpty()) EmptyNote(listOf("Nobody of this game is on your shortlist: add players from their page or the market.", if (academy == null) "This club has no academy team." else "Nobody in the academy is under contract beyond the season.", "Nobody is certain to be there.")[group])
                for (p in list) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.role(p.mainRole).short, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(38.dp))
                    Column(Modifier.weight(1f)) {
                        PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.SemiBold)
                        when (group) {
                            0 -> LinkedText((if (p.teamId < 0) "free agent" else w.teams[p.teamId].name + (if (p.contractEnd > w.season) " until ${p.contractEnd}: needs a transfer" else ": contract ends")) + " · asks about ${formatMoney(Market.asking(w, team, p))}", Ui.muted, 12.sp)
                            1 -> Facts("${formatMoney(p.salary)} a year · until ${p.contractEnd}")
                            else -> Facts("${formatMoney(NewYear.wage(w, team, p, tries))} a year · until ${if (p.preContractTeam == team.id) w.season + (p.preTerms?.years ?: 2) else p.contractEnd}")
                        }
                    }
                    Ovr(p.ca, 0); HGap(8)
                    val on = p.id in listOf(tries.sign, tries.promote, tries.go)[group]
                    Pill(if (on) listOf("Signed ✓", "Promoted ✓", "Gone ✓")[group] else listOf("Sign", "Promote", "Let go")[group], if (on) Ui.accent else Ui.card2, if (on) Ui.onAccent else Ui.text) {
                        when (group) { 0 -> sign = flip(sign, p.id); 1 -> promote = flip(promote, p.id); else -> go = flip(go, p.id) }
                    }
                }
                if (group == 0) CardLink("Edit the shortlist") { vm.go(Screen.Market) }
            }
        }
    }
}

private fun change(d: Double, least: Double) = if (d >= least) 1.0 else if (d <= -least) -1.0 else 0.0

/** How a player comes to be there: certain, or only by a guess of yours. */
@Composable
private fun Status(f: NewYear.Facts, tries: NewYear.Tries, id: Int) {
    val guess = tries.guess(id)
    val text = when { id in tries.renew -> "if renewed"; id in tries.sign -> "if signed"; id in tries.promote -> "if promoted"; id in f.join -> "agreed"; id in f.back -> "back"; else -> "" }
    if (text.isNotEmpty()) { Text(text, color = if (guess) Ui.gold else Ui.win, fontSize = 11.sp); HGap(8) }
}
