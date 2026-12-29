package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.BookKey
import dev.uem.em.mgmt.OpenCups
import dev.uem.em.model.AmScene
import dev.uem.em.model.CupEdition
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * The national open cups (24 Dec 2026, see mgmt.OpenCups) as the pages show them, read while no simulation runs (see [report]):
 * Events → National open cups (every country of a game), a country's cup by year (the page of any other competition, with its upsets
 * and past winners), and a line on the page of each club that plays in one.
 */
internal object CupView {
    /** A club of a cup: a professional team, or a club of the amateur league ([side] below 0). */
    class Side(val side: Int, val name: String, val country: String) { val amateur get() = side < 0 }
    class Game(val m: OpenCups.Match, val round: String, val a: Side?, val b: Side?)
    class Edition(val season: Int, val pros: Int, val amateurs: Int, val prize: Double, val comp: Int, val games: List<Game>, val winner: Side?, val second: Side?, val five: List<Amateur.Winner>,
        /** A result of this cup is covered (see mgmt.Spoilers): neither its winner nor its upsets are told. */ val waits: Boolean = false) {
        /** The first match that is still to be played (all of a round are on one day). */
        val next: Game? get() = games.firstOrNull { !it.m.played && !it.m.bye }
        val upsets get() = if (waits) emptyList() else games.filter { it.m.upset }
    }
    class Detail(val name: String, val league: String, val editions: List<Edition>)
    class Row(val country: String, val name: String, val edition: Edition)
    class Board(val rows: List<Row>, val seasons: List<Int>)

    private fun edition(w: World, s: AmScene, e: CupEdition, five: Boolean): Edition {
        fun side(x: Int?): Side? = x?.let { Side(it, OpenCups.name(w, s, it), s.country) }
        val n = OpenCups.size(e)
        val games = OpenCups.matches(e).map { Game(it, OpenCups.roundName(it, n), side(it.a), side(it.b)) }
        val waits = e.comp >= 0 && dev.uem.em.mgmt.Spoilers.inComp(w, e.comp).isNotEmpty()
        val last = games.getOrNull(games.size - 2)?.m?.takeIf { !waits }
        return Edition(e.season, e.seeds.count { it >= 0 }, e.seeds.count { it < 0 }, e.prize, e.comp, games, side(last?.winner), side(last?.loser), if (five && !waits && e.five.isNotEmpty()) Amateur.five(w, s, e.five) else emptyList(), waits)
    }

    fun board(w: World, titleId: String, season: Int): Board {
        val scenes = Amateur.scenes(w, titleId).map { w.amScenes[it] }
        val rows = scenes.mapNotNull { s -> s.cups.lastOrNull { it.season == season }?.let { Row(s.country, OpenCups.name(w, s), edition(w, s, it, false)) } }
        return Board(rows.sortedWith(compareByDescending<Row> { it.edition.pros }.thenBy { it.name }), scenes.flatMap { s -> s.cups.map { it.season } }.distinct().sortedDescending())
    }

    fun detail(w: World, titleId: String, country: String): Detail? {
        val s = w.amScenes.getOrNull(Amateur.scene(w, titleId, country)) ?: return null
        return Detail(OpenCups.name(w, s), Amateur.leagueName(s), s.cups.reversed().map { edition(w, s, it, true) })
    }

    /**
     * The next cup match of a team that the calendar does not have: your own cup's come onto it when the cup starts, those of the
     * other clubs never do (only their results are kept, see [OpenCups]).
     */
    class Drawn(val titleId: String, val country: String, val cup: String, val round: String, val m: OpenCups.Match, val a: Side?, val b: Side?)
    fun drawn(w: World, teams: Collection<Int>): List<Drawn> = if (w.day < OpenCups.drawDay(Dates.year(w.day))) emptyList() else teams.mapNotNull { id ->
        val team = w.teams.getOrNull(id)?.takeIf { it.nationalOf.isEmpty() } ?: return@mapNotNull null
        val s = w.amScenes.getOrNull(Amateur.scene(w, team.titleId, Amateur.home(w, team))) ?: return@mapNotNull null
        val e = OpenCups.now(w, s)?.takeIf { it.comp < 0 || w.comps.getOrNull(it.comp)?.status == 0 } ?: return@mapNotNull null
        val me = e.seeds.firstOrNull { if (it >= 0) it == id else OpenCups.team(w, s, it)?.id == id } ?: return@mapNotNull null
        val m = OpenCups.matches(e).firstOrNull { (it.a == me || it.b == me) && !it.played && !it.bye } ?: return@mapNotNull null
        fun side(x: Int?) = x?.let { Side(it, OpenCups.name(w, s, it), s.country) }
        Drawn(s.titleId, s.country, OpenCups.name(w, s), OpenCups.roundName(m, OpenCups.size(e)), m, side(m.a), side(m.b))
    }.distinctBy { listOf(it.titleId, it.country, it.m.round, it.m.a, it.m.b) }.sortedBy { it.m.day }

    /** What a club's page says of the last cup: its name and how far the club has come, or null. */
    class Line(val country: String, val name: String, val text: String, val other: Side?)
    fun line(w: World, team: Team): Line? {
        if (!team.active && team.id !in w.teams.indices) return null
        val s = w.amScenes.getOrNull(Amateur.scene(w, team.titleId, Amateur.home(w, team))) ?: return null
        val e = OpenCups.now(w, s) ?: return null
        val me = e.seeds.firstOrNull { if (it >= 0) it == team.id else OpenCups.team(w, s, it)?.id == team.id } ?: return null
        val mine = OpenCups.matches(e).filter { (it.a == me || it.b == me) }
        val m = mine.firstOrNull { !it.played && !it.bye } ?: mine.lastOrNull { !it.third || it.winner == me } ?: return null
        // (How far a club you follow has come would tell results that are covered; a cup without a club of yours keeps them on its own page.)
        if (w.spoilers == 1 && team.id in w.followed && !w.isMine(team.id) && Dates.year(w.day) == Dates.year(m.day) && mine.any { it.played } &&
            (e.comp < 0 || dev.uem.em.mgmt.Spoilers.inComp(w, e.comp).any { it.a == team.id || it.b == team.id }))
            return Line(s.country, "${OpenCups.name(w, s)} ${e.season}", if (e.comp < 0) "the results are on its page" else "a result you have not seen", null)
        val other = (if (m.a == me) m.b else m.a)?.let { Side(it, OpenCups.name(w, s, it), s.country) }
        val round = OpenCups.roundName(m, OpenCups.size(e))
        // (The club's own maps first: "out in the round of 16, 0–1 against …".)
        val score = if (m.a == me) "${m.wonA}–${m.wonB}" else "${m.wonB}–${m.wonA}"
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

/** To the two who made an upset (see mgmt.CupScout). */
@Composable
private fun ScoutLink(go: () -> Unit) = Text("Who made it ›", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { go() }.padding(horizontal = 6.dp, vertical = 2.dp))

/** "beat" and the club that lost: one piece, so that it goes on the next line whole. */
@Composable
private fun Beaten(vm: GameVm, w: World, titleId: String, side: CupView.Side, faded: Boolean, size: Int = 12) =
    Row(verticalAlignment = Alignment.CenterVertically) { Muted("  beat ", 11); CupSide(vm, w, titleId, side, strong = false, faded = faded, size = size) }

/** Where a cup stands, in a line: the next round, or who won. */
@Composable
private fun CupState(vm: GameVm, w: World, titleId: String, e: CupView.Edition) {
    val win = e.winner
    if (e.waits) { Muted("a result you have not seen", 11); return }
    if (win == null) { Muted(e.next?.let { "${it.round} on ${Dates.short(it.m.day)}" } ?: "starts soon", 11); return }
    // (Two long names go on two lines, each of them whole.)
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("🏆 ", fontSize = 11.sp); CupSide(vm, w, titleId, win, strong = true, faded = false) }
        e.second?.let { Beaten(vm, w, titleId, it, faded = true, 11) }
    }
}

/** Events → National open cups: every country's cup of a game in the December of a year, the cup upsets first. */
@Composable
internal fun OpenCupsScreen(vm: GameVm, w: World, titleId: String, year: Int = -1) {
    val t = Catalogue.get(titleId)
    var picked by rememberSaveable(titleId, year) { mutableStateOf(year) }
    val season = if (picked > 0) picked else OpenCups.lastYear(w)
    val data = steadyReport(vm, w, "cups|$titleId|$season") { CupView.board(w, titleId, season) }
    val upsets = remember(data) { data?.rows.orEmpty().flatMap { r -> r.edition.upsets.map { r to it } }.sortedWith(compareByDescending<Pair<CupView.Row, CupView.Game>> { it.second.m.round }.thenByDescending { it.first.edition.pros }) }
    Workspace(vm, "${t.short} open cups", "Cups", listOf(Screen.Comps), summary = {
        item {
            Card("${t.short} national open cups") {
                val seasons = (data?.seasons.orEmpty() + season).distinct().sortedDescending()
                if (data != null && seasons.size > 1) Select("Season", seasons.map { "$it" }, seasons.indexOf(season)) { picked = seasons[it] }
                if (data != null && data.rows.isNotEmpty()) { KV("Cups", "${data.rows.size} countries"); KV("Final day", Dates.format(OpenCups.finalDay(season))) }
                KV("Next draw", Dates.format(OpenCups.nextDraw(w)))
                Note("Each December, a country's professional clubs and the best clubs of its amateur league play one knockout. The first round is a single ${if (t.isMoba) "game" else "map"}, so favourites can fall; later rounds are best of three and the final best of five. " +
                    "An amateur club that beats a professional one wins supporters and prestige for its country's scene, which helps the scene turn professional.", 11)
            }
        }
        if (upsets.isNotEmpty()) longCard("cup-upsets", "Cup upsets · ${upsets.size}", minOf(upsets.size, 30), { it }) { i ->
            val (row, g) = upsets[i]
            val win = if (g.m.wonA > g.m.wonB) g.a else g.b; val out = if (win === g.a) g.b else g.a
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    if (win != null) CupSide(vm, w, titleId, win, strong = true, faded = false)
                    if (out != null) Beaten(vm, w, titleId, out, faded = false)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${flag(row.country)} ${row.name} · ${g.round} · ${maxOf(g.m.wonA, g.m.wonB)}–${minOf(g.m.wonA, g.m.wonB)}", color = Ui.muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clickable { vm.go(Screen.OpenCup(titleId, row.country, row.edition.season)) }.padding(end = 6.dp))
                    ScoutLink { vm.go(Screen.CupScout(titleId, row.country, row.edition.season, row.edition.games.indexOf(g))) }
                }
            }
        }
    }) {
        val rows = data?.rows
        if (rows == null) item { Card { Note(if (vm.sim != null) "The cups refresh when the simulation pauses." else "Reading the cups…") } }
        else if (rows.isEmpty()) item { Card { Note(if (OpenCups.drawDay(season) >= w.day) "The draw is on ${Dates.format(OpenCups.drawDay(season))}: every country with professional clubs in ${t.name} has a cup."
            else if (data.seasons.isEmpty()) "No cup has been played yet. The first draw is on ${Dates.format(OpenCups.nextDraw(w))}." else "No cups were played in $season.") } }
        else longCard("cups", "Cups $season · ${rows.size}", rows.size, { rows[it].country }) { i ->
            val r = rows[i]; val e = r.edition
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.OpenCup(titleId, r.country, e.season)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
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

/**
 * A country's open cup in one game, by year: the page of any other competition (its bracket, every match with box scores, statistics and
 * awards, see [BookPage]; a cup your own club plays in is a real competition), and under "About" what the cup is, its upsets and who won it.
 */
@Composable
internal fun OpenCupScreen(vm: GameVm, w: World, s: Screen.OpenCup) {
    val data = steadyReport(vm, w, "cup|${s.titleId}|${s.country}") { listOfNotNull(CupView.detail(w, s.titleId, s.country)) }?.firstOrNull()
    if (data == null) { DetailPage(summary = { item { Card { Note("The cup refreshes when the simulation pauses.") } } }) {}; return }
    val e = data.editions.firstOrNull { it.season == s.season } ?: data.editions.firstOrNull()
    val real = rememberCupPast(w, s.titleId, data.name)
    val about: LazyListScope.() -> Unit = { aboutCup(vm, w, s.titleId, s.country, data, e, real) }
    if (e == null) { DetailPage(summary = about) {}; return }
    val head = BookHead(data.editions.map { it.season }, e.season, "", emptyList(), 0, { y, _ -> vm.replace(Screen.OpenCup(s.titleId, s.country, y)) }, about, "About")
    // (The competition gets its clubs a few days before the first round: until then the draw is shown as in every other cup.)
    if (w.comps.getOrNull(e.comp)?.let { it.status > 0 } == true) { CompScreen(vm, w, e.comp, head); return }
    BookPage(vm, w, BookKey(s.titleId, s.country, e.season, BookKey.CUP), head, "${data.name} ${e.season}") { CompScreen(vm, it.world, it.compId, head) }
}

/** What a cup is and where it stands, the upsets of the year that is shown, and the past winners with their line-ups. */
private fun LazyListScope.aboutCup(vm: GameVm, w: World, titleId: String, country: String, data: CupView.Detail, e: CupView.Edition?, real: CompPast) {
    item {
        Card(data.name) {
            KV("Game", Catalogue.get(titleId).name)
            KV("Amateur league") { Text(data.league, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.Amateur(titleId, country)) }) }
            KV("Other countries") { Text("${Catalogue.get(titleId).short} open cups", color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.OpenCups(titleId, e?.season ?: -1)) }) }
            if (e != null) {
                KV("Clubs in ${e.season}", "${count(e.pros, "professional club")}, ${count(e.amateurs, "amateur club")}")
                KV("Prize money", formatMoney(e.prize))
                KV(if (e.waits) "Results" else if (e.winner == null) "Next" else "Winner") { CupState(vm, w, titleId, e) }
            }
            if (e == null || (e === data.editions.firstOrNull() && e.winner != null)) KV("Next draw", Dates.format(OpenCups.nextDraw(w)))
            Note("Played in December. The country's favourites are kept apart and the others are drawn against them. The first round is a single ${if (Catalogue.get(titleId).isMoba) "game" else "map"}, later rounds are best of three and the final is best of five. " +
                "Everybody who takes part gets a share of the prize money.", 11)
        }
    }
    val upsets = e?.upsets.orEmpty()
    if (upsets.isNotEmpty()) item {
        Card("Cup upsets ${e!!.season}") {
            for (g in upsets) FlowRow(Modifier.fillMaxWidth().padding(vertical = 3.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                val won = if (g.m.wonA > g.m.wonB) g.a else g.b; val out = if (won === g.a) g.b else g.a
                if (won != null) CupSide(vm, w, titleId, won, strong = true, faded = false)
                if (out != null) Beaten(vm, w, titleId, out, faded = false)
                Muted("  ${maxOf(g.m.wonA, g.m.wonB)}–${minOf(g.m.wonA, g.m.wonB)}  ", 11)
                ScoutLink { vm.go(Screen.CupScout(titleId, country, e.season, e.games.indexOf(g))) }
            }
            Note("An amateur club (A) that beats a professional one wins supporters, and prestige for the country's scene.", 11)
        }
    }
    val past = data.editions.filter { it.winner != null }
    if (!arena) item { SectionLabel("Past winners") }
    if (past.isEmpty()) item { Card { Note(if (real.real.isEmpty()) "Nobody has won the cup yet." else "Nobody has won the cup in this save yet.", 12) } }
    items(past, key = { "cup-${it.season}" }) { x ->
        Card("${x.season}", right = { x.games.getOrNull(x.games.size - 2)?.m?.let { Muted("${maxOf(it.wonA, it.wonB)}–${minOf(it.wonA, it.wonB)}", 12) } }) {
            x.winner?.let { CupSide(vm, w, titleId, it, strong = true, faded = false, size = 14) }
            x.second?.let { Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) { Muted("runner-up ", 11); CupSide(vm, w, titleId, it, strong = false, faded = false) } }
            if (x.five.isNotEmpty()) FiveLine(vm, w, titleId, x.five)
        }
    }
    realHistory(vm, w, real)
}

/** The way to a game's open cups on the events page: the season's, played in its December, and in a career's first season the ones it began with. */
@Composable
internal fun OpenCupsRow(vm: GameVm, w: World, titleId: String, season: Int) = Column {
    if (season == w.firstSeason && w.day >= OpenCups.drawDay(season - 1)) CupsOf(vm, w, titleId, season - 1)
    CupsOf(vm, w, titleId, season)
}

@Composable
private fun CupsOf(vm: GameVm, w: World, titleId: String, season: Int) {
    val data = steadyReport(vm, w, "cups|$titleId|$season") { CupView.board(w, titleId, season) }
    val rows = data?.rows.orEmpty()
    // A career that began after the finals of its first December has none of that year.
    if (rows.isEmpty() && season < w.firstSeason) return
    val next = rows.mapNotNull { it.edition.next }.minByOrNull { it.m.day }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.OpenCups(titleId, season)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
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

/** The last cup on the page of a club that played in it. */
@Composable
internal fun CupLine(vm: GameVm, w: World, team: Team) {
    val line = remember(w, vm.version, team.id) { CupView.line(w, team) } ?: return
    FlowCup {
        Text("${line.name}: ", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.OpenCup(team.titleId, line.country)) })
        Text(line.text, color = Ui.muted, fontSize = 12.sp)
        line.other?.let { CupSide(vm, w, team.titleId, it, strong = false, faded = false) }
    }
}

/** A match of a drawn cup on the schedule: it opens the cup. */
@Composable
internal fun DrawnRow(vm: GameVm, w: World, x: CupView.Drawn) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card2, RoundedCornerShape(8.dp)).clickable { vm.go(Screen.OpenCup(x.titleId, x.country)) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(66.dp)) { Muted(Dates.short(x.m.day), 11); Muted(x.round, 9); Muted("Bo${x.m.bestOf}", 9) }
        Column(Modifier.weight(1f)) {
            for (s in listOf(x.a, x.b)) if (s != null) CupSide(vm, w, x.titleId, s, strong = false, faded = false, size = 13) else Muted("TBD")
            Text(x.cup, color = Ui.accent, fontSize = 11.sp)
        }
    }

/** The cups your clubs play in, white on the home page's card for the weeks after the season: each line opens its cup. */
@Composable
internal fun MyCups(vm: GameVm, w: World) {
    val lines = remember(w, vm.version) { w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().map { w.teams[it] }.filter { it.active }.mapNotNull { t -> CupView.line(w, t)?.let { t.titleId to it } } }
    for ((id, l) in lines) Text("${l.name}: ${l.text}${l.other?.name ?: ""} ›", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable { vm.go(Screen.OpenCup(id, l.country)) }.padding(vertical = 4.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowCup(content: @Composable () -> Unit) = FlowRow(Modifier.padding(vertical = 2.dp)) { content() }
