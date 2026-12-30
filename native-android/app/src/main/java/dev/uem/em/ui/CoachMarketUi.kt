package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.ordinal
import dev.uem.em.mgmt.CoachMarket
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.StaffMove
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** The parts of World → Transfers. */
internal val MOVERS = listOf("Players", "Coaches", "Under pressure", "Organisations")

private val WHO = listOf("Head coaches", "All coaches", "General managers", "Everybody")
private fun of(who: Int, role: String) = when (who) { 0 -> role == "head-coach"; 1 -> role in Staffing.COACHING; 2 -> role == "general-manager"; else -> true }

/**
 * Transfers → Coaches: who was bought out for how much, signed without a club, promoted, extended, sacked, or left when the contract ended, by game,
 * year, league, role and kind of move (mgmt.CoachMarket).
 */
@Composable
internal fun CoachMoves(vm: GameVm, w: World, head: @Composable () -> Unit) {
    val titles = listOf<String?>(null) + Catalogue.IDS
    var title by rememberSaveable { mutableStateOf<String?>(Follow.game(vm, w)) }
    var season by rememberSaveable { mutableIntStateOf(Dates.year(w.day)) }
    var who by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    var leagueId by rememberSaveable { mutableIntStateOf(-1) }
    val kinds = CoachMarket.KINDS.keys.toList()
    val seasons = remember(vm.version) { (Dates.year(w.day) downTo (w.staffMoves.firstOrNull()?.let { Dates.year(it.day) } ?: Dates.year(w.day))).toList() }
    val leagues = remember(title, season, vm.version) { TransferLeagues.of(w, title, season) }
    if (leagueId >= 0 && leagues.none { it.id == leagueId }) leagueId = -1
    val rows = steadyReport(vm, w, "coaches-$title-$season-$who-$kind-$leagueId") {
        val members = TransferLeagues.members(w, leagueId, season)
        w.staffMoves.filter { m ->
            Dates.year(m.day) == season && m.staffId in w.staff.indices && of(who, m.role) && (kind == 0 || m.kind == kinds[kind - 1]) &&
                (title == null || CoachMarket.title(w, m) == title) && (members == null || m.fromTeam in members || m.toTeam in members)
        }.sortedWith(compareByDescending<StaffMove> { it.day }.thenByDescending { it.fee }.thenByDescending { known(w, it) }.thenBy { it.staffId })
    }
    Workspace(vm, "Coaching market", "Coaches on the move", listOf(Screen.StaffDir, Screen.Teams), .36f, summary = {
        item { head() }
        item { Tabs(titles.map { it?.let { id -> Catalogue.get(id).short } ?: "All" }, titles.indexOf(title).coerceAtLeast(0)) { title = titles[it] } }
        item {
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Select("Year", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it] }
                Select("Who", WHO, who) { who = it }
                Select("Move", listOf("All moves") + kinds.map { CoachMarket.KINDS.getValue(it) }, kind) { kind = it }
                Select("League", listOf("All leagues") + leagues.map { if (title == null) "${Catalogue.get(it.titleId).short} · ${it.name}" else it.name }, leagues.indexOfFirst { it.id == leagueId } + 1) { leagueId = if (it == 0) -1 else leagues[it - 1].id }
            }
        }
        if (rows != null) item {
            fun n(k: String) = rows.count { it.kind == k }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Muted("${counted(rows.size, "move")} · ${n(CoachMarket.BOUGHT)} bought out" + rows.sumOf { it.fee }.let { if (it > 0) " for ${formatMoney(it)}" else "" } +
                    " · ${n(CoachMarket.SACKED)} sacked · ${counted(n(CoachMarket.ENDED), "contract")} ended · ${n(CoachMarket.EXTENDED)} extended", 12)
            }
        }
    }) {
        if (rows == null) item { Card { Note(if (vm.sim != null) "The coaching market updates after simulation." else "Reading moves…") } }
        else if (rows.isEmpty()) item { Card { Note(if (w.staffMoves.isEmpty()) "No moves yet: coaches are sacked, extended and signed as the seasons are played." else "No moves match.") } }
        else items(StaffMoves.lines(rows)) { x -> StaffMoveRow(vm, w, x, showTitle = title == null) }
        item { Gap(24) }
    }
}

/** How well known the bigger of a move's clubs is: half the world changes coaches on 1 January, and the big clubs come first. */
private fun known(w: World, m: StaffMove): Double = listOf(m.fromTeam, m.toTeam).maxOf { id ->
    w.teams.getOrNull(id)?.let { t -> w.orgs[t.orgId].rep - (if (t.parentId >= 0) 30 else 0) - 12 * ((w.leagues.getOrNull(t.leagueId)?.tier ?: 4) - 1) } ?: -100.0
}

/** One move: when, who, from where to where, what it was and what it cost. */
@Composable
private fun StaffMoveRow(vm: GameVm, w: World, x: StaffMoves.Line, showTitle: Boolean) {
    val m = x.move; val s = w.staff[m.staffId]; val game = CoachMarket.title(w, m)
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, if (arena) Ui.shape else RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.short(m.day), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(48.dp))
            StaffPic(s, 22.dp); HGap(6)
            flag(s.nat).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); Spacer(Modifier.width(3.dp)) }
            Column(Modifier.weight(1f)) { StaffChip(s, vm, bold = true); Muted(Staffing.roleLabel(m.role, game), 10) }
            if (showTitle) TitleTag(game)
        }
        Row(Modifier.padding(start = 48.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                FromTo(vm, w, m, x.left?.fromTeam ?: m.fromTeam)
                Muted((x.left?.let { CoachMarket.KINDS.getValue(it.kind) + ", then a " + StaffMoves.label(m).replaceFirstChar { c -> c.lowercase() } } ?: StaffMoves.label(m)), 11)
            }
            if (m.fee > 0) Text(formatMoney(m.fee), color = Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FromTo(vm: GameVm, w: World, m: StaffMove, from: Int = m.fromTeam) = FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
    if (from >= 0) TeamChip(w, from, vm, 16.dp) else Text("Without a club", color = Ui.muted, fontSize = 13.sp)
    if (from != m.toTeam) Row(verticalAlignment = Alignment.CenterVertically) {
        Text("  →  ", color = Ui.muted, fontSize = 13.sp)
        if (m.toTeam >= 0) TeamChip(w, m.toTeam, vm, 16.dp) else Text(if (m.kind == CoachMarket.RETIRED) "Retired" else "Without a club", color = Ui.loss, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

internal object StaffMoves {
    /** A line of the list. [left]: how the person left the last club, when that was on the same day. */
    class Line(val move: StaffMove, val left: StaffMove? = null)

    /** Somebody who left a club and signed for another on the same day (New Year) is one line. */
    fun lines(rows: List<StaffMove>): List<Line> {
        val signed = rows.filter { it.kind == CoachMarket.SIGNED }.associateBy { it.day to it.staffId }
        val exits = rows.filter { it.toTeam < 0 && it.kind != CoachMarket.RETIRED }.associateBy { it.day to it.staffId }
        return rows.mapNotNull { m ->
            if (m.toTeam < 0 && m.kind != CoachMarket.RETIRED && signed[m.day to m.staffId]?.toTeam?.let { it != m.fromTeam } == true) null
            else Line(m, exits[m.day to m.staffId].takeIf { m.kind == CoachMarket.SIGNED && it?.fromTeam != m.toTeam })
        }
    }

    fun label(m: StaffMove): String = (CoachMarket.KINDS[m.kind] ?: m.kind.replaceFirstChar { it.uppercase() }) + if (m.until > 0) " · until the end of ${m.until}" else ""
}

/** The leagues of a season's moves, for the players' list and the coaches'. */
internal object TransferLeagues {
    /** Leagues of the chosen game(s) that played in the chosen year (their name then), the top divisions first. */
    fun of(w: World, title: String?, season: Int): List<dev.uem.em.model.League> {
        val played = w.comps.asSequence().filter { it.season == season && it.leagueId >= 0 && it.tier == dev.uem.em.model.CompTier.LEAGUE }.map { it.leagueId }.toHashSet()
        return w.leagues.filter { (title == null || it.titleId == title) && (it.id in played || (season == w.season && it.teamIds.isNotEmpty() && it.until == 0)) }
            .sortedWith(compareBy({ Catalogue.IDS.indexOf(it.titleId) }, { it.academy }, { it.tier }, { it.name }))
    }

    /** The clubs of a league that season (its events' entrants and the clubs' own records); null: every league. */
    fun members(w: World, leagueId: Int, season: Int): Set<Int>? = if (leagueId < 0) null else HashSet<Int>().also { s ->
        for (c in w.comps) if (c.leagueId == leagueId && c.season == season) s.addAll(c.teamIds)
        for (t in w.teams) if (t.history.any { it.season == season && it.leagueId == leagueId && it.compId < 0 }) s.add(t.id)
        if (season == w.season) w.leagues.getOrNull(leagueId)?.let { s.addAll(it.teamIds) }
    }
}

// ------------------------------------------------------------------ who has to fear for the job

internal fun pressureColor(p: Int) = if (p < 42) Ui.win else if (p < 56) Ui.gold else Ui.loss

/** Transfers → Under pressure: the head coaches of a game's leagues, whoever is closest to being sacked first. */
@Composable
internal fun HotSeats(vm: GameVm, w: World, head: @Composable () -> Unit) {
    val titles = w.titles
    var title by rememberSaveable { mutableStateOf(Follow.game(vm, w)) }
    var tier by rememberSaveable { mutableIntStateOf(0) }
    val rows = steadyReport(vm, w, "seats-$title-$tier") { CoachMarket.seats(w, title, tier == 0) }
    Workspace(vm, "Coaching market", "Head coaches under pressure", listOf(Screen.StaffDir, Screen.Teams), .36f, summary = {
        item { head() }
        item { Tabs(titles.map { Catalogue.get(it).short }, titles.indexOf(title).coerceAtLeast(0)) { title = titles[it] } }
        item {
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) { Select("Leagues", listOf("Top leagues", "Lower leagues"), tier) { tier = it } }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Muted("A club judges its head coach by the last two months: the place in the league against what the line-up promises, how often it wins, and the titles of the last year. Whoever has been there for less than five months gets time.", 12)
            }
        }
    }) {
        if (rows == null) item { Card { Note(if (vm.sim != null) "Updates after simulation." else "Reading results…") } }
        else if (rows.isEmpty()) item { Card { Note(if (dev.uem.em.comp.Season.over(w)) "The season is over: the clubs decide on 1 January." else "Too few matches in the last two months to judge anybody.") } }
        else items(rows, key = { it.s.id }) { x -> SeatRow(vm, w, x) }
        item { Gap(24) }
    }
}

@Composable
private fun SeatRow(vm: GameVm, w: World, x: CoachMarket.Seat) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, if (arena) Ui.shape else RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StaffPic(x.s, 26.dp); HGap(8)
            Column(Modifier.weight(1f)) { StaffChip(x.s, vm, bold = true); TeamChip(w, x.team.id, vm, 16.dp) }
            Text(CoachMarket.security(x.pressure), color = pressureColor(x.pressure), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Gap(4)
        Bar(x.pressure.toDouble(), color = pressureColor(x.pressure))
        Gap(3)
        Muted(seatText(w, x), 11)
    }
}

/** "9th of 10, the line-up promises 4th · 3–9 in the last two months · in the job since 1 Jan 2027". */
internal fun seatText(w: World, x: CoachMarket.Seat): String = listOfNotNull(
    x.place.takeIf { it > 0 }?.let { "${ordinal(it)} of ${x.of} on current form, the line-up promises ${ordinal(x.should)}" },
    "${x.won}–${x.lost} in the last two months", if (x.titles > 0) "${counted(x.titles, "title")} in the last year" else null, "in the job since ${Dates.format(x.s.joinedDay)}").joinToString(" · ")

/** The coach page: how secure the job is and what a club would have to pay to get them. */
@Composable
internal fun CoachJob(vm: GameVm, w: World, s: dev.uem.em.model.Staff, team: Team) {
    val seat = steadyReport(vm, w, "seat-${s.id}") { listOfNotNull(CoachMarket.seat(w, s, team)) }?.firstOrNull()
    Card("The job") {
        KV("Contract", "until 31 December ${s.contractEnd}")
        KV("To buy them out", "about ${formatMoney(Staffing.compensation(w, s))}")
        if (seat != null) {
            KV("Position at the club") { Text(CoachMarket.security(seat.pressure), color = pressureColor(seat.pressure), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            Muted(seatText(w, seat), 11)
        }
        val last = remember(vm.version) { w.staffMoves.lastOrNull { it.staffId == s.id } }
        if (last != null) Muted("Last move: ${Dates.format(last.day)}, ${StaffMoves.label(last).replaceFirstChar { it.lowercase() }}" + (if (last.fee > 0) ", ${formatMoney(last.fee)} compensation" else "") + ".", 11)
    }
}

/** The club page's transfers tab: coaches and general managers who came and went in a season. */
@Composable
internal fun ClubStaffMoves(vm: GameVm, w: World, team: Team, season: Int) {
    val list = report(vm, w, "staffmoves-${team.id}-$season") { w.staffMoves.filter { (it.fromTeam == team.id || it.toTeam == team.id) && Dates.year(it.day) == season && it.staffId in w.staff.indices } } ?: return
    Card("Coaches and general managers · $season") {
        if (list.isEmpty()) { Note("Nobody came or went, and no contract was extended."); return@Card }
        for (m in list.sortedBy { it.day }) {
            val s = w.staff[m.staffId]; val comes = m.toTeam == team.id && m.fromTeam != team.id; val goes = m.fromTeam == team.id && m.toTeam != team.id
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                StaffPic(s, 22.dp); HGap(6)
                Column(Modifier.weight(1f)) {
                    StaffChip(s, vm, bold = true)
                    FlowRow(verticalArrangement = Arrangement.Center) {
                        Muted(Staffing.roleLabel(m.role, team.titleId), 11)
                        val other = if (comes) m.fromTeam else if (goes) m.toTeam else -1
                        if (other >= 0) { Muted(if (comes) " · from " else " · to ", 11); TeamLink(w, other, size = 11.sp, color = Ui.accent) }
                        Muted(" · ${StaffMoves.label(m).replaceFirstChar { it.lowercase() }} · ${Dates.format(m.day)}", 11)
                    }
                }
                Text(if (m.fee > 0) formatMoney(m.fee) else if (comes) "in" else if (goes) "out" else "", color = if (m.fee > 0) Ui.gold else if (comes) Ui.win else Ui.loss, fontSize = 12.sp)
            }
        }
    }
}
