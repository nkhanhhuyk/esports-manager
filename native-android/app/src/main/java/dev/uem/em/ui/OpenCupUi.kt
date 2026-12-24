package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.OpenCups
import dev.uem.em.model.AmScene
import dev.uem.em.model.CupEdition
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * The national open cups (24 Dec 2026, see mgmt.OpenCups) as the pages show them, read while no simulation runs (see [report]):
 * Events → National open cups (every country of a game), a country's cup with its bracket and past winners, and a line on the
 * page of each club that plays in one.
 */
internal object CupView {
    /** A club of a cup: a professional team, or a club of the amateur league ([side] below 0). */
    class Side(val side: Int, val name: String, val country: String) { val amateur get() = side < 0 }
    class Game(val m: OpenCups.Match, val round: String, val a: Side?, val b: Side?)
    class Edition(val season: Int, val pros: Int, val amateurs: Int, val prize: Double, val comp: Int, val games: List<Game>, val winner: Side?, val second: Side?, val five: List<Amateur.Winner>) {
        /** The first match that is still to be played (all of a round are on one day). */
        val next: Game? get() = games.firstOrNull { !it.m.played && !it.m.bye }
        val upsets get() = games.filter { it.m.upset }
    }
    class Detail(val name: String, val league: String, val editions: List<Edition>)
    class Row(val country: String, val name: String, val edition: Edition)
    class Board(val rows: List<Row>, val seasons: List<Int>)

    private fun edition(w: World, s: AmScene, e: CupEdition, five: Boolean): Edition {
        fun side(x: Int?): Side? = x?.let { Side(it, OpenCups.name(w, s, it), s.country) }
        val n = OpenCups.size(e)
        val games = OpenCups.matches(e).map { Game(it, OpenCups.roundName(it, n), side(it.a), side(it.b)) }
        val last = games.getOrNull(games.size - 2)?.m
        return Edition(e.season, e.seeds.count { it >= 0 }, e.seeds.count { it < 0 }, e.prize, e.comp, games, side(last?.winner), side(last?.loser), if (five && e.five.isNotEmpty()) Amateur.five(w, s, e.five) else emptyList())
    }

    fun board(w: World, titleId: String, season: Int): Board {
        val scenes = Amateur.scenes(w, titleId).map { w.amScenes[it] }
        val rows = scenes.mapNotNull { s -> s.cups.lastOrNull { it.season == season }?.let { Row(s.country, OpenCups.name(w, s), edition(w, s, it, false)) } }
        return Board(rows.sortedWith(compareByDescending<Row> { it.edition.pros }.thenBy { it.name }), (scenes.flatMap { s -> s.cups.map { it.season } } + w.season).distinct().sortedDescending())
    }

    fun detail(w: World, titleId: String, country: String): Detail? {
        val s = w.amScenes.getOrNull(Amateur.scene(w, titleId, country)) ?: return null
        return Detail(OpenCups.name(w, s), Amateur.name(w, s), s.cups.reversed().map { edition(w, s, it, true) })
    }

    /** What a club's page says of this season's cup: its name and how far the club has come, or null. */
    class Line(val country: String, val name: String, val text: String, val other: Side?)
    fun line(w: World, team: Team): Line? {
        if (!team.active && team.id !in w.teams.indices) return null
        val s = w.amScenes.getOrNull(Amateur.scene(w, team.titleId, Amateur.home(w, team))) ?: return null
        val e = OpenCups.now(w, s) ?: return null
        val me = e.seeds.firstOrNull { if (it >= 0) it == team.id else OpenCups.team(w, s, it)?.id == team.id } ?: return null
        val mine = OpenCups.matches(e).filter { (it.a == me || it.b == me) }
        val m = mine.firstOrNull { !it.played && !it.bye } ?: mine.lastOrNull { !it.third || it.winner == me } ?: return null
        val other = (if (m.a == me) m.b else m.a)?.let { Side(it, OpenCups.name(w, s, it), s.country) }
        val round = OpenCups.roundName(m, OpenCups.size(e))
        val score = "${maxOf(m.wonA, m.wonB)}–${minOf(m.wonA, m.wonB)}"
        return Line(s.country, "${OpenCups.name(w, s)} ${e.season}", when {
            m.bye -> "through the first round without a match"
            !m.played -> "${round.lowercase().replaceFirstChar { it.uppercase() }} on ${Dates.short(m.day)}" + if (other != null) " against " else ""
            m.winner == me -> if (m.third) "third place, $score against " else if (round == "Final") "winners, $score against " else "won in the ${round.lowercase()}, $score against "
            else -> "out in the ${round.lowercase()}, $score against "
        }, if (m.bye) null else other)
    }
}

/** A club's name that opens its page; an amateur club has a small mark. */
@Composable
private fun CupSide(vm: GameVm, w: World, titleId: String, side: CupView.Side, strong: Boolean, faded: Boolean, modifier: Modifier = Modifier, size: Int = 12) =
    Row(modifier.clickable { if (side.amateur) openClub(vm, w, titleId, side.country, -1 - side.side) else vm.go(Screen.Team(side.side)) }, verticalAlignment = Alignment.CenterVertically) {
        if (!side.amateur) { TeamPic(w.teams[side.side], 16.dp); HGap(4) }
        Text(side.name, color = if (!side.amateur && w.isUserTeam(side.side)) Ui.gold else if (faded) Ui.muted else Ui.text, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal, fontSize = size.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (side.amateur) Text(" A", color = Ui.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }

/** The bracket as columns of rounds, like a competition's (the match for third place under the final). */
@Composable
private fun CupBracket(vm: GameVm, w: World, titleId: String, games: List<CupView.Game>) {
    val rounds = games.map { it.m.round }.distinct()
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for (r in rounds) Column(Modifier.width(176.dp).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val round = games.filter { it.m.round == r }
            Text("${round.first().round} · ${Dates.short(round.first().m.day)}", color = Ui.muted, fontSize = 10.sp, maxLines = 1)
            for (g in round) {
                val m = g.m; val final = r == rounds.last() && !m.third
                Column(Modifier.fillMaxWidth().background(Ui.card2, RoundedCornerShape(8.dp)).then(if (final) Modifier.border(1.dp, Ui.gold, RoundedCornerShape(8.dp)) else if (m.upset) Modifier.border(1.dp, Ui.accent, RoundedCornerShape(8.dp)) else Modifier).padding(8.dp)) {
                    if (r == rounds.last() || m.upset) Text((if (r == rounds.last()) g.round else "") + (if (m.upset) (if (r == rounds.last()) " · upset" else "Upset") else ""), color = if (final) Ui.gold else if (m.upset) Ui.accent else Ui.muted, fontSize = 9.sp, maxLines = 1)
                    for ((side, won) in listOf(g.a to m.wonA, g.b to m.wonB)) Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        val through = side != null && m.winner == side.side
                        if (side != null) CupSide(vm, w, titleId, side, through && !m.bye, m.played && !through, Modifier.weight(1f))
                        else Text(if (m.bye) "bye" else "to be decided", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (m.played) Text("$won", color = if (through) Ui.win else Ui.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

/** Where a cup stands, in a line: the next round, or who won. */
@Composable
private fun CupState(vm: GameVm, w: World, titleId: String, e: CupView.Edition) {
    val win = e.winner
    if (win == null) { Muted(e.next?.let { "${it.round} on ${Dates.short(it.m.day)}" } ?: "starts soon", 11); return }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("🏆 ", fontSize = 11.sp)
        CupSide(vm, w, titleId, win, strong = true, faded = false, Modifier.weight(1f, fill = false))
        e.second?.let { Muted("  beat ", 11); CupSide(vm, w, titleId, it, strong = false, faded = true, Modifier.weight(1f, fill = false), 11) }
    }
}

/** Events → National open cups: every country's cup of a game in a season, the season's cup upsets first. */
@Composable
internal fun OpenCupsScreen(vm: GameVm, w: World, titleId: String) {
    val t = Catalogue.get(titleId)
    var season by rememberSaveable(titleId) { mutableStateOf(w.season) }
    val data = steadyReport(vm, w, "cups|$titleId|$season") { CupView.board(w, titleId, season) }
    val upsets = remember(data) { data?.rows.orEmpty().flatMap { r -> r.edition.upsets.map { r to it } }.sortedWith(compareByDescending<Pair<CupView.Row, CupView.Game>> { it.second.m.round }.thenByDescending { it.first.edition.pros }) }
    Workspace(vm, "${t.short} open cups", "Cups", listOf(Screen.Comps), summary = {
        item {
            Card("${t.short} national open cups") {
                if (data != null && data.seasons.size > 1) Select("Season", data.seasons.map { "$it" }, data.seasons.indexOf(season).coerceAtLeast(0)) { season = data.seasons[it] }
                if (data != null) KV("Cups", if (data.rows.isEmpty()) "drawn on ${Dates.format(OpenCups.drawDay(season))}" else "${data.rows.size} countries")
                KV("Final day", Dates.format(OpenCups.finalDay(season)))
                Note("Each December, a country's professional clubs and the best clubs of its amateur league play one knockout. The first round is a single map, so favourites can fall; later rounds are best of three and the final best of five. " +
                    "An amateur club that beats a professional one wins supporters and prestige for its country's scene, which helps the scene turn professional.", 11)
            }
        }
        if (upsets.isNotEmpty()) longCard("cup-upsets", "Cup upsets · ${upsets.size}", minOf(upsets.size, 30), { it }) { i ->
            val (row, g) = upsets[i]
            val win = if (g.m.wonA > g.m.wonB) g.a else g.b; val out = if (win === g.a) g.b else g.a
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (win != null) CupSide(vm, w, titleId, win, strong = true, faded = false, Modifier.weight(1f, fill = false))
                    Muted("  beat ", 11)
                    if (out != null) CupSide(vm, w, titleId, out, strong = false, faded = false, Modifier.weight(1f, fill = false))
                }
                Text("${flag(row.country)} ${row.name} · ${g.round} · ${maxOf(g.m.wonA, g.m.wonB)}–${minOf(g.m.wonA, g.m.wonB)}", color = Ui.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { vm.go(Screen.OpenCup(titleId, row.country)) })
            }
        }
    }) {
        val rows = data?.rows
        if (rows == null) item { Card { Note(if (vm.sim != null) "The cups refresh when the simulation pauses." else "Reading the cups…") } }
        else if (rows.isEmpty()) item { Card { Note("The draw is on ${Dates.format(OpenCups.drawDay(season))}: every country with professional clubs in ${t.name} has a cup.") } }
        else longCard("cups", "Cups $season · ${rows.size}", rows.size, { rows[it].country }) { i ->
            val r = rows[i]; val e = r.edition
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.OpenCup(titleId, r.country)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(flag(r.country), fontSize = 16.sp)
                HGap(8)
                Column(Modifier.weight(1f)) {
                    Text(r.name, color = if (e.comp >= 0) Ui.gold else Ui.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    CupState(vm, w, titleId, e)
                    Muted("${count(e.pros, "professional club")}, ${count(e.amateurs, "amateur club")}" + (e.upsets.size.takeIf { it > 0 }?.let { " · ${count(it, "upset")}" } ?: ""), 10)
                }
            }
        }
    }
}

/** A country's open cup in one game: this season's bracket (or an earlier one) and the past winners with their line-ups. */
@Composable
internal fun OpenCupScreen(vm: GameVm, w: World, titleId: String, country: String) {
    val data = report(vm, w, "cup|$titleId|$country") { listOfNotNull(CupView.detail(w, titleId, country)) }?.firstOrNull()
    var at by rememberSaveable(titleId, country) { mutableStateOf(0) }
    val e = data?.editions?.getOrNull(at) ?: data?.editions?.firstOrNull()
    Workspace(vm, data?.name ?: "Open cup", "Past winners", listOf(Screen.OpenCups(titleId), Screen.Amateur(titleId, country)), summary = {
        if (data == null) item { Card { Note("The cup refreshes when the simulation pauses.") } }
        else {
            item {
                Card(data.name) {
                    if (data.editions.size > 1) Select("Season", data.editions.map { "${it.season}" }, data.editions.indexOf(e).coerceAtLeast(0)) { at = it }
                    KV("Game", Catalogue.get(titleId).name)
                    KV("Amateur league") { Text(data.league, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.Amateur(titleId, country)) }) }
                    if (e == null) KV("Draw", Dates.format(OpenCups.drawDay(if (w.day > OpenCups.drawDay(w.season)) w.season + 1 else w.season)))
                    else {
                        KV("Clubs", "${count(e.pros, "professional club")}, ${count(e.amateurs, "amateur club")}")
                        KV("Prize money", formatMoney(e.prize))
                        KV(if (e.winner == null) "Next" else "Winner") { CupState(vm, w, titleId, e) }
                        if (e.comp in w.comps.indices) KV("Your club's cup") { CompLink(w, e.comp, color = Ui.accent, weight = FontWeight.SemiBold) }
                    }
                    Note("Played in December. The country's favourites are kept apart and the others are drawn against them. The first round is a single map, later rounds are best of three and the final is best of five. " +
                        "Everybody who takes part gets a share of the prize money. A mark (A) shows a club of the amateur league.", 11)
                }
            }
            if (e != null) item { Card("Bracket ${e.season}") { CupBracket(vm, w, titleId, e.games) } }
        }
    }) {
        val past = data?.editions.orEmpty().filter { it.winner != null }
        if (data != null) item { SectionLabel("Past winners") }
        if (data != null && past.isEmpty()) item { Card { Note("Nobody has won the cup yet.", 12) } }
        items(past, key = { "cup-${it.season}" }) { x ->
            Card("${x.season}", right = { x.games.getOrNull(x.games.size - 2)?.m?.let { Muted("${maxOf(it.wonA, it.wonB)}–${minOf(it.wonA, it.wonB)}", 12) } }) {
                x.winner?.let { CupSide(vm, w, titleId, it, strong = true, faded = false, size = 14) }
                x.second?.let { Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) { Muted("runner-up ", 11); CupSide(vm, w, titleId, it, strong = false, faded = false) } }
                if (x.five.isNotEmpty()) FiveLine(vm, w, titleId, x.five)
            }
        }
    }
}

/** The way to a game's open cups on the events page. */
@Composable
internal fun OpenCupsRow(vm: GameVm, w: World, titleId: String, season: Int) {
    val data = steadyReport(vm, w, "cups|$titleId|$season") { CupView.board(w, titleId, season) }
    val rows = data?.rows.orEmpty()
    val next = rows.mapNotNull { it.edition.next }.minByOrNull { it.m.day }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.OpenCups(titleId)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("🏆", fontSize = 20.sp)
        HGap(10)
        Column(Modifier.weight(1f)) {
            Text("National open cups $season", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2)
            Muted("Professional and amateur clubs of a country in one knockout", 11)
            Muted(when {
                rows.isEmpty() -> if (w.day < OpenCups.drawDay(season)) "drawn on ${Dates.format(OpenCups.drawDay(season))}" else "none played"
                next != null -> "${rows.size} countries · next round on ${Dates.short(next.m.day)}"
                else -> "${rows.size} countries · amateur clubs beat professional ones ${count(rows.sumOf { it.edition.upsets.size }, "time")}"
            }, 11)
        }
        Text("›", color = Ui.accent, fontSize = 18.sp)
    }
}

/** This season's cup on the page of a club that plays in it. */
@Composable
internal fun CupLine(vm: GameVm, w: World, team: Team) {
    val line = remember(w, vm.version, team.id) { CupView.line(w, team) } ?: return
    FlowCup {
        Text(line.name, color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.OpenCup(team.titleId, line.country)) })
        Text(": ${line.text}", color = Ui.muted, fontSize = 12.sp)
        line.other?.let { CupSide(vm, w, team.titleId, it, strong = false, faded = false) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowCup(content: @Composable () -> Unit) = FlowRow(Modifier.padding(vertical = 2.dp)) { content() }
