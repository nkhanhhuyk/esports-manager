package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import dev.uem.em.mgmt.Amateur
import dev.uem.em.model.AmScene
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * The national amateur leagues as the screens show them (the owner, 22 Dec 2026: every nation's amateur league in every
 * game, continental finals and a world final; Events → Amateur). Read while no simulation runs (see [report]).
 */
internal object AmateurView {
    class Scene(val country: String, val continent: String, val name: String, val pro: Boolean, val leagueComp: Int, val clubs: Int, val score: Double,
                val streak: Int, val leader: String, val leaderTeam: Int, val champion: String, val championTeam: Int, val championSeason: Int, val round: Int)
    class Side(val name: String, val country: String, val teamId: Int)
    class Final(val continent: String, val winner: Side?, val runnerUp: Side?, val entrants: Int)
    class Board(val scenes: List<Scene>, val finals: List<Final>, val worldComp: Int, val proScore: Double)
    class Club(val index: Int, val name: String, val teamId: Int, val wins: Int, val losses: Int, val strength: Double, val titles: Int, val founded: Int)
    class Prospect(val index: Int, val seed: Long, val name: String, val handle: String, val pid: Int, val role: String, val age: Int, val ca: Double, val pa: Double)
    /** A past season: the champion (with its record) and the runner-up; a team id each when the club has a full team. */
    class Past(val season: Int, val champion: String, val championTeam: Int, val wins: Int, val losses: Int, val runnerUp: String, val runnerTeam: Int)
    class Detail(val name: String, val status: Int, val since: Int, val leagueComp: Int, val score: Double, val streak: Int, val prestige: Double,
                 val clubs: List<Club>, val rosters: Map<Int, List<Prospect>>, val history: List<Past>, val round: Int, val rounds: Int, val proScore: Double)

    /** The professional league's latest competition (its page), or -1. */
    private fun proComp(w: World, s: AmScene): Int =
        if (s.leagueId < 0) -1 else w.comps.lastOrNull { it.leagueId == s.leagueId }?.id ?: -1

    fun board(w: World, titleId: String, season: Int): Board {
        val scenes = Amateur.scenes(w, titleId).map { si ->
            val s = w.amScenes[si]
            val lead = if (s.status == AmScene.AMATEUR && s.round > 0) Amateur.standings(w, s).firstOrNull() else null
            val n = s.past.size
            val champ = if (n >= 5) s.clubs.getOrNull(s.past[n - 4]) else null
            Scene(s.country, GameData.continentOf(s.country), Amateur.name(w, s), s.status == AmScene.PRO, proComp(w, s), Amateur.active(s).size, s.score, s.streak,
                lead?.let { s.clubs[it].name } ?: "", lead?.let { s.clubs[it].teamId } ?: -1, champ?.name ?: "", champ?.teamId ?: -1, if (n >= 5) s.past[n - 5] else 0, s.round)
        }
        fun side(v: String?): Side? {
            val parts = v?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 } ?: return null
            val s = w.amScenes.getOrNull(parts[0]) ?: return null
            val c = s.clubs.getOrNull(parts[1]) ?: return null
            return Side(c.name, s.country, c.teamId)
        }
        val finals = Amateur.CONTINENTS.map { cont ->
            val raw = w.amFinals["$titleId|$season|$cont"]
            if (raw == null) Final(cont, null, null, 0) else {
                val head = raw.substringBefore('\n').split(';').associate { it.substringBefore(':') to it.substringAfter(':', "") }
                Final(cont, side(head["W"]), side(head["R"]), head["N"]?.toIntOrNull() ?: 0)
            }
        }
        val world = w.comps.lastOrNull { it.season == season && it.defKey == "$titleId:amworld" }?.id ?: -1
        return Board(scenes, finals, world, Amateur.proScore(w, titleId))
    }

    fun detail(w: World, titleId: String, country: String): List<Detail> {
        val si = Amateur.scene(w, titleId, country)
        if (si < 0) return emptyList()
        val s = w.amScenes[si]
        val t = Catalogue.get(titleId)
        val pool = Amateur.pool(w, titleId)
        val order = Amateur.standings(w, s)
        val clubs = order.map { ci ->
            val c = s.clubs[ci]
            Club(ci, c.name, c.teamId, s.table.getOrElse(ci * 2) { 0 }, s.table.getOrElse(ci * 2 + 1) { 0 }, Amateur.strength(w, s, ci), c.titles, c.founded)
        }
        val rosters = order.associateWith { ci ->
            val c = s.clubs[ci]
            val team = w.teams.getOrNull(c.teamId)
            if (team != null) team.roster.mapNotNull { w.players.getOrNull(it) }.map { p ->
                Prospect(-1, 0L, "${p.first} ${p.last}", p.handle, p.id, t.roles.firstOrNull { it.id == p.mainRole }?.short ?: p.mainRole, Dates.ageAt(p.birth, w.day), p.ca, p.pa)
            } else c.roster.filter { it in 0 until pool.size }.map { i ->
                val (first, last, handle) = Amateur.person(w, pool, i)
                val roleId = t.lineup.getOrNull(pool.role[i]) ?: t.lineup.first()
                Prospect(i, pool.seed[i], "$first $last", handle, pool.pid[i].coerceAtLeast(-1), t.roles.firstOrNull { it.id == roleId }?.short ?: roleId,
                    Dates.ageAt(pool.birth[i], w.day), Amateur.ca(w, pool, i), pool.pa[i].toDouble())
            }.sortedBy { t.lineup.indexOf(t.roles.firstOrNull { r -> r.short == it.role }?.id ?: "") }
        }
        val history = (0 until s.past.size / 5).reversed().map { k ->
            val a = s.past.copyOfRange(k * 5, k * 5 + 5)
            val c = s.clubs.getOrNull(a[1]); val r = s.clubs.getOrNull(a[4])
            AmateurView.Past(a[0], c?.name ?: "—", c?.teamId ?: -1, a[2], a[3], r?.name ?: "", r?.teamId ?: -1)
        }
        val n = order.size
        val rounds = if (n < 2) 0 else 2 * ((if (n % 2 == 0) n else n + 1) - 1)
        return listOf(Detail(Amateur.name(w, s), s.status, s.since, proComp(w, s), s.score, s.streak, s.prestige, clubs, rosters, history, s.round, rounds, Amateur.proScore(w, titleId)))
    }
}

/** A potential band for an amateur (how much they may still grow), not the hidden number. */
private fun growth(ca: Double, pa: Double): String = when {
    pa - ca >= 15 -> "High"
    pa - ca >= 7 -> "Medium"
    else -> "Low"
}

/**
 * One line around a club's name. The name is a link once the club has a page; before that it is plain text (the row opens
 * the league) and not searched for names: "Harbour Falcons" linked its second half to the professional club Falcons.
 */
@Composable
private fun ClubLine(w: World, before: String, club: String, teamId: Int, after: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(before, color = Ui.muted, fontSize = 11.sp, maxLines = 1)
    if (teamId >= 0) TeamLink(w, teamId, color = Ui.accent, size = 11.sp, modifier = Modifier.weight(1f, fill = false))
    else Text(club, color = Ui.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
    Text(after, color = Ui.muted, fontSize = 11.sp, maxLines = 1)
}

@Composable
private fun SideLink(w: World, side: AmateurView.Side?, color: androidx.compose.ui.graphics.Color = Ui.text) {
    if (side == null) { Muted("—", 12); return }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(flag(side.country) + " ", fontSize = 12.sp)
        if (side.teamId >= 0) TeamLink(w, side.teamId, color = color, size = 12.sp, weight = FontWeight.SemiBold)
        else Text(side.name, color = color, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Events → Amateur: the game's national amateur leagues (by continent, biggest scenes first), the season's Continental
 * Amateur Finals and the World Amateur Finals.
 */
@Composable
internal fun AmateurBoard(vm: GameVm, w: World, title: String, season: Int) {
    val data = report(vm, w, "amboard|$title|$season") { AmateurView.board(w, title, season) }
    var cont by rememberSaveable { mutableStateOf(0) }
    val conts = listOf("All continents") + Amateur.CONTINENTS
    Column {
        when {
            data == null -> Card { Muted("The amateur leagues refresh when the simulation pauses.") }
            data.scenes.isEmpty() -> Card { Muted("The national amateur leagues start on the next day of the calendar.") }
            else -> {
                Card("Continental Amateur Finals $season") {
                    Muted("Every national amateur champion plays its continent's finals on ${Dates.short(Amateur.finalsDay(season))}; the winners and runners-up go to the World Amateur Finals.", 11)
                    Gap(4)
                    for (f in data.finals) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(f.continent, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(104.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (f.winner == null) Muted("not played yet", 12)
                        else Column(Modifier.weight(1f)) {
                            SideLink(w, f.winner, Ui.gold)
                            Row(verticalAlignment = Alignment.CenterVertically) { Muted("runner-up ", 11); SideLink(w, f.runnerUp) }
                            Muted("${f.entrants} national champions", 10)
                        }
                    }
                    if (data.worldComp >= 0) { Gap(4); Row(verticalAlignment = Alignment.CenterVertically) { Muted("World final: ", 12); CompLink(w, data.worldComp, color = Ui.accent, weight = FontWeight.SemiBold, size = 12.sp) } }
                }
                Row(Modifier.padding(horizontal = 12.dp)) { Select("Continent", conts, cont) { cont = it } }
                val rows = data.scenes.filter { cont == 0 || it.continent == conts[cont] }.sortedByDescending { it.score }
                Card("National amateur leagues · ${rows.size}") {
                    Muted("Scene score (0–100): two seasons at ${data.proScore.toInt()}+ with six clubs turn a scene professional (one at a time, three seasons apart; every scene that did raises the bar by three). Tap a league for its table, clubs and prospects.", 11)
                    for (r in rows) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Amateur(title, r.country)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(flag(r.country), fontSize = 16.sp)
                        HGap(8)
                        Column(Modifier.weight(1f)) {
                            Text(r.name, color = if (r.pro) Ui.gold else Ui.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            when {
                                r.pro -> Muted("${r.clubs} clubs · professional", 11)
                                r.leader.isNotEmpty() -> ClubLine(w, "${r.clubs} clubs · leader ", r.leader, r.leaderTeam, " (round ${r.round})")
                                r.champion.isNotEmpty() -> ClubLine(w, "${r.clubs} clubs · champion ", r.champion, r.championTeam, " (${r.championSeason})")
                                else -> Muted("${r.clubs} clubs · first season from February", 11)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Muted("Score", 10)
                            Text("%.0f".format(r.score), color = if (r.score >= data.proScore) Ui.win else Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** Tap a prospect: they become a full player (scouting, their page, signings) and their page opens. */
private fun scout(vm: GameVm, w: World, titleId: String, p: AmateurView.Prospect) {
    if (p.pid >= 0) { vm.go(Screen.Player(p.pid)); return }
    if (vm.sim != null || vm.busy != null) { vm.toast = "Scouting opens when the simulation pauses"; return }
    val pool = Amateur.pool(w, titleId)
    if (p.index !in 0 until pool.size || pool.seed[p.index] != p.seed) { vm.touch(); return }
    val player = Amateur.materialize(w, pool, p.index) ?: return
    vm.edit()
    vm.go(Screen.Player(player.id))
}

/** One country's amateur league in one game: status and score, this season's table, a club's roster, past champions. */
@Composable
internal fun AmateurScreen(vm: GameVm, w: World, titleId: String, country: String) {
    val data = report(vm, w, "am|$titleId|$country") { AmateurView.detail(w, titleId, country) }?.firstOrNull()
    var open by rememberSaveable(titleId, country) { mutableStateOf(-1) }
    val t = Catalogue.get(titleId)
    Workspace(vm, data?.name ?: "Amateur league", "Clubs and prospects", listOf(Screen.Comps, Screen.Circuits), summary = {
        if (data == null) item { Card { Muted("The league refreshes when the simulation pauses.") } }
        else {
            item {
                Card(data.name) {
                    KV("Game", t.name)
                    KV("Status", when {
                        data.status == AmScene.PRO -> "Professional since ${data.since}"
                        data.since > 0 -> "Amateur again since ${data.since}"
                        else -> "Amateur"
                    })
                    if (data.leagueComp >= 0) KV("Professional league") { CompLink(w, data.leagueComp, color = Ui.accent, weight = FontWeight.SemiBold) }
                    KV("Scene score", "%.0f / 100".format(data.score))
                    KV(if (data.status == AmScene.PRO) "Seasons under ${Amateur.AMATEUR_SCORE.toInt()}" else "Seasons at ${data.proScore.toInt()}+", "${data.streak} of 2")
                    KV("Amateur prestige", "%.1f".format(data.prestige))
                    Muted("The score weighs the game's popularity in the country with this season's audience (30%), the economy (18%), the country's size (18%), " +
                        "results at the continental and world amateur finals (14%), the clubs' fans (12%) and money (8%). Two seasons in a row at ${data.proScore.toInt()} or more " +
                        "with six clubs or more turn the scene professional (its clubs sign their players and leave the amateur competitions); a league that turned professional " +
                        "this way and stays under ${Amateur.AMATEUR_SCORE.toInt()} for two seasons becomes amateur again.", 11)
                }
            }
            item {
                Card("Table ${w.season}" + if (data.rounds > 0) " · round ${data.round} of ${data.rounds}" else "") {
                    if (data.status == AmScene.PRO) Muted("The scene is professional: its clubs play the league above.", 11)
                    Table(listOf(Col("Club", 150.dp, false), Col("W", 34.dp), Col("L", 34.dp), Col("Titles", 46.dp), Col("Strength", 60.dp)), data.clubs.size,
                        onRow = { open = if (open == data.clubs[it].index) -1 else data.clubs[it].index }, highlight = { data.clubs[it].index == open }) { r, c ->
                        val club = data.clubs[r]
                        when (c) {
                            0 -> if (club.teamId >= 0) TeamLink(w, club.teamId) else Text(club.name, color = Ui.accent, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            1 -> Num("${club.wins}")
                            2 -> Num("${club.losses}")
                            3 -> Num("${club.titles}")
                            else -> Ovr(club.strength)
                        }
                    }
                    Muted("Tap a club for its roster. One round each Monday from February to June; the champion plays the continental finals in July.", 11)
                }
            }
        }
    }) {
        if (data != null) {
            val club = data.clubs.firstOrNull { it.index == open }
            if (club != null) item {
                val rows = data.rosters[club.index].orEmpty()
                Card("${club.name} · roster", right = { Muted("since ${club.founded}", 11) }) {
                    Table(listOf(Col("Player", 150.dp, false), Col("Pos", 46.dp, false), Col("Age", 36.dp), Col("Ability", 56.dp), Col("Growth", 62.dp, false)), rows.size) { r, c ->
                        val p = rows[r]
                        when (c) {
                            0 -> if (p.pid >= 0) PlayerLink(w, p.pid)
                                else Column(Modifier.clickable { scout(vm, w, titleId, p) }) {
                                    Text(p.handle, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Muted(p.name, 10)
                                }
                            1 -> Muted(p.role, 12)
                            2 -> Num("${p.age}")
                            3 -> Ovr(p.ca)
                            else -> Muted(growth(p.ca, p.pa), 12)
                        }
                    }
                    Muted("Prospects are scouted when you tap them: they become full players with a page, and clubs can sign them. National teams call up a nation's best amateurs; the most promising ones are scouted each season.", 11)
                }
            }
            item {
                Card("Champions") {
                    if (data.history.isEmpty()) Muted("The first season ends on 30 June.", 12)
                    for (h in data.history.take(20)) KV("${h.season}") {
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (h.championTeam >= 0) TeamLink(w, h.championTeam, label = h.champion, color = Ui.gold, weight = FontWeight.SemiBold)
                                else Text(h.champion, color = Ui.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Muted("  ${h.wins}–${h.losses}", 12)
                            }
                            if (h.runnerUp.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                                Muted("runner-up ", 11)
                                if (h.runnerTeam >= 0) TeamLink(w, h.runnerTeam, label = h.runnerUp, size = 12.sp) else Muted(h.runnerUp, 12)
                            }
                        }
                    }
                }
            }
        }
    }
}
