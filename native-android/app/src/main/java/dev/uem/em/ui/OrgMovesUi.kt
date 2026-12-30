package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Exits
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.OrgMove
import dev.uem.em.model.Org
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

private val WAYS = listOf("Everything", "New teams", "Teams given up")

/**
 * Transfers → Organisations: which organisations went into a game before a season, how and for how much, and which gave a team up, why, and who has the
 * players and the place in the league since (mgmt.Exits, mgmt.Expansion).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrgMoves(vm: GameVm, w: World, head: @Composable () -> Unit) {
    val titles = listOf<String?>(null) + Catalogue.IDS
    var title by rememberSaveable { mutableStateOf<String?>(null) }
    var season by rememberSaveable { mutableIntStateOf(w.orgMoves.lastOrNull()?.season ?: w.season) }
    var way by rememberSaveable { mutableIntStateOf(0) }
    val seasons = remember(vm.version) { (w.orgMoves.map { it.season } + w.season).distinct().sortedDescending() }
    val rows = remember(title, season, way, vm.version) {
        w.orgMoves.filter { m -> m.season == season && (title == null || m.titleId == title) && (way == 0 || m.out == (way == 2)) }
            .sortedWith(compareByDescending<OrgMove> { w.orgs[it.orgId].rep }.thenBy { it.teamId })
    }
    Workspace(vm, "Organisations", "Comings and goings", listOf(Screen.Teams), .36f, summary = {
        item { head() }
        item { Tabs(titles.map { it?.let { id -> Catalogue.get(id).short } ?: "All" }, titles.indexOf(title).coerceAtLeast(0)) { title = titles[it] } }
        item {
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Select("Before the season", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it] }
                Select("Show", WAYS, way) { way = it }
            }
        }
        if (rows.isNotEmpty()) item {
            val out = rows.count { it.out }; val new = rows.size - out
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Muted(listOfNotNull(if (new > 0) counted(new, "new team") else null, if (out > 0) "${counted(out, "team")} given up" else null).joinToString(" · "), 12) }
        }
    }) {
        if (rows.isEmpty()) item { Card { Note(if (w.orgMoves.isEmpty()) "Nothing yet. On 22 November organisations look at their teams and some give one up; on 1 January others start teams in new games." else "No organisation came or went here.") } }
        else items(rows) { m -> OrgMoveRow(vm, w, m, showTitle = title == null) }
        item { Gap(24) }
    }
}

/** One move of an organisation: who, which team, how and why. */
@Composable
private fun OrgMoveRow(vm: GameVm, w: World, m: OrgMove, showTitle: Boolean) {
    val o = w.orgs[m.orgId]
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, if (arena) Ui.shape else RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrgPic(w, o, 24.dp); HGap(8)
            Column(Modifier.weight(1f)) {
                OrgLink(w, o.id, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 2)
                Muted("${flag(o.country)} ${GameData.countries[o.country]?.name ?: o.country}", 11)
            }
            if (showTitle) TitleTag(m.titleId)
            Tag(if (m.out) "Out" else "In", if (m.out) Ui.loss else Ui.win, Ui.bg)
        }
        MoveText(vm, w, m)
    }
}

/** What happened, in lines of their own: the team, how it went and, for a team given up, the reasons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveText(vm: GameVm, w: World, m: OrgMove) {
    val t = w.teams[m.teamId]; val l = w.leagues.getOrNull(m.leagueId)
    FlowRow(Modifier.padding(top = 5.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Muted(if (!m.out) "Started " else if (m.way == Exits.SAID) "Gives up " else "Gave up ", 12); TeamChip(w, t.id, vm, 16.dp)
        if (l != null) { Muted(" · ", 12); LeagueLink(w, l, 12) } else Muted(" · amateur league of ${GameData.countryInText(m.country)}", 12)
    }
    if (m.out) {
        Exits.Why.entries.firstOrNull { it.name == m.why }?.let { Text(it.label, color = Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
        Muted(m.text, 12)
        val end = when (m.way) {
            Exits.SAID -> if (l == null) "The players are free on 1 January." else "For sale until New Year. Without a buyer the players are free on 1 January."
            Exits.SOLD -> if (m.other >= 0) "${w.teams[m.other].name} took over the players and the place" + (if (m.amount > 0) " for ${formatMoney(m.amount)}." else ".") else "The team was sold."
            Exits.HEIR -> "The players stayed together: ${w.teams.getOrNull(m.other)?.name ?: "a team of the past"} took over the team and the place."
            else -> "The team closed." + (w.teams.getOrNull(m.place)?.let { " ${it.name} got the place in the league." } ?: "")
        }
        LinkedText(end, Ui.text, 12.sp, clubs = listOfNotNull(m.other.takeIf { it >= 0 }, m.place.takeIf { it >= 0 }), modifier = Modifier.padding(top = 3.dp))
    } else {
        val how = when (Expansion.Way.entries.getOrNull(m.way)) {
            Expansion.Way.CLUB -> "Took over the place of ${w.teams.getOrNull(m.other)?.name ?: "a club"} for ${formatMoney(m.amount)}, with players and staff."
            Expansion.Way.PLACE -> "A new place in the league for ${formatMoney(m.amount)}."
            else -> "From the bottom, with unsigned players."
        }
        LinkedText(how, Ui.text, 12.sp, clubs = listOfNotNull(m.other.takeIf { it >= 0 }), modifier = Modifier.padding(top = 3.dp))
    }
}

/** The organisation's page: the games it went into and left. */
@Composable
internal fun OrgHistory(vm: GameVm, w: World, o: Org) {
    val all = remember(o.id, vm.version) { Exits.ofOrg(w, o) }
    if (all.isEmpty()) return
    Card("Teams started and given up") {
        for ((i, m) in all.take(8).withIndex()) Column(Modifier.padding(vertical = 5.dp)) {
            if (i > 0) Gap(2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Before ${m.season}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TitleTag(m.titleId); Tag(if (m.out) "Out" else "In", if (m.out) Ui.loss else Ui.win, Ui.bg)
            }
            MoveText(vm, w, m)
        }
        if (all.size > 8) Muted("and ${all.size - 8} more before that")
    }
}

/** The page of a team that is given up at the end of the year: why, what happens then and, at your own organisation, the way back. */
@Composable
internal fun LeavingCard(vm: GameVm, w: World, t: Team) {
    val m = Exits.of(w, t.id) ?: return
    Card("Last season of the team") {
        Row(verticalAlignment = Alignment.CenterVertically) { OrgLink(w, m.orgId, weight = FontWeight.SemiBold); Text(" give the team up on 31 December", color = Ui.text, fontSize = 13.sp) }
        Muted(m.text)
        Muted(if (t.leagueId >= 0) "Another organisation can take it over until then. Otherwise the players are free on 1 January; they may agree with other clubs now." else "The players are free on 1 January.")
        if (m.why == Exits.Why.YOURS.name && w.isUserTeam(t.id)) Pill("Keep the team") { vm.toast = Exits.stay(w, t); vm.edit() }
    }
}

/** On your organisation's page: give one of its teams up at the end of the year, the others play on. */
@Composable
internal fun GiveUpDesk(vm: GameVm, w: World, o: Org) {
    val teams = remember(o.id, vm.version) { o.teams.map { w.teams[it] }.filter { Exits.blocked(w, it) == null } }
    if (teams.isEmpty()) return
    val (going, there) = teams.partition { Exits.leaving(w, it.id) }
    Card("Give a team up") {
        for (t in going) { TeamChip(w, t.id, vm, 18.dp); Muted("Plays until 31 December."); Pill("Keep the team") { vm.toast = Exits.stay(w, t); vm.edit() } }
        if (there.isEmpty()) return@Card
        var index by rememberSaveable(o.id) { mutableIntStateOf(0) }
        var ask by rememberSaveable(o.id) { mutableStateOf(false) }
        val t = there.getOrElse(index) { there.first() }
        Select("Team", there.map { "${it.name} · ${Catalogue.get(it.titleId).short}" }, there.indexOf(t)) { index = it }
        KV("Players' wages a year", formatMoney(dev.uem.em.mgmt.Economy.wages(w, t)))
        KV("Contracts beyond this season", "${t.roster.count { w.players[it].let { p -> p.teamId == t.id && p.contractEnd > w.season } }}")
        Explain("How it works") {
            Note("The team plays until 31 December. On 1 January another organisation can take over the place with players and staff and pays you for it. If none does, the players are free, " +
                "you pay a part of the wages of those whose contracts run on, and the league gives the place to another club.")
            Note("Until New Year you can change your mind. Players of the team may agree with other clubs from the day you decide.")
        }
        Pill("Give it up on 31 December") { ask = true }
        if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = Ui.card2,
            title = { Text("Give up ${t.name}?", color = Ui.text) },
            text = { Text("The team plays on until the end of the year. ${counted(t.roster.size, "player")} look for new clubs unless another organisation takes the team over.", color = Ui.muted) },
            confirmButton = { TextButton(onClick = { ask = false; vm.toast = Exits.give(w, t); vm.edit() }) { Text("Give up", color = Ui.loss) } },
            dismissButton = { TextButton(onClick = { ask = false }) { Text("Cancel", color = Ui.text) } })
    }
}
