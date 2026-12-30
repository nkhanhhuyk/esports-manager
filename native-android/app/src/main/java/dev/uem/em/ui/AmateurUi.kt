package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
                val leader: Side?, val champion: Side?, val championSeason: Int, val round: Int, val played: Boolean)
    /** [comp]: the finals as a competition, when a club you run plays in them (else -1). */
    class Final(val continent: String, val winner: Side?, val runnerUp: Side?, val entrants: Int, val five: List<Int>, val comp: Int = -1)
    class Board(val scenes: List<Scene>, val finals: List<Final>, val worldComp: Int, val proScore: Double)
    class Club(val index: Int, val name: String, val division: Int, val place: Int, val wins: Int, val losses: Int, val strength: Double, val titles: Int, val teamId: Int)
    class Prospect(val index: Int, val seed: Long, val first: String, val last: String, val handle: String, val nat: String, val birth: Int, val pid: Int, val role: String, val age: Int, val ca: Double, val pa: Double)
    /** A past season: the champion (with its record and line-up) and the runner-up. */
    class Past(val season: Int, val champion: Side, val wins: Int, val losses: Int, val runnerUp: Side?, val five: List<Amateur.Winner>)
    /** A season that has a page: its divisions, and those that were played for real (your own club was in them) with their competition. */
    class Year(val season: Int, val divisions: Int, val real: Map<Int, Int>)
    class Detail(val name: String, val status: Int, val since: Int, val leagueComp: Int, val score: Double, val streak: Int, val prestige: Double,
                 val clubs: Int, val proScore: Double, val pastTeams: Int, val cup: String, val years: List<Year>, val own: String, val ownComp: Int)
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
            val lead = if (season == w.season && s.status == AmScene.AMATEUR && s.round > 0) Amateur.standings(w, s).firstOrNull() else null
            // This season: the last champion until there is a leader. A season of the past: its own.
            val n = if (season >= w.season) s.past.size else (0 until s.past.size / 5).firstOrNull { s.past[it * 5] == season }?.let { it * 5 + 5 } ?: 0
            // (A season of the past shows the league as it was then: a scene may have turned professional since.)
            val then = season < w.season && n >= 5
            Scene(s.country, GameData.continentOf(s.country), if (then) Amateur.leagueName(s) else Amateur.name(w, s), s.status == AmScene.PRO && !then, proComp(w, s), Amateur.active(s).size, Amateur.divisions(s), s.score,
                side(s, lead), if (n >= 5) side(s, s.past[n - 4]) else null, if (n >= 5) s.past[n - 5] else 0, s.round, lead != null && Amateur.played(s))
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
        val clubs = Amateur.active(s)
        // The seasons somebody played in, from the clubs' own records, and the one that is on now.
        val divs = java.util.TreeMap<Int, Int>(reverseOrder())
        for (c in s.clubs) for (x in c.seasons) divs.merge(x.season, x.division + 1, ::maxOf)
        if (s.status == AmScene.AMATEUR && clubs.size >= 2) divs[w.season] = Amateur.divisions(s)
        val real = w.comps.filter { it.defKey == "$titleId:am:$country" && it.teamIds.isNotEmpty() }.groupBy { it.season }
        val own = if (s.leagueId >= 0) null else Amateur.ownLeague(w, s)
        return listOf(Detail(Amateur.leagueName(s), s.status, s.since, proComp(w, s), s.score, s.streak, s.prestige, clubs.size, Amateur.proScore(w, titleId),
            clubs.count { ci -> w.teams.getOrNull(s.clubs[ci].let { if (it.teamId >= 0) it.teamId else it.past })?.let { PastTeams.find(it) } != null },
            dev.uem.em.mgmt.OpenCups.name(w, s), divs.map { (y, n) -> Year(y, n, real[y].orEmpty().associate { divisionOf(s, it, w.season) to it.id }) },
            own?.short ?: "", own?.let { l -> w.comps.lastOrNull { it.leagueId == l.id }?.id } ?: -1))
    }

    /** The division a real competition of a scene was (from the season its clubs have on record; the running one from the scene). */
    fun divisionOf(s: AmScene, c: dev.uem.em.model.Competition, now: Int): Int =
        if (c.season == now) s.liveDiv.coerceAtLeast(0)
        else c.teamIds.firstNotNullOfOrNull { tid -> s.clubs.firstOrNull { it.teamId == tid || it.past == tid }?.seasons?.firstOrNull { it.season == c.season }?.division } ?: 0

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
            Prospect(i, pool.seed[i], first, last, handle, s.country, pool.birth[i], pool.pid[i].coerceAtLeast(-1), role(t.lineup.getOrNull(pool.role[i]) ?: t.lineup.first()), Dates.ageAt(pool.birth[i], w.day), Amateur.ca(w, pool, i), pool.pa[i].toDouble())
        }
        return Page(si, ci, s.country, Amateur.leagueName(s), plays, light, c.div, Amateur.divisions(s), if (plays) table(w, s).filter { it.division == c.div } else emptyList(), s.round, c.titles,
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

/** An amateur club's crest: its team's or, as long as nobody has opened its page, the one the page will show (its looks follow from its place in the scene). */
@Composable
internal fun ClubPic(w: World, si: Int, ci: Int, size: androidx.compose.ui.unit.Dp) {
    val s = w.amScenes.getOrNull(si) ?: return
    val c = s.clubs.getOrNull(ci) ?: return
    val team = w.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past)
    if (team != null) TeamPic(team, size)
    else MadeClubPic(remember(si, ci, c.name, c.short) { dev.uem.em.model.Org(-1, c.name, c.short, s.country, "").also { it.mark = Amateur.mark(s.titleId, si, ci) } }, size)
}

/** The club an unsigned player plays for: opens it. */
@Composable
internal fun AmateurHome(vm: GameVm, w: World, titleId: String, home: Amateur.Home, size: androidx.compose.ui.unit.Dp) {
    if (home.team >= 0) TeamChip(w, home.team, vm, size)
    else Text(home.name, color = Ui.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickable { w.amScenes.getOrNull(home.scene)?.let { openClub(vm, w, titleId, it.country, home.club) } })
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

/** A champion's line-up in position order: full players, prospects (tap: scouted) and, without a page, who stopped playing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FiveLine(vm: GameVm, w: World, titleId: String, five: List<Amateur.Winner>) = FlowRow(Modifier.padding(top = 2.dp)) {
    for (x in five) Box(Modifier.padding(end = 8.dp, bottom = 2.dp)) {
        val p = w.players.getOrNull(x.playerId)
        if (p != null) PlayerChip(p, vm, 18.dp)
        else Row(verticalAlignment = Alignment.CenterVertically, modifier = if (x.index >= 0) Modifier.clickable { scout(vm, w, titleId, x.index, x.seed) } else Modifier) {
            ProspectPic(w, titleId, x.seed, x.first, x.last, x.handle, x.nat, x.birth, 18.dp)
            HGap(7)
            Text(x.handle, color = if (x.index >= 0) Ui.text else Ui.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The picture of somebody who is no full player yet: the one of the page they get once it is opened, because an amateur's looks follow
 * from their number in the pool (see Player.look). The owner, 24 Dec 2026: "sometimes player pictures dont show up until i tap into the
 * player page and go back then it shows up".
 */
@Composable
internal fun ProspectPic(w: World, titleId: String, seed: Long, first: String, last: String, handle: String, nat: String, birth: Int, size: androidx.compose.ui.unit.Dp) {
    val p = remember(titleId, seed, handle, birth) { prospectStandIn(w, titleId, seed, first, last, handle, nat, birth) }
    PlayerPic(p, size)
}

/** Somebody of the amateur pool as far as their picture needs them (they are in no list of the career). */
internal fun prospectStandIn(w: World, titleId: String, seed: Long, first: String, last: String, handle: String, nat: String, birth: Int): dev.uem.em.model.Player =
    dev.uem.em.model.Player(-1, first, last, handle, if (birth > 0) birth else w.day - 22 * 365, nat, titleId, emptyList(), dev.uem.em.model.Skills(0), DoubleArray(0)).also { it.amSeed = seed; it.amateur = true }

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
            Muted("Every national amateur champion plays its continent's finals, which end on ${Dates.short(Amateur.finalsDay(season))}; the winners and runners-up go to the World Amateur Finals.", 11)
            Gap(4)
            for (f in data.finals) Row(Modifier.fillMaxWidth().then(if (f.comp >= 0 || f.winner != null) Modifier.clickable { vm.go(Screen.AmateurFinals(title, f.continent, season)) } else Modifier).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(f.continent, color = if (f.comp >= 0 || f.winner != null) Ui.accent else Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(104.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (f.winner == null) Note(if (f.comp >= 0) "in progress: your club plays there" else "not played yet", 12)
                else Column(Modifier.weight(1f)) {
                    SideLink(vm, w, title, f.winner, Ui.gold)
                    if (f.five.isNotEmpty()) FlowRow { for (pid in f.five) Box(Modifier.padding(end = 8.dp)) { PlayerChip(w.players[pid], vm, 16.dp) } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Muted("runner-up ", 11); SideLink(vm, w, title, f.runnerUp) }
                    Muted(count(f.entrants, "national champion"), 10)
                }
            }
            if (data.worldComp >= 0) { Gap(4); Row(verticalAlignment = Alignment.CenterVertically) { Muted("World final: ", 12); CompLink(w, data.worldComp, color = Ui.accent, weight = FontWeight.SemiBold, size = 12.sp) } }
        }
    }
    item(key = "am-continent") { Row(Modifier.padding(horizontal = 12.dp)) { Select("Continent", listOf("All continents") + Amateur.CONTINENTS, cont) { setCont(it) } } }
    val rows = data.scenes.filter { cont == 0 || it.continent == Amateur.CONTINENTS.getOrNull(cont - 1) }
    longCard("am", "National amateur leagues · ${rows.size}", rows.size, { rows[it].country }, head = {
        Muted("Scene score (0–100): two seasons at ${data.proScore.toInt()}+ with six clubs turn a scene professional (one at a time, three seasons apart; every scene that did raises the bar by three). Tap a league for its table, clubs and prospects.", 11)
    }) { i -> SceneRow(vm, w, title, season, rows[i], data.proScore) }
}

/** One country's amateur league in the list: its clubs, who leads or won, the scene's score. */
@Composable
private fun SceneRow(vm: GameVm, w: World, title: String, season: Int, r: AmateurView.Scene, proScore: Double) =
    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Amateur(title, r.country, if (season >= w.season) -1 else season)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(flag(r.country), fontSize = 16.sp)
        HGap(8)
        Column(Modifier.weight(1f)) {
            Text(r.name, color = if (r.pro) Ui.gold else Ui.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val size = count(r.clubs, "club") + if (r.divisions > 1) ", ${r.divisions} divisions" else ""
            when {
                r.pro -> Muted("$size · professional", 11)
                r.leader != null -> if (r.played) ClubLine(vm, w, title, "$size · champion ", r.leader, " ($season)") else ClubLine(vm, w, title, "$size · leader ", r.leader, " (round ${r.round})")
                r.champion != null -> ClubLine(vm, w, title, if (season >= w.season) "$size · champion " else "Champion ", r.champion, " (${r.championSeason})")
                season < w.season -> Muted("no amateur season in $season", 11)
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
        // (The columns of a professional roster, see TeamRoster: the position first, then the face, the handle and the name.)
        fun open(p: AmateurView.Prospect) { if (p.pid >= 0) vm.go(Screen.Player(p.pid)) else scout(vm, w, titleId, p.index, p.seed) }
        Table(listOf(Col("Pos", 46.dp, false), Col("Player", 160.dp, false), Col("Age", 36.dp), Col("Ability", 56.dp), Col("Growth", 62.dp, false)), rows.size, onRow = { open(rows[it]) }) { r, c ->
            val p = rows[r]
            when (c) {
                0 -> Text(p.role, color = Ui.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                1 -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { open(p) }) {
                    flag(p.nat).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); HGap(3) }
                    val full = w.players.getOrNull(p.pid)
                    if (full != null) PlayerPic(full, 24.dp) else ProspectPic(w, titleId, p.seed, p.first, p.last, p.handle, p.nat, p.birth, 24.dp)
                    HGap(7)
                    Column {
                        Text(p.handle, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        OwnName(if (GameData.isEastern(p.nat, p.last)) "${p.last} ${p.first}" else "${p.first} ${p.last}", 10)
                    }
                }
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

/** "Professional" or "Amateur": what a team is ("" for national teams and selections, another name of a club, and a team that plays nowhere now). */
internal fun standing(w: World, t: Team): String = when {
    t.nationalOf.isNotEmpty() || t.kind == PastTeams.ALIAS -> ""
    Amateur.leagueOf(w, t) != null || (t.active && t.kind.isNotEmpty()) -> "Amateur"
    t.active -> "Professional"
    else -> ""
}

/** Professional or amateur, as a small label under a club's name. */
@Composable
internal fun LevelTag(text: String) {
    if (text.isNotEmpty()) Text(text, color = if (text.startsWith("Prof")) Ui.accent else Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
        modifier = Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp)).background(if (text.startsWith("Prof")) Ui.accentSoft else Ui.goldSoft).padding(horizontal = 7.dp, vertical = 2.dp))
}

/** A team's strength in the lists:, or an amateur club's prospects. */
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

/** What the last tab of an amateur league says about the country's scene: its status, its score and how it turns professional. */
internal fun LazyListScope.sceneCard(vm: GameVm, w: World, titleId: String, country: String, data: AmateurView.Detail) = item(key = "am-scene") {
    Card(data.name) {
        KV("Game", Catalogue.get(titleId).name)
        KV("Status", when {
            data.status == AmScene.PRO -> "Professional since ${data.since}"
            data.leagueComp >= 0 -> "Amateur, below the professional league since ${data.since}"
            data.since > 0 -> "Amateur again since ${data.since}"
            else -> "Amateur"
        })
        KV("Clubs", "${data.clubs}" + if (data.pastTeams > 0) " · ${count(data.pastTeams, "real team")} of the past" else "")
        val league = if (data.leagueComp >= 0) data.leagueComp else data.ownComp
        if (league >= 0) KV("Professional league") { CompLink(w, league, color = Ui.accent, weight = FontWeight.SemiBold) }
        KV("Scene score", "%.0f / 100".format(data.score))
        if (data.own.isEmpty()) KV(if (data.leagueComp >= 0) "Seasons under ${Amateur.AMATEUR_SCORE.toInt()}" else "Seasons at ${data.proScore.toInt()}+", "${data.streak} of 2")
        KV("Amateur prestige", "%.1f".format(data.prestige))
        KV("Open cup") { Text(data.cup, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.OpenCup(titleId, country)) }) }
        Note("One round each Monday from February to June. Between divisions two clubs go up and two go down each season; the champion (of Division 1) plays the continental finals in July.", 11)
        Note("The score weighs the game's popularity in the country with this season's audience (30%), the economy (18%), the country's size (18%), " +
            "results at the continental and world amateur finals and wins over professional clubs in the open cup (14%), its biggest clubs' fans (12%) and money (8%). " +
            if (data.own.isNotEmpty()) "The country already has its professional league, the ${data.own}, so this one stays amateur."
            else "Two seasons in a row at ${data.proScore.toInt()} or more with six clubs or more turn the scene professional: its eight leading clubs sign their players and leave the amateur " +
                "competitions, and the others keep playing this league when there are five or more. A league that turned professional this way and stays under ${Amateur.AMATEUR_SCORE.toInt()} for two seasons becomes amateur again.", 11)
    }
}

/** No full player ID when this season was written. Open a current prospect, or show their surviving record. */
@Composable
internal fun ArchivedAmateur(vm: GameVm, w: World, title: String, year: Int, m: dev.uem.em.mgmt.AmateurAlumni.Member) {
    val (first, last, handle) = remember(w, title, m.seed) { Amateur.person(w, title, m.country, m.seed) }
    var expanded by remember(m.seed) { mutableStateOf(false) }
    val t = Catalogue.get(title)
    Row(Modifier.fillMaxWidth().clickable {
        val pool = w.prospects.firstOrNull { it.titleId == title }
        val index = if (pool == null) -1 else (0 until pool.size).firstOrNull { pool.seed[it] == m.seed } ?: -1
        if (index >= 0) scout(vm, w, title, index, m.seed) else expanded = !expanded
    }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t.role(m.role).short, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(40.dp))
        ProspectPic(w, title, m.seed, first, last, handle, m.country, m.birth, 22.dp)
        HGap(6)
        Column(Modifier.weight(1f)) {
            Text(handle, fontSize = 13.sp, color = Ui.accent)
            Text("${flag(m.country)} $first $last", fontSize = 11.sp, color = Ui.muted)
            if (expanded) {
                val age = if (m.birth != 0) " · age ${Dates.ageAt(m.birth, Dates.day(year, 12, 31))}" else ""
                Text("$year · ${t.role(m.role).name}$age", fontSize = 12.sp, color = Ui.text)
                Text("This player left the amateur pool before a full profile was recorded.", fontSize = 11.sp, color = Ui.muted)
            }
        }
    }
}

internal fun LazyListScope.notablePlayers(vm: GameVm, w: World, alumni: List<dev.uem.em.mgmt.AmateurAlumni.Pro>) {
    item(key = "alumni") {
        Card("Notable players") {
            Note("Players who reached a senior professional team after playing here, ranked by professional games. Academy and national appearances do not count.")
            if (alumni.isEmpty()) Note("No professional debuts found in the recorded line-ups yet.")
        }
    }
    for (a in alumni) item(key = "alumni-${a.player}") {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerChip(w.players[a.player], vm, 28.dp)
                HGap(12)
                Text(count(a.games, "pro game"), color = Ui.gold, fontSize = 12.sp)
            }
            KV("Played here", a.years.joinToString(", "))
            KV("Pro debut · ${a.debut}") { TeamLink(w, a.club, maxLines = 2, color = Ui.accent) }
        }
    }
}
