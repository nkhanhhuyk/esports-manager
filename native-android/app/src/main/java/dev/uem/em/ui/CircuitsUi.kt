package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.whose
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.Competition
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Development circuits (More tab): by game and region — amateur clubs, Community Cups and the Amateur
 * Championship (and who moves up), University League, eligibility,
 * and the best prospects with how much their results say.
 */
@Composable
fun CircuitsScreen(vm: GameVm, w: World) {
    val games = w.titles
    var g by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(maxOf(0, games.indexOf(w.orgs.getOrNull(w.userOrg)?.teams?.firstOrNull()?.let { w.teams[it].titleId }))) }
    val titleId = games[g]
    val t = Catalogue.get(titleId)
    // Leagues that run now (one that merged into another has no circuits any more).
    val regions = remember(vm.version, titleId) { Circuits.tops(w, titleId) }
    // The season's events by the league they belong to, and the cup points: read once for the page, not for every region.
    val events = remember(vm.version, titleId) {
        val by = HashMap<Int, MutableList<Competition>>()
        for (c in w.comps) if (c.season == w.season && c.titleId == titleId && c.circuit.isNotBlank() && !c.neverPlayed)
            for (l in c.entrants.mapNotNull { e -> e.split(':').getOrNull(2)?.takeIf { it.startsWith("L") }?.drop(1)?.toIntOrNull() }.distinct()) by.getOrPut(l) { ArrayList() }.add(c)
        by.values.forEach { l -> l.sortBy { it.startDay } }
        by
    }
    val pts = remember(vm.version, titleId) { Circuits.amateurPoints(w, w.season, titleId) }
    val prospects = steadyReport(vm, w, "prospects|$titleId") { Circuits.prospects(w, titleId, 12) }
    Workspace(vm, "Development pathways", "Regional circuits", listOf(Screen.World, Screen.SoloQ), .4f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) { Explain("How the circuits work") {
                Note("Community clubs of unsigned players and university teams, with their own events. A roster place there is not a contract: professional teams can sign any of these players. Results are scouting evidence (with how much they say), not hidden ratings.", 11)
            } }
        }
        item { Tabs(games.map { Catalogue.get(it).short }, g) { g = it } }
        if (w.teams.none { it.kind.isNotEmpty() }) item { Card { Note("The circuits start on the next day of the calendar.") } }
        item {
            val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it] }?.filter { it.titleId == titleId }.orEmpty()
            if (mine.isNotEmpty()) Card("Your eligibility") { Explain("What your teams can enter") {
                for (tm in mine) Muted("${tm.name}: " + when (tm.kind) {
                    "" -> "a professional team — not eligible for amateur or university events (contracted players). It can enter open qualifiers where the ruleset has them; sign circuit players from the Market or develop them in the academy."
                    Circuits.AMATEUR, Circuits.COUNTRY -> "an amateur club: its country's amateur league from February to June, the region's Community Cups and the Amateur Championship, whose champion can move up (see below)."
                    Circuits.COLLEGIATE -> "a university team: enters the university events of its region."
                    else -> "enters its circuit's events, whose champion can move up (see below)."
                }, 11)
            } }
        }
    }) {
        item {
            Card("Prospects from circuit results") {
                if (prospects == null) Instructions(if (vm.sim != null) "The list updates when the simulation pauses." else "Reading the results…")
                else if (prospects.isEmpty()) Note("No circuit results yet this season.", 11)
                for ((p, e) in prospects.orEmpty()) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Player(p.id)) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerPic(p, 20.dp); HGap(6)
                    Column(Modifier.weight(1f)) {
                        LinkedText(p.handle + (if (p.teamId >= 0 && w.teams[p.teamId].kind.isEmpty()) " (signed: ${w.teams[p.teamId].short})" else ""), color = Ui.text, size = 12.sp, clubs = listOf(p.teamId), people = listOf(p.id))
                        Muted("${t.role(p.mainRole).short} · age ${Dates.ageAt(p.birth, w.day)} · ${count(e.games, "game")} in ${count(e.events, "event")} · avg rating %.2f vs opposition Elo %.0f · confidence ${e.confidence}".format(e.rating, e.oppElo), 10)
                    }
                }
            }
        }
        items(regions) { l ->
            val clubs = Circuits.clubsOf(w, titleId, l)
            val up = Circuits.above(w, l)
            // (Yours is open at first, or the leading one.)
            val mine = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().filter { w.teams[it].titleId == titleId }.map { w.teams[it].leagueId }
            var open by androidx.compose.runtime.saveable.rememberSaveable(titleId, l.id) { androidx.compose.runtime.mutableStateOf(if (regions.any { it.id in mine }) l.id in mine else l.id == regions.first().id) }
            val on = events[l.id].orEmpty()
            FoldCard(open, { open = !open }, "circuit:${l.short}", head = {
                Column(Modifier.weight(1f)) {
                    LinkedText("${l.short} region", color = Ui.text, size = 15.sp, weight = FontWeight.SemiBold)
                    Muted(listOfNotNull(dev.uem.em.core.counted(clubs.size, "club"), on.filter { it.status == 1 }.let { r -> if (r.isEmpty()) null else "now ${r.joinToString { it.short }}" },
                        on.filter { it.status == 0 && it.startDay >= w.day }.minByOrNull { it.startDay }?.let { "next ${it.short}, ${Dates.short(it.startDay)}" }).joinToString(" · "), 11)
                }
                HGap(8)
            }) {
                Muted(when {
                    up == null && dev.uem.em.comp.Formats.proRel(w, l) == false -> "${l.short} is closed: amateur clubs move up through open qualifiers where the game has them."
                    up == null -> "There is no league below ${l.short}: the Amateur Championship winner plays its last club for the place."
                    up.academy -> "The Amateur Championship winner joins ${up.name} as an independent club among the second teams (up to ${Circuits.GUESTS}); the best of them plays ${whose(l.short)} last club for its place."
                    else -> "The Amateur Championship winner moves up to ${up.name}; its lowest independent team drops to the amateur circuit."
                }, 11)
                Text("Events ${w.season}", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                for (c in on) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(c.id)) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, color = Ui.accent, fontSize = 12.sp)
                        Muted("${Dates.short(c.startDay)} · ${Circuits.eligibilityText(c)}", 10)
                    }
                    Muted(if (c.done && !dev.uem.em.mgmt.Spoilers.settled(w, c)) "covered" else if (c.done) "won by ${c.placements.firstOrNull()?.let { w.teams[it].short } ?: "—"}" else if (c.status == 1) "in progress" else "upcoming", 10, c.placements.take(1))
                }
                Text("Clubs (Community Cup points)", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                for (tm in clubs.sortedWith(compareByDescending<dev.uem.em.model.Team> { pts[it.id] ?: 0.0 }.thenByDescending { it.elo })) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Team(tm.id)) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    TeamPic(tm, 18.dp); HGap(6)
                    Text(tm.name, color = Ui.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Muted(tm.kind, 10); HGap(8)
                    Text("${(pts[tm.id] ?: 0.0).toInt()}", color = Ui.gold, fontSize = 12.sp, modifier = Modifier.width(40.dp))
                }
            }
        }
    }
}

/** On a player's page: what development-circuit results show. */
@Composable
fun CircuitEvidenceCard(w: World, p: Player) {
    val e = Circuits.evidence(w, p) ?: return
    Card("Circuit evidence") {
        KV("Games", "${e.games} in ${count(e.events, "event")}")
        KV("Average rating", "%.2f".format(e.rating))
        KV("Opposition level", "Elo %.0f (professional top leagues are about 1500-1900)".format(e.oppElo))
        KV("How much it says", e.confidence)
        Note("Amateur results show form against amateur opposition; they say little about stage nerves, team communication or play at the top level.", 10)
    }
}
