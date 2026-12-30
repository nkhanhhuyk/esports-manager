package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Draw
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.model.Competition
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import kotlin.math.roundToInt

/** A place of the draw in words: a group, or a match of a Swiss opening round. */
private fun placeName(st: Stage, k: Int) = if (st.type == StageType.SWISS) "Match ${k + 1}" else "Group ${'A' + k}"

/** The rules of a draw in a few sentences, by its own numbers. */
internal fun drawRules(st: Stage, plan: Draw.Plan): List<String> = buildList {
    val teams = plan.pots.sumOf { it.teams.size }
    val leagues = plan.pots.flatMap { it.teams }.filter { plan.league(it) >= 0 }
    if (st.type == StageType.SWISS) {
        add("The $teams teams are in ${plan.pots.size} pots by their rating on the day of the draw.")
        add(if (plan.pots.size == 4) "Round one is drawn: pot 1 meets pot 4, and pot 2 meets pot 3. From round two on teams with the same record meet." else "Round one is drawn: pot 1 meets pot 2. From round two on teams with the same record meet.")
        if (leagues.isNotEmpty()) add(if (leagues.maxOf { plan.cap(it) } <= 1) "Two clubs of one league never meet in round one." else "Clubs of one league meet in round one only where the numbers leave no other way.")
    } else {
        add("The $teams teams are in ${plan.pots.size} pots by their rating on the day of the draw: the best ${plan.places} in pot 1, the next ${plan.places} in pot 2 and so on. A ball goes to the first group that has no team of its pot yet.")
        if (leagues.isNotEmpty()) leagues.maxOf { plan.cap(it) }.let { m -> add(if (m <= 1) "Two clubs of one league are never in the same group." else "Clubs of one league are kept apart: no more than $m in a group, because a league sent more clubs than there are groups.") }
    }
}

/** The draw of an international event's opening stage, ball by ball (see comp.Draw): the rules, the pots, the groups filling up, and whom your club could still get. */
@Composable
internal fun DrawScreen(vm: GameVm, w: World, id: Int) {
    val c = w.comps.getOrNull(id) ?: return
    val st = c.stages.firstOrNull() ?: return
    val balls = remember(w, id, st.balls.size) { Draw.of(w, st) }
    val plan = remember(w, id, st.balls.size) { if (balls.isEmpty()) null else Draw.plan(w, st) }
    if (plan == null) { NoDraw(vm, w, c, st); return }
    // How many balls are out: the page starts before the first one, every time it is opened anew.
    var shown by rememberSaveable(id) { mutableStateOf(0) }
    // Whose draw is followed: your club's, the nation's you coach, a followed team's, else the top seed's.
    var mine by rememberSaveable(id) { mutableStateOf(c.teamIds.firstOrNull { w.isMine(it) } ?: c.teamIds.firstOrNull { it in w.followed } ?: st.teamIds.first()) }
    val out = balls.take(shown)
    val over = shown >= balls.size
    val pots = plan.pots.sortedBy { it.index }
    Workspace(vm, "The draw", if (st.type == StageType.SWISS) "Round one" else "Groups", listOf(Screen.Comp(c.id)), .42f, summary = {
        item(key = "ball") {
            Card("The draw", right = { Facts("${counted(shown, "ball")} of ${balls.size}", 12) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompPic(w, c, 34.dp)
                    HGap(10)
                    CompLink(w, c.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2)
                }
                Gap(8)
                val ball = out.lastOrNull()
                if (ball == null) for (r in drawRules(st, plan)) Facts(r, 13)
                else Column(Modifier.fillMaxWidth().background(Ui.card2, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TeamPic(w.teams[ball.team], 44.dp)
                        HGap(12)
                        Column(Modifier.weight(1f)) {
                            TeamLink(w, ball.team, size = 18.sp, weight = FontWeight.Bold, maxLines = 2)
                            Text("Pot ${ball.pot + 1} → ${placeName(st, ball.place)}", color = if (ball.team == mine) Ui.gold else Ui.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    for ((k, club) in Draw.passed(plan, out.dropLast(1), ball)) LinkedText("${placeName(st, k)} was not possible: ${w.teams[club].name} is there, another ${w.leagues.getOrNull(plan.league(club))?.short ?: "league"} club.", Ui.muted, 12.sp)
                }
                Gap(10)
                if (!over) {
                    PrimaryButton(if (shown == 0) "Draw the first ball" else "Next ball", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) { shown++ }
                    Row {
                        val pot = balls[shown].pot
                        TextButton(onClick = { while (shown < balls.size && balls[shown].pot == pot) shown++ }) { Text("The rest of pot ${pot + 1}", color = Ui.accent, fontSize = 13.sp) }
                        TextButton(onClick = { shown = balls.size }) { Text("All of it", color = Ui.accent, fontSize = 13.sp) }
                    }
                } else {
                    Muted(verdict(w, c, st, plan, balls, mine), 13)
                    TextButton(onClick = { shown = 0 }) { Text("Watch it again", color = Ui.accent, fontSize = 13.sp) }
                }
            }
        }
        item(key = "mine") { Rivals(w, c, st, plan, out, mine, over) { mine = it } }
    }) {
        item(key = "places") { Places(vm, w, st, plan, pots, out, mine) }
        item(key = "pots") {
            Card("Pots") {
                for (p in pots) {
                    Text("Pot ${p.index + 1}", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                    for (tid in p.teams) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        val b = out.firstOrNull { it.team == tid }
                        Box(Modifier.weight(1f)) { TeamChip(w, tid, vm, 18.dp, from = true) }
                        w.leagues.getOrNull(plan.league(tid))?.let { LeagueTag(w, it) }
                        HGap(8)
                        Box(Modifier.width(66.dp), contentAlignment = Alignment.CenterEnd) { if (b != null) Text(placeName(st, b.place), color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) else Facts("in the pot", 11) }
                    }
                }
            }
        }
        item(key = "rules") { if (shown > 0) Card("The rules") { for (r in drawRules(st, plan)) Facts(r, 13) } }
    }
}

/** Before the draw is made (or where there was none): when it is, how it works, who is through so far. */
@Composable
private fun NoDraw(vm: GameVm, w: World, c: Competition, st: Stage) = Workspace(vm, "The draw", "Teams", listOf(Screen.Comp(c.id)), summary = {
    item {
        Card("The draw") {
            CompLink(w, c.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2)
            Gap(6)
            if (c.status == 0) Facts("The draw is made three days before the event starts, on ${Dates.format(c.startDay - 3)}, once every place is taken. The teams go into pots by their rating; clubs of one league are kept apart.", 13)
            else Facts("The groups of this event were set by the seeding, without a draw.", 13)
        }
    }
}) {
    if (c.status > 0) item { Card("The field") { for ((i, tid) in st.teamIds.withIndex()) Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.width(28.dp)) { Facts("${i + 1}", 12) }; TeamChip(w, tid, vm, 18.dp, from = true) } } }
}

/** The groups (or the first round's matches) as they fill up. */
@Composable
private fun Places(vm: GameVm, w: World, st: Stage, plan: Draw.Plan, pots: List<Draw.Pot>, out: List<Draw.Ball>, mine: Int) = Card(if (st.type == StageType.SWISS) "Round one" else "Groups") {
    val last = out.lastOrNull()
    for (k in 0 until plan.places) {
        val here = pots.filter { k in it.places }
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Ui.card2, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(placeName(st, k), color = if (last?.place == k) Ui.accent else Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            for (p in here) {
                val b = out.firstOrNull { it.place == k && it.pot == p.index }
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(46.dp)) { Facts("Pot ${p.index + 1}", 11) }
                    if (b == null) Text("—", color = Ui.muted, fontSize = 13.sp)
                    else Box(Modifier.weight(1f)) { TeamChip(w, b.team, vm, 20.dp, bold = b.team == mine || b === last, from = true) }
                }
            }
        }
    }
}

/** Whom a club could still get: how often each team ends beside it when the draw goes on from here. */
@Composable
private fun Rivals(w: World, c: Competition, st: Stage, plan: Draw.Plan, out: List<Draw.Ball>, mine: Int, over: Boolean, pick: (Int) -> Unit) {
    val swiss = st.type == StageType.SWISS
    val teams = st.teamIds.toList()
    val odds = rememberOffMain(c.id, mine, out.size) { Draw.chances(plan, out, mine, w.seed) }
    Card(if (over) (if (swiss) "The first opponent" else "The group") else "Likely opponents") {
        Select("Team", teams.map { w.teams[it].name }, teams.indexOf(mine).coerceAtLeast(0)) { pick(teams[it]) }
        val at = out.firstOrNull { it.team == mine }
        Facts(if (at == null) "Still in pot ${plan.pots.first { mine in it.teams }.index + 1}. How likely each team is ${if (swiss) "the first opponent" else "in the same group"}, as the draw stands now:" else "In ${placeName(st, at.place).replaceFirstChar { it.lowercase() }}.", 12)
        Gap(4)
        if (odds == null) { EmptyNote("Working it out…"); return@Card }
        val rows = odds.entries.sortedByDescending { it.value }
        val potOf = plan.pots.flatMap { p -> p.teams.map { it to p.index } }.toMap()
        for ((k, x) in rows.take(12).withIndex()) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(46.dp)) { Facts("Pot ${(potOf[x.key] ?: 0) + 1}", 11) }
            Box(Modifier.weight(1f)) { TeamLink(w, x.key, size = 13.sp, weight = if (k == 0) FontWeight.SemiBold else FontWeight.Normal) }
            Text(if (x.value >= .999) "drawn" else "${(x.value * 100).roundToInt().coerceIn(1, 99)}%", color = if (x.value >= .999) Ui.win else Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (rows.isEmpty()) EmptyNote("Nobody yet.")
    }
}

/** The word after the last ball: the hardest group by average rating, and how hard the followed club's is. */
private fun verdict(w: World, c: Competition, st: Stage, plan: Draw.Plan, balls: List<Draw.Ball>, mine: Int): String {
    val own = balls.firstOrNull { it.team == mine }?.place ?: return ""
    if (st.type == StageType.SWISS) {
        val rival = balls.firstOrNull { it.place == own && it.team != mine }?.team ?: return ""
        return "${w.teams[mine].name} start against ${w.teams[rival].name}."
    }
    // (Ratings move on: only an event that is still going is judged by today's.)
    if (c.done) return "${w.teams[mine].name} were in group ${'A' + own}."
    val by = (0 until plan.places).sortedByDescending { k -> balls.filter { it.place == k }.map { w.teams[it.team].elo }.average() }
    val rank = by.indexOf(own) + 1
    val hardest = "group ${'A' + by[0]}"
    return when (rank) {
        1 -> "By average rating the group of ${w.teams[mine].name} is the hardest."
        plan.places -> "By average rating $hardest is the hardest and the group of ${w.teams[mine].name} the easiest."
        else -> "By average rating $hardest is the hardest. The group of ${w.teams[mine].name} is the ${dev.uem.em.core.ordinal(rank)} hardest of ${plan.places}."
    }
}

/** On the event's page: the way to the draw, first of all while nothing has been played yet. */
@Composable
internal fun DrawCard(vm: GameVm, w: World, c: Competition) {
    val st = c.stages.firstOrNull() ?: return
    if (st.balls.isEmpty()) return
    val fresh = st.fixtureIds.none { w.fixtures[it].done }
    val yours = c.teamIds.filter { w.isMine(it) }
    Card("The draw", onTitle = { vm.go(Screen.Draw(c.id)) }) {
        Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Draw(c.id)) }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Facts(if (!fresh) "How the ${if (st.type == StageType.SWISS) "first round" else "groups"} came about, ball by ball." else if (yours.isEmpty()) "The balls are out. Watch the draw before you look at the ${if (st.type == StageType.SWISS) "first round" else "groups"}." else "Your team is in it. Watch the draw ball by ball, with your likely opponents before each one.", 13)
            }
            TextButton(onClick = { vm.go(Screen.Draw(c.id)) }) { Text("Watch", color = Ui.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}
