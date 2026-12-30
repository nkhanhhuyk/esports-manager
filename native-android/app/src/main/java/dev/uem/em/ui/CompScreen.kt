package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Economy
import dev.uem.em.model.CompStats
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Standing
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue

private fun titleIdx(id: String?) = if (id == null) 0 else Catalogue.IDS.indexOf(id) + 1
private val TITLE_TABS get() = listOf("All") + Catalogue.IDS.map { Catalogue.get(it).short }

/** Editions of the same league split or event across seasons share this key. */
internal fun seriesKey(c: Competition) = if (c.leagueId >= 0) "L${c.leagueId}-${c.tier}" else c.titleId + ":" + c.name.replace(Regex("\\b(19|20)\\d{2}\\b"), "").trim()

private fun seriesName(c: Competition) = c.name.replace(Regex("\\s*\\b(19|20)\\d{2}\\b"), "").replace(Regex("\\s*Split \\d+$"), "").trim()
private fun tierLabel(t: CompTier) = when (t) { CompTier.WORLDS -> "World championship"; CompTier.INTERNATIONAL -> "International"; CompTier.LEAGUE -> "League"; CompTier.CHALLENGER -> "Challenger"; CompTier.CUSTOM -> "Custom (user-created)" }
/** What sort of competition it is, and where it belongs. */
private fun kindOf(c: Competition): List<String> = if (c.circuit == dev.uem.em.mgmt.OpenCups.CIRCUIT) listOfNotNull("National open cup", GameData.countries[c.defKey.substringAfterLast(':')]?.name)
    else if (dev.uem.em.mgmt.Farewells.isMatch(c)) listOf("One evening") else if (dev.uem.em.mgmt.OwnCups.isCup(c)) listOf("Invitational cup")
    else listOf(if (dev.uem.em.mgmt.Plays.amateur(c)) "Amateur" else tierLabel(c.tier), if (c.region.isNotEmpty()) GameData.regionName(c.region) else "international")
private fun stageType(t: StageType) = when (t) { StageType.RR -> "round robin"; StageType.DRR -> "double round robin"; StageType.GROUPS -> "groups"; StageType.SWISS -> "Swiss"; StageType.SINGLE_ELIM -> "single elimination"; StageType.DOUBLE_ELIM -> "double elimination" }
private fun stageType(s: Stage) = if (s.variant == "gauntlet") "gauntlet" else stageType(s.type)
/** How long a stage's matches are: "Bo3", or "Bo1–5" when the rounds of a knockout differ (a cup's first round, a longer final). */
internal fun lengths(s: Stage): String {
    val short = s.bracket.minOfOrNull { it.bestOf } ?: s.bestOf
    val long = s.bracket.maxOfOrNull { it.bestOf } ?: s.bestOf
    return if (short == long) "Bo$short" else "Bo$short–$long"
}
/** [from]: the day it starts. (The teams of a competition are known a few days before its first match, those of a cup from the draw on.) */
private fun statusLabel(w: World, s: Int, from: Int) = when { s == 0 -> "upcoming"; s == 1 && w.day < from -> "starts ${Dates.short(from)}"; s == 1 -> "in progress"; else -> "finished" }

/** The heading of a part of the season list, in line with the cards under it. */
@Composable
private fun SectionLabel(text: String) = Text(text, color = Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp))

@Composable
fun CompsScreen(vm: GameVm, w: World) {
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(w.teams.firstOrNull { w.isMine(it.id) }?.titleId) }
    var mode by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var season by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.season) }
    // Pro: the professional leagues and events; Amateur: the national amateur leagues, their finals and the development circuits.
    var level by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val seasons = remember(w, vm.version) { w.comps.mapTo(HashSet()) { it.season }.sortedDescending() }
    // Read by the page, not by a card in its list: scrolling back up must find the rows where they were.
    var cont by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    // Amateur: the nations' leagues, or the cups and university leagues (up to 243 leagues stood above them).
    var cups by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val amateur = title?.takeIf { mode == 0 && level == 1 }?.let { t -> steadyReport(vm, w, "amboard|$t|$season") { AmateurView.board(w, t, season) } }
    Workbench("Competition calendar", preview = {
        Tabs(TITLE_TABS, titleIdx(title)) { title = if (it == 0) null else Catalogue.IDS[it - 1] }
        Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Tabs(listOf("Season", "All competitions"), mode, Modifier.weight(1f)) { mode = it }
            Text("+ Create", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vm.go(Screen.CompEditor) }.padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }) {
        if (mode == 0) {
            Row(Modifier.padding(horizontal = 12.dp)) {
                Select("Season", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it] }
                Select("Level", listOf("Pro", "Amateur"), level) { level = it }
            }
            // Leagues first (one entry each, all its splits; top divisions before lower ones, strongest first), then the other events by date.
            val (leagues, others) = remember(w, vm.version, title, season, level) {
                val all = w.comps.filter { it.season == season && (title == null || it.titleId == title) && atLevel(it, level) && !it.neverPlayed }
                all.filter { it.leagueId >= 0 && it.split > 0 }.groupBy { "L${it.leagueId}-${it.tier}" }.values.map { g -> g.sortedBy { it.split } }
                    .sortedWith(compareBy<List<Competition>> { it.first().tier.ordinal }.thenBy { it.first().titleId }
                        .thenByDescending { g -> w.leagues.getOrNull(g.first().leagueId)?.let { dev.uem.em.comp.Season.leagueStrength(it) } ?: 0.0 }) to
                    all.filter { !(it.leagueId >= 0 && it.split > 0) }.sortedWith(compareBy<Competition> { it.startDay }.thenBy { it.tier.ordinal })
            }
            LazyColumn(Modifier.fillMaxSize()) {
                // Each top league's international places this season (from the two-year league coefficient).
                if (title != null && level == 0) item(key = "places") { PlacesCard(vm, w, title!!, season) }
                // The countries' open cups: professional and amateur clubs together, so on both levels.
                title?.let { game -> item(key = "open-cups") { OpenCupsRow(vm, w, game, season) } }
                // Amateur: every nation's amateur league in the game, the continental finals and the world final.
                val game = title
                if (level == 1 && game == null) item(key = "amateur") { Card { Note("Pick a game above for its national amateur leagues; the development circuits of every game are listed below.") } }
                if (level == 1 && game != null) {
                    item(key = "am-parts") { Tabs(listOf("National leagues", "Cups & universities"), cups) { cups = it } }
                    if (cups == 0) { amateurBoard(vm, w, game, season, amateur, cont) { cont = it }; return@LazyColumn }
                }
                if (level == 1 && leagues.isEmpty() && others.isEmpty()) item(key = "am-empty") { Card { Note("No cup or university league of this season is on the calendar yet.") } }
                if (leagues.isNotEmpty()) item(key = "lh") { SectionLabel("Leagues") }
                items(leagues, key = { "L" + it.first().id }) { g -> LeagueRow(vm, w, g) }
                if (others.isNotEmpty()) item(key = "oh") { SectionLabel("Events") }
                items(others, key = { it.id }) { c -> CompRow(vm, w, c) }
            }
        } else {
            Row(Modifier.padding(horizontal = 12.dp)) { Select("Level", listOf("Pro", "Amateur"), level) { level = it } }
            val series = remember(w, vm.version, title, level) {
                w.comps.filter { (title == null || it.titleId == title) && atLevel(it, level) && !it.neverPlayed }.groupBy { seriesKey(it) }.values
                    .sortedWith(compareByDescending<List<Competition>> { it.first().tier.ordinal }.thenBy { it.first().titleId }.thenBy { seriesName(it.first()) })
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(series, key = { seriesKey(it.first()) }) { eds ->
                    val latest = eds.maxByOrNull { it.season * 1000 + it.startDay }!!
                    val over = eds.filter { it.placements.isNotEmpty() && dev.uem.em.mgmt.Spoilers.settled(w, it) }
                    val last = over.maxByOrNull { it.season * 1000 + it.startDay }
                    val most = over.groupingBy { it.placements[0] }.eachCount().maxByOrNull { it.value }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Comp(latest.id)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CompPic(w, latest, 32.dp)
                        HGap(10)
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { TitleTag(latest.titleId); Text(seriesName(latest), color = if (latest.tier == CompTier.WORLDS) Ui.gold else Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                            Muted("${kindOf(latest).distinctBy { it.lowercase() }.joinToString(" · ")} · ${eds.size} edition${if (eds.size > 1) "s" else ""} · now ${latest.season}: ${statusLabel(w, latest.status, latest.startDay)}", 11)
                            if (most != null) Muted("Most titles: ${w.teams[most.key].short} (${most.value})", 11, listOf(most.key))
                        }
                        // The holder opens the edition they won, like the split champions of the season list.
                        if (last != null) Column(Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Comp(last.id)) }.padding(4.dp), horizontalAlignment = Alignment.End) {
                            Muted("Holder", 10)
                            Text(w.teams[last.placements[0]].short, color = Ui.gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Professional events, or the amateur and university ones; a national open cup is both. */
private fun atLevel(c: Competition, level: Int) = c.circuit == dev.uem.em.mgmt.OpenCups.CIRCUIT || c.circuit.isBlank() == (level == 0)

/**
 * A game's top leagues with their places at the season's internationals and their coefficient (the owner, 22 Dec 2026:
 * "show how many seeds each region/league/country get for each international competition"). Tap: Region standings.
 */
@Composable
private fun PlacesCard(vm: GameVm, w: World, title: String, season: Int) {
    val rows = remember(title, season, vm.version) { dev.uem.em.comp.RegionReport.places(w, title, season) }
    if (rows.isEmpty()) return
    // Each league's name opens its season page.
    val links = remember(title, season, vm.version) { rows.associate { p -> p.league to (w.comps.firstOrNull { it.leagueId == p.league && it.season == season && it.split > 0 }?.id ?: -1) } }
    // (The last one only in the seasons that have it: the championship of the leagues without a place at the world championship.)
    val shown = dev.uem.em.comp.RegionReport.EVENTS.take(rows.first().places.size)
    val labels = shown.map { dev.uem.em.comp.Formats.eventName(title, it) }
    val events = remember(title, season, vm.version) { shown.map { key -> w.comps.firstOrNull { it.season == season && it.defKey == "$title:$key" }?.id } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("International places $season", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("Coefficients ›", color = Ui.accent, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Regions) }.padding(4.dp))
        }
        Table(listOf(Col("League", 84.dp, false), Col("Coef.", 48.dp)) + labels.mapIndexed { i, l -> Col(l, if (labels.size > 3) 58.dp else 66.dp, to = events[i]?.let { Screen.Comp(it) }) }, rows.size) { r, col ->
            val p = rows[r]
            when (col) {
                0 -> links[p.league]?.takeIf { it >= 0 }?.let { CompLink(w, it, label = w.leagues[p.league].short, color = Ui.accent, weight = FontWeight.SemiBold) }
                    ?: Text(w.leagues[p.league].short, color = Ui.text, fontSize = 13.sp)
                1 -> Num("%.1f".format(p.coef), color = Ui.muted)
                else -> Num(p.places.getOrElse(col - 2) { 0 }.let { if (it > 0) "$it" else "–" }, bold = true)
            }
        }
        // Only where the season's rules give the winner's region a place more (not at the Counter-Strike Majors).
        val extra = remember(title, season, vm.version) { w.comps.any { c -> c.season == season && c.titleId == title && c.entrants.any { it.startsWith("winregion:") || it.startsWith("msiregion:") || it.startsWith("msiseed:") } } }
        Muted("Shared out before each season on the leagues' two-year coefficient" +
            (if (extra) "; the ${labels[2]} places include the extra ones won at ${labels[0]} and ${labels[1]}." else ".") +
            (if (labels.size > 3) " The leagues without a place at ${labels[2]} play the ${labels[3]}, whose results count for their coefficient." else ""), 10)
    }
}

/** A league's season name: the league and the year (its splits are chosen on its page). */
internal fun leagueYearName(c: Competition) = "${seriesName(c)} ${c.season}"

/**
 * One league in the season list: its name and year (tap: Split 1), and each split's champion left to right
 * (Split 1, Split 2, Split 3; tap one: that split).
 */
@Composable
private fun LeagueRow(vm: GameVm, w: World, splits: List<Competition>) {
    val c = splits.first()
    val live = splits.firstOrNull { it.status == 1 }
    val mine = splits.flatMap { it.teamIds }.firstOrNull { w.isMine(it) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clickable { vm.go(Screen.Comp(c.id)) }, verticalAlignment = Alignment.CenterVertically) {
            CompPic(w, c, 34.dp)
            HGap(10)
            Column {
                FitText(leagueYearName(c), Ui.text, 14.sp, min = 10.sp, weight = FontWeight.SemiBold, lines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TitleTag(c.titleId)
                    Muted("${splits.size} split${if (splits.size > 1) "s" else ""} · ${live?.let { "Split ${it.split}: ${it.stages.getOrNull(it.current)?.name ?: "live"}" } ?: if (splits.all { it.done }) "finished" else "from ${Dates.short(splits.filter { !it.done }.minOf { it.startDay })}"}", 11)
                }
                val prize = splits.sumOf { it.prizePool }
                if (prize > 0) Muted("Prize money ${formatMoney(prize)}", 11)
                if (mine != null) Text(w.teams[mine].short + ": " + splits.joinToString(" · ") { s -> "S${s.split} " + (s.placements.indexOf(mine).takeIf { it >= 0 && s.done }?.let { ordinal(it + 1) } ?: if (s.done) "—" else if (s.status == 1) "live" else "–") }, color = Ui.accent, fontSize = 11.sp)
            }
        }
        // Split champions, Split 1 on the left: a tap opens that split (the owner, 23 Dec 2026: "go directly to the split").
        for (s in splits) Column(Modifier.width(52.dp).clip(RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Comp(s.id)) }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val champ = s.placements.firstOrNull()?.takeIf { dev.uem.em.mgmt.Spoilers.settled(w, s) }
            Text("S${s.split}", color = Ui.muted, fontSize = 10.sp)
            if (champ != null) {
                TeamPic(w.teams[champ], 22.dp)
                Text(w.teams[champ].short, color = Ui.gold, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else if (s.done) CoveredMark(12) else Text(if (s.status == 1) "live" else Dates.short(s.startDay), color = Ui.muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun CompRow(vm: GameVm, w: World, c: Competition) {
    val mine = c.teamIds.firstOrNull { w.isMine(it) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Comp(c.id)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CompPic(w, c, 34.dp)
        HGap(10)
        Column(Modifier.weight(1f)) {
            Text(c.name, color = if (c.tier == CompTier.WORLDS) Ui.gold else Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitleTag(c.titleId)
                Muted("${Dates.short(c.startDay)} · ${c.teamIds.size.takeIf { it > 0 }?.let { "$it teams · " } ?: ""}${when (c.status) { 0 -> "upcoming"; 1 -> c.stages.getOrNull(c.current)?.name ?: "live"; else -> "finished" }}", 11)
            }
            if (c.prizePool > 0) Muted("Prize pool ${formatMoney(c.prizePool)}${dev.uem.em.comp.Fearless.played(Catalogue.get(c.titleId), c).takeIf { it != "none" }?.let { " · " + dev.uem.em.comp.Fearless.LABEL[it] } ?: ""}", 11)
            if (mine != null) LinkedText("${w.teams[mine].short}: ${c.placements.indexOf(mine).takeIf { it >= 0 }?.let { ordinal(it + 1) } ?: if (c.done) "—" else "competing"}", color = Ui.accent, size = 11.sp, clubs = listOf(mine))
        }
        if (c.placements.isNotEmpty() && dev.uem.em.mgmt.Spoilers.settled(w, c)) Column(horizontalAlignment = Alignment.End) {
            Muted("Champion", 10)
            TeamPic(w.teams[c.placements[0]], 24.dp)
            Text(w.teams[c.placements[0]].short, color = Ui.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

private val COMP_TABS = listOf("Standings", "Matches", "Player stats", "Placements & prizes", "Teams", "History", "Rule changes")

/** A competition's page. [head]: the years of an amateur league (with its divisions), of the continental finals or of a national cup (see [BookHead]); [w] can be the small world of a rebuilt season. */
@OptIn(ExperimentalLayoutApi::class)
/** Parts of an event's page that give no result away: its matches show a covered series as covered. */
private val SAFE_TABS = setOf("Matches", "Rule changes", "History")
private fun book0(w: World) = w.book != null

@Composable
internal fun CompScreen(vm: GameVm, w: World, id: Int, head: BookHead? = null) {
    val c = w.comps[id]
    val t = Catalogue.get(c.titleId)
    // A league page has a Circuit points tab; switching the year or split keeps the tab open.
    val tabs = if (head != null) COMP_TABS - "Rule changes" + "Awards" + listOfNotNull(head.last.takeIf { head.scene != null })
        else if (c.leagueId >= 0 && c.split > 0) COMP_TABS + "Circuit points" + "Awards" else COMP_TABS + "Awards"
    var tab by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf((UiDefaults.keepTab.takeIf { it >= 0 }?.also { UiDefaults.keepTab = -1 } ?: UiDefaults.tab).coerceAtMost(tabs.size - 1)) }
    // Stages shown: an event's play-in (its own competition) first, as a separate Play-Ins stage, then the event's stages.
    val playIn = remember(w, id, vm.version) { w.comps.firstOrNull { it.season == c.season && c.defKey.isNotEmpty() && it.defKey == c.defKey + ":playin" } }
    val mainOf = if (c.defKey.endsWith(":playin")) w.comps.firstOrNull { it.season == c.season && it.defKey == c.defKey.removeSuffix(":playin") } else null
    val refs: List<Pair<Competition, Int>> = (playIn?.stages?.indices?.map { playIn to it } ?: emptyList()) + c.stages.indices.map { c to it }
    // The stage chosen stays when you come back to the page (Back).
    var si by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf(
        if (playIn != null && c.status == 0) playIn.current.coerceIn(0, maxOf(0, playIn.stages.size - 1))
        else (playIn?.stages?.size ?: 0) + c.current.coerceIn(0, maxOf(0, c.stages.size - 1))) }
    val piLabel = dev.uem.em.comp.Formats.playInLabel(c.titleId)
    val editions = remember(w, id, vm.version) { val series = seriesKey(c); w.comps.filter { seriesKey(it) == series && (it.id == c.id || !it.neverPlayed) }.sortedByDescending { it.season * 1000 + it.startDay } }
    val shown = tabs.getOrElse(tab) { tabs[0] }
    // Results of this event you asked not to be told yet: everything that would give them away waits (see mgmt.Spoilers).
    val covered = if (book0(w)) emptyList() else dev.uem.em.mgmt.Spoilers.inComp(w, c.id) + (playIn?.let { dev.uem.em.mgmt.Spoilers.inComp(w, it.id) } ?: emptyList())
    var anyway by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf(false) }
    val quiet = covered.isNotEmpty() && !anyway
    val past = if (shown == "History") rememberPast(vm, w, c) else null
    val board = if (shown == "Player stats") rememberCompBoard(vm, w, c) else null
    // An amateur season (your own club's is a real competition, and has the way to the others above it).
    val book = w.book
    val seasons = if (head == null && book == null) remember(w, id, vm.version) { seasonsOf(w, c) } else null
    DetailPage(summary = {
        item {
            Passport("Competition", Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), portrait = {
                CompPic(w, c, if(arena) 76.dp else 52.dp)
            }) {
                // A league: its name and year (the split is chosen below).
                if(arena) CompLink(w,c.id,label=if(c.leagueId>=0 && c.split>0) leagueYearName(c) else c.name,size=22.sp,weight=FontWeight.Black,maxLines=4) else Text(if (c.leagueId >= 0 && c.split > 0) leagueYearName(c) else c.name, color = if (c.tier == CompTier.WORLDS) Ui.gold else Ui.text, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                FlowRow { TitleTag(t.id); Text((kindOf(c) + statusLabel(w, c.status, c.startDay)).distinctBy { it.lowercase() }.joinToString(" · "), color = Ui.muted, fontSize = 12.sp) }
                // The last series' day: an event that is over but was never played (circuits planned for a league that had merged) says so.
                // (The later rounds of a national cup are not drawn yet, but its last day is known.)
                val end = if (!c.done && c.circuit == dev.uem.em.mgmt.OpenCups.CIRCUIT) dev.uem.em.mgmt.OpenCups.finalDay(dev.uem.em.mgmt.OpenCups.yearOf(w, c) ?: c.season)
                    else c.stages.lastOrNull()?.fixtureIds?.lastOrNull()?.let { w.fixtures.getOrNull(it)?.day } ?: c.endDay.takeIf { it > 0 }
                Muted(if (c.neverPlayed) "Not played: no team entered or the event was called off" else "${Dates.format(c.startDay)} – ${end?.let { Dates.format(it) } ?: "to be set"}", 11)
                // Match rules of this competition (coach comms, timeouts, import limit).
                val rules = buildList {
                    if (t.isMoba) add("coach comms " + when (c.coachComms) { 1 -> "allowed"; 0 -> "not allowed"; else -> if (t.id in w.coachCommsTitles) "allowed (game rule)" else "not allowed (game rule)" })
                    else add("${count(c.timeouts.takeIf { it >= 0 } ?: dev.uem.em.sim.TacticalEngine.defaultTimeouts(t.id), "tactical timeout")} per map")
                    c.leagueId.takeIf { it >= 0 }?.let { lid -> w.teams.firstOrNull { it.leagueId == lid }?.let { add(dev.uem.em.mgmt.Imports.ruleText(w, it)) } }
                }
                Muted("Rules: " + rules.joinToString(" · "), 11)
                // Host city and prestige (each edition keeps the prestige it started with; the family's evolves).
                val prev = w.comps.filter { it.defKey == c.defKey && c.defKey.isNotEmpty() && it.season < c.season }.maxByOrNull { it.season }
                Muted(listOfNotNull(c.host.takeIf { it.isNotEmpty() }?.let { "Host: $it" }, "Prestige ${c.prestige}" + (prev?.let { p0 -> if (p0.prestige != c.prestige) " (${if (c.prestige > p0.prestige) "▲" else "▼"} from ${p0.prestige} in ${p0.season})" else "" } ?: "")).joinToString(" · "), 11)
                if (c.attendance>0) {
                    KV("Opening attendance","%,d".format(c.attendance))
                    if (c.customId < 0) Note("Home support lifts morale. Visiting squads gain one fatigue point within their continent, three from abroad.")
                }
                if (c.customId >= 0) OwnCupLink(vm, w, c)
                if (w.role == "commissioner" && !c.done) Row {
                    if (t.isMoba) { Pill("Comms: rule") { c.coachComms = -1; vm.edit() }; Pill("allow") { c.coachComms = 1; vm.edit() }; Pill("ban") { c.coachComms = 0; vm.edit() } }
                    else for (k in listOf(1, 2, 3, 4)) Pill(count(k, "timeout")) { c.timeouts = k; vm.edit() }
                }
            }
            if (head != null) BookSelects(head) { UiDefaults.keepTab = tab }
            else if (seasons != null) Row(Modifier.padding(horizontal = 12.dp)) { Pill(if (seasons is Screen.Amateur) "All seasons and divisions ›" else if (seasons is Screen.OpenCup) "All years ›" else "All years and continents ›") { UiDefaults.keepTab = tab; vm.go(seasons) } }
            else if (c.leagueId >= 0 && c.split > 0) {
                // A league: one page, the year and the split chosen here (the page switches in place; Back still goes back).
                val years = editions.map { it.season }.distinct().sortedDescending()
                val splits = editions.filter { it.season == c.season }.sortedBy { it.split }
                Row(Modifier.padding(horizontal = 12.dp)) {
                    if (years.size > 1) Select("Year", years.map { "$it" }, years.indexOf(c.season)) { i ->
                        val y = years[i]
                        (editions.firstOrNull { it.season == y && it.split == c.split } ?: editions.filter { it.season == y }.maxByOrNull { it.split })?.let { UiDefaults.keepTab = tab; vm.replace(Screen.Comp(it.id)) }
                    }
                    if (splits.size > 1) Select("Split", splits.map { "Split ${it.split}" }, splits.indexOf(c)) { UiDefaults.keepTab = tab; vm.replace(Screen.Comp(splits[it].id)) }
                }
            } else if (editions.size > 1) Row(Modifier.padding(horizontal = 12.dp)) {
                Select("Edition", editions.map { "${it.season}${if (it.split > 0) " S${it.split}" else ""}" }, editions.indexOf(c)) { vm.replace(Screen.Comp(editions[it].id)) }
            }
        }
    }) {
        if (quiet) { item(key = "covered") { CoveredEvent(vm, w, c, covered) { anyway = true } } }
        if (book != null) bookNote(book)?.let { note -> item { Card { Note(note, 11) } } }
        if (c.defKey.endsWith(":rivalry")) item {
            // Region pride: series won by each league in this edition, and over every edition.
            val leagues = c.entrants.firstOrNull()?.split(':')?.let { listOfNotNull(it.getOrNull(1)?.toIntOrNull(), it.getOrNull(2)?.toIntOrNull()) }.orEmpty().mapNotNull { w.leagues.getOrNull(it) }
            val now = dev.uem.em.comp.Rivalry.score(w, c)
            val all = HashMap<Int, Int>().also { m -> for (e in w.comps.filter { it.defKey == c.defKey && it.done }) dev.uem.em.comp.Rivalry.score(w, e).forEach { (k, v) -> m.merge(k, v, Int::plus) } }
            val champs = w.comps.filter { it.defKey == c.defKey && it.done && it.placements.isNotEmpty() }.groupingBy { w.teams[it.placements[0]].leagueId }.eachCount()
            if (leagues.size == 2) Card("Rivalry") {
                Note("Series won by each league. Pride and prestige only: rivalry cups never count for seeds or circuit points.", 10)
                KV("This edition", "${leagues[0].short} ${now[leagues[0].id] ?: 0} – ${now[leagues[1].id] ?: 0} ${leagues[1].short}")
                KV("All editions", "${leagues[0].short} ${all[leagues[0].id] ?: 0} – ${all[leagues[1].id] ?: 0} ${leagues[1].short}")
                KV("Titles", "${leagues[0].short} ${champs[leagues[0].id] ?: 0} – ${champs[leagues[1].id] ?: 0} ${leagues[1].short}")
            }
        }
        if (!quiet && c.done && !c.defKey.endsWith(":playin") && !c.name.endsWith("(cancelled)") && (c.placements.firstOrNull() ?: -1) in w.teams.indices)
            item { ChampionshipMemoryCard(vm,w,c) }
        // The champions' skins and the MVP skins of this world championship.
        if (!quiet && c.done && (c.skinLine != null || c.mvpSkins.isNotEmpty())) item { ChampionshipCard(vm, w, comp = c.id) }
        if (c.name.startsWith(dev.uem.em.comp.Season.EWC)) item {
            // Club Championship: every game's Esports World Cup counts for the organisation.
            val table = remember(c.season, vm.version) { dev.uem.em.comp.Season.ewcClubStandings(w, c.season) }
            val events = w.comps.filter { it.season == c.season && it.name.startsWith(dev.uem.em.comp.Season.EWC) }
            Card("Club Championship ${c.season}", right = { Muted("${events.count { it.done }} of ${events.size} events done", 11) }) {
                Note("Points by placing in each game's event (1000 · 600 · 350 · 150); the best clubs share the Club Championship prize when the last event ends.", 11)
                if (table.isEmpty()) Note("No event finished yet.", 11)
                table.take(12).forEachIndexed { i, (org, pts, n) ->
                    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Org(org)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = if (i == 0) Ui.gold else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(24.dp))
                        Text(w.orgs[org].name, color = Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Muted("$n event${if (n == 1) "" else "s"}  ", 11)
                        Text("$pts", color = Ui.gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Gap(4)
                androidx.compose.foundation.layout.FlowRow { for (e in events) Pill("${dev.uem.em.titles.Catalogue.get(e.titleId).short}${if (e.done) " ✓" else ""}") { vm.go(Screen.Comp(e.id)) } }
            }
        }
        if (c.name.startsWith(dev.uem.em.comp.Season.ENC)) item {
            // Road to the Nations Cup: the six continental qualifiers of this game and season.
            val quals = w.comps.filter { it.season == c.season && it.titleId == c.titleId && dev.uem.em.comp.Season.isEncQualifier(it) }
            val cup = w.comps.firstOrNull { it.season == c.season && it.titleId == c.titleId && it.name.startsWith(dev.uem.em.comp.Season.ENC) && !dev.uem.em.comp.Season.isEncQualifier(it) }
            if (quals.isNotEmpty()) Card("Road to the Nations Cup", right = { Muted("${quals.count { it.done }} of ${quals.size} qualifiers done", 11) }) {
                Note("Every country and territory plays its continent's qualifier after First Stand (best-of-one groups midweek, then a best-of-three bracket). The two finalists of each continent go to the Nations Cup: 12 nations, two groups of six, the top four of each group to the quarterfinals.", 11)
                for (q in quals) {
                    val continent = q.entrants.firstOrNull { it.startsWith("continent:") }?.split(':')?.drop(2)?.joinToString(":") ?: q.short
                    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(q.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(continent, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Muted(when { q.done -> "${q.teamIds.size} nations · done"; q.status == 1 -> "${q.teamIds.size} nations · in progress"; else -> "${dev.uem.em.mgmt.Extras.nationsOf(continent).size} nations · from ${Dates.format(q.startDay)}" }, 10)
                        }
                        if (q.done) Column(horizontalAlignment = Alignment.End) {
                            q.placements.take(2).forEach { tid -> TeamChip(w, tid, vm, 16.dp) }
                        }
                    }
                }
                if (cup != null && cup.id != c.id) { Gap(4); Pill("Nations Cup ${c.season}") { vm.go(Screen.Comp(cup.id)) } }
            }
        }
        item {
            val champ = c.placements.firstOrNull()?.takeIf { c.done && !quiet }
            // An MVP for each stage once it is over (Regular Season MVP, Playoffs MVP, Swiss Stage MVP…), then the competition's.
            val stageMvps = if (c.stages.size >= 2 && !quiet) c.stages.indices.mapNotNull { si -> dev.uem.em.comp.Progress.stageMvp(w, c, si).takeIf { it >= 0 }?.let { si to it } } else emptyList()
            // The gold names open the team or player (and the team under an MVP opens that team).
            fun mvpTile(label: String, pid: Int, tid: Int) = Tile(label, w.players[pid].handle, w.teams.getOrNull(tid)?.short, Ui.gold, Screen.Player(pid), w.teams.getOrNull(tid)?.let { Screen.Team(it.id) })
            val stageTiles = stageMvps.map { (si, pid) -> mvpTile("${c.stages[si].name} MVP", pid, c.stageStat(si, pid)?.teamId ?: -1) }
            Tiles(listOfNotNull(
                Tile("Prize pool", formatMoney(c.prizePool)),
                if (c.teamIds.isNotEmpty()) Tile("Teams", "${c.teamIds.size}", entrantSummary(c))
                else teamsExpected(w, c).let { (n, last) -> Tile("Teams", n?.toString() ?: "—", (if (last) "last edition · " else "") + entrantSummary(c)) },
                Tile("Format", c.stages.joinToString(" / ") { lengths(it) }, dev.uem.em.comp.Fearless.played(Catalogue.get(c.titleId), c).takeIf { it != "none" }?.let { dev.uem.em.comp.Fearless.LABEL[it] } ?: c.stages.joinToString(" → ") { stageType(it) }),
                if (champ != null) Tile("Champion", w.teams[champ].short, "${homeFlag(w, champ)} ${w.teams[champ].name}".trim(), Ui.gold, Screen.Team(champ)) else Tile("Stage", c.stages.getOrNull(c.current)?.name ?: "—", statusLabel(w, c.status, c.startDay)),
                if (c.mvp >= 0 && !quiet) mvpTile(if (c.stages.size >= 2 || playIn != null) "Competition MVP" else "MVP", c.mvp, teamInComp(w, c, c.mvp)) else null,
            ) + listOfNotNull(
                // The play-in's (wildcard's) MVP, from its own games.
                playIn?.takeIf { it.mvp >= 0 }?.let { p -> mvpTile("$piLabel MVP", p.mvp, teamInComp(w, p, p.mvp)) },
            ) + stageTiles + listOfNotNull(
                Tile("Matches", "${c.stages.sumOf { s -> s.fixtureIds.count { w.fixtures[it].done } }} / ${c.stages.sumOf { it.fixtureIds.size }}", "played"),
            ))
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp)) {
                // A play-in competition's page leads to its main event (the play-in is that event's first stage).
                if (mainOf != null) Column(Modifier.padding(end = 6.dp).background(Ui.card2, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Comp(mainOf.id)) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("Main event ›", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(mainOf.short, color = Ui.muted, fontSize = 10.sp)
                }
                refs.forEachIndexed { i, (rc, k) ->
                    val s = rc.stages[k]
                    val pi = rc.id != c.id
                    Column(
                        Modifier.padding(end = 6.dp).background(if (i == si) Ui.accent else Ui.card2, RoundedCornerShape(10.dp)).clickable { si = i }.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(if (pi) (if (piLabel == "Play-In") "Play-Ins" else piLabel) + (if (rc.stages.size > 1) " · ${s.name.removePrefix("$piLabel ").removePrefix(piLabel)}" else "") else s.name, color = if (i == si) Ui.onAccent else Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("${stageType(s)} · ${statusLabel(w, s.status, s.startDay)}", color = if (i == si) Ui.onAccent else Ui.muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item { Tabs(tabs.mapIndexed { i, l -> if (i == 0 && refs.getOrNull(si)?.let { (rc, k) -> rc.stages[k].bracket.isNotEmpty() } == true) "Bracket" else l }, tab) { tab = it } }
        val ref = refs.getOrNull(si)
        val sc = ref?.first ?: c
        val st = ref?.let { (rc, k) -> rc.stages[k] }
        if (ref != null && sc.id != c.id && (tab == 0 || tab == 1)) item {
            Aside("${if (piLabel == "Play-In") "Play-Ins" else piLabel} (${sc.name}): ${sc.stages.size} stage${if (sc.stages.size > 1) "s" else ""}; the top ${c.entrants.firstOrNull { it.startsWith("qual:${sc.id}:") }?.substringAfterLast(':') ?: "?"} join the main event.", 11)
        }
        if (dev.uem.em.mgmt.Pickem.championship(c) && (dev.uem.em.mgmt.Pickem.open(w, c) || dev.uem.em.mgmt.Pickem.entry(w, c) != null)) item { PickemCard(vm, w, c) }
        // The draw of the opening stage: above the groups (or the first round) it led to.
        if ((shown == "Standings" || shown == "Matches") && st != null && st === sc.stages.first() && st.balls.isNotEmpty()) item { DrawCard(vm, w, sc) }
        if ((shown == "Standings" || shown == "Matches") && book == null && st != null && st.status == 1 && st === sc.stages.getOrNull(sc.current)) item { FinalDayCard(vm, w, sc) }
        // (The pools of a Swiss stage are its results.)
        if (quiet && (shown !in SAFE_TABS || shown == "Matches" && st?.type == StageType.SWISS)) { item(key = "waits") { Card { Note("This part waits until you have seen the results above.") } }; item { Gap(16) }; return@DetailPage }
        when (shown) {
            "Standings" -> item { if (st != null) StageCard(vm, w, sc, st) }
            "Matches" -> if (st != null) stageMatches(vm, w, sc, refs.indexOf(ref), st) else item { Card { Note(if (book?.nameless == true) "Only the two finalists are known." else "No matches scheduled yet.") } }
            "Player stats" -> board?.let { compPlayerStats(vm, w, c, it) }
            "Placements & prizes" -> item { Placements(vm, w, c) }
            "History" -> past?.let { compHistory(vm, w, c, it) }
            "Rule changes" -> item { RuleChanges(vm, w, c) }
            // A league split's Circuit points and Awards; every other competition's Awards (its All-Pro team).
            "Circuit points" -> item { CircuitPointsTab(vm, w, c) }
            "Awards" -> item { if (c.leagueId >= 0 && c.split > 0) SplitAwardsTab(vm, w, c) else EventAwardsTab(vm, w, c) }
            head?.last -> head?.scene?.invoke(this)
            else -> { item { Entrants(vm, w, c) }; if (c.leagueId >= 0) item { ExpansionDraftCard(vm, w, c) }; if (c.leagueId >= 0) item { LeagueTiesCard(vm, w, c) }; item { RaceCard(vm, w, c) }; if (c.tier == CompTier.WORLDS && dev.uem.em.comp.Formats.applies(c.titleId)) item { FormatCard(w, c.titleId) } }
        }
        item { Gap(16) }
    }
}

/** One league's circuit points in a year at the end of a split: the events that gave points so far, and the total. */
private class CircuitTable(val teams: List<Int>, val sources: List<Competition>, val pts: Map<Int, DoubleArray>, val total: Map<Int, Double>, val last: Boolean, val running: Boolean, val lastSplit: Int)

private fun circuitTable(w: World, c: Competition): CircuitTable {
    val splits = w.comps.filter { it.season == c.season && it.leagueId == c.leagueId && it.split > 0 }.sortedBy { it.split }
    val lastSplit = splits.maxOfOrNull { it.split } ?: c.split
    val isLast = c.split >= lastSplit
    // The end of the chosen split (the last split: the whole season, the events after it included).
    val cutoff = if (isLast) Int.MAX_VALUE else dev.uem.em.mgmt.Rankings.endDay(w, c)
    val teams = splits.flatMap { it.teamIds }.distinct().ifEmpty { w.leagues.getOrNull(c.leagueId)?.teamIds?.toList().orEmpty() }
    val set = teams.toHashSet()
    val ends = HashMap<Int, Int>()
    val sources = w.comps.filter { e ->
        e.season == c.season && e.titleId == c.titleId && e.done && e.circuitPoints.isNotEmpty() &&
            e.placements.withIndex().any { (i, tid) -> tid in set && (e.circuitPoints.getOrNull(i) ?: 0) > 0 } &&
            (isLast || dev.uem.em.mgmt.Rankings.endDay(w, e).also { ends[e.id] = it } <= cutoff)
    }.sortedBy { ends[it.id] ?: dev.uem.em.mgmt.Rankings.endDay(w, it) }
    val pts = HashMap<Int, DoubleArray>()
    sources.forEachIndexed { k, e ->
        e.placements.forEachIndexed { i, tid -> if (tid in set) pts.getOrPut(tid) { DoubleArray(sources.size) }[k] += (e.circuitPoints.getOrNull(i) ?: 0) * dev.uem.em.comp.Season.splitWeight(e.split) }
    }
    val total = teams.associateWith { pts[it]?.sum() ?: 0.0 }
    return CircuitTable(teams.sortedWith(compareByDescending<Int> { total[it] ?: 0.0 }.thenByDescending { w.teams[it].elo }), sources, pts, total, isLast, !c.done, lastSplit)
}

@Composable
private fun CircuitPointsTab(vm: GameVm, w: World, c: Competition) {
    val d = remember(c.id, vm.step(8)) { circuitTable(w, c) }
    val head = if (d.last) "Circuit points ${c.season}: season total" else "Circuit points ${c.season} at the end of split ${c.split}"
    Card(head) {
        Muted(when {
            d.last && d.running -> "The last split is still being played: points so far this season. When it ends, this is the season's total."
            d.last -> "Every event of the season that gave circuit points (split ${c.split} is the last): the season's total. Later splits and events weigh more."
            d.running -> "Split ${c.split} is still being played: points so far. Choose another split above to compare."
            else -> "Points from every event finished by the end of split ${c.split}. Choose split ${d.lastSplit} for the season's total."
        }, 11)
        Gap(4)
        if (d.sources.isEmpty()) { Note("No circuit points given yet this season.", 11); return@Card }
        val cols = listOf(Col("#", 24.dp), Col("Team", 140.dp, false)) + d.sources.map { Col(it.short.removePrefix("${w.leagues.getOrNull(c.leagueId)?.short ?: ""} ").ifBlank { it.short }, 56.dp) } + Col("Total", 52.dp)
        Table(cols, d.teams.size, onRow = { vm.go(Screen.Team(d.teams[it])) }, highlight = { w.isMine(d.teams[it]) }) { r, col ->
            val tid = d.teams[r]
            when {
                col == 0 -> Num("${r + 1}", Ui.muted)
                col == 1 -> TeamChip(w, tid, vm, 18.dp, from = true)
                col == cols.size - 1 -> Num("%.0f".format(d.total[tid] ?: 0.0), Ui.gold, bold = true)
                else -> { val v = d.pts[tid]?.getOrNull(col - 2) ?: 0.0; Num(if (v > 0) "%.0f".format(v) else "—", if (v > 0) Ui.text else Ui.muted) }
            }
        }
        Gap(4)
        Muted("Columns: " + d.sources.joinToString(" · ") { it.name }, 10)
    }
}

@Composable
private fun StageCard(vm: GameVm, w: World, c: Competition, st: Stage) {
    Card(st.name, right = { Muted("${stageType(st)} · ${lengths(st)} · ${statusLabel(w, st.status, st.startDay)}", 11) }) {
        if (st.status == 0 && st.standings.isEmpty() && st.bracket.all { it.teamA < 0 && it.teamB < 0 }) {
            val field = invitedTeams(w, c)
            if (c.neverPlayed) Muted("Not played.")
            else if (field.isNotEmpty() && st === c.stages.firstOrNull()) {
                Muted("Starts ${Dates.format(st.startDay)} with:")
                for (id in field) Row(Modifier.padding(vertical = 4.dp)) { TeamChip(w, id, vm, 20.dp, from = true) }
            } else Muted("Starts ${Dates.format(st.startDay)}. Entrants: ${entrantSummary(c)}.")
            return@Card
        }
        when (st.type) {
            StageType.SINGLE_ELIM, StageType.DOUBLE_ELIM -> BracketView(vm, w, st)
            StageType.GROUPS -> for (g in st.standings.map { it.group }.distinct().sorted()) {
                Text("Group ${'A' + g}", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                StandingsFull(vm, w, c, st, Stages.sortStandings(w, st.standings.filter { it.group == g }))
            }
            else -> StandingsFull(vm, w, c, st, if (st.type == StageType.SWISS) st.standings.sortedWith(compareByDescending<Standing> { it.w }.thenBy { it.l }.thenByDescending { it.gw - it.gl }) else Stages.sortStandings(w, st.standings))
        }
        if (st.type == StageType.SWISS) Muted("Swiss: ${st.swissWins} wins advance, ${st.swissLosses} losses are eliminated.", 11)
        if (st.advance > 0 && st.type != StageType.SWISS) Muted("Top ${st.advance} ${if (st.type == StageType.GROUPS) "of each group " else ""}advance (highlighted).", 11)
    }
}

@Composable
private fun StandingsFull(vm: GameVm, w: World, c: Competition, st: Stage, rows: List<Standing>) {
    val fx = st.fixtureIds.map { w.fixtures[it] }.filter { it.done }
    fun form(tid: Int) = fx.filter { it.a == tid || it.b == tid }.sortedByDescending { it.day }.take(5).reversed()
    Table(listOf(Col("#", 24.dp), Col("Team", 150.dp, false), Col("W", 28.dp), Col("L", 28.dp), Col(if (Catalogue.get(c.titleId).isMoba) "Games" else "Maps", 50.dp), Col("Diff", 38.dp), Col("Win%", 42.dp), Col("Form", 90.dp, false)), rows.size,
        onRow = { vm.go(Screen.Team(rows[it].teamId)) }, highlight = { w.isMine(rows[it].teamId) }) { r, col ->
        val row = rows[r]
        val adv = st.advance > 0 && r < st.advance
        when (col) {
            0 -> Row(verticalAlignment = Alignment.CenterVertically) { if (adv) Box(Modifier.size(width = 3.dp, height = 14.dp).background(Ui.win)); Num(" ${r + 1}", if (adv) Ui.win else Ui.muted) }
            1 -> TeamChip(w, row.teamId, vm, 18.dp, from = true)
            2 -> Num("${row.w}", bold = true)
            3 -> Num("${row.l}")
            4 -> Num("${row.gw}-${row.gl}", Ui.muted)
            5 -> Num("%+d".format(row.gw - row.gl), if (row.gw >= row.gl) Ui.win else Ui.loss)
            6 -> Num("${dev.uem.em.core.percent(row.w, row.w + row.l)}%")
            else -> Row { for (f in form(row.teamId)) Text(if (f.winner == row.teamId) "W" else "L", color = if (f.winner == row.teamId) Ui.win else Ui.loss, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 3.dp)) }
        }
    }
}

/** The bracket as columns of rounds, scrolling sideways. */
@Composable
private fun BracketView(vm: GameVm, w: World, st: Stage) {
    val rounds = st.bracket.map { it.round }.distinct().sorted()
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for (r in rounds) {
            Column(Modifier.width(170.dp).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val nodes = st.bracket.filter { it.round == r }
                Text(if (st.type == StageType.DOUBLE_ELIM) "Round ${r + 1}" else nodes.first().label.substringBefore(" ").let { nodes.first().label }, color = Ui.muted, fontSize = 10.sp, maxLines = 1)
                for (nd in nodes) {
                    val f = nd.fixtureId.takeIf { it >= 0 }?.let { w.fixtures[it] }
                    Column(
                        Modifier.fillMaxWidth().background(Ui.card2, RoundedCornerShape(8.dp)).then(if (nd.isFinal) Modifier.border(1.dp, Ui.gold, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable(enabled = f != null) { f?.let { vm.go(Screen.Match(it.id)) } }.padding(8.dp),
                    ) {
                        Text(nd.label, color = if (nd.isFinal) Ui.gold else Ui.muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        for ((tid, score) in listOf(nd.teamA to f?.takeIf { it.done }?.scoreA, nd.teamB to f?.takeIf { it.done }?.scoreB)) {
                            Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (tid >= 0) {
                                    TeamPic(w.teams[tid], 16.dp); HGap(4); HomeFlag(w, tid, 12.sp)
                                    TeamLink(w, tid, short = true, color = if (nd.winner == tid) Ui.text else if (nd.winner >= 0) Ui.muted else Ui.text, weight = if (nd.winner == tid) FontWeight.Bold else FontWeight.Normal, size = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                                } else Text(if (tid == -1) "bye" else "TBD", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                if (score != null) Text("$score", color = if (nd.winner == tid) Ui.win else Ui.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        if (f != null && !f.done) Muted("${Dates.short(f.day)} · Bo${f.bestOf}", 9)
                    }
                }
            }
        }
    }
}

/**
 * A stage's matches behind a filter that fits the stage: matchweek (league stage), group and matchday (groups),
 * the teams' records going in (Swiss) or the bracket round (playoffs). Previous / next step through it; the
 * choice is remembered for the stage while the app is open.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.stageMatches(vm: GameVm, w: World, c: Competition, si: Int, st: Stage) {
    val fx = st.fixtureIds.map { w.fixtures[it] }
    if (fx.isEmpty() && st.type != StageType.SWISS) { item { Card { Note("No matches scheduled yet.") } }; return }
    val kind = FixtureFilters.kind(st)
    item(key = "filter-${c.id}-$si") {
        val navKey = "${c.id}:$si"
        val recs = remember(w, c.id, si, fx.size, fx.count { it.done }) { if (kind == "swiss") FixtureFilters.swissRecords(w, st) else emptyMap() }
        val main = remember(w, c.id, si, fx.size, fx.count { it.done }) {
            when (kind) {
                "matchweek" -> FixtureFilters.matchweeks(fx)
                "group" -> FixtureFilters.groups(fx)
                "swiss" -> FixtureFilters.swiss(w, st, fx)
                else -> FixtureFilters.rounds(w, st, fx)
            }
        }
        val allLabel = when (kind) { "matchweek" -> "All matchweeks"; "group" -> "All groups"; "swiss" -> "All Swiss matches"; else -> "All rounds" }
        val options = main + FixtureFilters.Bucket("all", allLabel, fx.sortedBy { it.day })
        var pick by androidx.compose.runtime.saveable.rememberSaveable(navKey) { androidx.compose.runtime.mutableStateOf(options.indexOfFirst { it.key == FixtureFilters.chosen[navKey] }.takeIf { it >= 0 } ?: FixtureFilters.defaultIndex(main)) }
        val sel = pick.coerceIn(0, options.size - 1)
        fun choose(i: Int) { pick = i; FixtureFilters.chosen[navKey] = options[i].key }
        // Groups: a second filter, the matchday within the group.
        var day by androidx.compose.runtime.saveable.rememberSaveable(navKey, sel) { androidx.compose.runtime.mutableStateOf(0) }
        val days = if (kind == "group") listOf(FixtureFilters.Bucket("all", "All matchdays", options[sel].fixtures)) + FixtureFilters.matchdays(options[sel].fixtures) else emptyList()
        val shown = if (kind == "group") days.getOrElse(day) { days.first() } else options[sel]
        Column {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Select("", options.map { it.label }, sel) { choose(it) }
                if (kind == "group" && days.size > 2) Select("", days.map { it.label }, day.coerceIn(0, days.size - 1)) { day = it }
            }
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (sel > 0 && sel < main.size) Pill("‹ ${options[sel - 1].label}") { choose(sel - 1) }
                if (sel < main.size - 1) Pill("${options[sel + 1].label} ›") { choose(sel + 1) }
            }
            Aside(FixtureFilters.summary(shown))
            if (shown.fixtures.isEmpty()) Card { Muted(if (kind == "swiss") "No ${shown.label} yet: they are drawn once the earlier rounds are played." else "No matches here yet.") }
            for ((d, list) in shown.fixtures.groupBy { it.day }) {
                Text(Dates.format(d, true), color = Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp))
                for (f in list) {
                    if (kind == "swiss" && (shown.key == "sx" || shown.key == "all")) Aside("Round ${f.round + 1} · ${FixtureFilters.recordText(recs, f)}", 10)
                    else if (kind == "swiss") Aside("Round ${f.round + 1}", 10)
                    FixtureRow(vm, w, f)
                }
            }
        }
    }
}

@Composable
fun FixtureRow(vm: GameVm, w: World, f: Fixture) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(if (w.isMine(f.a) || w.isMine(f.b)) Ui.card2 else Ui.card, RoundedCornerShape(8.dp))
            .clickable { if (!dev.uem.em.mgmt.Spoilers.tells(w, f)) vm.go(Screen.Match(f.id)) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(66.dp)) { Muted(Dates.short(f.day), 11); Muted(fixtureLabel(w, f).let { it.substringAfter(" · ", it) }.replace(" · ", "\n"), 9); Muted("Bo${f.bestOf}", 9) }
        Column(Modifier.weight(1f)) {
            val covered = dev.uem.em.mgmt.Spoilers.hidden(w, f.id); val told = dev.uem.em.mgmt.Spoilers.tells(w, f)
            for ((tid, sc) in listOf(f.a to f.scoreA, f.b to f.scoreB)) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { if (tid >= 0 && !told) TeamChip(w, tid, vm, 18.dp, bold = !covered && f.winner == tid, from = true) else Muted("TBD") }
                if (covered) CoveredMark() else if (f.done) Num("$sc", if (f.winner == tid) Ui.win else Ui.muted, bold = f.winner == tid)
            }
        }
    }
}

/** The player statistics of a competition: what is chosen, and the players it gives. */
private class CompBoard(val groups: List<Pair<String, List<StatCol>>>, val g: Int, val stages: List<Int>, val range: Int, val teams: List<Int>, val team: Int, val minIdx: Int, val maxGp: Int,
                        val rows: List<Map.Entry<Int, CompStats>>, val table: TableState, val setG: (Int) -> Unit, val setRange: (Int) -> Unit, val setTeam: (Int) -> Unit, val setMin: (Int) -> Unit)

@Composable
private fun rememberCompBoard(vm: GameVm, w: World, c: Competition): CompBoard {
    val gs = groups(Catalogue.get(c.titleId))
    var g by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var team by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
    // Range: every stage combined, or one stage (Regular Season, Playoffs, Swiss Stage, Knockout Stage…).
    val stagesWithStats = remember(w, c.id, vm.version) { c.stages.indices.filter { si -> c.stageStats.keys.any { it / dev.uem.em.model.STAGE_KEY == si } } }
    var range by androidx.compose.runtime.saveable.rememberSaveable(c.id) { androidx.compose.runtime.mutableStateOf(0) }
    val stats: Map<Int, CompStats> = remember(w, c.id, range, vm.version) { stagesWithStats.getOrNull(range - 1)?.let { c.stageRows(it) } ?: c.pstats }
    // (The version too: a running event's numbers grow in the same map.)
    val teams = remember(stats, vm.version) { stats.values.map { it.teamId }.distinct().filter { it >= 0 }.sortedBy { w.teams[it].name } }
    // A team that went out early has few games: rates like KDA are noise there, so a minimum applies (40% of the most games by default).
    var minIdx by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(1) }
    val maxGp = remember(stats, vm.version) { stats.values.maxOfOrNull { it.gp } ?: 0 }
    val minNeeded = listOf(1, (maxGp * 0.4).toInt(), (maxGp * 0.6).toInt())[minIdx.coerceIn(0, 2)].coerceAtLeast(1)
    // Another group of columns gives another list too: the table keeps its order for as long as the list is the same.
    val rows = remember(stats, vm.version, team, minNeeded, g) { stats.entries.filter { it.value.gp >= (if (team >= 0) 1 else minNeeded) && (team < 0 || it.value.teamId == team) }.toList() }
    val table = rememberTableState(3)
    return CompBoard(gs, g.coerceIn(0, gs.size - 1), stagesWithStats, range.coerceIn(0, stagesWithStats.size), teams, team, minIdx, maxGp, rows, table, { g = it }, { range = it }, { team = it }, { minIdx = it })
}

private fun androidx.compose.foundation.lazy.LazyListScope.compPlayerStats(vm: GameVm, w: World, c: Competition, b: CompBoard) {
    val t = Catalogue.get(c.titleId)
    val idx: (String) -> Int = { t.statIndex[it] ?: -1 }
    longTable("stats", "Player stats", b.table, b.rows, listOf<SCol<Map.Entry<Int, CompStats>>>(
        SCol("Player", 140.dp, false) { e -> Column { PlayerChip(w.players[e.key], vm, 18.dp); Muted("${w.teams.getOrNull(e.value.teamId)?.short ?: "—"}${dev.uem.em.mgmt.Champions.rolesIn(w.players[e.key], t.id).firstOrNull()?.let { " · " + t.role(it).short }.orEmpty()}", 10, listOf(e.value.teamId)) } },
    ) + b.groups[b.g].second.map { col -> SCol<Map.Entry<Int, CompStats>>(col.title, 58.dp, key = { e -> col.v(e.value.gp, e.value.w, e.value.r, e.value.m, e.value.v, idx) }) { e -> Num(col.v(e.value.gp, e.value.w, e.value.r, e.value.m, e.value.v, idx)?.let { col.fmt(it) } ?: "—") } },
        key = { it.key }, right = { Muted(count(b.rows.size, "player"), 11) }, onRow = { vm.go(Screen.Player(it.key)) }, highlight = { w.isMine(it.value.teamId) }) {
        Row {
            Select("Stats", b.groups.map { it.first }, b.g) { b.setG(it) }
            Select("Team", listOf("All teams") + b.teams.map { w.teams[it].short }, if (b.team < 0) 0 else (b.teams.indexOf(b.team) + 1).coerceAtLeast(0)) { b.setTeam(if (it == 0) -1 else b.teams[it - 1]) }
        }
        if (b.stages.size >= 2) Select("Range", listOf("Combined") + b.stages.map { c.stages[it].name }, b.range) { b.setRange(it) }
        if (b.team < 0) Select("Min. games", listOf("any", "${(b.maxGp * 0.4).toInt().coerceAtLeast(1)}+ (40%)", "${(b.maxGp * 0.6).toInt().coerceAtLeast(1)}+ (60%)"), b.minIdx) { b.setMin(it) }
        if (b.rows.isEmpty()) Note(w.book?.takeIf { !it.played }?.let { bookWait(it) } ?: "No games played yet.")
    }
}

@Composable
private fun Placements(vm: GameVm, w: World, c: Competition) {
    Card(if (c.done) "Final placements" else "Prize distribution") {
        if (!c.done) {
            Note("Prize money by placing (paid when the competition ends):", 12)
            if (c.tier != dev.uem.em.model.CompTier.CUSTOM && c.prizePool > 0) Muted("The pool moves with the game's popularity, the event's reputation and its local market: " + dev.uem.em.comp.Prizes.explain(w, c), 10)
            Note("Every team is paid; the gaps between places are kept small.", 10)
            val n = c.teamIds.size.takeIf { it > 0 } ?: teamsExpected(w, c).first ?: c.entrants.sumOf { r -> r.split(':').getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..32 } ?: 1 }.coerceIn(2, 32)
            Economy.prizeShares(n).forEachIndexed { i, sh -> KV(ordinal(i + 1), "${formatMoney(c.prizePool * sh)}${c.circuitPoints.getOrNull(i)?.takeIf { it > 0 }?.let { " · $it pts" } ?: ""}") }
            return@Card
        }
        // Where the placings lead: places at the season's other events, named and linked (the order stays the placing order).
        val earned = remember(w, c.id, w.day) { dev.uem.em.comp.Ecosystem.earned(w, c) }
        if (earned.isNotEmpty()) Note("Qualifications earned are noted under each team (some places are decided on circuit points or through regional finals, so they need not follow the placing order).", 10)
        c.placements.forEachIndexed { i, tid ->
            Row(Modifier.fillMaxWidth().background(if (w.isMine(tid)) Ui.card2 else Color.Transparent).clickable { vm.go(Screen.Team(tid)) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (i == 0) "🏆" else ordinal(i + 1), color = if (i < 3) Ui.gold else Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    TeamChip(w, tid, vm, 18.dp, bold = i == 0, from = true)
                    earned[tid]?.forEach { (cid, how) ->
                        Row(Modifier.padding(start = 24.dp, top = 1.dp)) {
                            Muted("↳ ", 10)
                            Column {
                                CompLink(w, cid, dev.uem.em.comp.Ecosystem.shortLabel(w, w.comps[cid]), color = Ui.accent, size = 10.sp, weight = FontWeight.Bold)
                                Muted(how, 10)
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Economy.prizeShares(c.placements.size).getOrNull(i)?.let { Text(formatMoney(c.prizePool * it), color = Ui.text, fontSize = 12.sp) }
                    c.circuitPoints.getOrNull(i)?.takeIf { it > 0 }?.let { Muted("$it circuit pts", 10) }
                }
            }
        }
    }
}

@Composable
private fun Entrants(vm: GameVm, w: World, c: Competition) {
    QualificationCard(vm, w, c)
    Card("Teams (${c.teamIds.size})") {
        if (c.teamIds.isEmpty()) Note("Entrants are decided when the competition starts.")
        // First by league or region, each in the order it qualified (or finished, in a league's own edition): the
        // "Seed" column; tap another column to sort by it.
        val groups = remember(w, c.id, c.teamIds.size, c.entries.size, c.placements.size) { dev.uem.em.comp.Ecosystem.byLeague(w, c) }
        val seedOf = HashMap<Int, Pair<Int, String>>().also { m -> var k = 0; for ((label, _, ids) in groups) ids.forEachIndexed { i, t -> m[t] = k++ to "$label #${i + 1}" } }
        if (groups.size > 1) Muted(groups.joinToString(" · ") { (label, _, ids) -> "$label ${ids.size}" }, 11)
        val rows = c.teamIds.map { w.teams[it] }
        SortTable(rows, listOf(
            SCol("Seed", 76.dp, false, key = { (seedOf[it.id]?.first ?: Int.MAX_VALUE).toDouble() }) { tm -> Muted(seedOf[tm.id]?.second ?: "—", 11) },
            SCol("Team", 150.dp, false) { tm -> TeamChip(w, tm.id, vm, 18.dp, from = true) },
            SCol("Country", 84.dp, false) { tm -> if (tm.nationalOf.isEmpty()) dev.uem.em.mgmt.Amateur.home(w, tm).let { cc -> NationLink(tm.titleId, cc, GameData.countries[cc]?.name ?: cc, color = Ui.muted, size = 11.sp) } else Muted("—", 11) },
            SCol("Region", 70.dp, false) { tm -> Muted(GameData.regionName(tm.region), 11) },
            SCol("Elo", 46.dp, key = { it.elo }) { tm -> Num("${tm.elo.toInt()}") },
            SCol("Str", 44.dp, key = { Lineups.strength(w, it) }) { tm -> Ovr(Lineups.strength(w, tm), 1) },
            SCol("Reg.", 40.dp, key = { (c.registrations[it.id]?.players?.size ?: 0).toDouble() }) { tm -> Num("${c.registrations[tm.id]?.players?.size ?: "—"}", Ui.muted) },
        ), initialSort = 0, initialDesc = false, onRow = { vm.go(Screen.Team(it.id)) }, highlight = { w.isMine(it.id) })
    }
}

/** Editions of the same competition: same league and split, or the same event (name without the year). */
internal fun compFamily(w: World, c: dev.uem.em.model.Competition): List<dev.uem.em.model.Competition> {
    fun key(x: dev.uem.em.model.Competition) = x.name.replace(Regex("\\b(19|20)\\d{2}\\b"), "").replace(Regex("\\s+"), " ").trim().lowercase()
    return w.comps.filter { o -> o.titleId == c.titleId && o.tier == c.tier && o.done && o.placements.isNotEmpty() &&
        (if (c.leagueId >= 0) o.leagueId == c.leagueId else o.leagueId < 0 && key(o) == key(c)) }.sortedWith(compareByDescending<dev.uem.em.model.Competition> { it.season }.thenByDescending { it.split })
}

/** The MVP of a competition's final (the final series' MVP), or -1. */
/** How a competition's teams got in, in a few words ("league teams, best of the rest"), each way once. */
/** How many teams an event will have whose field is not drawn yet, or else how many its last edition had (true). */
internal fun teamsExpected(w: World, c: dev.uem.em.model.Competition): Pair<Int?, Boolean> {
    val rule = c.entrants.singleOrNull().orEmpty()
    if (rule.startsWith("amworld:")) return dev.uem.em.mgmt.Amateur.CONTINENTS.size * 2 to false
    if (rule.startsWith("league:")) w.leagues.getOrNull(rule.split(':')[1].toIntOrNull() ?: -1)?.let { l -> return l.teamIds.count { w.teams[it].active } to false }
    invitedTeams(w, c).let { if (it.isNotEmpty()) return it.size to false }
    val last = if (c.defKey.isEmpty()) null else w.comps.filter { it.defKey == c.defKey && it.season < c.season && it.teamIds.isNotEmpty() }.maxByOrNull { it.season }
    return last?.teamIds?.size to (last != null)
}

/** The teams of an event to which every team was invited by name, or none. */
internal fun invitedTeams(w: World, c: dev.uem.em.model.Competition): List<Int> =
    if (c.entrants.isEmpty() || c.entrants.any { !it.startsWith("ids:") }) emptyList()
    else c.entrants.flatMap { r -> r.removePrefix("ids:").split(',').mapNotNull { it.toIntOrNull() } }.filter { it in w.teams.indices }.distinct()

internal fun entrantSummary(c: dev.uem.em.model.Competition): String = c.entrants.map { if (it.startsWith("kind:")) "kind:" + it.substringAfterLast(':') else it.substringBefore(':') }.distinct().joinToString {
    when (it) {
        "kind:collegiate" -> "the region's universities"; "kind:gc" -> "the region's Game Changers teams"
        "league" -> "league teams"; "top", "pseed" -> "qualified from leagues"; "circuit" -> "circuit points"; "invite" -> "invited"
        "rest" -> "best of the rest"; "allstar" -> "all-star squads"; "rivalstar" -> "leagues' select squads"; "rivalcont" -> "continents' select squads"; "qual", "lcq" -> "qualifiers"; "msiwin" -> "mid-season champion"
        "msiseed", "msiregion" -> "best regions' extra seeds"; "winregion" -> "winners' regions' extra seeds"; "rival" -> "rival leagues' best"; "bottom", "bottomnth" -> "league's last places"; "promo", "promonth" -> "lower leagues' best"
        "nation", "nations", "continent", "fill" -> "national teams"; "elo" -> "invited on strength"; "open" -> "open qualifiers"; "points" -> "championship points"
        "amateur", "amateurpts" -> "amateur clubs"; "country" -> "community clubs of countries without a league"; "amworld" -> "continental amateur finals"; "amleague" -> "the division's clubs"; "amfinals" -> "national amateur champions"; "opencup" -> "the country's professional and amateur clubs"; "ids" -> "invited"; else -> it
    }
}

/** The team a player played for in a competition (not the current one): from the edition's player stats. */
internal fun teamInComp(w: World, c: dev.uem.em.model.Competition, pid: Int): Int =
    c.pstats[pid]?.teamId ?: w.players.getOrNull(pid)?.teamId ?: -1

internal fun finalsMvp(w: World, c: dev.uem.em.model.Competition): Int =
    c.stages.flatMap { it.bracket }.lastOrNull { it.isFinal && it.fixtureId >= 0 }?.let { w.fixtures.getOrNull(it.fixtureId)?.mvp } ?: -1

