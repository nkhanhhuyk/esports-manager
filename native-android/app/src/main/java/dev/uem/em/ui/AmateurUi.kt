package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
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
import dev.uem.em.data.GameData
import dev.uem.em.gen.PastTeams
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.AmScene
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * The national amateur leagues as the screens show them (the owner, 22 Dec 2026: every nation's amateur league in every
 * game, continental finals and a world final; Events → Amateur). Read while no simulation runs (see [report]).
 */
internal object AmateurView {
    /** A club: its place in the scene's list (the page opens from it) and its name. */
    class Side(val name: String, val country: String, val index: Int)
    class Scene(val country: String, val continent: String, val name: String, val pro: Boolean, val leagueComp: Int, val clubs: Int, val divisions: Int, val score: Double,
                val leader: Side?, val champion: Side?, val championSeason: Int, val round: Int)
    /** [comp]: the finals as a competition, when a club you run plays in them (else -1). */
    class Final(val continent: String, val winner: Side?, val runnerUp: Side?, val entrants: Int, val five: List<Int>, val comp: Int = -1)
    class Board(val scenes: List<Scene>, val finals: List<Final>, val worldComp: Int, val proScore: Double)
    class Club(val index: Int, val name: String, val division: Int, val place: Int, val wins: Int, val losses: Int, val strength: Double, val titles: Int, val teamId: Int)
    class Prospect(val index: Int, val seed: Long, val name: String, val handle: String, val pid: Int, val role: String, val age: Int, val ca: Double, val pa: Double)
    /** A past season: the champion (with its record and line-up) and the runner-up. */
    class Past(val season: Int, val champion: Side, val wins: Int, val losses: Int, val runnerUp: Side?, val five: List<Amateur.Winner>)
    class Detail(val name: String, val status: Int, val since: Int, val leagueComp: Int, val score: Double, val streak: Int, val prestige: Double,
                 val clubs: List<Club>, val divisions: Int, val history: List<Past>, val round: Int, val proScore: Double, val pastTeams: Int,
                 val live: Int, val liveDiv: Int, val results: List<List<Amateur.Series>>, val cup: String)
    /** An amateur club on its team page. [light]: it has no full team, its players are the game's amateur prospects. */
    class Page(val scene: Int, val club: Int, val country: String, val league: String, val plays: Boolean, val light: Boolean, val division: Int, val divisions: Int,
               val table: List<Club>, val round: Int, val titles: Int, val fans: Double, val strength: Double, val coach: String, val coachId: Int,
               val players: List<Prospect>, val seasons: List<dev.uem.em.model.AmClub.Season>)

    /** The professional league's latest competition (its page), or -1. */
    private fun proComp(w: World, s: AmScene): Int =
        if (s.leagueId < 0) -1 else w.comps.lastOrNull { it.leagueId == s.leagueId }?.id ?: -1

    fun board(w: World, titleId: String, season: Int): Board {
        fun side(s: AmScene, ci: Int?): Side? = ci?.let { s.clubs.getOrNull(it) }?.let { Side(it.name, s.country, ci) }
        val scenes = Amateur.scenes(w, titleId).map { si ->
            val s = w.amScenes[si]
            val lead = if (s.status == AmScene.AMATEUR && s.round > 0) Amateur.standings(w, s).firstOrNull() else null
            val n = s.past.size
            Scene(s.country, GameData.continentOf(s.country), Amateur.name(w, s), s.status == AmScene.PRO, proComp(w, s), Amateur.active(s).size, Amateur.divisions(s), s.score,
                side(s, lead), if (n >= 5) side(s, s.past[n - 4]) else null, if (n >= 5) s.past[n - 5] else 0, s.round)
        }
        fun side(v: String?): Side? {
            val parts = v?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 } ?: return null
            return side(w.amScenes.getOrNull(parts[0]) ?: return null, parts[1])
        }
        val finals = Amateur.CONTINENTS.map { cont ->
            val raw = w.amFinals["$titleId|$season|$cont"]
            val comp = Amateur.finals(w, titleId, season, cont)?.id ?: -1
            if (raw == null) Final(cont, null, null, 0, emptyList(), comp) else {
                val head = raw.substringBefore('\n').split(';').associate { it.substringBefore(':') to it.substringAfter(':', "") }
                Final(cont, side(head["W"]), side(head["R"]), head["N"]?.toIntOrNull() ?: 0, head["P"].orEmpty().split(',').mapNotNull { it.toIntOrNull() }.filter { it in 0 until w.players.size }, comp)
            }
        }
        val world = w.comps.lastOrNull { it.season == season && it.defKey == "$titleId:amworld" }?.id ?: -1
        return Board(scenes.sortedByDescending { it.score }, finals, world, Amateur.proScore(w, titleId))
    }

    /** The scene's clubs in table order, division by division. */
    private fun table(w: World, s: AmScene): List<Club> {
        val at = HashMap<Int, Int>()
        return Amateur.standings(w, s).map { ci ->
            val c = s.clubs[ci]
            Club(ci, c.name, c.div, at.merge(c.div, 1, Int::plus)!!, s.table.getOrElse(ci * 2) { 0 }, s.table.getOrElse(ci * 2 + 1) { 0 }, Amateur.strength(w, s, ci), c.titles, if (c.teamId >= 0) c.teamId else c.past)
        }
    }

    fun detail(w: World, titleId: String, country: String): List<Detail> {
        val si = Amateur.scene(w, titleId, country)
        if (si < 0) return emptyList()
        val s = w.amScenes[si]
        val history = (0 until s.past.size / 5).reversed().map { k ->
            val a = s.past.copyOfRange(k * 5, k * 5 + 5)
            AmateurView.Past(a[0], Side(s.clubs.getOrNull(a[1])?.name ?: "—", country, a[1]), a[2], a[3], s.clubs.getOrNull(a[4])?.let { Side(it.name, country, a[4]) }, Amateur.winners(w, s, k))
        }
        val clubs = table(w, s)
        return listOf(Detail(Amateur.name(w, s), s.status, s.since, proComp(w, s), s.score, s.streak, s.prestige, clubs, Amateur.divisions(s), history, s.round, Amateur.proScore(w, titleId),
            clubs.count { c -> w.teams.getOrNull(c.teamId)?.let { PastTeams.find(it) } != null },
            Amateur.live(w, s)?.takeIf { it.teamIds.isNotEmpty() }?.id ?: -1, s.liveDiv, if (s.status == AmScene.AMATEUR) (0 until Amateur.divisions(s)).map { Amateur.results(w, si, it) } else emptyList(), dev.uem.em.mgmt.OpenCups.name(w, s)))
    }

    /** What a club's team page shows of its amateur league (null: it never played there). */
    fun page(w: World, team: Team): Page? {
        val (si, ci) = Amateur.clubOf(w, team) ?: return null
        val s = w.amScenes[si]; val c = s.clubs[ci]
        val t = Catalogue.get(s.titleId)
        val pool = Amateur.pool(w, s.titleId)
        val plays = c.folded == 0 && s.status == AmScene.AMATEUR
        val light = plays && c.teamId < 0
        fun role(id: String) = t.roles.firstOrNull { it.id == id }?.short ?: id
        val players = if (!light) emptyList() else c.roster.filter { it in 0 until pool.size }.sortedWith(compareBy<Int> { pool.role[it] }.thenByDescending { Amateur.ca(w, pool, it) }).map { i ->
            val (first, last, handle) = Amateur.person(w, pool, i)
            Prospect(i, pool.seed[i], "$first $last", handle, pool.pid[i].coerceAtLeast(-1), role(t.lineup.getOrNull(pool.role[i]) ?: t.lineup.first()), Dates.ageAt(pool.birth[i], w.day), Amateur.ca(w, pool, i), pool.pa[i].toDouble())
        }
        return Page(si, ci, s.country, Amateur.name(w, s), plays, light, c.div, Amateur.divisions(s), if (plays) table(w, s).filter { it.division == c.div } else emptyList(), s.round, c.titles,
            c.fans, Amateur.strength(w, s, ci), if (light) Amateur.coach(w, si, ci) else "", c.coachId, players, c.seasons)
    }
}

/** A potential band for an amateur (how much they may still grow), not the hidden number. */
private fun growth(ca: Double, pa: Double): String = when {
    pa - ca >= 15 -> "High"
    pa - ca >= 7 -> "Medium"
    else -> "Low"
}

/** Opens an amateur club's team page (a made-up club gets its page the first time someone opens it). */
internal fun openClub(vm: GameVm, w: World, titleId: String, country: String, index: Int) {
    if (vm.sim != null || vm.busy != null) { vm.toast = "Amateur clubs open when the simulation pauses"; return }
    val si = Amateur.scene(w, titleId, country)
    val club = w.amScenes.getOrNull(si)?.clubs?.getOrNull(index) ?: return
    val before = w.teams.size
    val team = Amateur.clubRecord(w, si, index)
    if (w.teams.size > before) vm.edit()
    vm.go(Screen.Team(team.id))
}

/** One line around a club's name, which opens the club's page (the text is not searched for names: "Harbour Falcons" is not the professional club Falcons). */
@Composable
private fun ClubLine(vm: GameVm, w: World, titleId: String, before: String, club: AmateurView.Side, after: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(before, color = Ui.muted, fontSize = 11.sp, maxLines = 1)
    Text(club.name, color = Ui.accent, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).clickable { openClub(vm, w, titleId, club.country, club.index) })
    Text(after, color = Ui.muted, fontSize = 11.sp, maxLines = 1)
}

@Composable
private fun SideLink(vm: GameVm, w: World, titleId: String, side: AmateurView.Side?, color: androidx.compose.ui.graphics.Color = Ui.text) {
    if (side == null) { Muted("—", 12); return }
    Row(Modifier.clickable { openClub(vm, w, titleId, side.country, side.index) }, verticalAlignment = Alignment.CenterVertically) {
        Text(flag(side.country) + " ", fontSize = 12.sp)
        Text(side.name, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A champion's line-up in position order: full players with their picture, prospects by name (tap: scouted), who stopped playing by name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FiveLine(vm: GameVm, w: World, titleId: String, five: List<Amateur.Winner>) = FlowRow(Modifier.padding(top = 2.dp)) {
    for (x in five) Box(Modifier.padding(end = 8.dp)) {
        val p = w.players.getOrNull(x.playerId)
        when {
            p != null -> PlayerChip(p, vm, 18.dp)
            x.index >= 0 -> Text(x.handle, color = Ui.accent, fontSize = 13.sp, modifier = Modifier.clickable { scout(vm, w, titleId, x.index, x.seed) })
            else -> Text(x.handle, color = Ui.text, fontSize = 13.sp)
        }
    }
}

/**
 * Events → Amateur: the season's Continental Amateur Finals, the World Amateur Finals and the game's national amateur leagues
 * (by continent, biggest scenes first), each league a row of the page's own list ([longCard]). [data] is read by the page,
 * not in here: null while it is read for the first time.
 */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.amateurBoard(vm: GameVm, w: World, title: String, season: Int, data: AmateurView.Board?, cont: Int, setCont: (Int) -> Unit) {
    if (data == null) { item(key = "am-wait") { Card { Note(if (vm.sim != null) "The amateur leagues refresh when the simulation pauses." else "Reading the amateur leagues…") } }; return }
    if (data.scenes.isEmpty()) { item(key = "am-none") { Card { Note("The national amateur leagues start on the next day of the calendar.") } }; return }
    item(key = "am-finals") {
        Card("Continental Amateur Finals $season") {
            Muted("Every national amateur champion plays its continent's finals on ${Dates.short(Amateur.finalsDay(season))}; the winners and runners-up go to the World Amateur Finals.", 11)
            Gap(4)
            for (f in data.finals) Row(Modifier.fillMaxWidth().then(if (f.comp >= 0) Modifier.clickable { vm.go(Screen.Comp(f.comp)) } else Modifier).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(f.continent, color = if (f.comp >= 0) Ui.accent else Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(104.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (f.winner == null) Note(if (f.comp >= 0) "in progress: your club plays there" else "not played yet", 12)
                else Column(Modifier.weight(1f)) {
                    SideLink(vm, w, title, f.winner, Ui.gold)
                    if (f.five.isNotEmpty()) FlowRow { for (pid in f.five) Box(Modifier.padding(end = 8.dp)) { PlayerChip(w.players[pid], vm, 16.dp) } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Muted("runner-up ", 11); SideLink(vm, w, title, f.runnerUp) }
                    Muted("${f.entrants} national champions", 10)
                }
            }
            if (data.worldComp >= 0) { Gap(4); Row(verticalAlignment = Alignment.CenterVertically) { Muted("World final: ", 12); CompLink(w, data.worldComp, color = Ui.accent, weight = FontWeight.SemiBold, size = 12.sp) } }
        }
    }
    item(key = "am-continent") { Row(Modifier.padding(horizontal = 12.dp)) { Select("Continent", listOf("All continents") + Amateur.CONTINENTS, cont) { setCont(it) } } }
    val rows = data.scenes.filter { cont == 0 || it.continent == Amateur.CONTINENTS.getOrNull(cont - 1) }
    longCard("am", "National amateur leagues · ${rows.size}", rows.size, { rows[it].country }, head = {
        Muted("Scene score (0–100): two seasons at ${data.proScore.toInt()}+ with six clubs turn a scene professional (one at a time, three seasons apart; every scene that did raises the bar by three). Tap a league for its table, clubs and prospects.", 11)
    }) { i -> SceneRow(vm, w, title, rows[i], data.proScore) }
}

/** One country's amateur league in the list: its clubs, who leads or won, the scene's score. */
@Composable
private fun SceneRow(vm: GameVm, w: World, title: String, r: AmateurView.Scene, proScore: Double) =
    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Amateur(title, r.country)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(flag(r.country), fontSize = 16.sp)
        HGap(8)
        Column(Modifier.weight(1f)) {
            Text(r.name, color = if (r.pro) Ui.gold else Ui.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val size = count(r.clubs, "club") + if (r.divisions > 1) ", ${r.divisions} divisions" else ""
            when {
                r.pro -> Muted("$size · professional", 11)
                r.leader != null -> ClubLine(vm, w, title, "$size · leader ", r.leader, " (round ${r.round})")
                r.champion != null -> ClubLine(vm, w, title, "$size · champion ", r.champion, " (${r.championSeason})")
                else -> Muted("$size · first season from February", 11)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("Score", color = Ui.muted, fontSize = 10.sp) // the word, not the coach called Score
            Text("%.0f".format(r.score), color = if (r.score >= proScore) Ui.win else Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }

/** Tap a prospect: they become a full player (scouting, their page, signings) and their page opens. */
private fun scout(vm: GameVm, w: World, titleId: String, index: Int, seed: Long) {
    if (vm.sim != null || vm.busy != null) { vm.toast = "Scouting opens when the simulation pauses"; return }
    val pool = Amateur.pool(w, titleId)
    if (index !in 0 until pool.size || pool.seed[index] != seed) { vm.touch(); return }
    val player = Amateur.materialize(w, pool, index) ?: return
    vm.edit()
    vm.go(Screen.Player(player.id))
}

/** An amateur club's players: prospects, scouted when you tap them. */
@Composable
internal fun AmateurRoster(vm: GameVm, w: World, titleId: String, page: AmateurView.Page) {
    val rows = page.players
    Card("Roster (${rows.size})") {
        Table(listOf(Col("Player", 150.dp, false), Col("Pos", 46.dp, false), Col("Age", 36.dp), Col("Ability", 56.dp), Col("Growth", 62.dp, false)), rows.size) { r, c ->
            val p = rows[r]
            when (c) {
                0 -> if (p.pid >= 0) PlayerLink(w, p.pid)
                    else Column(Modifier.clickable { scout(vm, w, titleId, p.index, p.seed) }) {
                        Text(p.handle, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        OwnName(p.name, 10)
                    }
                1 -> Muted(p.role, 12)
                2 -> Num("${p.age}")
                3 -> Ovr(p.ca)
                else -> Muted(growth(p.ca, p.pa), 12)
            }
        }
        if (page.coach.isNotEmpty()) { Gap(4); KV("Head coach") { CoachLink(vm, w, page) } }
        Note("Amateurs without a contract. Tap a prospect to scout them: they become a full player with a page, and clubs can sign them. National teams call up a nation's best amateurs; the most promising ones are scouted each season.", 11)
    }
}

/** The head coach of an amateur club (their page is made the first time someone opens it). */
@Composable
internal fun CoachLink(vm: GameVm, w: World, page: AmateurView.Page) =
    if (page.coachId in w.staff.indices) StaffChip(w.staff[page.coachId], vm, bold = true)
    else Text(page.coach, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
        if (vm.sim != null || vm.busy != null) vm.toast = "The coach's page opens when the simulation pauses"
        else Amateur.coachRecord(w, page.scene, page.club)?.let { vm.edit(); vm.go(Screen.Staff(it.id)) }
    })

/** The table of one division, with the clubs that go up (green) and down (red); [mine] stands out. */
@Composable
internal fun DivisionTable(vm: GameVm, w: World, titleId: String, country: String, clubs: List<AmateurView.Club>, divisions: Int, mine: Int = -1) {
    val division = clubs.firstOrNull()?.division ?: 0
    // (As the next season's draw moves them: see Amateur.MOVES.)
    val up = if (division > 0) minOf(Amateur.MOVES, clubs.size / 2) else 0
    val down = if (division < divisions - 1) minOf(Amateur.MOVES, clubs.size / 2) else 0
    Table(listOf(Col("#", 28.dp), Col("Club", 150.dp, false), Col("W", 34.dp), Col("L", 34.dp), Col("Titles", 46.dp), Col("Strength", 60.dp)), clubs.size,
        onRow = { openClub(vm, w, titleId, country, clubs[it].index) }, highlight = { clubs[it].index == mine }) { r, c ->
        val club = clubs[r]
        when (c) {
            0 -> Num("${club.place}", if (club.place <= up) Ui.win else if (club.place > clubs.size - down) Ui.loss else if (division == 0 && club.place == 1) Ui.gold else Ui.muted, bold = true)
            1 -> Text(club.name, color = Ui.accent, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            2 -> Num("${club.wins}")
            3 -> Num("${club.losses}")
            4 -> Num("${club.titles}", if (club.titles > 0) Ui.gold else Ui.muted)
            else -> Ovr(club.strength)
        }
    }
}

/** The division an amateur club plays in, on its page. */
@Composable
internal fun AmateurTable(vm: GameVm, w: World, titleId: String, page: AmateurView.Page) {
    if (page.table.isEmpty()) return
    val rounds = Amateur.rounds(page.table.size)
    Card(page.league, onTitle = { vm.go(Screen.Amateur(titleId, page.country)) },
        right = { Muted(listOfNotNull(if (page.divisions > 1) "Division ${page.division + 1}" else null, if (page.round > 0) "round ${minOf(page.round, rounds)} of $rounds" else null).joinToString(" · "), 11) }) {
        DivisionTable(vm, w, titleId, page.country, page.table, page.divisions, page.club)
    }
}

/** What an amateur club's page shows instead of a professional team's numbers. */
@Composable
internal fun AmateurTiles(w: World, page: AmateurView.Page) {
    val row = page.table.firstOrNull { it.index == page.club }
    Tiles(listOf(
        Tile("Strength", dev.uem.em.sim.Scale.text(page.strength, 1), color = OvrStyle.color(page.strength)),
        Tile("Place", row?.let { "#${it.place}" } ?: "—", if (page.divisions > 1) "Division ${page.division + 1} of ${page.divisions}" else "one division"),
        Tile("Season ${w.season}", row?.let { "${it.wins}–${it.losses}" } ?: "—", "won–lost"),
        Tile("Players", "${page.players.size}", "without a contract"),
        Tile("Supporters", "%,.0f".format(page.fans)),
        Tile("Amateur titles", "${page.titles}", color = if (page.titles > 0) Ui.gold else Ui.text),
    ))
}

/** Where a team plays, in a word or two: its league, its country's amateur league, or nowhere now. */
internal fun whereabouts(w: World, t: Team): String = when {
    t.leagueId in w.leagues.indices -> w.leagues[t.leagueId].short
    t.kind == PastTeams.ALIAS -> "another name"
    t.nationalOf.isNotEmpty() -> "—"
    Amateur.leagueOf(w, t) != null || (t.active && (t.kind == Circuits.AMATEUR || t.kind == Circuits.COUNTRY)) -> "amateur"
    t.active && t.kind == Circuits.COLLEGIATE -> "university"
    t.active -> "no league"
    else -> "inactive"
}

/** A team's strength in the lists: a full team's lineup, or an amateur club's prospects. */
internal fun strengthOf(w: World, t: Team): Double =
    if (t.active || t.roster.isNotEmpty()) dev.uem.em.sim.Lineups.strength(w, t) else Amateur.placeOf(w, t)?.let { (si, ci) -> Amateur.strength(w, w.amScenes[si], ci) } ?: 0.0

/** An amateur club's seasons in its country's league, on the History tab of its page. */
@Composable
internal fun AmateurSeasons(page: AmateurView.Page) {
    if (page.seasons.isEmpty() && page.titles == 0) return
    Card(page.league, right = { if (page.titles > 0) Text(count(page.titles, "title"), color = Ui.gold, fontSize = 12.sp) }) {
        if (page.seasons.isEmpty()) { Note("First season in progress."); return@Card }
        val rows = page.seasons.reversed()
        Table(listOf(Col("Season", 56.dp, false), Col("Division", 66.dp), Col("Place", 48.dp), Col("W-L", 56.dp)), rows.size) { r, c ->
            val s = rows[r]
            when (c) {
                0 -> Num("${s.season}")
                1 -> Num("${s.division + 1}")
                2 -> Num("#${s.place}", if (s.division == 0 && s.place == 1) Ui.gold else Ui.text, bold = true)
                else -> Num("${s.wins}-${s.losses}")
            }
        }
    }
}

/** A division's results, round by round (the latest first). */
@Composable
private fun RoundResults(vm: GameVm, w: World, titleId: String, country: String, clubs: List<AmateurView.Club>, results: List<Amateur.Series>) {
    val rounds = results.map { it.round }.distinct().sortedDescending()
    var at by rememberSaveable(titleId, country) { mutableStateOf(0) }
    val round = rounds.getOrElse(at) { rounds.first() }
    val names = remember(clubs) { clubs.associate { it.index to it.name } }
    Card("Results") {
        if (rounds.size > 1) Select("Round", rounds.map { "Round ${it + 1}" }, rounds.indexOf(round)) { at = it }
        for (s in results) if (s.round == round) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(names[s.a] ?: "—", color = if (s.wonA > s.wonB) Ui.text else Ui.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.weight(1f).clickable { openClub(vm, w, titleId, country, s.a) })
            Text("  ${s.wonA}–${s.wonB}  ", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(names[s.b] ?: "—", color = if (s.wonB > s.wonA) Ui.text else Ui.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable { openClub(vm, w, titleId, country, s.b) })
        }
    }
}

/** One country's amateur league in one game: status and score, this season's divisions, the champions with their line-ups. */
@Composable
internal fun AmateurScreen(vm: GameVm, w: World, titleId: String, country: String) {
    val data = report(vm, w, "am|$titleId|$country") { AmateurView.detail(w, titleId, country) }?.firstOrNull()
    var division by rememberSaveable(titleId, country) { mutableStateOf(0) }
    val t = Catalogue.get(titleId)
    Workspace(vm, data?.name ?: "Amateur league", "Champions", listOf(Screen.Comps, Screen.Circuits), summary = {
        if (data == null) item { Card { Note("The league refreshes when the simulation pauses.") } }
        else {
            item {
                Card(data.name) {
                    KV("Game", t.name)
                    KV("Status", when {
                        data.status == AmScene.PRO -> "Professional since ${data.since}"
                        data.leagueComp >= 0 -> "Amateur, below the professional league since ${data.since}"
                        data.since > 0 -> "Amateur again since ${data.since}"
                        else -> "Amateur"
                    })
                    KV("Clubs", "${data.clubs.size}" + if (data.pastTeams > 0) " · ${count(data.pastTeams, "real team")} of the past" else "")
                    if (data.leagueComp >= 0) KV("Professional league") { CompLink(w, data.leagueComp, color = Ui.accent, weight = FontWeight.SemiBold) }
                    KV("Scene score", "%.0f / 100".format(data.score))
                    KV(if (data.leagueComp >= 0) "Seasons under ${Amateur.AMATEUR_SCORE.toInt()}" else "Seasons at ${data.proScore.toInt()}+", "${data.streak} of 2")
                    KV("Amateur prestige", "%.1f".format(data.prestige))
                    KV("Open cup") { Text(data.cup, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.OpenCup(titleId, country)) }) }
                    Note("The score weighs the game's popularity in the country with this season's audience (30%), the economy (18%), the country's size (18%), " +
                        "results at the continental and world amateur finals and wins over professional clubs in the open cup (14%), its biggest clubs' fans (12%) and money (8%). Two seasons in a row at ${data.proScore.toInt()} or more " +
                        "with six clubs or more turn the scene professional: its eight leading clubs sign their players and leave the amateur competitions, and the others keep playing " +
                        "this league when there are five or more. A league that turned professional this way and stays under ${Amateur.AMATEUR_SCORE.toInt()} for two seasons becomes amateur again.", 11)
                }
            }
            item {
                val shown = division.coerceIn(0, data.divisions - 1)
                val clubs = data.clubs.filter { it.division == shown }
                val rounds = Amateur.rounds(clubs.size)
                Card("Table ${w.season}" + if (rounds > 0 && data.status == AmScene.AMATEUR) " · round ${minOf(data.round, rounds)} of $rounds" else "") {
                    if (data.status == AmScene.PRO) Note("The scene is professional: its clubs play the league above.", 11)
                    if (data.divisions > 1) Select("Division", (1..data.divisions).map { "Division $it" }, shown) { division = it }
                    if (data.live >= 0 && shown == data.liveDiv) Row(verticalAlignment = Alignment.CenterVertically) { Muted("Your club's division: ", 12); CompLink(w, data.live, color = Ui.accent, weight = FontWeight.SemiBold, size = 12.sp, label = "fixtures, results and statistics") }
                    DivisionTable(vm, w, titleId, country, clubs, data.divisions)
                    Note("Tap a club for its page: players, coach, seasons. One round each Monday from February to June; " + (if (data.divisions > 1)
                        "two clubs go up (green) and two go down (red) between the divisions each season, and the champion of Division 1 plays the continental finals in July." else "the champion plays the continental finals in July."), 11)
                }
            }
            val results = data.results.getOrNull(division.coerceIn(0, data.divisions - 1)).orEmpty()
            if (results.isNotEmpty() && !(data.live >= 0 && division.coerceIn(0, data.divisions - 1) == data.liveDiv)) item { RoundResults(vm, w, titleId, country, data.clubs, results) }
        }
    }) {
        if (data != null) {
            item { SectionLabel("Champions") }
            if (data.history.isEmpty()) item { Card { Note("The first season ends on 30 June.", 12) } }
            items(data.history.size, key = { "amy${data.history[it].season}" }) { i ->
                val h = data.history[i]
                Card("${h.season}", right = { Muted("${h.wins}–${h.losses}", 12) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🏆 ", fontSize = 13.sp)
                        Text(h.champion.name, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).clickable { openClub(vm, w, titleId, country, h.champion.index) })
                    }
                    h.runnerUp?.let { r -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Muted("runner-up ", 11)
                        Text(r.name, color = Ui.accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).clickable { openClub(vm, w, titleId, country, r.index) })
                    } }
                    if (h.five.isNotEmpty()) FiveLine(vm, w, titleId, h.five)
                }
            }
        }
    }
}
