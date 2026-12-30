package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Farewell
import dev.uem.em.mgmt.Farewells
import dev.uem.em.mgmt.OwnCups
import dev.uem.em.model.Fixture
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** On the page of somebody who has stopped: their farewell match, planned or played, or the way to one at your club. */
@Composable
internal fun FarewellCard(vm: GameVm, w: World, p: Player) {
    val f = Farewells.of(w, p)
    // (Whether your club can hold one takes a look at their whole career: read beside the page.)
    val no = report(vm, w, "farewell-${p.id}") { listOfNotNull(Farewells.blocked(w, p)) }
    if (f == null && (no == null || no.isNotEmpty())) return
    Card("Farewell match") {
        if (f == null) {
            Note("Call ${p.handle} back for one evening, with old teammates beside them and your supporters in the hall.")
            PrimaryButton("Plan a farewell match") { Farewells.plan(w, p)?.let { vm.edit(); vm.go(Screen.Farewell(it.id)) } }
        } else if (f.orgId == w.userOrg) FarewellRow(vm, w, f)
        else {
            LinkedText("${w.teams[f.teamId].name} ${if (f.status == Farewells.PLAYED) "held it" else "hold it"} · ${Farewells.state(w, f)}", Ui.text, 13.sp)
            if (f.compId >= 0) CompLink(w, f.compId, label = "The match", color = Ui.accent, weight = FontWeight.SemiBold)
        }
    }
}

/** The farewells your club plans, holds and has held (in the club's history). */
@Composable
internal fun FarewellsCard(vm: GameVm, w: World, orgId: Int) {
    val all = remember(orgId, vm.version, w.farewells.size) { w.farewells.filter { it.orgId == orgId && it.status != Farewells.OFF }.reversed() }
    if (all.isEmpty()) return
    Card("Farewell matches") { for (f in all) FarewellRow(vm, w, f) }
}

@Composable
private fun FarewellRow(vm: GameVm, w: World, f: Farewell) {
    val p = w.players[f.playerId]
    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Farewell(f.id)) }.heightIn(min = 48.dp).testTag("farewell:${f.id}"), verticalAlignment = Alignment.CenterVertically) {
        PlayerPic(p, 30.dp); HGap(10)
        Column(Modifier.weight(1f)) {
            PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.SemiBold)
            Facts(Farewells.state(w, f))
        }
        Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
    }
}

/** One position of a side: who plays there, and everybody who could (the first one is the staff's choice). */
private class SidePlace(val role: String, val who: Farewells.Mate?, val all: List<Farewells.Mate>)
private class FarewellPage(val friends: List<SidePlace>, val rivals: List<SidePlace>, val sums: Farewells.Estimate, val clash: Fixture?)
/** Looking through everybody they ever played with takes a moment: once a day is enough. */
private class People { var key = -1; var who: Farewells.People? = null }

private fun read(w: World, f: Farewell, known: People): FarewellPage {
    val key = w.day * 8 + f.status
    val who = known.who?.takeIf { known.key == key } ?: Farewells.people(w, f).also { known.who = it; known.key = key }
    fun side(against: Boolean): List<SidePlace> {
        val five = if (f.status >= Farewells.READY) w.teams[if (against) f.otherTeam else f.sideTeam].roster else Farewells.lineup(w, f, who, against)
        val everybody = (who.mates + who.rivals + who.guests).associateBy { it.p.id }
        return Catalogue.get(w.players[f.playerId].titleId).lineup.mapIndexed { i, r ->
            val id = five.getOrElse(i) { -1 }
            SidePlace(r, id.takeIf { it >= 0 }?.let { everybody[it] ?: Farewells.Mate(w.players[it], 0, 0, w.players[it].ca) }, if (Farewells.changeable(f) && id != f.playerId) Farewells.choices(w, f, who, against, r).take(40) else emptyList())
        }
    }
    return FarewellPage(side(false), if (f.rivals) side(true) else emptyList(), Farewells.estimate(w, f), if (f.status < Farewells.READY) Farewells.clash(w, f) else null)
}

/** A farewell match your club plans, holds or has held (see mgmt.Farewells). */
@Composable
internal fun FarewellScreen(vm: GameVm, w: World, id: Int) {
    @Suppress("UNUSED_EXPRESSION") vm.version
    val f = Farewells.of(w, id)?.takeIf { it.orgId == w.userOrg }
    if (f == null) { EmptyNote("Your club has no such match."); return }
    val known = remember(id) { People() }
    val page = steadyReport(vm, w, "farewell-page-$id") { read(w, f, known) }
    fun done(r: Academies.Result) { vm.toast = r.text; if (r.ok) vm.edit() }
    Workspace(vm, "Farewell match", "The teams", listOf(Screen.Player(f.playerId), Screen.Finances), .4f, bottom = 16, summary = {
        item(key = "plan") { Plan(vm, w, f, page, ::done) }
        item(key = "money") { Money(w, f, page) }
    }) {
        item(key = "friends") { Side(vm, w, f, page, false) }
        item(key = "others") { if (f.rivals) Side(vm, w, f, page, true) else Today(vm, w, f) }
    }
}

/** What they were to the club, the evening, and what you can still decide. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Plan(vm: GameVm, w: World, f: Farewell, page: FarewellPage?, done: (Academies.Result) -> Unit) {
    val p = w.players[f.playerId]; val o = w.orgs[f.orgId]
    var ask by rememberSaveable(f.id) { mutableStateOf(false) }
    fun set(x: () -> Unit) { x(); vm.edit() }
    Card(if (f.status == Farewells.PLAYED) "The evening" else "Goodbye to ${p.handle}") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerPic(p, 56.dp); HGap(12)
            Column(Modifier.weight(1f)) {
                PlayerLink(w, p.id, size = 17.sp, weight = FontWeight.Bold)
                TeamLink(w, f.teamId, color = Ui.accent, size = 13.sp)
                Facts(listOf(counted(f.years.size, "season"), if (f.years.isEmpty()) "" else dev.uem.em.core.seasonSpans(f.years), if (f.titles > 0) counted(f.titles, "title") else "").filter { it.isNotEmpty() }.joinToString(" · "))
            }
        }
        Gap(8)
        when (f.status) {
            Farewells.PLAYED -> { Result(vm, w, f); return@Card }
            Farewells.OFF -> { Muted("It was called off."); return@Card }
        }
        if (Farewells.open(f)) {
            Muted("Nothing has been said in public yet." + if (f.decide - w.day > 60) "" else " Decide until ${Dates.format(f.decide)}${if (f.points >= Farewells.LEGEND) "; after that your staff hold it." else "."}")
            FlowRow {
                Select("Evening", Farewells.EVENINGS.map { d -> Farewells.next(w, f, d).let { "${Dates.format(it)} · in ${counted((it - w.day) / 7, "week")}" } }, Farewells.EVENINGS.indexOf(f.date).coerceAtLeast(0)) { set { f.date = Farewells.EVENINGS[it] } }
                Select("The money that is left", Farewells.PURSES, f.purse) { set { f.purse = it } }
            }
            Facts(Farewells.PURSE_NOTES[f.purse])
            Gap(6)
            Tabs(listOf("Against today's team", "Against old rivals"), if (f.rivals) 1 else 0) { set { f.rivals = it == 1; f.other.clear() } }
        } else {
            KV("Evening", Dates.format(f.start))
            KV("The money that is left", Farewells.PURSES[f.purse])
        }
        page?.clash?.let { x -> LinkedText("${w.teams[f.teamId].name} also play in the ${w.comps[x.compId].short} on this day.", Ui.loss, 12.sp) }
        if (Farewells.changeable(f)) {
            val halls = OwnCups.halls(o)
            FlowRow {
                Select("Hall", halls.map { i -> OwnCups.HALLS[i].let { "${it.name}, ${"%,d".format(it.seats)} seats" } }, halls.indexOf(f.hall).coerceAtLeast(0)) { set { f.hall = halls[it] } }
                Select("Ticket", OwnCups.TICKETS.map { if (it <= 0) "free" else formatMoney(it) }, OwnCups.TICKETS.indexOf(f.ticket).coerceAtLeast(0)) { set { f.ticket = OwnCups.TICKETS[it] } }
            }
        } else {
            KV("Hall", Farewells.hall(w, f).let { "${it.name}, ${"%,d".format(it.seats)} seats" })
            KV("Ticket", if (f.ticket <= 0) "free" else formatMoney(f.ticket))
            CompLink(w, f.compId, label = "The match", color = Ui.accent, weight = FontWeight.SemiBold)
        }
        if (Farewells.open(f)) PrimaryButton("Announce it") { done(Farewells.announce(w, f)) }
        else if (Farewells.changeable(f)) Muted("Hall, ticket and teams can be changed until ${Dates.format(f.start - Farewells.NAMED)}. Then the teams are named and the hall is paid.")
        if (Farewells.changeable(f)) SecondaryButton(if (Farewells.open(f)) "No farewell match" else "Call it off") { ask = true }
        Explain {
            Note("A best of three that counts for nothing: no statistics, no rating, no title. It is played like every other match, and you can look at it afterwards.")
            Note("Whoever has stopped plays nearly as in their best years for this evening. The two sides are evened out, so either can win.")
            Note("Old teammates come if they are free that day. Everybody who shared a season with ${p.handle} can be asked, also players of other clubs and people who stopped long ago.")
            Note("The longer they were with you and the bigger their name, the more people come. A good evening wins supporters.")
        }
    }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = Ui.card2,
        title = { Text(if (Farewells.open(f)) "No farewell match for ${p.handle}?" else "Call it off?", color = Ui.text) },
        text = { Text(if (Farewells.open(f)) "You can still plan one from the player's page this year." else "It has been announced. The news will report that it does not take place.", color = Ui.muted) },
        confirmButton = { TextButton(onClick = { ask = false; val r = Farewells.drop(w, f); done(r); if (r.ok) vm.back() }) { Text(if (Farewells.open(f)) "No match" else "Call it off", color = Ui.loss) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Keep it", color = Ui.muted) } })
}

/** The match is over: score, the line of the one who left, and where to see it all. */
@Composable
private fun Result(vm: GameVm, w: World, f: Farewell) {
    val fx = Farewells.match(w, f) ?: return
    val p = w.players[f.playerId]; val t = Catalogue.get(p.titleId)
    val won = fx.winner == f.sideTeam
    Text("${if (won) "Won" else "Lost"} ${max(fx.scoreA, fx.scoreB)}–${min(fx.scoreA, fx.scoreB)}", color = if (won) Ui.win else Ui.loss, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    KV("Played", Dates.format(fx.day))
    Row(verticalAlignment = Alignment.CenterVertically) { Facts("Against "); TeamLink(w, f.otherTeam, weight = FontWeight.SemiBold) }
    line(w, f, p.id, t)?.let { KV("Their last line", it) }
    KV("Visitors", "%,d".format(f.crowd))
    KV("New supporters", "%,d".format(f.fans.roundToInt()))
    CardLink("Match details") { vm.go(Screen.Match(fx.id)) }
}

/** "7 / 3 / 9": kills, deaths and assists of the evening. */
private fun line(w: World, f: Farewell, pid: Int, t: dev.uem.em.titles.TitleDef): String? {
    val s = w.comps.getOrNull(f.compId)?.pstats?.get(pid)?.takeIf { it.gp > 0 } ?: return null
    fun sum(k: String) = t.statIndex[k]?.let { s.v.getOrNull(it) }?.roundToInt() ?: 0
    return "${sum("k")} / ${sum("d")} / ${sum("a")}"
}

/** What it should cost and bring in; afterwards what it really did. */
@Composable
private fun Money(w: World, f: Farewell, page: FarewellPage?) {
    if (f.status == Farewells.OFF) return
    val over = f.status == Farewells.PLAYED
    Card(if (over) "Accounts" else "What to expect") {
        val lines = if (over) f.book else page?.sums?.lines
        if (lines == null) { Muted("Working it out…"); return@Card }
        AccountLines(lines)
        if (!over) {
            page?.let { Note("About ${"%,d".format((it.sums.visitors / 50.0).roundToInt() * 50)} visitors.") }
            KV("Your balance", formatMoney(w.orgs[f.orgId].balance))
        }
    }
}

/** The five of a side made for the evening, with whoever else could play there. */
@Composable
private fun Side(vm: GameVm, w: World, f: Farewell, page: FarewellPage?, against: Boolean) {
    val p = w.players[f.playerId]; val t = Catalogue.get(p.titleId)
    var open by rememberSaveable(f.id, against) { mutableIntStateOf(-1) }
    val places = if (against) page?.rivals else page?.friends
    Card(if (against) "Old rivals" else "Beside ${p.handle}") {
        if (places == null) { Muted("Looking for ${if (against) "old rivals" else "old teammates"}…"); return@Card }
        for ((i, x) in places.withIndex()) Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.role(x.role).short, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(48.dp))
                val m = x.who
                if (m == null) Column(Modifier.weight(1f)) { Muted("No one free for this position") }
                else {
                    Column(Modifier.weight(1f)) {
                        PlayerChip(m.p, vm, 22.dp)
                        Muted(if (m.p.id == f.playerId) "Their last match" else about(w, m, against), clubs = listOf(m.p.teamId))
                    }
                    if (f.status >= Farewells.PLAYED) Num(line(w, f, m.p.id, t) ?: "—") else Ovr(Farewells.level(m.p))
                }
                if (x.all.size > 1 || x.all.size == 1 && m == null) { HGap(8); Pill(if (open == i) "Close" else "Change", Ui.card2, Ui.accent) { open = if (open == i) -1 else i } }
            }
            if (open == i && x.all.isNotEmpty()) {
                val asked = (if (against) f.other else f.side).getOrElse(i) { -1 }
                SearchSelect("Ask", listOf("Leave it to the staff") + x.all.map { "${it.p.handle} · ${about(w, it, against)}" }, x.all.indexOfFirst { it.p.id == asked } + 1, searchFrom = 12) { k ->
                    Farewells.ask(w, f, against, i, if (k == 0) -1 else x.all[k - 1].p.id); open = -1; vm.edit()
                }
            }
        }
        if (Farewells.changeable(f)) Muted("The number is how well they would play that evening.")
    }
}

/** "3 years together · 2 titles · has stopped": what connects somebody with the one who leaves. */
private fun about(w: World, m: Farewells.Mate, against: Boolean): String = listOf(
    if (m.years <= 0) "a guest" else if (against) "met in ${counted(m.years, "event")}" else "${counted(m.years, "year")} together",
    if (m.titles > 0) counted(m.titles, "title") else "",
    if (m.p.retired) "has stopped" else w.teams.getOrNull(m.p.teamId)?.short ?: "without a club",
).filter { it.isNotEmpty() }.joinToString(" · ")

/** The other side when it is the club's present team. */
@Composable
private fun Today(vm: GameVm, w: World, f: Farewell) {
    val team = w.teams[f.teamId]; val t = Catalogue.get(team.titleId)
    Card("Against today's team") {
        TeamChip(w, team.id, vm, 22.dp)
        Gap(4)
        val five = remember(team.id, vm.version) { Lineups.auto(w, team) }
        for ((i, id) in five.withIndex()) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.role(t.lineup[i]).short, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(48.dp))
            val q = w.players.getOrNull(id)
            if (q == null) Muted("No one") else {
                Column(Modifier.weight(1f)) { PlayerChip(q, vm, 22.dp) }
                if (f.status >= Farewells.PLAYED) Num(line(w, f, id, t) ?: "—") else Ovr(q.ca)
            }
        }
        if (f.status < Farewells.PLAYED) Muted("Your line-up on that day plays.")
    }
}
