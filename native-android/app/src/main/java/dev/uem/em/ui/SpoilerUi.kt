package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.mgmt.Spoilers
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.World
import dev.uem.em.titles.TitleDef

private const val LISTED = 5

/** Whether results of followed teams stay covered (Settings, Match centre). */
@Composable
internal fun SpoilerSetting(vm: GameVm, w: World) {
    Tabs(listOf("Show their results", "Cover them until I have seen them"), w.spoilers.coerceIn(0, 1)) { w.spoilers = it; if (it == 0) w.covered.clear(); vm.edit() }
    Instructions("Covered: a simulated match of a followed team shows no score in match lists, news and posts until you go through it game by game or ask for the result. Your own matches are always shown. Player statistics and rankings count every match at once.", 11)
}

/** The sign in place of a covered score. */
@Composable
internal fun CoveredMark(size: Int = 13) = Text("?", color = Ui.gold, fontSize = size.sp, fontWeight = FontWeight.Black)

/** A covered series on its match page: game by game from the box score, or straight to the result (see mgmt.Spoilers). */
@Composable
internal fun CoveredSeries(vm: GameVm, w: World, f: Fixture, t: TitleDef, rec: MatchRecord?, reading: String?) {
    var seen by rememberSaveable(f.id) { mutableIntStateOf(0) }
    val unit = if (t.isMoba) "game" else "map"
    fun open() { Spoilers.reveal(w, f.id); vm.edit() }
    Card("The result is covered") {
        if (rec == null) {
            Note(reading ?: "This series has no box score any more, so only its result can be shown.")
            if (reading == null) { Gap(6); PrimaryButton("Show the result") { open() } }
            return@Card
        }
        val won = IntArray(2)
        for (i in 0 until seen.coerceAtMost(rec.games.size)) { won[rec.games[i].winner]++; CoveredGame(vm, w, f, t, rec.games[i], i, won.copyOf()); HorizontalDivider(color = Ui.line, modifier = Modifier.padding(vertical = 6.dp)) }
        if (seen == 0) { Note("Go through it $unit by $unit, or look at the result."); Gap(6) }
        // (After the last one the page shows the whole match; how many there are is not said before.)
        PrimaryButton(if (seen == 0) "Show ${unit} 1" else if (seen < rec.games.size) "Show $unit ${seen + 1}" else "It is over: the whole match") { if (seen < rec.games.size) seen++ else open() }
        if (seen < rec.games.size) { Gap(4); SecondaryButton("Straight to the result") { open() } }
    }
}

/** One game of a covered series: who won it and how, the best player of the winners, and the score in the series after it. */
@Composable
private fun CoveredGame(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord, i: Int, won: IntArray) {
    val winner = if (g.winner == 0) f.a else f.b
    val k = t.statIndex["k"]
    val how = if (t.isMoba) "%d:%02d".format(g.duration / 60, g.duration % 60) + (if (k != null) ", kills " + listOf(g.winner, 1 - g.winner).joinToString("–") { s -> "${g.lines.filter { it.team == s }.sumOf { it.s[k] }.toInt()}" } else "")
        else "${t.mapName(g.mapId)}, " + listOf(g.winner, 1 - g.winner).joinToString("–") { "${g.score.getOrElse(it) { 0 }}" }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${i + 1}", color = Ui.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold); HGap(8)
        Column(Modifier.weight(1f)) { TeamChip(w, winner, vm, 22.dp, bold = true); Facts(how) }
        Text("${won[0]} – ${won[1]}", color = Ui.text, fontSize = 18.sp, fontWeight = FontWeight.Black)
    }
    g.lines.filter { it.team == g.winner }.maxByOrNull { it.rating }?.let { l -> Row(verticalAlignment = Alignment.CenterVertically) {
        if (l.charId.isNotEmpty()) { CharPic(l.charId, t.charIndex[l.charId]?.name ?: l.charId, 24.dp); HGap(6) }
        PlayerLink(w, l.playerId, size = 12.sp); Facts("  rating %.2f".format(l.rating))
    } }
}

/** Covered series in a list, each a way to its page, with one button for all of them. */
@Composable
internal fun CoveredList(vm: GameVm, w: World, all: List<Fixture>, title: String, note: String = "", anyway: (() -> Unit)? = null) {
    // (A later round is not even counted before the one that led to it is seen.)
    val list = Spoilers.open(w, all)
    if (list.isEmpty()) return
    Card(title) {
        for (f in list.take(LISTED)) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Match(f.id)) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FlowRow { TeamLink(w, f.a, size = 13.sp, maxLines = 1); Text(" – ", color = Ui.muted, fontSize = 13.sp); TeamLink(w, f.b, size = 13.sp, maxLines = 1) }
                Facts("${w.comps[f.compId].short} · ${Dates.short(f.day)} · best of ${f.bestOf}")
            }
            Text("Look ›", color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (list.size > LISTED) Facts("and ${list.size - LISTED} more")
        if (note.isNotEmpty()) Note(note)
        Gap(4)
        Pill(if (list.size == 1) "Show the result" else "Show all ${list.size} results") { Spoilers.reveal(w, list); vm.edit() }
        if (anyway != null) CardLink("Open this page anyway") { anyway() }
    }
}

/** On the home page: what waits to be looked at. */
@Composable
internal fun CoveredHomeCard(vm: GameVm, w: World) { if (w.covered.isNotEmpty()) CoveredList(vm, w, Spoilers.series(w).asReversed(), "Results you have not seen") }

/** In place of a table, a bracket or statistics that would give covered results of the event away. */
@Composable
internal fun CoveredEvent(vm: GameVm, w: World, c: Competition, list: List<Fixture>, open: () -> Unit) {
    val n = Spoilers.open(w, list).size
    CoveredList(vm, w, list, "${counted(n, "result")} covered", "Tables, brackets, statistics and awards of ${c.short} would give ${if (n == 1) "it" else "them"} away.", open)
}

/** Stories or posts held back. */
@Composable
internal fun HeldNote(n: Int, one: String, many: String) { if (n > 0) Facts("${counted(n, one, many)} about teams whose results are covered ${if (n == 1) "waits" else "wait"} until you have seen them.") }
