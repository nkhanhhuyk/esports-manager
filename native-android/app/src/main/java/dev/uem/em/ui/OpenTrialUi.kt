package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.OpenTrial
import dev.uem.em.mgmt.OpenTrials
import dev.uem.em.mgmt.Roles
import dev.uem.em.mgmt.TrialGuest
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Composites
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

/** The way to the open trials of an amateur club you run, on its squad page: what is booked, who waits, or that one can be held. */
@Composable
internal fun OpenTrialCard(vm: GameVm, w: World, team: Team) {
    if (!AmateurJobs.runs(w, team)) return
    val trial = OpenTrials.current(w, team)
    Card("Open trial", onTitle = { vm.go(Screen.OpenTrials(team.id)) }) {
        Facts(when {
            trial == null -> "Invite the players of the neighbourhood for a Saturday of scrims, and sign whom you like on the spot."
            OpenTrials.waiting(w, trial) -> "${counted(trial.guests.size, "player")} came on ${Dates.format(trial.day)}. They wait for your answer until ${Dates.format(trial.day + OpenTrials.STAY)}."
            trial.guests.isEmpty() && trial.day >= w.day -> "Announced for ${Dates.format(trial.day)}."
            else -> "The last one was on ${Dates.format(trial.day)}."
        })
        CardLink(if (trial != null && OpenTrials.waiting(w, trial)) "See who came" else "Open trials") { vm.go(Screen.OpenTrials(team.id)) }
    }
}

/** An amateur club's open trials (see mgmt.OpenTrials): the next one, everybody who came to the last one with their marks, and who joined that way. */
@Composable
internal fun OpenTrialsScreen(vm: GameVm, w: World, teamId: Int) {
    val team = w.teams.getOrNull(teamId)?.takeIf { AmateurJobs.runs(w, it) }
    if (team == null) { Card { EmptyNote("Open trials are held by an amateur club you run.") }; return }
    val t = Catalogue.get(team.titleId)
    val trial = OpenTrials.last(w, team)
    val may = Roles.can(w, "transfers")
    val best = remember(trial?.day, w.day) { trial?.let { bestAt(w, t, it) }.orEmpty() }
    Workspace(vm, "Open trials", "The guests", listOf(Screen.Squad, Screen.Market), .37f, summary = {
        item(key = "next") { NextTrial(vm, w, team, t, trial, may) }
        if (trial != null && trial.guests.isNotEmpty()) item(key = "about") {
            Card("How to read the marks") {
                Facts("Your coaches mark each of the two scrims from 1 to 10. Two scrims show form more than class: a good mark can be a good day, and a quiet newcomer can have more in them. The potential is what your scouts think after watching.")
            }
        }
    }) {
        if (trial != null && trial.guests.isNotEmpty()) guests(vm, w, team, t, trial, may, best)
        else item(key = "nobody") { Card { EmptyNote(if (trial == null) "No trial has been held yet." else "Nobody is on the list before the day.") } }
        joined(vm, w, team)
    }
}

/** What each guest does best: the skills that stand out in their own game (nobody at a trial is as good as a professional). */
private fun bestAt(w: World, t: TitleDef, trial: OpenTrial): Map<Int, List<String>> {
    val usual = trial.guests.map { it.role }.distinct().associateWith { Composites.peers(w, t, it) }
    return trial.guests.associate { g ->
        val mine = Composites.of(w.players[g.playerId], t, g.role); val peers = usual.getValue(g.role)
        val d = DoubleArray(mine.size) { mine[it] - peers[it] }; val own = d.average()
        g.playerId to Composites.skills(t).indices.filter { d[it] - own >= 2.5 }.sortedByDescending { d[it] }.take(2).map { Composites.skills(t)[it].name }
    }
}

@Composable
private fun NextTrial(vm: GameVm, w: World, team: Team, t: TitleDef, trial: OpenTrial?, may: Boolean) {
    Card(if (trial != null && trial.guests.isEmpty() && trial.day >= w.day) "Announced" else "The next trial", right = { TeamChip(w, team.id, vm) }) {
        if (trial != null && trial.guests.isEmpty() && trial.day >= w.day) {
            KV("Day", Dates.format(trial.day)); KV("Looking for", if (trial.role.isEmpty()) "Every position" else t.role(trial.role).name); KV("Room and drinks", formatMoney(trial.cost))
            Facts("The room is booked and the word is out. Whoever comes plays two scrims in mixed teams, and you hear about them the same evening.")
            return@Card
        }
        val why = OpenTrials.blocked(w, team)
        Facts("Rent a room for a Saturday and invite whoever wants to come: players without a club from your country, the known ones and new faces. They play two scrims in mixed teams, your coaches mark them, and you can sign whom you like for a week.")
        if (why != null) { Gap(6); Facts(why); return@Card }
        if (!may) { Gap(6); Facts(Roles.denyReason(w, "transfers")); return@Card }
        var role by rememberSaveable(team.id) { mutableStateOf(0) }
        var late by rememberSaveable(team.id) { mutableStateOf(0) }
        val days = OpenTrials.days(w)
        Gap(6)
        // (In a narrow column the day goes on a line of its own.)
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
            Select("Looking for", listOf("Every position") + t.lineup.map { t.role(it).name }, role.coerceIn(0, t.lineup.size)) { role = it }
            Select("Day", days.map { Dates.format(it) }, late.coerceIn(0, 1)) { late = it }
        }
        Facts("Two weeks more to spread the word bring a few players more. Asking for one position brings more of them and fewer of the others.", 11)
        Gap(4)
        PrimaryButton("Announce it · ${formatMoney(OpenTrials.cost(w, team))}", Icons.Rounded.Person, Modifier.fillMaxWidth()) {
            if (OpenTrials.book(w, team, if (role == 0) "" else t.lineup[role - 1], days[late.coerceIn(0, 1)])) { vm.toast = "Announced for ${Dates.format(days[late.coerceIn(0, 1)])}"; vm.edit() }
        }
    }
}

/** Everybody who came, the best marks first: who they are, how the scrims went, whom they would replace, and what they ask for. */
private fun LazyListScope.guests(vm: GameVm, w: World, team: Team, t: TitleDef, trial: OpenTrial, may: Boolean, best: Map<Int, List<String>>) {
    val open = OpenTrials.waiting(w, trial)
    item(key = "guests") { SectionLabel("${Dates.format(trial.day)} · ${counted(trial.guests.size, "player")}" + if (open) " · until ${Dates.format(trial.day + OpenTrials.STAY)}" else "") }
    items(trial.guests.size, key = { "g${trial.guests[it].playerId}" }) { i -> Guest(vm, w, team, t, trial, trial.guests[i], open, may, best[trial.guests[i].playerId].orEmpty()) }
}

@Composable
private fun Guest(vm: GameVm, w: World, team: Team, t: TitleDef, trial: OpenTrial, g: TrialGuest, open: Boolean, may: Boolean, best: List<String>) {
    val p = w.players[g.playerId]
    val role = t.role(g.role)
    val mine = p.id in team.roster
    // Whom they would replace: the starter at the position they played, by what each is worth there.
    val starter = remember(p.id, team.lineup.toList(), w.day) { team.lineup.getOrNull(t.lineup.indexOf(g.role))?.let { w.players.getOrNull(it) }?.takeIf { it.id != p.id } }
    val gain = remember(p.id, starter?.id, w.day) { starter?.let { Ratings.effectiveness(p, t, role) - Ratings.effectiveness(it, t, role) } }
    Card(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerPic(p, 40.dp); HGap(10)
            Column(Modifier.weight(1f)) {
                PlayerLink(w, p.id, size = 15.sp, weight = FontWeight.Bold)
                Facts("${role.name} · ${Dates.ageAt(p.birth, w.day)} · ${flag(p.nat).ifEmpty { p.nat }}")
            }
            Column(horizontalAlignment = Alignment.End) { Text(OpenTrials.text(g), color = Rate.color((g.first + g.second) / 2.0), fontWeight = FontWeight.Black, fontSize = 20.sp); Facts("${"%.1f".format(g.first / 10.0)} and ${"%.1f".format(g.second / 10.0)}", 11) }
        }
        Gap(4)
        Row(verticalAlignment = Alignment.CenterVertically) { Facts("Ability "); Ovr(p.ca); Facts(" · potential ${Extras.potentialText(w, p)}") }
        if (best.isNotEmpty()) Facts("Best at ${best.joinToString(" and ") { it.lowercase() }}")
        if (starter != null && gain != null && !mine) Row(verticalAlignment = Alignment.CenterVertically) {
            Facts(when { gain >= 0.5 -> "${"%.0f".format(gain)} stronger than "; gain <= -0.5 -> "${"%.0f".format(-gain)} weaker than "; else -> "As strong as " })
            PlayerLink(w, starter.id, size = 12.sp); Facts(", your starter")
        }
        when {
            mine -> { Gap(4); Tag(if (g.signed) "Signed at the trial" else "In your squad", Ui.accentSoft, Ui.accent) }
            !open || !may -> if (p.teamId >= 0) Row(verticalAlignment = Alignment.CenterVertically) { Facts("Now at "); TeamLink(w, p.teamId, size = 12.sp) }
            p.teamId >= 0 || p.retired -> Facts("No longer free.")
            else -> {
                val asks = remember(p.id, w.day, team.roster.size) { Market.asking(w, team, p) }
                Gap(6)
                SecondaryButton("Sign for ${formatMoney(asks)} a season until the end of ${Market.firstSeason(w) + OpenTrials.years(w, p) - 1}", Icons.Rounded.Done, Modifier.fillMaxWidth(), Ui.accent) {
                    val r = OpenTrials.sign(w, trial, g); vm.toast = r.text; if (r.ok) vm.edit()
                }
            }
        }
    }
}

/** Who joined at a trial, and what became of them. */
private fun LazyListScope.joined(vm: GameVm, w: World, team: Team) {
    val all = w.openTrials.filter { it.teamId == team.id }.reversed().flatMap { x -> x.guests.filter { it.signed }.map { x to it } }
    if (all.isEmpty()) return
    item(key = "joined") {
        Card("Signed at your trials") {
            for ((x, g) in all) {
                val p: Player = w.players[g.playerId]
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.Bold); Facts("${Dates.format(x.day)} · marks ${OpenTrials.text(g)}", 11) }
                    if (p.teamId >= 0 && p.teamId != team.id) TeamLink(w, p.teamId, size = 12.sp) else Facts(if (p.retired) "retired" else if (p.teamId == team.id) "in the squad" else "without a club")
                    HGap(10); Ovr(p.ca)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Ui.line, RoundedCornerShape(1.dp)))
            }
        }
    }
}
