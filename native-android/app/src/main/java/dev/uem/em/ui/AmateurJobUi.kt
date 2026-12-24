package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.data.GameData
import dev.uem.em.gen.PastTeams
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** The amateur clubs you can run in a game (see [AmateurJobs]), the best known teams of the past first. */
internal object AmateurJobView {
    class Row(val scene: Int, val club: Int, val name: String, val short: String, val country: String, val division: Int, val divisions: Int, val strength: Double,
              val years: String, val fame: Int, val past: Boolean, val teamId: Int)

    fun rows(w: World, titleId: String): List<Row> {
        val out = ArrayList<Row>()
        for (si in Amateur.scenes(w, titleId)) {
            val s = w.amScenes[si]
            val n = Amateur.divisions(s)
            for (ci in Amateur.active(s)) {
                if (!AmateurJobs.open(w, si, ci)) continue
                val c = s.clubs[ci]
                val team = w.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past)
                val e = team?.let { PastTeams.find(it) }
                out.add(Row(si, ci, c.name, team?.short ?: e?.short ?: c.name.take(3).uppercase(), s.country, c.div, n, Amateur.strength(w, s, ci), e?.years ?: "", e?.fame ?: 0, e != null, team?.id ?: -1))
            }
        }
        return out.sortedWith(compareByDescending<Row> { it.past }.thenByDescending { it.fame }.thenByDescending { it.strength })
    }

    /** Where a club could go up to: the league above its region's amateur circuit, or the way of a country without a league. */
    fun wayUp(w: World, si: Int): String {
        val s = w.amScenes[si]
        val region = GameData.regionOf(s.country)
        val upper = w.leagues.filter { it.titleId == s.titleId && it.tier == 1 && it.until == 0 && (it.region == region || region in GameData.expand(it.region)) }.minByOrNull { GameData.expand(it.region).size }
        if (upper == null) {
            val to = Circuits.nearest(w, s.titleId, s.country)
            return "win your country's league, your continent's finals and the World Amateur Finals" + (to?.let { ": its champion joins ${it.name}" } ?: "") + ". A scene that grows can also turn professional."
        }
        val to = Circuits.above(w, upper)
        return if (to != null) "win the ${upper.short} Amateur Championship in November: its champion joins ${to.name}, below ${upper.name}."
            else "win the ${upper.short} Amateur Championship in November: its champion plays the last club of ${upper.name} for its place."
    }
}

/** Choosing an amateur club: a new career's first step, or an open job. Teams of the past and made-up clubs of every country, by game. */
@Composable
internal fun AmateurPickScreen(vm: GameVm, w: World) {
    var title by rememberSaveable { mutableStateOf(w.titles.firstOrNull() ?: "lol") }
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(0) }
    var chosen by remember { mutableStateOf<AmateurJobView.Row?>(null) }
    val all = remember(title, vm.version) { AmateurJobView.rows(w, title) }
    val rows = remember(all, query, kind) {
        val q = query.trim().lowercase()
        all.filter { r -> (kind == 0 || r.past == (kind == 1)) && (q.isEmpty() || r.name.lowercase().contains(q) || r.short.lowercase().contains(q) || GameData.countries[r.country]?.name?.lowercase()?.contains(q) == true) }
    }
    Workbench("Amateur clubs", Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), preview = {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp)) {
            Text("AMATEUR CLUBS", color = Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Choose the club you run", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Note("Teams of the past and the clubs of every country's amateur league. Sign prospects, win the league and climb to a professional league and the world championship.", 12)
            Gap(6)
            OutlinedTextField(value = query, onValueChange = { query = it.take(30) }, singleLine = true, placeholder = { Text("Search by club or country") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, modifier = Modifier.fillMaxWidth())
        }
        Tabs(w.titles.map { Catalogue.get(it).short }, w.titles.indexOf(title).coerceAtLeast(0)) { title = w.titles[it] }
        Tabs(listOf("All clubs", "Teams of the past", "New clubs"), kind) { kind = it }
    }) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 8.dp)) {
            item(key = "count") { Box(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { Muted("${count(rows.size, "club")} · best known first", 11) } }
            items(rows.size, key = { "${rows[it].scene}.${rows[it].club}" }) { i ->
                val r = rows[i]
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val team = w.teams.getOrNull(r.teamId)
                    if (team != null) TeamPic(team, 36.dp) else Pic(null, r.short, 36.dp)
                    HGap(10)
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Muted("${flag(r.country)} ${GameData.countries[r.country]?.name ?: r.country}" + (if (r.divisions > 1) " · Division ${r.division + 1} of ${r.divisions}" else ""), 11)
                        Muted("Strength ${dev.uem.em.sim.Scale.text(r.strength, 0)}" + (if (r.past) " · team of the past" + (if (r.years.isNotEmpty()) " (${r.years})" else "") else ""), 11)
                    }
                    HGap(8)
                    PrimaryButton("Run") { chosen = r }
                }
            }
            if (rows.isEmpty()) item { Card { EmptyNote(if (all.isEmpty()) "No amateur leagues in this career yet: they start between two seasons." else "No club matches.") } }
        }
        Row(Modifier.fillMaxWidth().background(Ui.card).padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.pickingAmateur = false }) { Text("Back", color = Ui.muted) }
        }
    }
    chosen?.let { r -> RunClubDialog(vm, w, r.scene, r.club) { chosen = null } }
}

/** What running an amateur club means, before you take it. */
@Composable
internal fun RunClubDialog(vm: GameVm, w: World, si: Int, ci: Int, close: () -> Unit) {
    val s = w.amScenes[si]; val c = s.clubs[ci]
    val mine = w.orgs.getOrNull(w.userOrg)?.takeIf { !w.sacked }
    val way = remember(si) { AmateurJobView.wayUp(w, si) }
    AlertDialog(onDismissRequest = close, containerColor = Ui.card2,
        title = { Text("Run ${c.name}?", color = Ui.text) },
        text = {
            Column {
                if (mine != null) { Text("You leave ${mine.name} today.", color = Ui.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold); Gap(6) }
                Text("${c.name} play the ${Amateur.name(w, s)}. Its matches are played for real: one a week from February to June.", color = Ui.text, fontSize = 13.sp)
                Gap(6)
                Text("The players sign agreements with small allowances. Unsigned players can join on any day; players of other amateur clubs from July to January.", color = Ui.text, fontSize = 13.sp)
                Gap(6)
                Text("The way up: $way", color = Ui.text, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { close(); vm.runAmateur(si, ci) }) { Text("Run the club", color = Ui.accent) } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel", color = Ui.muted) } })
}

/** On an amateur club's page: run it (from your club, or in a career you only watch). */
@Composable
internal fun RunClubPill(vm: GameVm, w: World, team: Team, page: AmateurView.Page?) {
    if (page == null || !page.plays || w.isUserTeam(team.id)) return
    val open = remember(team.id, vm.version) { AmateurJobs.open(w, page.scene, page.club) }
    if (!open) return
    var ask by remember { mutableStateOf(false) }
    Pill("Run this club") { if (vm.sim != null || vm.busy != null) vm.toast = "Stop the simulation first" else ask = true }
    if (ask) RunClubDialog(vm, w, page.scene, page.club) { ask = false }
}
