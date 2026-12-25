package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.SplitAwards
import dev.uem.em.model.Competition
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** An award's winner with the team they won it with ("Shanks · AL"): both open their page. */
@Composable
internal fun AwardWinner(w: World, playerId: Int, teamId: Int, color: Color = Ui.text, size: TextUnit = 12.sp, weight: FontWeight? = FontWeight.SemiBold) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        PlayerLink(w, playerId, size = size, color = color, weight = weight)
        if (teamId in w.teams.indices) { Text(" · ", color = Ui.muted, fontSize = 11.sp); TeamLink(w, teamId, short = true, size = 11.sp, color = Ui.muted) }
    }

/** One cell of an All-Pro table: the player (the first team in gold) with their team at the time under the name. */
@Composable
private fun AllProCell(w: World, a: dev.uem.em.model.Award?, first: Boolean) {
    if (a == null) Muted("—", 12)
    else androidx.compose.foundation.layout.Column {
        PlayerLink(w, a.playerId, size = 12.sp, color = if (first) Ui.gold else Ui.text, weight = if (first) FontWeight.SemiBold else null)
        if (a.teamId in w.teams.indices) TeamLink(w, a.teamId, short = true, size = 10.sp, color = Ui.muted)
    }
}

/** The All-Pro tables' columns: a position, then each team (all three fit a phone's width). */
private fun allProCols(teams: Int) = listOf(Col("Position", 62.dp, false)) + listOf("1st Team", "2nd Team", "3rd Team").take(teams).map { Col(it, 94.dp, false) }

/** A league split's awards (mgmt.SplitAwards): the All-Pro teams by position, then the rookie, most improved and coach. */
@Composable
internal fun SplitAwardsTab(vm: GameVm, w: World, c: Competition) {
    val t = Catalogue.get(c.titleId)
    val lg = w.leagues.getOrNull(c.leagueId)
    if (lg?.academy == true) { Card("Awards") { Note("Academy leagues give their awards at the end of the season: the MVP, the Rookie of the Season and the Team of the Season (see the History tab).") }; return }
    val list = remember(w, c.id, vm.version) { SplitAwards.of(w, c) }
    if (list.isEmpty()) {
        Card("Split ${c.split} awards") {
            Note(if (c.done) "No awards for this split: it ended before the game gave split awards." else "Given when the split ends: the All-Pro teams (first, second and third team by position), the Rookie of the Split, the Most Improved Player and the Coach of the Split.")
        }
        return
    }
    Card("Split ${c.split} All-Pro teams", right = { Muted("${c.season}", 11) }) {
        Note("The best regulars of the regular season in each position (average rating, a little for the team's place).", 10)
        val teams = SplitAwards.TEAMS.map { n -> list.filter { it.name.contains(n) } }
        Table(allProCols(3), t.lineup.size) { r, col ->
            val role = t.role(t.lineup[r])
            if (col == 0) Text(role.name, color = Ui.muted, fontSize = 12.sp)
            else AllProCell(w, teams[col - 1].firstOrNull { it.name.endsWith("· ${role.short}") }, col == 1)
        }
    }
    val others = list.filter { a -> SplitAwards.TEAMS.none { a.name.contains(it) } }
    if (others.isNotEmpty()) Card("Split ${c.split} individual awards") {
        for (a in others) KV(a.name.substringAfter("S${c.split} ")) {
            if (a.staffId < 0) AwardWinner(w, a.playerId, a.teamId)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                w.staff.getOrNull(a.staffId)?.let { s -> Text(s.name(), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.Staff(s.id)) }) }
                w.teams.getOrNull(a.teamId)?.let { Text(" · ", color = Ui.muted, fontSize = 11.sp); TeamLink(w, it.id, short = true, size = 11.sp, color = Ui.muted) }
            }
        }
        dev.uem.em.mgmt.Plays.of(c)?.takeIf { others.any { it.name.endsWith(SplitAwards.PLAY) } }?.let { LinkedText("Play of the Split: ${dev.uem.em.mgmt.Plays.text(w, c, it)}", Ui.muted, 11.sp) }
        Gap(4)
        Note("Rookie: a first split at this level or higher, 22 or younger. Most improved: the largest rise in average rating since the league's previous split. Coach: the head coach whose team finished furthest above its expected place. Play of the Split: the split's standout single game (kills and assists against deaths in a MOBA, clutches and multi-kills in a shooter, the game's rating and the stakes).", 10)
    }
}

/**
 * Every other competition's awards (22 Dec 2026): its MVPs (the event's, each stage's and the final's), its three
 * All-Pro teams by position and its play of the event. Each name opens the player, each team opens the team they won
 * it with.
 */
@Composable
internal fun EventAwardsTab(vm: GameVm, w: World, c: Competition) {
    val t = Catalogue.get(c.titleId)
    val list = remember(w, c.id, vm.version) { w.awards.filter { it.compId == c.id && SplitAwards.isEventTeam(it.name) } }
    val stageMvps = remember(w, c.id, vm.version) { if (c.stages.size >= 2) c.stages.indices.mapNotNull { si -> dev.uem.em.comp.Progress.stageMvp(w, c, si).takeIf { it >= 0 }?.let { si to it } } else emptyList() }
    // Awards of one player: an amateur event's Rising Star.
    val single = remember(w, c.id, vm.version) { w.awards.filter { it.compId == c.id && it.name.endsWith(SplitAwards.RISING) } }
    val play = dev.uem.em.mgmt.Plays.of(c)
    if (w.book?.played == false && list.isEmpty()) { Card("Awards") { Note(bookWait(w.book!!)) }; return }
    Card("Awards", right = { Muted("${dev.uem.em.mgmt.Legacy.yearOf(c.name, c.season)}", 11) }) {
        if (c.mvp >= 0) KV(if (c.stages.size >= 2) "Competition MVP" else "MVP") { AwardWinner(w, c.mvp, teamInComp(w, c, c.mvp), Ui.gold) }
        for ((si, pid) in stageMvps) KV("${c.stages[si].name} MVP") { AwardWinner(w, pid, c.stageStat(si, pid)?.teamId ?: teamInComp(w, c, pid)) }
        finalsMvp(w, c).takeIf { it >= 0 }?.let { fm -> KV("Finals MVP") { AwardWinner(w, fm, teamInComp(w, c, fm)) } }
        if (play != null) KV(if (c.done) "Play of the event" else "Play of the event so far") { AwardWinner(w, play.playerId, play.teamId) }
        play?.let { LinkedText(dev.uem.em.mgmt.Plays.text(w, c, it), Ui.muted, 11.sp) }
        for (a in single) KV(a.name.removePrefix("${c.short} ")) { AwardWinner(w, a.playerId, a.teamId) }
        if (c.mvp < 0 && play == null) Muted(if (c.done) "No awards were recorded for this edition." else if (dev.uem.em.mgmt.Plays.tracked(w, c)) "Given when the event ends: the MVP, the All-Pro teams and the play of the event." else "Given when the event ends: the MVP.", 11)
    }
    if (list.isNotEmpty()) Card("All-Pro teams") {
        Note("The best regulars in each position over the whole event (average rating, a little for how far the team went).", 10)
        val teams = list.maxOf { SplitAwards.eventTeam(it.name) } + 1
        Table(allProCols(teams), t.lineup.size) { r, col ->
            val role = t.role(t.lineup[r])
            if (col == 0) Text(role.name, color = Ui.muted, fontSize = 12.sp)
            else AllProCell(w, list.firstOrNull { SplitAwards.eventTeam(it.name) == col - 1 && it.name.endsWith("· ${role.short}") }, col == 1)
        }
    } else if (c.done) Card("All-Pro teams") { Note(if (dev.uem.em.mgmt.Plays.tracked(w, c)) "Not given for this edition: it ended before the game gave event All-Pro teams (22 Dec 2026), or had too few games." else "Qualifiers, play-ins and all-star events have no All-Pro teams (the main events and league splits do).", 11) }
}
