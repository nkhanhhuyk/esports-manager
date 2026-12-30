package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Champions
import dev.uem.em.mgmt.HistoryBook
import dev.uem.em.model.Competition
import dev.uem.em.model.Player
import dev.uem.em.model.World

/**
 * What a competition's History tab shows (the owner, 23 Dec 2026: "like this before the save thing ... for after the save
 * started also, for all leagues and competitions"): the editions of this career by year and the real ones before it, in one
 * layout: the champion and who they beat, the MVPs, and the roster that won in position order.
 */
internal class CompPast(val years: List<Pair<Int, List<Competition>>>, val real: List<HistoryBook.Event>, val people: Map<String, Player>, val teams: Map<String, Int>)

@Composable
internal fun rememberPast(vm: GameVm, w: World, c: Competition): CompPast {
    val years = remember(w, c.id, vm.version) { compFamily(w, c).filter { dev.uem.em.mgmt.Spoilers.settled(w, it) }.groupBy { dev.uem.em.mgmt.OpenCups.yearOf(w, it) ?: it.season }.toList().sortedByDescending { it.first } }
    val real = remember(w, c.id) { if (w.fictional || w.book != null) emptyList() else HistoryBook.forComp(c, w.leagues.getOrNull(c.leagueId)?.short) }
    return rememberReal(w, c.titleId, years, real)
}

/** A country's open cup with a real name (the KeSPA Cup): its editions before the save. */
@Composable
internal fun rememberCupPast(w: World, titleId: String, name: String): CompPast =
    rememberReal(w, titleId, remember(titleId) { emptyList() }, remember(w, titleId, name) { if (w.fictional) emptyList() else HistoryBook.forCup(titleId, name) })

@Composable
private fun rememberReal(w: World, titleId: String, years: List<Pair<Int, List<Competition>>>, real: List<HistoryBook.Event>): CompPast {
    val people = remember(w, real) { if (real.isEmpty()) emptyMap() else HistoryBook.people(w, titleId) }
    // The clubs of the records that are teams here too (also those without a league place now): their logo and page.
    val teams = remember(w, real) {
        if (real.isEmpty()) emptyMap() else {
            val names = real.flatMapTo(HashSet()) { listOf(HistoryBook.norm(it.winner), HistoryBook.norm(it.runnerUp)) }
            dev.uem.em.gen.PastTeams.byRecord(w, titleId, HistoryBook::norm).filterKeys { it in names }
        }
    }
    return remember(years, real, people, teams) { CompPast(years, real, people, teams) }
}

/** The History tab's cards: one for each year. */
internal fun LazyListScope.compHistory(vm: GameVm, w: World, c: Competition, past: CompPast) {
    item(key = "past:save") { SectionLabel("Champions in the save") }
    if (past.years.isEmpty()) item(key = "past:none") { Card { Note("No finished edition yet.") } }
    items(past.years, key = { "past:${it.first}" }) { (year, editions) -> YearCard(vm, w, c, year, editions) }
    amateurYears(vm, w, c)
    realHistory(vm, w, past)
}

/** A league that grew out of a country's amateur scene: the way to its amateur seasons (they have pages of their own). */
private fun LazyListScope.amateurYears(vm: GameVm, w: World, c: Competition) {
    val league = if (w.book != null) null else w.leagues.getOrNull(c.leagueId)
    val (scene, last) = league?.let { Amateur.before(w, it) } ?: return
    item(key = "past:amateur") {
        Card("Before it turned professional") {
            Text(Amateur.leagueName(scene), color = Ui.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { vm.go(Screen.Amateur(scene.titleId, scene.country, last)) }.padding(vertical = 4.dp))
            Muted("Its amateur seasons up to $last: tables, results and champions.", 11)
        }
    }
}

/** The real editions before the save. */
internal fun LazyListScope.realHistory(vm: GameVm, w: World, past: CompPast) {
    if (past.real.isEmpty()) return
    item(key = "past:real") {
        Column {
            SectionLabel("Before the save (real history)")
            Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 4.dp)) {
                Note("From the records of every edition since the scene began (League of Legends: Leaguepedia; CS Majors, The International and VCT events compiled). Finals MVP where the records name one.", 10)
            }
        }
    }
    items(past.real.size, key = { "past:real$it" }) { i -> RealCard(vm, w, past.real[i], past) }
}

@Composable
private fun YearCard(vm: GameVm, w: World, c: Competition, year: Int, editions: List<Competition>) {
    Card("$year") {
        // The league's Player of the Year (over every split of the year).
        val poty = remember(w, c.id, year, vm.version) { if (c.leagueId < 0) null else w.awards.firstOrNull { a -> a.season == year && a.compId >= 0 && a.name.endsWith("Player of the Year") && w.comps.getOrNull(a.compId)?.leagueId == c.leagueId } }
        w.players.getOrNull(poty?.playerId ?: -1)?.let { p -> Mvp(vm, w, "Player of the Year ", p, poty!!.teamId) }
        for ((i, e) in editions.withIndex()) {
            if (i > 0) Gap(10)
            Edition(vm, w, c, e)
        }
    }
}

/** One edition of the career: tap for its page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Edition(vm: GameVm, w: World, c: Competition, e: Competition) {
    Column(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(e.id)) }.padding(vertical = 2.dp)) {
        if (e.split > 0) Text("Split ${e.split}", color = Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Won(vm, w, e.placements[0], "", e.placements.getOrNull(1) ?: -1, "")
        val mvp = w.players.getOrNull(e.mvp)
        val finals = w.players.getOrNull(finalsMvp(w, e))
        if (mvp != null || finals != null) FlowRow {
            // With the team they won it with (players move on).
            mvp?.let { Mvp(vm, w, "MVP ", it, teamInComp(w, e, it.id)) }
            if (mvp != null && finals != null) HGap(12)
            finals?.let { Mvp(vm, w, "Finals MVP ", it, teamInComp(w, e, it.id)) }
        } else if (LocalBook.current?.editions?.containsKey(e.id) == true) Text("The season's page ›", color = Ui.accent, fontSize = 11.sp)
        val squad = remember(e.id, w) { Champions.squad(w, e) }
        if (squad.all.isNotEmpty()) FlowRow(Modifier.padding(top = 2.dp)) {
            for (pid in squad.starters) Box(Modifier.padding(end = 8.dp)) { PlayerChip(w.players[pid], vm, 18.dp) }
            if (squad.subs.isNotEmpty()) Note("also played ", 11)
            for (pid in squad.subs) Box(Modifier.padding(end = 8.dp)) { PlayerChip(w.players[pid], vm, 18.dp) }
        }
    }
}

/** A real edition before the save, from the records. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealCard(vm: GameVm, w: World, e: HistoryBook.Event, past: CompPast) {
    Card("${HistoryBook.playedIn(e)}", right = { OwnName(e.name, 11) }) {
        fun said(name: String) = dev.uem.em.mgmt.Careers.called(e.titleId, name)
        Won(vm, w, past.teams[HistoryBook.norm(e.winner)] ?: -1, said(e.winner), past.teams[HistoryBook.norm(e.runnerUp)] ?: -1, said(e.runnerUp))
        if (e.finalsMvp.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            Note("Finals MVP ", 11)
            past.people[HistoryBook.norm(e.finalsMvp)]?.let { PlayerChip(it, vm, 16.dp) } ?: Text(e.finalsMvp, color = Ui.text, fontSize = 12.sp)
        }
        val winners = remember(e, past.people) { Champions.ordered(e, past.people) }
        if (winners.isNotEmpty()) FlowRow(Modifier.padding(top = 2.dp)) {
            for (h in winners) Box(Modifier.padding(end = 8.dp)) { past.people[HistoryBook.norm(h)]?.let { PlayerChip(it, vm, 18.dp) } ?: Text(h, color = Ui.text, fontSize = 14.sp) }
        }
    }
}

/** "🏆 T1  def. KT Rolster": clubs that are teams here with their logo and page, others by name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Won(vm: GameVm, w: World, champ: Int, champName: String, runner: Int, runnerName: String) =
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text("🏆 ", fontSize = 13.sp)
        if (champ >= 0) TeamChip(w, champ, vm, 20.dp, bold = true, from = true) else Text(champName, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if (runner >= 0 || runnerName.isNotBlank()) {
            Text("   def. ", color = Ui.muted, fontSize = 12.sp)
            if (runner >= 0) { HomeFlag(w, runner, 12.sp); TeamLink(w, runner, size = 12.sp, color = LINK_COLOR) } else Text(runnerName, color = Ui.muted, fontSize = 12.sp)
        }
    }

@Composable
private fun Mvp(vm: GameVm, w: World, label: String, p: Player, team: Int) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, color = Ui.muted, fontSize = 11.sp)
    PlayerPic(p, 16.dp, round = true)
    HGap(5)
    AwardWinner(w, p.id, team, size = 13.sp)
}
