package dev.uem.em.ui

import dev.uem.em.model.gameAtMove

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.model.CompTier
import dev.uem.em.model.Transfer
import dev.uem.em.model.inSeason
import dev.uem.em.model.TransferLog
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Which split of a season a move belongs to: the window that leads into a split counts as that split (the
 * off-season before split 1 is split 1, the break between split 1 and split 2 is split 2), read from the
 * league events of the title (one league, or the title's top leagues).
 */
object TransferSplits {
    /** The last day of each split's league play (index 1..3); an unfinished split runs on (Int.MAX_VALUE), a missing one is -1. */
    fun ends(w: World, titleId: String, season: Int, leagueId: Int): IntArray {
        val out = IntArray(4) { -1 }
        for (c in w.comps) {
            if (c.titleId != titleId || c.season != season || c.tier != CompTier.LEAGUE || c.split !in 1..3) continue
            if (leagueId >= 0) { if (c.leagueId != leagueId) continue }
            else { val lg = w.leagues.getOrNull(c.leagueId) ?: continue; if (lg.tier != 1 || lg.academy) continue }
            val end = if (c.status != 2) Int.MAX_VALUE else if (c.endDay > 0) c.endDay else dev.uem.em.model.CompPacking.endDayOf(w, c)
            if (end > out[c.split]) out[c.split] = end
        }
        return out
    }

    /** The split (1..3) a move on [day] belongs to, from [ends] (0 when the season has no split events). */
    fun of(day: Int, ends: IntArray): Int {
        var last = 0
        for (k in 1..3) { if (ends[k] < 0) continue; last = k; if (day <= ends[k]) return k }
        return last
    }
}

/** How a move reads in the transfer history. */
fun transferKindLabel(x: Transfer): String = when (x.kind) {
    "transfer" -> "Transfer"
    "free agent" -> "Free agent signing"
    "signed" -> if (x.fromTeam < 0) "Free agent signing" else "Signing"
    "pre-contract" -> "Pre-contract (free)"
    "trial" -> "Trial"
    "loan" -> "Loan"
    "loan return" -> "Back from loan"
    "trade" -> "Trade"
    "promoted" -> "Promoted from the academy"
    "demoted" -> "Moved to the academy"
    "contract ended" -> "Contract ended → free agent"
    "released" -> "Released → free agent"
    "released (club relegated)" -> "Released (club relegated) → free agent"
    else -> x.kind.replaceFirstChar { it.uppercase() }
}

private val SPLITS = listOf("All splits", "Split 1", "Split 2", "Split 3")

/**
 * World → Transfers: every move of every season — transfers between clubs, free agents signing, contracts running
 * out and players released to free agency, loans, trades and academy promotions — by game, year, split and league.
 */
@Composable
fun TransfersScreen(vm: GameVm, w: World) {
    val titles = listOf<String?>(null) + Catalogue.IDS
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var season by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.season) }
    var split by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var leagueId by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
    val seasons = remember(vm.version) {
        val first = ((w.transfers as? TransferLog)?.firstSeason ?: w.transfers.minOfOrNull { it.season } ?: w.season).coerceAtMost(w.season)
        (w.season downTo first).toList()
    }
    // Leagues of the chosen game(s) that played in the chosen year (their name then), the top divisions first.
    val leagues = remember(title, season, vm.version) {
        val played = w.comps.asSequence().filter { it.season == season && it.leagueId >= 0 && it.tier == CompTier.LEAGUE }.map { it.leagueId }.toHashSet()
        w.leagues.filter { (title == null || it.titleId == title) && (it.id in played || (season == w.season && it.teamIds.isNotEmpty() && it.until == 0)) }
            .sortedWith(compareBy({ Catalogue.IDS.indexOf(it.titleId) }, { it.academy }, { it.tier }, { it.name }))
    }
    if (leagueId >= 0 && leagues.none { it.id == leagueId }) leagueId = -1
    val rows = report(vm,w,"transfers-$title-$season-$split-$leagueId") {
        // The clubs of the chosen league that season (its events' entrants and the clubs' own records).
        val members: Set<Int>? = if (leagueId < 0) null else HashSet<Int>().also { s ->
            for (c in w.comps) if (c.leagueId == leagueId && c.season == season) s.addAll(c.teamIds)
            for (t in w.teams) if (t.history.any { it.season == season && it.leagueId == leagueId && it.compId < 0 }) s.add(t.id)
            if (season == w.season) w.leagues.getOrNull(leagueId)?.let { s.addAll(it.teamIds) }
        }
        val ends = HashMap<String, IntArray>()
        val lgTitle = w.leagues.getOrNull(leagueId)?.titleId
        w.transfers.inSeason(season).filter { x ->
            if (x.playerId !in w.players.indices) return@filter false
            val game = x.gameAtMove(w)
            if (title != null && game != title) return@filter false
            if (members != null && x.fromTeam !in members && x.toTeam !in members) return@filter false
            if (split > 0) {
                val e = ends.getOrPut(game) { TransferSplits.ends(w, game, season, if (lgTitle == game) leagueId else -1) }
                if (TransferSplits.of(x.day, e) != split) return@filter false
            }
            true
        }.sortedWith(compareByDescending<Transfer> { it.day }.thenByDescending { it.fee }).toList()
    } ?: run {
        Note(if (vm.sim!=null) "Transfer history updates after simulation." else "Reading transfers…")
        return
    }
    Workspace(vm, "Transfer filters", "Transfer log", listOf(Screen.Players, Screen.Teams), .36f, summary = {
        item { Tabs(titles.map { it?.let { id -> Catalogue.get(id).short } ?: "All" }, titles.indexOf(title).coerceAtLeast(0)) { title = titles[it] } }
        item {
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Select("Year", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it] }
                Select("Split", SPLITS, split) { split = it }
                Select("League", listOf("All leagues") + leagues.map { if (title == null) "${Catalogue.get(it.titleId).short} · ${it.name}" else it.name }, leagues.indexOfFirst { it.id == leagueId } + 1) { leagueId = if (it == 0) -1 else leagues[it - 1].id }
            }
        }
        item {
            val moved = rows.count { it.fromTeam >= 0 && it.toTeam >= 0 }
            val freeIn = rows.count { it.fromTeam < 0 && it.toTeam >= 0 }
            val out = rows.count { it.toTeam < 0 }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Muted("%,d move%s · %,d between clubs · %,d free agents signed · %,d to free agency (contracts ended or released)".format(rows.size, if (rows.size == 1) "" else "s", moved, freeIn, out), 12)
            }
        }
    }) {
        if (rows.isEmpty()) item { Card { Note(if (w.transfers.isEmpty()) "No moves yet: the transfer history fills in as the seasons are played." else "No moves match.") } }
        items(rows) { x -> TransferRow(vm, w, x, showTitle = title == null) }
        item { Gap(24) }
    }
}

@Composable
private fun TransferRow(vm: GameVm, w: World, x: Transfer, showTitle: Boolean) {
    val p = w.players[x.playerId]
    val game = x.gameAtMove(w)
    val t = Catalogue.get(game)
    val roles = p.path?.gameChange?.takeIf { game == it.from }?.roles ?: p.roles
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.short(x.day), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(48.dp))
            flag(p.nat).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); Spacer(Modifier.width(3.dp)) }
            Column(Modifier.weight(1f)) { PlayerChip(p, vm, 20.dp) }
            if (showTitle) { TitleTag(game); Spacer(Modifier.width(6.dp)) }
            Instructions(roles.firstOrNull()?.let { t.role(it).short } ?: "", 11)
        }
        Row(Modifier.padding(start = 48.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                // (Two long names go on two lines, each of them whole.)
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    if (x.fromTeam >= 0) TeamChip(w, x.fromTeam, vm, 16.dp) else Text("Free agent", color = Ui.muted, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("  →  ", color = Ui.muted, fontSize = 13.sp)
                        if (x.toTeam >= 0) TeamChip(w, x.toTeam, vm, 16.dp) else Text("Free agency", color = Ui.loss, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Muted(transferKindLabel(x), 11)
            }
            if (x.fee > 0) Text(formatMoney(x.fee), color = Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
