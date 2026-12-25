package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurBooks
import dev.uem.em.mgmt.Book
import dev.uem.em.mgmt.BookKey
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The rebuilt amateur season the page shows (see [AmateurBooks]): its people and clubs have numbers of their own. */
internal val LocalBook = staticCompositionLocalOf<Book?> { null }

/**
 * Pages of rebuilt amateur seasons. A name on them leads into the career: its club, its player (a prospect is scouted, as anywhere
 * else), or, for somebody who stopped playing since without ever having a page, what the season says about them.
 */
object BookPages {
    /** The book shown last: links are followed from its page. (A state: the title above the page waits for the book as the page does.) */
    internal var open: Book? by mutableStateOf(null)

    /** A season is being worked out: an open page still shows it as it was before the last day (tests wait for it). */
    internal val working get() = making.isLocked

    fun page(k: BookKey): Screen = if (k.cup) Screen.OpenCup(k.titleId, k.place, k.season) else if (k.finals) Screen.AmateurFinals(k.titleId, k.place, k.season) else Screen.Amateur(k.titleId, k.place, k.season, k.division)

    /** The page to open for [s] (null: none can be opened now; the player has been told). */
    fun resolve(vm: GameVm, s: Screen): Screen? {
        val far = when (s) {
            is Screen.Player -> s.id >= AmateurBooks.PLAYERS
            is Screen.Match -> s.id >= AmateurBooks.MATCHES
            is Screen.Comp -> s.id >= AmateurBooks.CLUBS
            is Screen.Team -> s.id >= AmateurBooks.CLUBS
            is Screen.Org -> s.id >= AmateurBooks.CLUBS
            is Screen.Road -> s.teamId >= AmateurBooks.CLUBS
            else -> false
        }
        if (!far) return s
        val w = vm.world ?: return null
        val book = open ?: return null
        val k = book.key
        return when (s) {
            is Screen.Match -> Screen.AmateurMatch(k.titleId, k.place, k.season, k.division, s.id)
            is Screen.Comp -> (if (s.id == book.compId) k else book.editions[s.id])?.let { page(it) }
            is Screen.Player -> player(vm, w, book, s.id)
            is Screen.Team -> club(vm, w, book, s.id)
            is Screen.Road -> club(vm, w, book, s.teamId)
            is Screen.Org -> book.world.orgs.getOrNull(s.id)?.teams?.firstOrNull()?.let { club(vm, w, book, it) }
            else -> null
        }
    }

    private fun club(vm: GameVm, w: World, book: Book, id: Int): Screen? {
        record(w, book, id)?.let { return Screen.Team(it.id) }
        if (vm.sim != null || vm.busy != null) { vm.toast = "Amateur clubs open when the simulation pauses"; return null }
        val side = book.sides[id] ?: return null
        val team = Amateur.clubRecord(w, side.scene, side.club)
        vm.edit()
        return Screen.Team(team.id)
    }

    private fun player(vm: GameVm, w: World, book: Book, id: Int): Screen? {
        val x = book.people[id] ?: return null
        val k = book.key
        if (x.pid in w.players.indices) return Screen.Player(x.pid)
        if (vm.sim != null || vm.busy != null) { vm.toast = "Scouting opens when the simulation pauses"; return null }
        val pool = Amateur.pool(w, k.titleId)
        val i = (0 until pool.size).firstOrNull { pool.seed[it] == x.seed }
        if (i != null) {
            val made = pool.pid[i] >= 0
            Amateur.materialize(w, pool, i)?.let { if (!made) vm.edit(); return Screen.Player(it.id) }
        }
        w.players.firstOrNull { it.amSeed == x.seed }?.let { return Screen.Player(it.id) }
        return Screen.AmateurPlayer(k.titleId, k.place, k.season, k.division, id)
    }

    /** The career's record of a book's club: its logo, colours and crest are shown. */
    internal fun record(w: World?, book: Book?, id: Int): Team? {
        val side = book?.sides?.get(id) ?: return null
        if (side.scene < 0) return w?.teams?.getOrNull(side.team)
        val club = w?.amScenes?.getOrNull(side.scene)?.clubs?.getOrNull(side.club) ?: return null
        return w.teams.getOrNull(if (club.teamId >= 0) club.teamId else club.past)
    }

    /** The career's player a book's player is, if they had a page when the season was played (their photo or edited face is shown). */
    internal fun record(w: World?, book: Book?, p: Player): Player? = book?.people?.get(p.id)?.let { w?.players?.getOrNull(it.pid) }

    private fun of(w: World, key: BookKey): Book? = open?.takeIf { it.key == key } ?: AmateurBooks.kept(w, key)

    /** The title of a match's or a former player's page. */
    internal fun title(w: World, s: Screen): String? = when (s) {
        is Screen.AmateurMatch -> of(w, BookKey(s.titleId, s.place, s.season, s.division))?.world?.let { b -> b.fixtures.getOrNull(s.id)?.let { f -> "${b.teams.getOrNull(f.a)?.short ?: "TBD"} vs ${b.teams.getOrNull(f.b)?.short ?: "TBD"}" } }
        is Screen.AmateurPlayer -> of(w, BookKey(s.titleId, s.place, s.season, s.division))?.world?.players?.getOrNull(s.id)?.handle
        else -> null
    }
}

/** Above the tabs of an amateur season's page: the years, its divisions (or the other continents' finals), and what its [last] tab says about the country's scene (or its cup). */
internal class BookHead(val years: List<Int>, val year: Int, val label: String, val parts: List<String>, val part: Int, val go: (year: Int, part: Int) -> Unit, val scene: (LazyListScope.() -> Unit)? = null, val last: String = "Scene")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookSelects(h: BookHead, keep: () -> Unit = {}) = FlowRow(Modifier.padding(horizontal = 12.dp)) {
    if (h.years.size > 1) Select("Year", h.years.map { "$it" }, h.years.indexOf(h.year)) { keep(); h.go(h.years[it], h.part) }
    if (h.parts.size > 1) Select(h.label, h.parts, h.part) { keep(); h.go(h.year, it) }
}

/** A season's book as far as it is worked out: [none]: nothing is known of that season. */
private class Shown(val book: Book?, val none: Boolean)

/** One book is worked out at a time: a second page that wants the same one finds it made. */
private val making = Mutex()

/** The table and results at once, the box scores, statistics and awards a moment later (unless only the results are asked for: [play]). While the career simulates, what was there stays. */
@Composable
private fun rememberBook(vm: GameVm, w: World, key: BookKey, play: Boolean = true): Shown {
    val running = vm.sim != null || vm.busy != null
    var book by remember(w, key) { mutableStateOf(AmateurBooks.kept(w, key)) }
    var none by remember(w, key) { mutableStateOf(false) }
    LaunchedEffect(w, key, vm.version, running) {
        if (running) return@LaunchedEffect
        making.withLock {
            AmateurBooks.kept(w, key)?.let { book = it; if (!play || it.played || it.nameless) return@withLock }
            val stamp = AmateurBooks.stamp(w, key)
            // (A list: a report that finds nothing is an answer, none at all means that a simulation began.)
            val src = (vm.readReport(w) { listOfNotNull(AmateurBooks.source(w, key)) } ?: return@withLock).firstOrNull()
            if (src == null) { none = true; return@withLock }
            if (book?.played != true) book = withContext(Dispatchers.Default) { AmateurBooks.open(src).also { AmateurBooks.keep(w, key, it, stamp) } }
            if (src.known && play) book = withContext(Dispatchers.Default) { AmateurBooks.play(src).also { AmateurBooks.keep(w, key, it, stamp) } }
        }
    }
    return Shown(book, none)
}

/**
 * A club's own matches in its amateur league by year, in the order they are played: each opens its box score. (A season a club of
 * yours was in is a real competition: its matches are among the team's other ones.)
 */
@Composable
internal fun ClubMatches(vm: GameVm, w: World, team: Team, page: AmateurView.Page) {
    val years = remember(w, vm.version, team.id, page) {
        val real = w.comps.filter { it.defKey == "${team.titleId}:am:${page.country}" && team.id in it.teamIds }.map { it.season }
        // (Its own record first: the division it is in now can be next season's.)
        (page.seasons.map { it.season to it.division } + if (page.plays && page.round > 0) listOf(w.season to page.division) else emptyList())
            .distinctBy { it.first }.filter { it.first !in real }.sortedByDescending { it.first }
    }
    if (years.isEmpty()) return
    var year by rememberSaveable(team.id) { mutableStateOf(years[0].first) }
    val (season, division) = years.firstOrNull { it.first == year } ?: years[0]
    val x = rememberBook(vm, w, BookKey(team.titleId, page.country, season, division), play = false)
    val book = x.book
    val me = remember(book) { book?.sides?.entries?.firstOrNull { it.value.scene == page.scene && it.value.club == page.club }?.key }
    Card("Amateur league matches", right = { Select("", years.map { "${it.first}" }, years.indexOfFirst { it.first == season }) { year = years[it].first } }) {
        if (book == null || me == null) Note(if (x.none || book != null) "Nothing is known of this season's matches." else if (vm.sim != null || vm.busy != null) "The matches open when the simulation pauses." else "Opening the season…")
        else {
            BookPages.open = book
            CompositionLocalProvider(LocalBook provides book) { SeriesList(vm, book.world, me, remember(book, me) { book.world.fixtures.filter { it.a == me || it.b == me }.sortedBy { it.day } }) }
        }
    }
}

/** A page on a season's book: [page] shows it, with the links and pictures of its clubs and people leading to the career's. */
@Composable
internal fun BookPage(vm: GameVm, w: World, key: BookKey, head: BookHead?, title: String, page: @Composable (Book) -> Unit) {
    val x = rememberBook(vm, w, key)
    val book = x.book
    if (book != null) {
        BookPages.open = book
        CompositionLocalProvider(LocalBook provides book) { page(book) }
        return
    }
    DetailPage(summary = {
        item { Card(title) { Note(when {
            x.none -> "Nothing is known of this season."
            vm.sim != null || vm.busy != null -> "The season opens when the simulation pauses."
            else -> "Opening the season…"
        }) } }
        if (head != null) item { BookSelects(head) }
    }) { if (head?.scene != null && x.none) head.scene.invoke(this) }
}

/** What a season's page says about itself while something of it is missing. */
internal fun bookNote(b: Book): String? = when {
    b.nameless && b.key.cup -> "Line-ups and box scores of this cup were not kept."
    b.nameless && b.key.finals -> "Only the two finalists of these finals are known: every match of a season is kept since 24 December 2026."
    b.nameless -> "The table is this season's. Its results were not kept at the time, so the scores here are worked out to fit the table; line-ups and box scores are kept since the version of 24 December 2026."
    !b.played -> "The box scores, statistics and awards of this season are being worked out…"
    b.fitted > 0 -> "The first ${dev.uem.em.core.counted(b.fitted, "match", "matches")} of this season ${if (b.fitted == 1) "was" else "were"} played before results were kept: their scores are worked out to fit the table."
    else -> null
}

/** In place of a box score or statistics that are not there (yet). */
internal fun bookWait(b: Book): String = if (b.nameless) "Line-ups and box scores were not kept in this season yet." else "Working out the box scores of this season…"

/** One country's amateur league in one game: every season with its divisions, results, box scores, statistics and awards. */
@Composable
internal fun AmateurScreen(vm: GameVm, w: World, s: Screen.Amateur) {
    val data = steadyReport(vm, w, "am|${s.titleId}|${s.country}") { AmateurView.detail(w, s.titleId, s.country) }?.firstOrNull()
    if (data == null) { DetailPage(summary = { item { Card { Note("The league refreshes when the simulation pauses.") } } }) {}; return }
    val year = data.years.firstOrNull { it.season == s.season } ?: data.years.firstOrNull()
    val scene: LazyListScope.() -> Unit = { sceneCard(vm, w, s.titleId, s.country, data) }
    if (year == null) { DetailPage(summary = scene) {}; return }
    val division = s.division.coerceIn(0, year.divisions - 1)
    val head = BookHead(data.years.map { it.season }, year.season, "Division", (1..year.divisions).map { "Division $it" }, division, { y, d -> vm.replace(Screen.Amateur(s.titleId, s.country, y, d)) }, scene)
    val real = year.real[division]
    if (real != null && real in w.comps.indices) { CompScreen(vm, w, real, head); return }
    BookPage(vm, w, BookKey(s.titleId, s.country, year.season, division), head, "${data.name} ${year.season}") { CompScreen(vm, it.world, it.compId, head) }
}

/** The years of the Continental Amateur Finals of a game: the continents played, and the finals your own club played in (real competitions). */
private class FinalsYears(val years: List<Int>, val real: Map<Pair<Int, String>, Int>)

/** A continent's Amateur Finals: the national champions, their groups and bracket, box scores and awards, by year. */
@Composable
internal fun AmateurFinalsScreen(vm: GameVm, w: World, s: Screen.AmateurFinals) {
    val t = Catalogue.get(s.titleId)
    val data = steadyReport(vm, w, "amf|${s.titleId}") {
        val years = w.amFinals.keys.filter { it.startsWith("${s.titleId}|") }.map { it.split('|') }.filter { it.last() in Amateur.CONTINENTS }.mapNotNull { it[1].toIntOrNull() }
        val real = w.comps.filter { it.titleId == s.titleId && it.teamIds.isNotEmpty() && it.defKey.startsWith("${s.titleId}:amfinals:") }.associate { (it.season to it.defKey.substringAfterLast(':')) to it.id }
        FinalsYears((years + real.keys.map { it.first }).distinct().sortedDescending(), real)
    }
    if (data == null) { DetailPage(summary = { item { Card { Note("The finals refresh when the simulation pauses.") } } }) {}; return }
    val year = s.season.takeIf { it in data.years } ?: data.years.firstOrNull()
    val title = "${t.short} ${s.continent} Amateur Finals"
    if (year == null) {
        DetailPage(summary = { item { Card(title) { Note("Every national amateur champion of the continent plays here in the first week of July; the first finals are on ${Dates.short(Amateur.finalsDay(w.season))}.") } } }) {}
        return
    }
    val conts = Amateur.CONTINENTS
    val head = BookHead(data.years, year, "Continent", conts, conts.indexOf(s.continent).coerceAtLeast(0), { y, c -> vm.replace(Screen.AmateurFinals(s.titleId, conts[c], y)) })
    data.real[year to s.continent]?.takeIf { it in w.comps.indices }?.let { CompScreen(vm, w, it, head); return }
    BookPage(vm, w, BookKey(s.titleId, s.continent, year, -1), head, "$title $year") { CompScreen(vm, it.world, it.compId, head) }
}

/** A match of an amateur season, with its box scores. */
@Composable
internal fun AmateurMatchScreen(vm: GameVm, w: World, s: Screen.AmateurMatch) =
    BookPage(vm, w, BookKey(s.titleId, s.place, s.season, s.division), null, "Match") { b ->
        if (b.world.fixtures.getOrNull(s.id) != null) MatchScreen(vm, b.world, s.id) else DetailPage(summary = { item { Card { Note("The match is not on the schedule any more.") } } }) {}
    }

/**
 * Somebody who played an amateur season and left the game without ever being scouted: there is no player's page in the career, only
 * what the season itself knows of them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AmateurPlayerScreen(vm: GameVm, w: World, s: Screen.AmateurPlayer) = BookPage(vm, w, BookKey(s.titleId, s.place, s.season, s.division), null, "Player") { b ->
    val bw = b.world
    val p = bw.players.getOrNull(s.id)
    if (p == null) { DetailPage(summary = { item { Card { Note("The player is not in this season any more.") } } }) {}; return@BookPage }
    val t = Catalogue.get(s.titleId)
    val c = b.comp
    val cs = c.pstats[s.id]
    // (What they played: the games of the season with this player, by character.)
    val games = remember(b, s.id) { b.records.values.sortedBy { it.day }.flatMap { r -> r.games.mapNotNull { g -> g.lines.firstOrNull { it.playerId == s.id }?.let { l -> Triple(r.fixtureId, l, l.team == g.winner) } } } }
    DetailPage(summary = {
        item {
            Passport("Amateur player", Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), portrait = { PlayerPic(p, if (arena) 96.dp else 72.dp) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    flag(p.nat).takeIf { it.isNotEmpty() }?.let { NationLink(t.id, p.nat, "$it ", size = 18.sp) }
                    Text(p.handle, color = Ui.text, fontWeight = FontWeight.Black, fontSize = if (arena) 24.sp else 20.sp)
                }
                OwnName(realName(p), 13)
                Row(verticalAlignment = Alignment.CenterVertically) { TitleTag(t.id); Text(t.role(p.mainRole).name, color = Ui.text, fontSize = 12.sp) }
                TeamChip(bw, p.teamId, vm, 18.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Muted("Age ${Dates.ageAt(p.birth, c.startDay)} then (born ${Dates.format(p.birth)}) · ", 12)
                    NationLink(t.id, p.nat, GameData.countries[p.nat]?.name ?: p.nat, Ui.accent, 12.sp)
                }
                Muted("Stopped playing as an amateur, before a professional club or a scout noticed them.", 11)
            }
        }
        if (cs != null && cs.gp > 0) item {
            fun avg(k: String) = t.statIndex[k]?.let { cs.v.getOrElse(it) { 0.0 } / cs.gp }
            Tiles(listOfNotNull(
                Tile("Games", "${cs.gp}", "${cs.w} won"),
                Tile("Win rate", "${dev.uem.em.core.percent(cs.w, cs.gp)}%"),
                Tile("Rating", "%.2f".format(cs.r / cs.gp)),
                avg("k")?.let { k -> Tile("K / D / A", "%.1f / %.1f / %.1f".format(k, avg("d") ?: 0.0, avg("a") ?: 0.0), "per game") },
                Tile("Series MVP", "${cs.m}"),
            ))
        }
    }) {
        item { Card("Season") { Row(verticalAlignment = Alignment.CenterVertically) { CompLink(bw, c.id, color = Ui.accent, weight = FontWeight.SemiBold) } } }
        val heroes = games.filter { it.second.charId.isNotEmpty() }.groupBy { it.second.charId }.entries.sortedByDescending { it.value.size }
        if (heroes.isNotEmpty()) item {
            Card("${t.charsLabel} played") {
                Table(listOf(Col("Name", 150.dp, false), Col("Games", 56.dp), Col("Won", 48.dp), Col("Rating", 60.dp)), heroes.size) { r, col ->
                    val (id, l) = heroes[r]
                    when (col) {
                        0 -> Row(verticalAlignment = Alignment.CenterVertically) { CharPic(id, t.charIndex[id]?.name ?: id, 22.dp); HGap(6); Text(t.charIndex[id]?.name ?: id, color = Ui.text, fontSize = 13.sp) }
                        1 -> Num("${l.size}")
                        2 -> Num("${l.count { it.third }}")
                        else -> Num("%.2f".format(l.sumOf { it.second.rating } / l.size))
                    }
                }
            }
        }
        val series = games.map { it.first }.distinct().mapNotNull { bw.fixtures.getOrNull(it) }
        if (series.isNotEmpty()) item { SectionLabel("Matches") }
        items(series.size, key = { "bm${series[it].id}" }) { FixtureRow(vm, bw, series[it]) }
        item { Gap(16) }
    }
}

/** Above a real amateur competition's page (your own club played there): the way to its other seasons and divisions. */
internal fun seasonsOf(w: World, c: dev.uem.em.model.Competition): Screen? {
    val at = c.defKey.split(':')
    if (at.size != 3 || at[0] != c.titleId) return null
    return when (at[1]) {
        "am" -> {
            val s = w.amScenes.getOrNull(Amateur.scene(w, c.titleId, at[2])) ?: return null
            Screen.Amateur(c.titleId, at[2], c.season, AmateurView.divisionOf(s, c, w.season))
        }
        "amfinals" -> Screen.AmateurFinals(c.titleId, at[2], c.season)
        "opencup" -> dev.uem.em.mgmt.OpenCups.yearOf(w, c)?.let { Screen.OpenCup(c.titleId, at[2], it) }
        else -> null
    }
}
