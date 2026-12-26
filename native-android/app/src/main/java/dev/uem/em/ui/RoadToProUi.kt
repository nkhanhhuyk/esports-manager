package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.RoadToPro
import dev.uem.em.model.League
import dev.uem.em.model.Team
import dev.uem.em.model.World

/** The way to a professional league, read beside the page. Null: nothing to show (yet). */
@Composable
private fun road(vm: GameVm, w: World, scene: Int, club: Int): RoadToPro.Road? =
    report(vm, w, "road-to-pro-$scene-$club") { listOfNotNull(RoadToPro.read(w, scene, club)) }?.firstOrNull()

/** A league by its latest competition's page. */
@Composable
internal fun LeagueLink(w: World, l: League, size: Int = 13, weight: FontWeight? = null, modifier: Modifier = Modifier) {
    val c = w.comps.lastOrNull { it.leagueId == l.id }
    LinkName(l.name, c?.let { Screen.Comp(it.id) }, Ui.text, size.sp, weight, 2, modifier)
}

/** A league's short name beside one of its clubs, small and grey, and still a way to the league. */
@Composable
internal fun LeagueTag(w: World, l: League, size: Int = 11) = LinkName(l.short, w.comps.lastOrNull { it.leagueId == l.id }?.let { Screen.Comp(it.id) }, Ui.muted, size.sp, null, 1, Modifier)

private fun RoadToPro.Step.color() = when (state) { RoadToPro.State.DONE -> Ui.win; RoadToPro.State.NOW -> Ui.accent; RoadToPro.State.MISSED -> Ui.loss; else -> Ui.muted }

/** An amateur club's page: how it becomes a professional club this season, stop by stop, and apart from it the country's scene (see mgmt.RoadToPro). */
@Composable
internal fun RoadToProCard(vm: GameVm, w: World, scene: Int, club: Int) {
    val r = road(vm, w, scene, club) ?: return
    val mine = r.team != null && w.isUserTeam(r.team.id)
    Card("Road to pro", right = { Facts("${r.season}", 12) }) {
        val to = r.to
        if (to != null) KV("Leads to") { LeagueLink(w, to, weight = FontWeight.SemiBold) }
        else if (r.series && r.upper != null) KV("Leads to") { LeagueLink(w, r.upper, weight = FontWeight.SemiBold) }
        if (r.series) r.rival?.let { KV("Last there today") { TeamLink(w, it.id, weight = FontWeight.SemiBold) } }
        if (r.closed) LinkedText(if (r.upper != null) "${r.upper.name} takes nobody up at the moment and has no league below it. Only the scene as a whole leads up." else "No second league of the game is open to a club from here. Only the scene as a whole leads up.", Ui.gold, 13.sp)
        Gap(6)
        for (s in r.steps) StepLine(vm, w, s, s === r.next)
        if (r.gone && !r.closed) { Gap(4); Text("Nothing leads up any more this season. The next chance is the ${r.season + 1} season.", color = Ui.gold, fontSize = 13.sp) }
        val points = r.points.filter { it.points > 0 }
        if (points.isNotEmpty()) {
            var all by rememberSaveable(scene, club) { mutableStateOf(false) }
            SectionLabel("Amateur points")
            // (The eight best play the championship; a club you run always does.)
            for ((i, p) in points.withIndex()) if (all || i < 4 || p.team == r.team?.id) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = if (i < RoadToPro.TAKEN) Ui.text else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(24.dp))
                TeamLink(w, p.team, color = if (p.team == r.team?.id) Ui.gold else Ui.text, modifier = Modifier.weight(1f))
                Num("${p.points}")
            }
            if (points.size > 4) CardLink(if (all) "Show less" else "All ${points.size} clubs") { all = !all }
        }
        SectionLabel("The whole scene")
        val n = r.national
        if (n.own != null) Row(verticalAlignment = Alignment.CenterVertically) { Facts("The country has its professional league: "); LeagueLink(w, n.own, 12) }
        else {
            KV("Scene score", "%.0f of %.0f".format(n.score, n.bar), color = if (n.score >= n.bar) Ui.win else Ui.text)
            KV("Seasons above it", "${n.above} of 2", color = if (n.above > 0) Ui.win else Ui.text)
            if (n.clubs < 6) Facts("It needs six clubs or more: ${counted(n.clubs, "club")} today.")
            if (n.first > w.season) Facts("One league of a game turns professional at a time: the next one in ${n.first} at the earliest.")
            Muted("Apart from your results, the ${n.name} can turn professional as a whole: with viewers, supporters, money and good results against other countries. Its eight best clubs go along" + (if (mine) ", yours in any case." else if (n.rank > 0) "; this one is number ${n.rank} of all time." else "."))
        }
    }
}

@Composable
private fun StepLine(vm: GameVm, w: World, s: RoadToPro.Step, next: Boolean) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(s.color()))
    HGap(10)
    Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompLink(w, s.comp, s.name, if (s.state == RoadToPro.State.MISSED) Ui.muted else Ui.text, 13.sp, if (next) FontWeight.Bold else null, 2, Modifier.weight(1f)); HGap(6)
            Text(when (s.state) { RoadToPro.State.NEXT -> Dates.short(s.day); RoadToPro.State.NOW -> "now"; RoadToPro.State.DONE -> "✓"; else -> "✕" }, color = if (next) Ui.accent else s.color(), fontSize = 12.sp, fontWeight = if (next) FontWeight.Bold else null)
        }
        Facts(listOfNotNull(s.need.takeIf { s.state != RoadToPro.State.DONE }, s.stands.takeIf { it.isNotEmpty() }, s.left.takeIf { it > 0 && s.state == RoadToPro.State.NOW }?.let { "${counted(it, "match", "matches")} left" }).joinToString(" · "))
    }
}

/** Home: the next stop on an amateur club's way up, in two lines. */
@Composable
internal fun RoadHomeCard(vm: GameVm, w: World, team: Team) {
    if (!AmateurJobs.runs(w, team)) return
    val at = dev.uem.em.mgmt.Amateur.clubOf(w, team) ?: return
    val r = road(vm, w, at.first, at.second) ?: return
    val s = r.next
    Card("Road to pro", onTitle = { vm.go(Screen.Team(team.id, TEAM_ROAD)) }) {
        if (s == null) Facts(if (r.closed) "Only the scene as a whole leads up at the moment." else "Nothing leads up any more this season. The next chance is the ${r.season + 1} season.")
        else Column(Modifier.fillMaxWidth().clickable { vm.go(if (s.comp >= 0) Screen.Comp(s.comp) else Screen.Team(team.id, TEAM_ROAD)) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); HGap(6)
                Text(if (s.state == RoadToPro.State.NOW) "now" else Dates.short(s.day), color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Facts(listOfNotNull(s.need, s.stands.takeIf { it.isNotEmpty() }, s.left.takeIf { it > 0 }?.let { "${counted(it, "match", "matches")} left" }).joinToString(" · "))
        }
        (r.to ?: r.upper.takeIf { r.series })?.let { l -> Row(verticalAlignment = Alignment.CenterVertically) { Facts("Leads to "); LeagueLink(w, l, 12, modifier = Modifier.weight(1f, fill = false)) } }
    }
}
