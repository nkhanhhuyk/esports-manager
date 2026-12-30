package dev.uem.em.ui

import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import dev.uem.em.core.Dates
import androidx.compose.runtime.CompositionLocalProvider
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** Importance for ordering the match centre: internationals first, then top leagues, then the rest. */
internal fun watchWeight(w: World, f: Fixture): Int {
    val c = w.comps[f.compId]
    var v = when (c.tier) { CompTier.WORLDS -> 400; CompTier.INTERNATIONAL -> 300; CompTier.LEAGUE -> 200; else -> 100 }
    if (f.nodeId.isNotEmpty()) v += 40
    if (f.a in w.followed || f.b in w.followed) v += 500
    if (w.isMine(f.a) || w.isMine(f.b)) v += 1000
    return v + ((w.teams.getOrNull(f.a)?.elo ?: 1500.0) + (w.teams.getOrNull(f.b)?.elo ?: 1500.0)).toInt() / 100
}

/** "Watch live" / "Play live" / "Go to match day" for one fixture. */
@Composable
fun WatchButton(vm: GameVm, w: World, f: Fixture) {
    if (f.done || f.a < 0 || f.b < 0) return
    val mine = dev.uem.em.mgmt.NationalJobs.mayPlay(w, f)
    if (f.day <= w.day + 1) Button(onClick = { vm.startLive(f.id, spectate = !mine) }, colors = ButtonDefaults.buttonColors(containerColor = Ui.accent)) { Text(if (mine) "Play live" else "Watch live", fontSize = 12.sp) }
    else TextButton(onClick = { vm.advanceAndWatch(f.id) }) { Text("Go to match day & ${if (mine) "play" else "watch"}", color = Ui.accent, fontSize = 12.sp) }
}

@Composable
private fun WatchRow(vm: GameVm, w: World, f: Fixture) {
    val c = w.comps[f.compId]
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(if (w.isMine(f.a) || w.isMine(f.b)) Ui.card2 else Ui.card, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Match(f.id)) }.padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TitleTag(f.titleId)
            Text(c.name, color = if (c.tier == CompTier.WORLDS) Ui.gold else Ui.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Muted("${Dates.short(f.day)} · Bo${f.bestOf}", 11)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Column(Modifier.weight(1f)) {
                val covered = dev.uem.em.mgmt.Spoilers.hidden(w, f.id); val told = dev.uem.em.mgmt.Spoilers.tells(w, f)
                for ((tid, sc) in listOf(f.a to f.scoreA, f.b to f.scoreB)) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { if (tid >= 0 && !told) TeamChip(w, tid, vm, 18.dp, bold = !covered && f.winner == tid) else Muted("TBD") }
                    if (covered) CoveredMark() else if (f.done) Num("$sc", if (f.winner == tid) Ui.win else Ui.muted, bold = f.winner == tid)
                }
            }
            HGap(8)
            if (dev.uem.em.mgmt.Spoilers.tells(w, f)) Muted("after a result\nyou have not seen", 10) else if (!f.done) WatchButton(vm, w, f) else TextButton(onClick = { vm.go(Screen.Match(f.id)) }) { Text("Report & replay", color = Ui.accent, fontSize = 12.sp) }
        }
    }
}

/** Match centre: watch any match live on the 2D map, or open recorded replays. */
@Composable
fun WatchScreen(vm: GameVm, w: World) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val list = remember(tab, title, vm.version) {
        when (tab) {
            0 -> w.fixtures.filter { !it.done && it.day <= w.day + 1 && it.a >= 0 && it.b >= 0 }
            1 -> w.fixtures.filter { !it.done && it.day in (w.day + 2)..(w.day + 10) && it.a >= 0 && it.b >= 0 }
            // The series watched live, most recent first (their reports; no 2D replay is kept).
            else -> return@remember w.watched.asReversed().mapNotNull { w.fixtures.getOrNull(it) }.filter { it.done && (title == null || it.titleId == title) }.take(120)
        }.filter { title == null || it.titleId == title }.sortedWith(compareByDescending<Fixture> { watchWeight(w, it) }.thenBy { it.day }).take(120)
    }
    Workspace(vm, "Match filters", "Fixtures", listOf(Screen.Schedule, Screen.Comps), .37f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Note("Watch any match live: both coaches draft (shown step by step), then every game plays on the 2D map. The result counts — it is the same simulation as when you do not watch.", 12)
                Note("On an unfolded screen two matches fit side by side: tap \"$ANOTHER\" in the live view.", 12)
            }
        }
        item { ResumeLiveCard(vm, w) }
        if (w.covered.isNotEmpty()) item(key = "covered") { CoveredHomeCard(vm, w) }
        if (w.followed.isNotEmpty()) item(key = "cover") { Card("Results of followed teams") { SpoilerSetting(vm, w) } }
        item { Tabs(listOf("Today & tomorrow", "Next 10 days", "Watched"), tab) { tab = it } }
        item { Tabs(listOf("All") + Catalogue.IDS.map { Catalogue.get(it).short }, if (title == null) 0 else Catalogue.IDS.indexOf(title) + 1) { title = if (it == 0) null else Catalogue.IDS[it - 1] } }
    }) {
        if (list.isEmpty()) item { Card { Muted(when (tab) { 0 -> "No matches today or tomorrow. Try the next days, or continue the calendar."; 1 -> "Nothing scheduled in the next ten days yet."; else -> "No series watched live yet. The series you watch are listed here with their match reports (no 2D replay is kept)." }) } }
        items(list, key = { it.id }) { f -> WatchRow(vm, w, f) }
        item { Gap(16) }
    }
}

/** An unfinished live series (kept across app restarts). */
@Composable
fun ResumeLiveCard(vm: GameVm, w: World) {
    val open = listOfNotNull(w.live, w.beside).filter { st -> w.fixtures.getOrNull(st.fixtureId)?.done == false }
    if (open.isEmpty()) return
    Card(if (open.size == 1) "Unfinished live series" else "Two unfinished live series", right = {
        // (Side by side again, or one behind the other on a folded screen.)
        if (open.size == 2) CardLink("Resume both") { vm.startLive(open[0].fixtureId, open[0].spectator); vm.startBeside(open[1].fixtureId) }
    }) { for (st in open) {
        val f = w.fixtures[st.fixtureId]
        val wins = IntArray(2).also { a -> st.games.forEach { a[it.winner]++ } }
        if (st !== open[0]) Gap(12)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamLink(w, f.a, size = 14.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false))
            Text("  ${wins[0]} – ${wins[1]}  ", color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            TeamLink(w, f.b, size = 14.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false))
        }
        Muted("${w.comps[f.compId].name} · Bo${f.bestOf} · ${count(st.games.size, "game")} played. Resume where you stopped; if you continue the calendar instead, the coaches finish it from this score.", 12)
        Gap(4)
        Button(onClick = { vm.startLive(f.id, st.spectator) }, colors = ButtonDefaults.buttonColors(containerColor = Ui.accent)) { Text("Resume") }
    } }
}

/** A recorded game from a match report, on the 2D map. */
@Composable
fun ReplayScreen(vm: GameVm, w: World, fixtureId: Int, game: Int) {
    val f = w.fixtures[fixtureId]
    val page = matchPage(w, f)
    val rec = page.record
    val g = rec?.games?.getOrNull(game)
    val t = Catalogue.get(f.titleId)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Ui.card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Replay · ${if (t.isMoba) "Game" else "Map"} ${game + 1}", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Muted("${w.teams[f.a].short} ${f.scoreA} – ${f.scoreB} ${w.teams[f.b].short} · ${w.comps[f.compId].name}", 12, listOf(f.a, f.b))
            }
            if (rec != null && game + 1 < rec.games.size && rec.games[game + 1].replay != null) TextButton(onClick = { vm.back(); vm.go(Screen.Replay(fixtureId, game + 1)) }) { Text("Next game ›", color = Ui.accent) }
        }
        if (page.notice != null) Card { Instructions(page.notice) }
        else if (g == null) Card { Note("This game is not available.") }
        else CompositionLocalProvider(LocalMatchRecord provides rec) {
            if (t.isMoba) MobaViewer(w, f, g) else TacticalViewer(w, f, g)
        }
    }
}

/** Home for a spectator career: followed teams, matches to watch, results. */
@Composable
fun SpectatorHome(vm: GameVm, w: World) {
    val followed = w.followed.mapNotNull { w.teams.getOrNull(it) }
    val today = remember(vm.version) { (w.schedule[w.day].orEmpty() + w.schedule[w.day + 1].orEmpty()).map { w.fixtures[it] }.filter { !it.done && it.a >= 0 && it.b >= 0 && !dev.uem.em.mgmt.Spoilers.tells(w, it) }.sortedByDescending { watchWeight(w, it) } }
    val lines = remember(vm.version, w.followed.size) { Follow.lines(w, w.followed) }
    Workspace(vm, "Following", "Live and upcoming", listOf(Screen.Watch, Screen.Schedule), .44f, summary = {
        item {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(androidx.compose.material.icons.Icons.Rounded.PlayArrow, Ui.accent, 48.dp)
                HGap(12)
                Column {
                    Text("Spectator", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Muted("Season ${w.season} · ${Dates.format(w.day)} · following ${count(followed.size, "team")}")
                }
            }
        }
        item { QuickActions(vm, w, spectator = true) }
        if (dev.uem.em.comp.Season.over(w)) item {
            Card("The ${w.season} season is over") {
                Muted(offSeasonText(w))
                Pill("Go to 1 January") { vm.advance(GameVm.Span.SEASON_END) }
            }
        }
        item { DashboardPanel(vm,w) }
        if (widget(w,"guide")) item { TipCard(vm, w) }
        if (widget(w,"figures")) item {
            Tiles(listOf(
                Tile("Matches today & tomorrow", "${today.size}", "watch any of them live"),
                Tile("Followed teams", "${followed.size}", if (w.stopForFollowed) "the calendar stops before they play" else "calendar does not stop"),
                Tile("Competitions live", "${w.comps.count { it.status == 1 }}", "${w.comps.count { it.done && it.season == w.season }} finished this season"),
            ))
        }
        item { ResumeLiveCard(vm, w) }
        item(key = "new") { WhatsNewCard(vm) }
        if (w.covered.isNotEmpty()) item(key = "covered") { CoveredHomeCard(vm, w) }
    }) {
        if (today.isNotEmpty()) item {
            Card("Watch now", right = { CardLink("Match centre") { vm.go(Screen.Watch) } }) {
                for (f in today.take(6)) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Match(f.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TitleTag(f.titleId)
                    Column(Modifier.weight(1f)) {
                        Text("${w.teams[f.a].short} vs ${w.teams[f.b].short}", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Muted("${w.comps[f.compId].short} · Bo${f.bestOf} · ${if (f.day <= w.day) "today" else "tomorrow"}", 10)
                    }
                    WatchButton(vm, w, f)
                }
            }
        }
        if (followed.isEmpty()) item { Card("Follow teams") { Note("Open any team and tap Follow: the calendar stops before they play so you can watch them.") } }
        for (team in followed) item(key = "f${team.id}") {
            val next = lines[team.id]?.next
            val last = lines[team.id]?.results?.firstOrNull()
            Card(null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TitleTag(team.titleId)
                    Column(Modifier.weight(1f)) { TeamChip(w, team.id, vm, 22.dp, bold = true) }
                    Muted("Elo ${team.elo.toInt()}", 11)
                }
                if (last != null) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Match(last.id)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    val won = last.winner == team.id; val covered = dev.uem.em.mgmt.Spoilers.hidden(w, last.id)
                    Text(if (covered) "?" else if (won) "W" else "L", color = if (covered) Ui.gold else if (won) Ui.win else Ui.loss, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                    Text("${if (covered) "result covered" else if (last.a == team.id) "${last.scoreA}-${last.scoreB}" else "${last.scoreB}-${last.scoreA}"} vs ${w.teams[if (last.a == team.id) last.b else last.a].short}", color = Ui.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Muted(Dates.short(last.day), 11)
                }
                if (next != null) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Muted("Next: ${Dates.short(next.day)} vs ${w.teams.getOrNull(if (next.a == team.id) next.b else next.a)?.short ?: "TBD"} · ${w.comps[next.compId].short}", 12, listOf(next.a, next.b))
                    Column(Modifier.weight(1f)) {}
                    WatchButton(vm, w, next)
                }
            }
        }
        item {
            val big = w.comps.filter { dev.uem.em.mgmt.Spoilers.settled(w, it) && it.season == w.season && it.tier != CompTier.CHALLENGER && it.placements.isNotEmpty() }.sortedByDescending { it.startDay }.take(8)
            if (big.isNotEmpty()) Card("Latest champions") {
                for (c in big) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(c.id)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    TitleTag(c.titleId)
                    Text(c.short, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TeamChip(w, c.placements[0], vm, 16.dp, bold = true)
                }
            }
        }
        item {
            Card("News") {
                for (item in dev.uem.em.mgmt.Headlines.latest(w, 8)) { NewsItem(vm, w, item.index, item.news, preview = false, more = item.more); Gap(6) }
            }
        }
    }
}
