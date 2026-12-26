package dev.uem.em.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.CareerPositions
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.model.forPlayer
import dev.uem.em.titles.Catalogue

private fun position(title: String, id: String?) =
    Catalogue.get(title).roles.firstOrNull { it.id == id }?.name ?: "—"

/** The game and position stay with the linked name, including in Arena's frozen column. */
@Composable
private fun HistoryTeam(w: World, team: Int, title: String, role: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        val t = w.teams.getOrNull(team)
        if (t != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.opens(Screen.Team(team))) { TeamPic(t, 16.dp) }
            TeamLink(w, team, size = 13.sp, weight = FontWeight.Medium, maxLines = 2,
                color = if (w.isMine(team)) Ui.gold else Ui.text, modifier = Modifier.padding(start = 5.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            TitleTag(title)
            Text(role, color = Ui.muted, fontSize = 12.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
internal fun PlayerCareerHistory(vm: GameVm, w: World, p: Player, hasPast: Boolean) {
    // Read old season lines, squad packs and transfers together, off the main thread.
    val history = steadyReport(vm, w, "player-career:${p.id}") {
        val positions = CareerPositions(w, p)
        val squads = positions.squadRoles()
        val clubs = p.stats.groupBy { it.teamId to it.titleId }.map { (key, lines) ->
            val (team, title) = key
            val seasons = lines.map { it.season }.distinct().sorted()
            val roles = positions.roles(title, team, seasons, squads)
            val games = lines.sumOf { it.gp }
            Club(team, title, roles, if (seasons.size == 1) "${seasons.first()}" else "${seasons.first()}–${seasons.last()}",
                games, lines.sumOf { it.w }, lines.sumOf { it.l }, lines.sumOf { it.ratingSum } / maxOf(1, games))
        }
        val fees = w.transfers.forPlayer(p.id).asReversed().associate { (it.day to it.toTeam) to it.fee }
        History(positions.events, positions.stints, clubs, fees)
    }
    val heading = if (hasPast) "Moves in the save" else "Career timeline"
    if (history == null) {
        Card(heading) { Instructions(if (vm.sim != null) "History updates after simulation." else "Reading career…") }
        return
    }
    var tab by rememberSaveable(p.id) { mutableIntStateOf(0) }
    val spells = tab == 1 && history.stints.isNotEmpty()
    val seasons = listOf(0) + if (spells) history.stints.flatMap {
        Dates.year(it.start)..Dates.year(it.end ?: w.day)
    }.distinct().sortedDescending() else history.events.map { it.row.season }.distinct().sortedDescending()
    var selected by rememberSaveable(p.id, spells) { mutableIntStateOf(0) }
    val season = selected.takeIf { it in seasons } ?: 0
    Card(heading, right = {
        if (seasons.size > 2) Select("", seasons.map { if (it == 0) "All seasons" else "$it" }, seasons.indexOf(season)) { selected = seasons[it] }
    }) {
        if (history.stints.isNotEmpty()) Tabs(listOf("Moves", "Team history"), if (spells) 1 else 0) { tab = it }
        if (spells) {
            for (stint in history.stints.asReversed()) {
                if (season != 0 && season !in Dates.year(stint.start)..Dates.year(stint.end ?: w.day)) continue
                val title = w.teams[stint.team].titleId
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(116.dp)) {
                        Text(Dates.format(stint.start), color = Ui.text, fontSize = 12.sp)
                        Text("– " + (stint.end?.let { Dates.format(it) } ?: "Present"), color = Ui.muted, fontSize = 12.sp)
                    }
                    HistoryTeam(w, stint.team, title, position(title, stint.role))
                }
            }
        } else {
            if (history.events.isEmpty()) Note("No moves recorded.")
            for (event in history.events.asReversed()) {
                val row = event.row
                if (season != 0 && season != row.season) continue
                val fee = if (row.games > 0 || event.changed) 0.0 else history.fees[row.day to row.teamId] ?: 0.0
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(116.dp).padding(end = 6.dp)) {
                        Text(Dates.format(row.day), color = Ui.text, fontSize = 12.sp)
                        Text(row.type, color = Ui.muted, fontSize = 11.sp, lineHeight = 14.sp)
                    }
                    Column(Modifier.weight(1f)) { HistoryTeam(w, row.teamId, event.title, event.roles.joinToString(" → ") { position(event.title, it) }) }
                    if (fee > 0) Text(formatMoney(fee), color = Ui.gold, fontSize = 12.sp)
                    if (row.games > 0) Text("${row.games} game${if (row.games == 1) "" else "s"}", color = Ui.muted, fontSize = 12.sp)
                }
            }
            if (history.events.any { it.row.games > 0 }) Note("Stand-in: games that season for a team the player never joined (filling a seat for the day while unsigned, or short of players there).", 11)
        }
    }
    if (history.clubs.isNotEmpty()) Card("Clubs") {
        Table(listOf(Col("Team", 156.dp, false), Col("Seasons", 80.dp), Col("GP", 38.dp), Col("W-L", 60.dp), Col("Rating", 62.dp)), history.clubs.size) { r, c ->
            val club = history.clubs[r]
            when (c) {
                // Let long names and position lists wrap instead of pushing the column past Arena's pinning limit.
                0 -> HistoryTeam(w, club.team, club.title,
                    club.roles.joinToString(" / ") { position(club.title, it) }.ifEmpty { "—" }, Modifier.widthIn(max = 163.dp))
                1 -> Num(club.seasons)
                2 -> Num("${club.games}")
                3 -> Num("${club.wins}-${club.losses}")
                else -> Num("%.2f".format(club.rating), bold = true)
            }
        }
        Note("Positions show the main role at the time, or the national squad role when recorded. Individual matches can differ.", 11)
    }
}

private class Club(val team: Int, val title: String, val roles: List<String>, val seasons: String,
                   val games: Int, val wins: Int, val losses: Int, val rating: Double)
private class History(val events: List<CareerPositions.Event>, val stints: List<CareerPositions.Stint>,
                      val clubs: List<Club>, val fees: Map<Pair<Int, Int>, Double>)
