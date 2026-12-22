package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.SplitAwards
import dev.uem.em.model.Competition
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** A league split's awards (mgmt.SplitAwards): the All-Pro teams by position, then the rookie, most improved and coach. */
@Composable
internal fun SplitAwardsTab(vm: GameVm, w: World, c: Competition) {
    val t = Catalogue.get(c.titleId)
    val lg = w.leagues.getOrNull(c.leagueId)
    if (lg?.academy == true) { Card("Awards") { Muted("Academy leagues give their awards at the end of the season: the MVP, the Rookie of the Season and the Team of the Season (see the History tab).") }; return }
    val list = remember(c.id, vm.version) { SplitAwards.of(w, c) }
    if (list.isEmpty()) {
        Card("Split ${c.split} awards") {
            Muted(if (c.done) "No awards for this split: it ended before the game gave split awards." else "Given when the split ends: the All-Pro teams (first, second and third team by position), the Rookie of the Split, the Most Improved Player and the Coach of the Split.")
        }
        return
    }
    Card("Split ${c.split} All-Pro teams", right = { Muted("${c.season}", 11) }) {
        Muted("The best regulars of the regular season in each position (average rating, a little for the team's place).", 10)
        val teams = SplitAwards.TEAMS.map { n -> list.filter { it.name.contains(n) } }
        Table(listOf(Col("Position", 64.dp, false), Col("1st Team", 128.dp, false), Col("2nd Team", 128.dp, false), Col("3rd Team", 128.dp, false)), t.lineup.size) { r, col ->
            val role = t.role(t.lineup[r])
            if (col == 0) Text(role.name, color = Ui.muted, fontSize = 12.sp)
            else {
                val a = teams[col - 1].firstOrNull { it.name.endsWith("· ${role.short}") }
                if (a == null) Muted("—", 12)
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayerLink(w, a.playerId, size = 12.sp, color = if (col == 1) Ui.gold else Ui.text, weight = if (col == 1) FontWeight.SemiBold else null)
                    w.teams.getOrNull(a.teamId)?.let { Text(" ${it.short}", color = Ui.muted, fontSize = 11.sp) }
                }
            }
        }
    }
    val others = list.filter { a -> SplitAwards.TEAMS.none { a.name.contains(it) } }
    if (others.isNotEmpty()) Card("Split ${c.split} individual awards") {
        for (a in others) KV(a.name.substringAfter("S${c.split} ")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (a.staffId >= 0) w.staff.getOrNull(a.staffId)?.let { s -> Text(s.name(), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.Staff(s.id)) }) }
                else PlayerLink(w, a.playerId, size = 12.sp, weight = FontWeight.SemiBold)
                w.teams.getOrNull(a.teamId)?.let { Text(" · ", color = Ui.muted, fontSize = 11.sp); TeamLink(w, it.id, short = true, size = 11.sp, color = Ui.muted) }
            }
        }
        dev.uem.em.mgmt.Plays.of(c)?.takeIf { others.any { it.name.endsWith(SplitAwards.PLAY) } }?.let { LinkedText("Play of the Split: ${dev.uem.em.mgmt.Plays.text(w, c, it)}", Ui.muted, 11.sp) }
        Gap(4)
        Muted("Rookie: a first split at this level or higher, 22 or younger. Most improved: the largest rise in average rating since the league's previous split. Coach: the head coach whose team finished furthest above its expected place. Play of the Split: the split's standout single game (kills and assists against deaths in a MOBA, clutches and multi-kills in a shooter, the game's rating and the stakes).", 10)
    }
}

/**
 * Every other competition's awards (22 Dec 2026): its MVPs, its All-Pro team by position (a second team at events of
 * twelve teams or more) and its play of the event. Each name opens the player.
 */
@Composable
internal fun EventAwardsTab(vm: GameVm, w: World, c: Competition) {
    val t = Catalogue.get(c.titleId)
    val list = remember(c.id, vm.version) { w.awards.filter { it.compId == c.id && SplitAwards.isEventTeam(it.name) } }
    val play = dev.uem.em.mgmt.Plays.of(c)
    Card("Awards", right = { Muted("${c.season}", 11) }) {
        if (c.mvp >= 0) KV(if (c.stages.size >= 2) "Competition MVP" else "MVP") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerLink(w, c.mvp, size = 12.sp, color = Ui.gold, weight = FontWeight.SemiBold)
                w.teams.getOrNull(teamInComp(w, c, c.mvp))?.let { Text(" · ", color = Ui.muted, fontSize = 11.sp); TeamLink(w, it.id, short = true, size = 11.sp, color = Ui.muted) }
            }
        }
        finalsMvp(w, c).takeIf { it >= 0 }?.let { fm -> KV("Finals MVP") { PlayerLink(w, fm, size = 12.sp, weight = FontWeight.SemiBold) } }
        if (play != null) KV(if (c.done) "Play of the event" else "Play of the event so far") { PlayerLink(w, play.playerId, size = 12.sp, weight = FontWeight.SemiBold) }
        play?.let { LinkedText(dev.uem.em.mgmt.Plays.text(w, c, it), Ui.muted, 11.sp) }
        if (c.mvp < 0 && play == null) Muted(if (c.done) "No awards were recorded for this edition." else if (dev.uem.em.mgmt.Plays.tracked(w, c)) "Given when the event ends: the MVP, the All-Pro team and the play of the event." else "Given when the event ends: the MVP.", 11)
    }
    if (list.isNotEmpty()) Card("All-Pro team") {
        Muted("The best regular in each position over the whole event (average rating, a little for how far the team went).", 10)
        val second = list.any { it.name.contains(SplitAwards.EVENT_TEAM2) }
        val cols = listOf(Col("Position", 64.dp, false), Col("All-Pro Team", 140.dp, false)) + if (second) listOf(Col("Second Team", 140.dp, false)) else emptyList()
        Table(cols, t.lineup.size) { r, col ->
            val role = t.role(t.lineup[r])
            if (col == 0) Text(role.name, color = Ui.muted, fontSize = 12.sp)
            else {
                val key = if (col == 1) SplitAwards.EVENT_TEAM else SplitAwards.EVENT_TEAM2
                val a = list.firstOrNull { it.name.contains(key) && it.name.endsWith(" ${role.short}") }
                if (a == null) Muted("—", 12)
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayerLink(w, a.playerId, size = 12.sp, color = if (col == 1) Ui.gold else Ui.text, weight = if (col == 1) FontWeight.SemiBold else null)
                    w.teams.getOrNull(a.teamId)?.let { Text(" ${it.short}", color = Ui.muted, fontSize = 11.sp) }
                }
            }
        }
    } else if (c.done) Card("All-Pro team") { Muted(if (dev.uem.em.mgmt.Plays.tracked(w, c)) "Not given for this edition: it ended before the game gave event All-Pro teams (22 Dec 2026), or had too few games." else "Qualifiers, play-ins and all-star events have no All-Pro team (the main events and league splits do).", 11) }
}
