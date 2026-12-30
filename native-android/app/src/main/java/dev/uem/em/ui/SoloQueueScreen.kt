package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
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
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.SoloQueue
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/** Solo queue ladders: every server of every game, with unsigned players for scouting. */
@Composable
fun SoloQueueScreen(vm: GameVm, w: World) {
    val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.firstOrNull()
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(mine ?: w.titles.first()) }
    var server by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var unsigned by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // The unsigned players of the live ladder in the order of what they would change in your lineup (see LineupFitUi).
    var fitting by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(false) }
    val lineup = lineupsOf(w, title).firstOrNull()
    // Two views: the live ladder (now), and the weekly history (a season, then one of its weeks: stored snapshots,
    // nothing is simulated again).
    var history by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // Seasons before last are packed (see SoloArchive): one season's weeks are read when it is picked.
    val seasons = (dev.uem.em.model.SoloArchive.seasons(w, title) + w.season).distinct().sortedDescending()
    var season by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(w.season) }
    val weeks = remember(title, season, vm.version) { dev.uem.em.model.SoloArchive.weeks(w, title, season).sortedByDescending { it.week } }
    var weekPick by androidx.compose.runtime.saveable.rememberSaveable(title, season) { androidx.compose.runtime.mutableStateOf(0) }
    val sel = weekPick.coerceIn(0, maxOf(0, weeks.size - 1))
    val snap = if (history) weeks.getOrNull(sel) else null
    val rows: List<Ladder> = remember(title, history, snap, vm.version) {
        if (!history) SoloQueue.ladder(w, title, null).map { Ladder(it, it.soloMmr, it.soloGames, it.soloWins, it.soloDelta, it.teamId, SoloQueue.server(w, it), true) }
        else if (snap == null) emptyList()
        else snap.ids.indices.map { i -> Ladder(w.players[snap.ids[i]], snap.mmr[i].toDouble(), snap.games[i], snap.wins[i], snap.delta[i].toDouble(), snap.teams[i], snap.server(i), false) }
    }
    val servers = remember(rows) { rows.groupingBy { it.server }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    val byFit = fitting && !history && lineup != null
    val book = if (byFit) fitBook(vm, w, lineup, "ladder-$title") { SoloQueue.ladder(w, title, null).asSequence().filter { it.teamId < 0 } } else null
    val list = remember(rows, server, unsigned, byFit, book) {
        val bySrv = if (server == null) rows else rows.filter { it.server == server }
        val placed = bySrv.withIndex()
        if (byFit) placed.filter { (book?.get(it.value.p.id)?.synergy ?: 0.0) > 0 }.sortedByDescending { book!![it.value.p.id]!!.synergy }.take(150)
        else placed.filter { !unsigned || it.value.team < 0 }.take(150)
    }
    // A tap shows the player's ranked games in a pop-up; their page is one tap further (the owner, 30 Dec 2026).
    var shown by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(-1) }
    if (shown in w.players.indices) SoloMatchesSheet(vm, w, shown) { shown = -1 }
    Workspace(vm, "Ladder filters", "Ranked players", listOf(Screen.Players, Screen.Rankings), .38f, summary = {
        item {
            Card("Solo queue") {
                Note("Ranked ladders of each game's servers. The ladder rewards mechanics and time spent queueing; teamwork, macro and shotcalling count for much more in professional play, so ladder stars are not always good professionals (and some strong professionals rank lower). Unsigned players near the top are worth scouting.", 11)
            }
            Tabs(w.titles.map { Catalogue.get(it).short }, w.titles.indexOf(title)) { title = w.titles[it]; server = null }
            Tabs(listOf("Live ladder", "Weekly history"), if (history) 1 else 0) { history = it == 1; server = null }
            if (history) {
                Row(Modifier.padding(horizontal = 12.dp)) {
                    Select("Year", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it]; server = null }
                    if (weeks.isNotEmpty()) Select("Week", weeks.map { "Week ${it.week} · ${Dates.short(it.day)}" }, sel) { weekPick = it; server = null }
                }
                if (snap != null) Aside("Week ${snap.week} of season ${snap.season} (${Dates.format(snap.day)}): the ladder as it stood that week — the top 60 and each server's top 10${if (snap.season < w.season - 1) " (older seasons keep their top 30)" else ""}. Teams as they were then.", 10)
                else Aside(if (season == w.season) "No week played yet this season: the first weekly ladder is kept on the first Monday." else "No weekly ladders were kept for $season (older save).", 10)
            } else Aside("The ladder now: ratings, this season's games and the change since last week.", 10, help = true)
            Tabs(listOf("All servers") + servers.take(12).map { GameData.regionShort(it) }, if (server == null) 0 else servers.indexOf(server) + 1) { server = if (it == 0) null else servers[it - 1] }
            Tabs(listOf("Everyone", "Unsigned only") + (if (lineup != null && !history) listOf("Unsigned for your lineup") else emptyList()), if (byFit) 2 else if (unsigned) 1 else 0) { unsigned = it == 1; fitting = it == 2 }
            if (byFit) Aside("Unsigned players, first those who would lift your lineup synergy most in their position. A player's page tells you what else would change.", 10, help = true)
        }
    }) {
        items(list, key = { it.value.p.id }) { (place, r) -> LadderRow(w, r, place + 1, book?.get(r.p.id)) { shown = r.p.id } }
        if (list.isEmpty()) item { Card { Note(if (byFit && book == null) "Reading the ladder…" else if (byFit) "No unsigned player on this ladder would lift your lineup." else if (history) "Nobody on this ladder that week." else "Nobody on this ladder yet: ratings appear after the first week of play.") } }
        item { Gap(16) }
    }
}

/** One ladder line: live (the player now) or from a weekly snapshot. */
private class Ladder(val p: Player, val mmr: Double, val games: Int, val wins: Int, val delta: Double, val team: Int, val server: String, val live: Boolean)

@Composable
private fun LadderRow(w: World, r: Ladder, place: Int, fit: dev.uem.em.sim.LineupFit.Change? = null, open: () -> Unit) {
    val p = r.p
    val t = Catalogue.get(p.titleId)
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$place", color = if (place <= 3) Ui.gold else Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
        PlayerPic(p, 26.dp, round = true); HGap(6)
        Column(Modifier.weight(1f)) {
            Text(p.handle, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val team = w.teams.getOrNull(r.team)
            Text(listOfNotNull(team?.short ?: if (p.amateur) "amateur · unsigned" else "unsigned", t.role(p.mainRole).short, "age ${Dates.ageAt(p.birth, w.day)}", GameData.countries[p.nat]?.name).joinToString(" · "),
                color = if (team == null) Ui.gold else Ui.muted, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (fit != null) Text("Synergy ${dev.uem.em.sim.LineupFit.percent(fit.synergy)} · team ${gainText(fit.strength)}" + (fit.covers?.let { " · brings ${it.lowercase()}" } ?: ""),
                color = fitColor(fit.synergy), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(SoloQueue.rank(p.titleId, r.mmr, place), color = Ui.text, fontSize = 11.sp, maxLines = 1)
            val wr = if (r.games > 0) " · ${dev.uem.em.core.percent(r.wins, r.games)}%" else ""
            val kda = if (r.live) SoloQueue.kdaText(p, short = true).let { if (it.isEmpty()) "" else " · $it" } else ""
            Text("${count(r.games, "game")}$wr$kda ${if (r.delta >= 1) "▲" else if (r.delta <= -1) "▼" else ""}", color = if (r.delta >= 1) Ui.win else if (r.delta <= -1) Ui.loss else Ui.muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun LadderHistory(vm: GameVm,w: World,p: Player) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(false) }
    Pill(if (open) "Close scouting record" else "Ladder scouting record") { open=!open }
    if (!open) return
    val seasons=(dev.uem.em.model.SoloArchive.seasons(w,p.titleId)+w.season).distinct().sortedDescending()
    var index by androidx.compose.runtime.remember(p.id,seasons) { androidx.compose.runtime.mutableIntStateOf(0) }
    SearchSelect("Peak season",seasons.map { it.toString() },index) { index=it }
    val season=seasons[index]
    val best=report(vm,w,"peak-${p.id}-$season") {
        dev.uem.em.mgmt.LadderScout.peak(w,p,season) ?: (0 to 0)
    }
    if (best!=null) Muted(if (best.first==0) "Outside the retained weekly lists." else "Best retained server rank #${best.first} · week ${best.second}")
    val t=dev.uem.em.titles.Catalogue.get(p.titleId)
    val pool=p.profChar.entries.sortedByDescending { it.value }.mapNotNull { t.charIndex[it.key]?.name }.take(5)
    if (pool.isNotEmpty()) NoNames { KV("Current comfort pool",pool.joinToString(" · ")) }
    val duels=p.path?.duels.orEmpty().filter { dev.uem.em.comp.Season.holds(w,season,it.day) }
    if (duels.isEmpty()) return
    Note("Individual challenges against professionals · separate from ranked totals")
    KV("Results","${count(duels.count { it.win }, "win")} from ${duels.size}")
    for (duel in duels.sortedByDescending { if(it.win) it.gap else Int.MIN_VALUE }.take(5)) {
        PlayerLink(w,duel.pro)
        val pick=t.charIndex[duel.pick]?.name.orEmpty()
        Instructions(listOf(dev.uem.em.core.Dates.format(duel.day),pick,if (duel.win) "Won" else "Lost",
            "Opponent rating ${dev.uem.em.core.plusMinus(duel.gap.toDouble(), 0)}").filter { it.isNotBlank() }.joinToString(" · "))
    }
}

/** A player's solo queue: rank, this season, history and how it compares with his professional level. */
@Composable
fun SoloQueueCard(vm: GameVm, w: World, p: Player) {
    if (p.soloMmr <= 0.0) return
    val server = SoloQueue.server(w, p)
    val place = remember(p.id, vm.version) { SoloQueue.ladder(w, p.titleId, server).indexOf(p) + 1 }
    Card("Solo queue", right = { Pill("Ladder") { vm.go(Screen.SoloQ) } }) {
        p.path?.breakout?.let { star ->
            KV("Ladder following",star.audience.toString())
            if (star.sponsorship>0) KV("Personal equipment deal · ${star.lastSeason}",dev.uem.em.core.formatMoney(star.sponsorship.toDouble()))
            if (star.offers.isNotEmpty()) {
                Note("Competing professional offers")
                for (club in star.offers) TeamLink(w,club)
            }
        }
        NoNames {
        KV("Rank", SoloQueue.rank(p.titleId, p.soloMmr, place))
        KV("Server", "${GameData.regionName(server)} · #$place")
        KV("This season", "${count(p.soloGames, "game")} · ${if (p.soloGames > 0) "${dev.uem.em.core.percent(p.soloWins, p.soloGames)}% wins" else "—"} · peak ${SoloQueue.rank(p.titleId, p.soloPeak)}")
        }
        SoloQueue.kdaText(p).takeIf { it.isNotEmpty() }?.let { KV("K / D / A per game", it) }
        KV("Last week", dev.uem.em.core.plusMinus(p.soloDelta, 0), if (p.soloDelta >= 0) Ui.win else Ui.loss)
        KV("Queue habits", when { p.soloGrind > 0.4 -> "grinds a lot"; p.soloGrind < -0.4 -> "rarely queues"; else -> "regular" })
        Muted(SoloQueue.comparison(w, p), 11)
        var games by androidx.compose.runtime.saveable.rememberSaveable(p.id) { mutableStateOf(false) }
        Gap(4)
        Pill("Matches, ${if (Catalogue.get(p.titleId).characters.isEmpty()) "maps" else Catalogue.get(p.titleId).charsLabel.lowercase()} and positions", Ui.accent) { games = true }
        if (games) SoloMatchesSheet(vm, w, p.id) { games = false }
        LadderHistory(vm,w,p)
        if (p.amateur) Text("Amateur: has never played professionally.", color = Ui.gold, fontSize = 11.sp)
        if (p.soloHistory.isNotEmpty()) {
            Gap(4)
            for (h in p.soloHistory.takeLast(5).reversed()) { val x = h.split('|'); if (x.size >= 5) Instructions("Season ${x[0]}: ${SoloQueue.rank(p.titleId, x[1].toDouble())} · ${count(x[2].toInt(), "game")} · ${dev.uem.em.core.percent(x[3].toInt(), x[2].toInt())}% · peak ${SoloQueue.rank(p.titleId, x[4].toDouble())}" +
                (if (x.size >= 8 && x[2].toInt() > 0 && x[6].toInt() + x[5].toInt() > 0) " · KDA %.2f".format((x[5].toDouble() + x[7].toDouble()) / maxOf(1.0, x[6].toDouble())) else ""), 10) }
        }
    }
}
