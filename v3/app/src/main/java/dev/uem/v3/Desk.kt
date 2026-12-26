package dev.uem.v3

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.CancellationException

private enum class Page(val label: String, val icon: ImageVector) {
    HOME("Desk", Icons.Default.Home), SQUAD("Squad", Icons.Default.Person),
    WORLD("Leagues", Icons.AutoMirrored.Filled.List), HISTORY("Results", Icons.Default.PlayArrow)
}

@Composable
fun Desk(vm: Manager, s: Session) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    val c = s.state
    val game = vm.game
    val mine = s.world.club(c.mine)
    BackHandler { if (page != Page.HOME) page = Page.HOME else vm.library() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 740.dp
        @Composable fun Dest(p: Page, m: Modifier) {
            val current = page == p
            val color = if (current) ink.primary else ink.onSurfaceVariant
            Column(m.background(if (current) ink.primary.copy(.1f) else Color.Transparent)
                .testTag("nav-${p.name}").clickable { page = p }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(p.icon, null, tint = color, modifier = Modifier.size(21.dp))
                Small(p.label, color = color)
            }
        }
        Row {
            if (rail) Column(Modifier.fillMaxHeight().width(72.dp).background(ink.surface)
                .verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Heading("V3", 22, ink.primary, Modifier.padding(vertical = 14.dp))
                Page.entries.forEach { Dest(it, Modifier.fillMaxWidth()) }
            }
            Column {
                Row(Modifier.fillMaxWidth().background(ink.surface).padding(6.dp, 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.library() }, Modifier.testTag("library"), enabled = !vm.busy) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, "Saved careers", tint = ink.onSurfaceVariant)
                    }
                    if (rail) Heading(if (page == Page.HOME) "Club desk" else page.label, 22,
                        modifier = Modifier.padding(end = 20.dp))
                    Column(Modifier.weight(1f).clickable { vm.club = mine.id }) {
                        Strong(mine.name)
                        Small("${c.year}   ·   ${c.stage}")
                    }
                    ActionButton(if (c.week == 14) "Next season" else "▷  Continue",
                        Modifier.testTag("continue"), !vm.busy) { vm.advance(s) }
                }
                Row(Modifier.fillMaxWidth().background(ink.surface)) {
                    Sport.entries.forEach { g ->
                        val chosen = g == game
                        Column(Modifier.weight(1f).testTag(g.name).clickable { vm.game = g }
                            .background(if (chosen) ink.primary.copy(.08f) else Color.Transparent),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(Modifier.heightIn(min = 44.dp), gap, Alignment.CenterVertically) {
                                Box(Modifier.clip(cut).background(Navy).padding(3.dp)) { GameMark(g) }
                                Strong(g.title, color = if (chosen) ink.primary else ink.onSurfaceVariant)
                            }
                            Spacer(Modifier.fillMaxWidth().height(2.dp)
                                .background(if (chosen) ink.primary else ink.outlineVariant))
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    key(game, page) {
                        when (page) {
                            Page.HOME -> Home(vm, s, game, { page = Page.SQUAD }, { page = Page.HISTORY })
                            Page.SQUAD -> Squad(vm, s, game)
                            Page.WORLD -> Leagues(vm, s, game)
                            Page.HISTORY -> Results(vm, s, game)
                        }
                    }
                }
                if (!rail) Row(Modifier.fillMaxWidth().background(ink.surface)) {
                    Page.entries.forEach { Dest(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Home(vm: Manager, s: Session, g: Sport, prepare: () -> Unit, results: () -> Unit) {
    val w = s.world
    val c = s.state
    val k = g.ordinal
    val mine = w.club(c.mine)
    val f = remember(c.week, c.year, g) { Calendar.fixtures(c, g).find { it.contains(c.mine) } }
    Split({
        Column(Modifier.clip(cut).background(Brush.linearGradient(listOf(Color(0xff0a3b47), Navy,
            Color(0xff382037))))) {
            Box {
                Canvas(Modifier.matchParentSize()) {
                    for (i in -2..11) {
                        val x = size.width * i / 9
                        drawLine(Color.White.copy(.032f), Offset(x, size.height),
                            Offset(x + size.height * .55f, 0f), if (i % 3 == 0) 24.dp.toPx() else 2.dp.toPx())
                    }
                }
                Column(Modifier.fillMaxWidth().padding(14.dp), gap, Alignment.CenterHorizontally) {
                    Heading(c.competition(g) + "    /    " + c.year, 14, Color(0xffccdef5))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        fun contender(side: Int) = w.club(f?.club(side) ?: c.brackets[k].single())
                        @Composable fun Team(club: Club, m: Modifier) {
                            Column(m.clickable { vm.club = club.id }.padding(4.dp), gap, Alignment.CenterHorizontally) {
                                Crest(club, 62)
                                Text(club.name, color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            }
                        }
                        if (f != null) {
                            Team(contender(0), Modifier.weight(1f))
                            Heading("VS", 32, Color.White)
                            Team(contender(1), Modifier.weight(1f))
                        } else if (c.week == 14) {
                            Team(contender(0), Modifier.weight(1f))
                            Heading("World champions", 22, Mint, Modifier.weight(1f))
                        } else {
                            Team(mine, Modifier.weight(1f))
                            Heading(if (c.mine in c.brackets[k]) "Bye to round of 128" else "Out of contention",
                                20, Color.White, Modifier.weight(1f))
                        }
                    }
                    Small(c.stage, color = Mint)
                }
            }
        }
        Row(horizontalArrangement = gap) {
            ActionButton("Prepare squad", Modifier.weight(1f), run = prepare)
            OutlinedButton(results, Modifier.weight(1f).heightIn(min = 44.dp), shape = cut) { Text("Results") }
        }
        if (f != null) {
            ActionButton("▷  Watch week  ·  ${g.title}", Modifier.fillMaxWidth().testTag("watch-week"), !vm.busy) {
                vm.watchWeek(s,g)
            }
            Small("Plays your match and saves the week for both divisions.")
        }
        s.last[k]?.let { score -> Panel("Last match", "${score.fixture.year}") { ScoreRow(vm, s, score) } }
        Panel("Game plan", g.genre) {
            val plan = c.orders[k].plan
            Column(Modifier.padding(13.dp), Arrangement.spacedBy(5.dp)) {
                Strong(plan.label, color = ink.primary)
                Small(plan.note(g))
                Small("Continue advances both titles and saves the week.")
            }
        }
    }, {
        Standings(vm, s, g, mine.id)
        Panel("Starting six", g.title) { Roster(vm, s, g, mine.id, startersOnly = true) }
        Small("Career seed   /   ${c.seed}")
    })
}

@Composable
fun Standings(vm: Manager, s: Session, g: Sport, id: Int) {
    val c = s.state
    val w = s.world
    Panel(w.club(id).home.name, "Premier circuit") {
        Row(Modifier.padding(10.dp, 8.dp)) {
            Small("RANK   /   CLUB", Modifier.weight(1f))
            Small("W", Modifier.width(36.dp))
            Small("L", Modifier.width(24.dp))
        }
        Calendar.table(w, c, g, id).forEachIndexed { i, team ->
            val active = c.mine == team
            val wins = c.tables[g.ordinal][team]
            Row(Modifier.fillMaxWidth().background(if (active) ink.primary.copy(.10f) else Color.Transparent)
                .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Small("${i + 1}", Modifier.width(19.dp))
                ClubLink(vm, w.club(team), Modifier.weight(1f), active)
                Strong("$wins", Modifier.width(36.dp), ink.primary)
                Strong("${minOf(c.week, 6) - wins}", Modifier.width(24.dp))
            }
            HorizontalDivider(color = ink.outlineVariant)
        }
        Small("First place qualifies for ${g.championship}. Ties use a seeded draw.", Modifier.padding(12.dp))
    }
}

@Composable
private fun ScoreRow(vm: Manager, s: Session, score: Score) {
    val f = score.fixture
    Column(Modifier.padding(10.dp, 4.dp)) {
        repeat(2) { side ->
            val id = f.club(side)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClubLink(vm, s.world.club(id), Modifier.weight(1f), id == score.winner)
                if (id == score.winner) Small("WIN   ", color = ink.primary)
                Strong(if (side == 0) "${score.left}" else "${score.right}")
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Small("Week ${f.week + 1}  /  " + if (f.game == Sport.TIDE) "Kills" else "Rounds")
            TextButton({ vm.watch(s, score) }, Modifier.testTag("replay-${f.week}")) { Text("▷  Replay") }
        }
    }
}
@Composable
private fun Leagues(vm: Manager, s: Session, g: Sport) {
    val w = s.world
    val c = s.state
    var id by rememberSaveable { mutableIntStateOf(c.mine) }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query) { w.geo.countries.withIndex().filter { (_, country) ->
        country.name.contains(query.trim(), true) || country.code.equals(query.trim(), true)
    }.sortedBy { it.value.name } }
    Split({
        Panel("Premier circuits", "250") {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(10.dp),
                label = { Text("Find a territory") }, singleLine = true)
            if (found.isEmpty()) Small("No matching league", Modifier.padding(12.dp))
            else key(query) {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 232.dp)) {
                    items(found.size) { index ->
                        val (i, territory) = found[index]
                        Flat(territory.name, id / 4 == i, Modifier.fillMaxWidth()) { id = i * 4 }
                    }
                }
            }
        }
        Standings(vm, s, g, id)
    }, {
        val alive = c.brackets[g.ordinal]
        Panel(g.championship, if (c.week < 6) "Qualifying" else "${alive.size} left") {
            if (c.week < 6) Small("250 champions advance. Six receive a bye. Win each knockout to lift the title.",
                Modifier.padding(12.dp))
            else {
                Small(c.stage, Modifier.padding(12.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 410.dp)) {
                    items(alive.size) { i ->
                        val team = w.club(alive[i])
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ClubLink(vm, team, Modifier.weight(1f), team.id == c.mine)
                            Small(if (c.week == 6 && i < 6) "Bye · ${team.home.code}  " else "${team.home.code}  ")
                        }
                        if ((i + 1) % 2 == 0) HorizontalDivider(color = ink.outlineVariant)
                    }
                }
            }
        }
    })
}

@Composable
private fun Results(vm: Manager, s: Session, g: Sport) {
    var year by rememberSaveable { mutableIntStateOf(s.state.year) }
    val games by produceState<List<Score>?>(null, s.revision, year) {
        value = null
        try { value = vm.history(s, g, year, s.state.mine) }
        catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) { vm.error = e.message ?: "Could not read results" }
    }
    Split({
        Panel("Season results", g.title) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton({ year-- }, enabled = year > s.state.start) { Text("‹ Earlier") }
                Heading("$year")
                TextButton({ year++ }, enabled = year < s.state.year) { Text("Later ›") }
            }
            val list = games
            if (list == null) LinearProgressIndicator()
            else if (list.isEmpty()) Small("Advance a week to see the first result.", Modifier.padding(14.dp))
            else Column(Modifier.padding(14.dp), gap) {
                val wins = list.count { it.winner == s.state.mine }
                Heading("$wins wins  /  ${list.size - wins} losses", 21, ink.primary)
                LinearProgressIndicator({ wins.toFloat() / list.size }, Modifier.fillMaxWidth())
                Small("Replay a match to inspect the key events and player statistics.")
            }
        }
    }, {
        games?.forEach { score ->
            Panel(if (score.fixture.week < 6) "Premier circuit" else g.championship, "$year") {
                ScoreRow(vm, s, score)
            }
        }
    })
}
