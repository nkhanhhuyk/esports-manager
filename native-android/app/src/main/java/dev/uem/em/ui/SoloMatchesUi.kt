package dev.uem.em.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.SoloMatches
import dev.uem.em.mgmt.SoloQueue
import dev.uem.em.model.Line
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlinx.coroutines.launch

/**
 * A player's ranked games in a pop-up over the ladder (the owner, 30 Dec 2026): the last ten matches, the heroes they played most, their positions; a
 * match opens its whole box score, the name of another known player in it goes on to their games. Back leads the same way back.
 */
@Composable
internal fun SoloMatchesSheet(vm: GameVm, w: World, first: Int, close: () -> Unit) {
    // What was opened, the latest last: "player" or "player@match".
    var path by rememberSaveable(first) { mutableStateOf(arrayListOf("$first")) }
    val here = path.last(); val pid = here.substringBefore('@').toInt(); val key = here.substringAfter('@', "")
    fun open(next: String) { if (next != here) path = ArrayList(path + next) }
    fun back() { path = ArrayList(path.dropLast(1)) }
    val lists = remember(first) { HashMap<Int, LazyListState>() }
    val kept = remember(first, vm.version) { HashMap<Int, List<Pair<SoloMatches.Match, SoloMatches.Box>>>() }
    val p = w.players[pid]
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(enabled = path.size > 1) { back() }
        val tall = LocalConfiguration.current.screenHeightDp
        Column(Modifier.fillMaxWidth(0.96f).widthIn(max = 900.dp).heightIn(max = (tall * 0.9f).dp).clip(RoundedCornerShape(16.dp)).background(Ui.bg).border(1.dp, Ui.line, RoundedCornerShape(16.dp)).testTag("solo-matches")) {
            Row(Modifier.fillMaxWidth().background(Ui.card).padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerPic(p, 40.dp); HGap(10)
                Column(Modifier.weight(1f).clickable { close(); vm.go(Screen.Player(pid)) }) {
                    FitText(p.handle, Ui.text, 17.sp, weight = FontWeight.Bold)
                    val place = remember(pid, vm.version) { SoloQueue.ladder(w, p.titleId, SoloQueue.server(w, p)).indexOf(p) + 1 }
                    Facts(listOfNotNull(Catalogue.get(p.titleId).short, SoloQueue.rank(p.titleId, p.soloMmr, place).takeIf { p.soloMmr > 0 }, GameData.regionShort(SoloQueue.server(w, p)) + if (place > 0) " #$place" else "").joinToString(" · "), 11)
                }
                Column(horizontalAlignment = Alignment.End) {
                    CardLink("Player page") { close(); vm.go(Screen.Player(pid)) }
                    if (path.size > 1) CardLink("Back") { back() }
                }
            }
            // (Kept while the pop-up is open: the way back shows them at once.)
            val games = kept[pid] ?: report(vm, w, "solo-matches-$pid") { SoloMatches.recent(w, p).map { it to SoloMatches.play(w, it) } }?.also { kept[pid] = it }
            val at = games?.firstOrNull { it.first.key == key }
            Column(Modifier.weight(1f, fill = false)) {
                if (key.isNotEmpty() && games == null) EmptyNote("Reading the match…")
                else if (key.isNotEmpty() && at != null) SoloMatchPage(vm, w, p, at.first, at.second) { open("$it") }
                else SoloPlayerPage(vm, w, p, games, lists.getOrPut(pid) { LazyListState() }, { open("$pid@${it.key}") }) { open("$it") }
            }
            Row(Modifier.fillMaxWidth().background(Ui.card).padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = close) { Text("Close", color = Ui.accent) }
            }
        }
    }
}

private fun kda(t: TitleDef, l: Line, key: String) = t.statIndex[key]?.let { l.s.getOrNull(it) } ?: 0.0

/** When a game was played: the evening's day and the time ("13 Jan · 22:47"; after midnight the next day's date). */
private fun played(m: SoloMatches.Match) = "${Dates.short(m.day + m.minute / 1440)} · %d:%02d".format(m.minute / 60 % 24, m.minute % 60)

private class Game(val m: SoloMatches.Match, val x: SoloMatches.Box)

@Composable
private fun SoloPlayerPage(vm: GameVm, w: World, p: Player, games: List<Pair<SoloMatches.Match, SoloMatches.Box>>?, state: LazyListState, open: (SoloMatches.Match) -> Unit, other: (Int) -> Unit) {
    val t = Catalogue.get(p.titleId)
    val seasons = remember(p.id, vm.version) { SoloMatches.seasons(w, p) }
    var season by rememberSaveable(p.id) { mutableIntStateOf(0) }
    val year = seasons.getOrNull(season.coerceIn(0, maxOf(0, seasons.size - 1)))
    val sheet = year?.let { y -> report(vm, w, "solo-sheet-${p.id}-$y") { SoloMatches.sheet(w, p, y) } }
    val heroes = if (t.characters.isEmpty()) "Maps" else t.charsLabel
    val count = games?.size ?: 1
    // Where the three parts begin in the list below.
    val starts = intArrayOf(0, 1 + maxOf(1, count), 2 + maxOf(1, count))
    val scope = rememberCoroutineScope()
    val part by remember(state, count) { derivedStateOf { if (!state.canScrollForward && state.canScrollBackward) 2 else starts.indexOfLast { it <= state.firstVisibleItemIndex }.coerceAtLeast(0) } }
    Tabs(listOf("Matches", heroes, "Positions"), part) { scope.launch { state.animateScrollToItem(starts[it]) } }
    LazyColumn(Modifier.fillMaxWidth().testTag("solo-list"), state) {
        item { SectionLabel(if (games.isNullOrEmpty()) "Recent matches" else "Last ${count(games.size, "match", "matches")}") }
        if (games == null) item { EmptyNote(if (vm.sim != null || vm.busy != null) "The matches can be read when the simulation has stopped." else "Reading the matches…") }
        else if (games.isEmpty()) item { EmptyNote("No ranked games in the last ${SoloMatches.WEEKS} weeks.") }
        else items(games, key = { it.first.key }) { (m, x) -> SoloRow(w, t, p, Game(m, x), { open(m) }, other) }
        item {
            Card("Most played ${heroes.lowercase()}", right = if (seasons.size > 1) ({ Pill("${seasons[(season + 1) % seasons.size]} ›") { season = (season + 1) % seasons.size } }) else null) {
                if (year == null) EmptyNote("No ranked games yet.")
                else if (sheet == null) EmptyNote("Counting…")
                else {
                    Facts("$year · ${count(sheet.games, "ranked game")} · ${dev.uem.em.core.percent(sheet.wins, maxOf(1, sheet.games))}% won", 11)
                    Gap(4)
                    sheet.heroes.take(20).forEachIndexed { i, r -> HeroRow(t, i + 1, r, sheet.heroes[0].games) }
                }
            }
        }
        item {
            Card("Positions") {
                if (year == null) EmptyNote("No ranked games yet.")
                else if (sheet == null) EmptyNote("Counting…")
                else { Facts("$year · from the most to the least played", 11); Gap(4); for (r in sheet.roles) BarRow(t.role(r.id).name, "", r, sheet.roles[0].games) }
            }
            Gap(10)
        }
    }
}

/** "24 games · 58%" with a bar as long as the number of games. */
@Composable
private fun BarRow(name: String, sub: String, r: SoloMatches.Row, most: Int, pic: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (pic != null) { pic(); HGap(8) }
        Column(Modifier.weight(1f)) {
            Text(name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, color = Ui.muted, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Gap(3)
            Bar(r.games.toDouble(), maxOf(1, most).toDouble(), Ui.accent, Modifier.fillMaxWidth(), 4.dp)
        }
        HGap(10)
        Column(Modifier.width(76.dp), horizontalAlignment = Alignment.End) {
            Text(count(r.games, "game"), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            val share = dev.uem.em.core.percent(r.wins, maxOf(1, r.games))
            Text(if (r.games == 0) "—" else "$share% won", color = if (r.games == 0) Ui.muted else if (r.wins * 2 >= r.games) Ui.win else Ui.loss, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun HeroRow(t: TitleDef, place: Int, r: SoloMatches.Row, most: Int) {
    val maps = t.characters.isEmpty()
    val name = if (maps) t.mapName(r.id) else t.charIndex[r.id]?.name ?: r.id
    val roles = if (maps) "" else r.roles.joinToString(", ") { (role, n) -> t.role(t.lineup[role]).name + if (r.roles.size > 1) " $n" else "" }
    val why = r.why?.takeIf { it != SoloMatches.Why.MAIN && it != SoloMatches.Why.FILLED && !maps }?.text
    BarRow("$place. $name", listOfNotNull(roles.ifEmpty { null }, why).joinToString(" · "), r, most) { if (!maps) CharPic(r.id, name, 34.dp, round = true) }
}

/** One of the last matches: who won, the score, what the player did; both teams' heroes with the known players' names. */
@Composable
private fun SoloRow(w: World, t: TitleDef, p: Player, g: Game, open: () -> Unit, other: (Int) -> Unit) {
    val me = g.x.line(p.id) ?: return
    val side = me.team; val won = side == 0
    val color = if (won) Ui.win else Ui.loss
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(Ui.card).border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(12.dp)).clickable(onClick = open).testTag("solo-match:${g.m.key}")) {
        Row(Modifier.fillMaxWidth().background(color.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (won) "Win" else "Loss", color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold); HGap(8)
            Text("${g.x.score[side]} – ${g.x.score[1 - side]}", color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(if (t.isMoba) " kills" else " · ${t.mapName(g.x.map)}", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${played(g.m)} · ${g.x.seconds / 60} min", color = Ui.muted, fontSize = 11.sp, maxLines = 1)
        }
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (me.charId.isNotEmpty()) { CharPic(me.charId, me.charId, 38.dp, round = true, tap = false); HGap(8) }
            Column(Modifier.weight(1f)) {
                Text(t.charIndex[me.charId]?.name ?: t.role(me.roleId).name, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val why = g.m.seats.firstOrNull { it?.pid == p.id }?.why?.text
                Text(listOfNotNull(t.role(me.roleId).name.takeIf { me.charId.isNotEmpty() }, why).joinToString(" · "), color = Ui.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                val k = kda(t, me, "k"); val d = kda(t, me, "d"); val a = kda(t, me, "a")
                Text("%.0f / %.0f / %.0f".format(k, d, a), color = Ui.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("%.2f KDA".format((k + a) / maxOf(1.0, d)), color = Ui.muted, fontSize = 11.sp, maxLines = 1)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            @Composable fun team(s: Int, modifier: Modifier) = Column(modifier) {
                Text(if (s == side) "Own team" else "Opponents", color = Ui.muted, fontSize = 10.sp, modifier = Modifier.padding(start = 4.dp))
                Row(Modifier.fillMaxWidth()) { for (l in lines(t, g.x, s)) Seat(w, t, g.x, l, l.playerId == p.id, Modifier.weight(1f), other) }
            }
            if (maxWidth > 560.dp) Row { team(side, Modifier.weight(1f)); HGap(12); team(1 - side, Modifier.weight(1f)) }
            else Column { team(side, Modifier.fillMaxWidth()); team(1 - side, Modifier.fillMaxWidth()) }
        }
        Text("Box score ›", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.End).padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

private fun lines(t: TitleDef, x: SoloMatches.Box, side: Int) = x.lines.filter { it.team == side }.sortedBy { l -> t.lineup.indexOf(l.roleId).let { if (it < 0) 9 else it } }

/** A place in a team: the hero, and who played it. A known player's name goes on to their games. */
@Composable
private fun Seat(w: World, t: TitleDef, x: SoloMatches.Box, l: Line, own: Boolean, modifier: Modifier, other: (Int) -> Unit) {
    val who = x.player(w, l.playerId); val known = who.id < SoloMatches.UNKNOWN
    Column(modifier.padding(horizontal = 1.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (l.charId.isNotEmpty()) {
            CharPic(l.charId, t.charIndex[l.charId]?.name ?: l.charId, 30.dp, round = true, tap = false)
            NameUnder(t.charIndex[l.charId]?.name ?: l.charId, Ui.text, 9.sp, 60.dp)
        } else Stranger(who, 26)
        FitText(who.handle, if (own) Ui.gold else if (known) Ui.accent else Ui.muted, 10.sp, (if (known && !own) Modifier.clip(RoundedCornerShape(6.dp)).clickable { other(who.id) } else Modifier).padding(horizontal = 2.dp, vertical = 3.dp), min = 7.sp,
            weight = if (known) FontWeight.SemiBold else null)
    }
}

/** A picture for people of the career, the first letters for everybody else (nobody draws a face for them). */
@Composable
internal fun Stranger(p: Player, size: Int) { if (p.id < SoloMatches.UNKNOWN) PlayerPic(p, size.dp) else Box(Modifier.size(size.dp).clip(RoundedCornerShape(50)).background(Ui.card3), contentAlignment = Alignment.Center) { Initials(p.handle, size.dp) } }

/** A whole ranked match: both teams with every number, the builds, the bans. */
@Composable
private fun SoloMatchPage(vm: GameVm, w: World, p: Player, m: SoloMatches.Match, x: SoloMatches.Box, other: (Int) -> Unit) {
    val t = Catalogue.get(m.titleId)
    val order = if (t.isMoba && x.blue == 1) intArrayOf(1, 0) else intArrayOf(0, 1)
    val names = if (t.id == "dota2") listOf("Radiant", "Dire") else if (t.isMoba) listOf("Blue side", "Red side") else listOf("Winners", "Losers")
    val best = x.lines.filter { it.team == 0 }.maxByOrNull { it.rating }?.playerId ?: -1
    LazyColumn(Modifier.fillMaxWidth().testTag("solo-box")) {
        item {
            Card {
                val side = x.line(p.id)?.team ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (side == 0) "Win" else "Loss", color = if (side == 0) Ui.win else Ui.loss, fontSize = 18.sp, fontWeight = FontWeight.Bold); HGap(12)
                    Text("${x.score[side]} – ${x.score[1 - side]}", color = Ui.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Facts(listOfNotNull("Ranked", GameData.regionName(m.server), if (t.isMoba) null else t.mapName(x.map), played(m), "${x.seconds / 60} min %02d s".format(x.seconds % 60)).joinToString(" · "))
                Facts("Around ${SoloQueue.rank(t.id, m.mmr.toDouble())} · grey names are players your career does not know", 11)
            }
        }
        for ((k, s) in order.withIndex()) item {
            val lines = lines(t, x, s)
            Card(names[k] + if (!t.isMoba) "" else if (s == 0) " · won" else " · lost") {
                fun sum(key: String) = lines.sumOf { kda(t, it, key) }
                Facts(listOfNotNull("${x.score[s]} ${if (t.isMoba) "kills" else "rounds"}", if (t.isMoba) "%.1fk gold".format(sum("gold") / 1000) else null, if (t.isMoba && "towers" in t.statIndex) "%.0f towers".format(sum("towers")) else null,
                    "%.1fk damage".format(sum("dmg") / 1000).takeIf { "dmg" in t.statIndex }).joinToString(" · "), 11)
                FullBoxScore(vm, w, t, lines, best, short = true, who = { x.player(w, it.playerId) }) { if (it.playerId < SoloMatches.UNKNOWN) other(it.playerId) }
            }
        }
        if (x.bans.isNotEmpty()) item {
            Card("Bans") {
                for (row in x.bans.chunked(5)) Row(Modifier.fillMaxWidth()) {
                    for (id in row) Column(Modifier.weight(1f).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CharPic(id, t.charIndex[id]?.name ?: id, 32.dp, round = true)
                        NameUnder(t.charIndex[id]?.name ?: id, Ui.muted, 9.sp, 60.dp)
                    }
                }
            }
        }
        item { Gap(10) }
    }
}
