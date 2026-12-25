package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.LineupFit

// What a player would change in your lineup, wherever you look for players (the owner, 24 Dec 2026: "sort the transfer list and
// scouting results by how much a player would lift your lineup synergy"; see sim.LineupFit): the market's columns and card, a card
// on the player's page, the scouts' reports, the solo queue ladders and the transfer planner.

/** Your lineups of a game, the first team's before the second team's. */
internal fun lineupsOf(w: World, titleId: String): List<Team> =
    w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().map { w.teams[it] }.filter { it.active && it.titleId == titleId && it.roster.isNotEmpty() }.sortedBy { if (it.parentId < 0) 0 else 1 }

/** What each player of a list would change in one lineup ([fit] null: the game has not worked out its first synergy reference yet). */
internal class FitBook(val fit: LineupFit?, private val by: Map<Int, LineupFit.Change>) {
    operator fun get(id: Int): LineupFit.Change? = by[id]
}

/** Read off the main thread; null while it is read or a simulation runs, and without a [team]. [what] names the list. */
@Composable
internal fun fitBook(vm: GameVm, w: World, team: Team?, what: String, people: () -> Sequence<Player>): FitBook? =
    if (team == null) null else report(vm, w, "fit|${team.id}|$what") {
        val fit = LineupFit.of(w, team)
        FitBook(fit, if (fit == null) emptyMap() else people().mapNotNull { p -> fit.change(p)?.let { p.id to it } }.toMap())
    }

internal fun fitColor(v: Double): Color = if (v >= 0.05) Ui.win else if (v <= -0.05) Ui.loss else Ui.muted

/** A change of team strength: "+1.3". */
internal fun gainText(v: Double): String = "%+.1f".format(v).let { if (it == "-0.0" || it == "+0.0") "0.0" else it }

/** The columns of a list of players: how much your lineup's synergy would change, what they bring, the gain in all. */
internal fun fitColumns(book: FitBook?): List<SCol<Player>> = listOf(
    SCol("Synergy", 60.dp, key = { book?.get(it.id)?.synergy }) { p -> book?.get(p.id).let { c -> Num(c?.let { LineupFit.percent(it.synergy) } ?: "—", c?.let { fitColor(it.synergy) } ?: Ui.muted) } },
    SCol("Team", 46.dp, key = { book?.get(it.id)?.strength }) { p -> book?.get(p.id).let { c -> Num(c?.let { gainText(it.strength) } ?: "—", c?.let { fitColor(it.strength) } ?: Ui.muted) } },
    SCol("Brings", 104.dp, false) { p -> Text(book?.get(p.id)?.covers ?: "", color = Ui.gold, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2) },
)

/** The market's card about your lineup: what it lacks, and the way to the players who would complete it. */
@Composable
internal fun LineupNeeds(vm: GameVm, w: World, teams: List<Team>, team: Team, book: FitBook?, sorted: Boolean, onTeam: (Int) -> Unit, onSort: () -> Unit) {
    Card("Lineup fit", right = { if (teams.size > 1) Select("", teams.map { if (it.parentId < 0) "First team" else "Second team" }, teams.indexOf(team).coerceAtLeast(0), onTeam) }) {
        KV("Compared with") { TeamLink(w, team.id, color = Ui.accent, weight = FontWeight.SemiBold) }
        if (book == null) { Instructions(if (vm.sim != null || vm.busy != null) "Updates after the simulation." else "Reading your lineup…"); return@Card }
        val fit = book.fit
        if (fit == null) { Instructions("Lineup synergy is worked out when the next day is played."); return@Card }
        KV("Lineup synergy now", LineupFit.percent(fit.synergy), color = fitColor(fit.synergy))
        KV("Nobody stands out at", if (fit.gaps.isEmpty()) "every skill is covered" else fit.gaps.joinToString(" · "), color = if (fit.gaps.isEmpty()) Ui.win else Ui.loss)
        Gap(4)
        Pill(if (sorted) "Sort by ability" else "Sort by lineup synergy", if (sorted) Ui.card2 else Ui.accent, onClick = onSort)
        Note("Each player is put into your lineup in place of whoever plays their position. Synergy: how the lineup's synergy in matches would change, as counted on the team's page. Team: what it gains in strength, their own play and the synergy together. Brings: the skill nobody in the lineup covers now. Tap a column's title to sort by it.")
    }
}

/** A player's page: what they would change in your lineup (not for those who play in it). */
@Composable
internal fun LineupFitCard(w: World, p: Player) {
    if (p.retired) return
    val teams = lineupsOf(w, p.titleId).filter { p.id !in it.lineup }
    if (teams.isEmpty()) return
    val rows = remember(w, p.id, p.attrVersion, w.day, teams.map { it.lineup.toList() }) { teams.mapNotNull { t -> LineupFit.of(w, t)?.let { f -> f.change(p)?.let { Triple(t, f, it) } } } }
    if (rows.isEmpty()) return
    Card("In your lineup") {
        rows.forEachIndexed { i, (team, fit, c) ->
            if (i > 0) Gap(8)
            if (rows.size > 1) TeamLink(w, team.id, color = Ui.accent, weight = FontWeight.SemiBold)
            KV("In place of") { if (c.replaces >= 0) PlayerLink(w, c.replaces, weight = FontWeight.SemiBold) else Text("nobody plays there", color = Ui.muted, fontSize = 13.sp) }
            KV("Lineup synergy", "${LineupFit.percent(fit.synergy)} → ${LineupFit.percent(fit.synergy + c.synergy)}", color = fitColor(c.synergy))
            KV("Team strength", gainText(c.strength), color = fitColor(c.strength))
            c.covers?.let { Text("Brings ${it.lowercase()}: nobody in the lineup stands out at it now.", color = Ui.gold, fontSize = 13.sp) }
            c.opens?.let { Text("Nobody would stand out at ${it.lowercase()} any more.", color = Ui.loss, fontSize = 13.sp) }
        }
        Note("Synergy as counted in matches (see the team's page); team strength is their own play and the synergy together.")
    }
}
