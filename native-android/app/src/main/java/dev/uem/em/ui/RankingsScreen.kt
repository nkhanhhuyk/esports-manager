package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.OrgRankings
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Rankings
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

private val RANK_TABS = listOf("Clubs", "Countries & territories", "Organisations")

/** World rankings: clubs (per game, organisations over all games) and countries / territories. */
@Composable
fun RankingsScreen(vm: GameVm, w: World) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val titles = w.titles
    var game by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf((titles.indexOf(w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId) + 1).coerceAtLeast(0)) }
    var all by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val titleId = titles.getOrNull(game - 1)
    // The lists are read beside the page (every result of two years counts) and their rows are items of the page's list
    // (23 Dec 2026: as one card this page took the longest of all to open, and "Show all" built hundreds of clubs at once).
    val clubs = if (tab == 0 && titleId != null) steadyReport(vm, w, "rank-clubs|$titleId") { places(Rankings.clubs(w, titleId)) } else null
    val orgs = if (tab == 0 && titleId == null) steadyReport(vm, w, "rank-orgs") { places(Rankings.orgs(w, titles)) } else null
    val nations = if (tab == 1) steadyReport(vm, w, "rank-nations|$titleId") { places(if (titleId != null) Rankings.nations(w, titleId) else Rankings.nationsAll(w, titles)) } else null
    val window = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(2) }
    val mode = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val achieved = if (tab == 2) steadyReport(vm, w, "rank-achieved|${window.value}|${mode.value}") { achievements(w, window.value, mode.value) } else null
    val table = androidx.compose.runtime.saveable.rememberSaveable(tab, titleId == null, saver = TableState.saver) { TableState(-1, true) }
    val shown = remember(clubs, orgs, nations, all) { (clubs ?: orgs ?: nations)?.let { if (all) it else it.take(TOP) } }
    Workspace(vm, "Ranking filters", "Leaderboard", listOf(Screen.Stats, Screen.History), .37f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Note("Points from results: every finished event scores by placing, scaled by its prestige.", 12)
            }
        }
        item { Tabs(RANK_TABS, tab) { tab = it } }
        item { Row(Modifier.padding(horizontal = 12.dp)) { Select("Game", listOf("All games") + titles.map { Catalogue.get(it).name }, game) { game = it } } }
    }) {
        @Suppress("UNCHECKED_CAST")
        when {
            tab == 2 -> achievementTable(vm, w, achieved, window, mode)
            tab == 1 -> longTable("nations", "Countries & territories · ${titleId?.let { Catalogue.get(it).name } ?: "all games"}", table, shown.orEmpty() as List<Place<Rankings.NationRow>>, listOf(
                placeColumn(),
                SCol("Country / territory", 170.dp, false) { (_, r) ->
                    if (r.teamId >= 0) TeamLink(w, r.teamId, label = "${flag(r.nat)} ${GameData.countries[r.nat]?.name ?: r.nat}")
                    else if (titleId != null) NationLink(titleId, r.nat)
                    else Text("${flag(r.nat)} ${GameData.countries[r.nat]?.name ?: r.nat}", color = Ui.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                SCol("Points", 60.dp, key = { it.row.points }) { (_, r) -> Num("%,.0f".format(r.points), bold = true) },
                SCol("National", 64.dp, key = { it.row.national }) { (_, r) -> Num("%,.0f".format(r.national), Ui.muted) },
                SCol("Club", 56.dp, key = { it.row.players }) { (_, r) -> Num("%,.0f".format(r.players), Ui.muted) },
                SCol("Pros", 42.dp, key = { it.row.pros.toDouble() }) { (_, r) -> Num("${r.pros}", Ui.muted) },
                SCol("Squad", 50.dp, key = { it.row.strength }) { (_, r) -> if (r.strength > 0) Ovr(r.strength, 0, 12) else Muted("—", 11) },
            ), key = { it.row.nat }, onRow = { (_, r) -> if (r.teamId >= 0) vm.go(Screen.Team(r.teamId)) }, head = {
                if (nations == null) Reading(vm)
                else {
                    if (nations.all { it.row.points == 0.0 }) Note("No results yet: ordered by the strength of each country's best players until the first events finish.", 11)
                    Note("National = the national team's Esports Nations Cup and qualifier results (two years). Club = a quarter of the club ranking points earned by the country's players. Pros = players at a club. Squad = the best five players' rating. Tap a country for its national team (after its first qualifier).", 10)
                }
            })
            titleId != null -> longTable("clubs", "Club ranking · ${Catalogue.get(titleId).name}", table, shown.orEmpty() as List<Place<Rankings.ClubRow>>, listOf(
                placeColumn(),
                SCol("Team", 170.dp, false) { (_, r) -> TeamChip(w, r.teamId, vm, 18.dp) },
                SCol("Points", 60.dp, key = { it.row.points }) { (_, r) -> Num("%,.0f".format(r.points), bold = true) },
                SCol("League", 70.dp, false) { (_, r) -> val tm = w.teams[r.teamId]; Muted(tm.leagueId.takeIf { it >= 0 }?.let { w.leagues[it].short } ?: GameData.regionShort(tm.region), 11) },
                SCol("Best results", 220.dp, false) { (_, r) -> Muted(r.best.joinToString(" · ") { (cid, _) -> val cc = w.comps[cid]; "${ordinal(cc.placements.indexOf(r.teamId) + 1)} ${cc.short}" }.ifEmpty { "—" }, 11) },
            ), key = { it.row.teamId }, onRow = { vm.go(Screen.Team(it.row.teamId)) }, highlight = { w.isUserTeam(it.row.teamId) }, head = {
                if (clubs == null) Reading(vm)
                else if (clubs.all { it.row.points == 0.0 }) Note("No results in the last 12 months yet: ordered by strength (Elo) until the first events finish.", 11)
            })
            else -> longTable("orgs", "Organisations · all games", table, shown.orEmpty() as List<Place<Rankings.OrgRow>>, listOf(
                placeColumn(),
                SCol("Organisation", 180.dp, false) { (_, r) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        r.teams.maxByOrNull { w.teams[it].elo }?.let { TeamPic(w.teams[it], 18.dp) }
                        Spacer(Modifier.width(6.dp))
                        OrgLink(w, r.orgId, size = 13.sp)
                    }
                },
                SCol("Points", 64.dp, key = { it.row.points }) { (_, r) -> Num("%,.0f".format(r.points), bold = true) },
                SCol("Games", 150.dp, false) { (_, r) -> Muted(r.teams.map { Catalogue.get(w.teams[it].titleId).short }.distinct().joinToString(" · "), 11) },
            ), key = { it.row.orgId }, onRow = { vm.go(Screen.Org(it.row.orgId)) }, highlight = { it.row.orgId == w.userOrg }, head = {
                if (orgs == null) Reading(vm)
                else if (orgs.all { it.row.points == 0.0 }) Note("No results in the last 12 months yet: ordered by their strongest team until the first events finish.", 11)
            })
        }
        val more = (clubs ?: orgs ?: nations)?.size ?: 0
        if (!all && more > TOP) item(key = "more") { Row(Modifier.padding(horizontal = 12.dp)) { CardLink("Show all $more") { all = true } } }
        item {
            Card("How the points work") {
                Note("Each finished competition gives prestige × 10 points to the winner, 70% to the runner-up, 50% to 3rd–4th, 30% to 5th–8th, 15% to 9th–16th and 5% to the rest. Prestige: World Championship 100, Esports World Cup 80, Nations Cup 75, mid-season event 70, First Stand 60, top leagues 25–55 per split, Nations Cup qualifiers 30, second divisions 12. Amateur and university events count a fifth of their points.", 11)
                Note("Clubs: the last 12 months, results older than six months at half value. Countries and territories: two years, the older year at half value.", 11)
            }
        }
    }
}

/** A row of a ranking with its place, which stays when another column sorts the table. */
private data class Place<T>(val place: Int, val row: T)
private const val TOP = 50
private fun <T> places(rows: List<T>): List<Place<T>> = rows.mapIndexed { i, r -> Place(i + 1, r) }
private fun <T> placeColumn() = SCol<Place<T>>("#", 34.dp, key = { -it.place.toDouble() }) { Text("${it.place}", color = if (it.place <= 3) Ui.gold else Ui.muted, fontSize = 12.sp) }

@Composable
private fun Reading(vm: GameVm) = Instructions(if (vm.sim != null) "The ranking updates when the simulation pauses." else "Reading the results…")

/**
 * Organisations across the seven games: a window (this season, last season, the last three, all time) and a
 * mode (total achievement, per-title average, development index), with each organisation's departments,
 * points per game and best results.
 */
private fun achievements(w: World, window: Int, mode: Int): List<OrgRankings.Row> {
    val (from, to) = when (window) { 0 -> w.season to w.season; 1 -> (w.season - 1) to (w.season - 1); 2 -> (w.season - 2) to w.season; else -> 0 to w.season }
    return OrgRankings.sorted(OrgRankings.table(w, from, to), mode).filter { it.total + it.development > 0 }.take(60)
}

private fun LazyListScope.achievementTable(vm: GameVm, w: World, rows: List<OrgRankings.Row>?, window: MutableState<Int>, mode: MutableState<Int>) =
    longCard("achieved", "Organisation ranking", rows?.size ?: 0, { rows!![it].orgId }, head = {
        Row { Select("", listOf("This season", "Last season", "Last 3 seasons", "All time"), window.value) { window.value = it }; Select("", listOf("Total achievement", "Per-title average", "Development index"), mode.value) { mode.value = it } }
        Note("World championship 100 points for a title (60 final, 35 semi-final), internationals by prestige, league titles 25; academy and second-tier results only in the development index. Per-title average divides by the games the organisation plays, so size alone does not win.", 10)
        if (rows == null) Reading(vm) else if (rows.isEmpty()) Note("No finished events in this window yet.", 11)
    }) { i ->
        val r = rows!![i]
        Row(Modifier.clickable { vm.go(Screen.Org(r.orgId)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", color = if (i < 3) Ui.gold else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(26.dp))
            Column(Modifier.weight(1f)) {
                Text(w.orgs[r.orgId].name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Muted(r.byTitle.entries.sortedByDescending { it.value }.joinToString(" · ") { "${Catalogue.get(it.key).short} ${it.value.roundToInt()}" }.ifEmpty { count(r.titles.size, "game") } +
                    (if (r.best.isNotEmpty()) " · best: " + r.best.joinToString { w.comps[it].short } else ""), 10)
            }
            Text("${(when (mode.value) { 1 -> r.perTitle; 2 -> r.development; else -> r.total }).toInt()}", color = Ui.gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
