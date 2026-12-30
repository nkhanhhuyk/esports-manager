package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.CupGuest
import dev.uem.em.mgmt.CupLine
import dev.uem.em.mgmt.CupYear
import dev.uem.em.mgmt.OwnCup
import dev.uem.em.mgmt.OwnCups
import dev.uem.em.mgmt.Spoilers
import dev.uem.em.model.Competition
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.abs
import kotlin.math.roundToInt

/** On the business page: the cups your organisation holds, or the way to the first one. */
@Composable
internal fun OwnCupsCard(vm: GameVm, w: World) {
    val mine = OwnCups.mine(w)
    val no = OwnCups.blocked(w)
    Card("A cup of your own") {
        if (mine.isEmpty()) Note("Invite clubs to a tournament on a free weekend. You choose the hall, the tickets and the prize money; companies pay for their name on it.")
        for (c in mine) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.OwnCup(c.id)) }.heightIn(min = 48.dp).testTag("cup:${c.id}"), verticalAlignment = Alignment.CenterVertically) {
            TitleTag(c.titleId)
            Column(Modifier.weight(1f)) {
                Text(c.name, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Facts(OwnCups.state(w, c))
            }
            Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
        }
        if (no != null) Muted(no)
        else if (OwnCups.more(w)) SecondaryButton(if (mine.isEmpty()) "Plan a cup" else "Plan another one") { OwnCups.plan(w)?.let { vm.edit(); vm.go(Screen.OwnCup(it.id)) } }
    }
}

/** On the page of an edition: the way to the cup it belongs to, for its organiser. */
@Composable
internal fun OwnCupLink(vm: GameVm, w: World, comp: Competition) {
    val c = OwnCups.cupOf(w, comp)?.takeIf { it.orgId == w.userOrg } ?: return
    CardLink("Your cup: tickets, money and past editions") { vm.go(Screen.OwnCup(c.id)) }
}

/** A club that could be asked, with everything the table shows. */
private class Choice(val team: Team, val asks: Double, val offer: Double, val chance: Double, val near: Boolean)
/** [clash]: what your own team plays in on these days. */
private class CupPage(val clubs: List<Choice>, val sums: OwnCups.Estimate, val clash: Competition?)

private fun read(w: World, c: OwnCup): CupPage {
    val home = OwnCups.country(w, c); val region = GameData.regionOf(home)
    val clubs = if (c.status == OwnCups.SET) emptyList() else OwnCups.candidates(w, c).map { t ->
        Choice(t, OwnCups.asks(w, c, t), OwnCups.offered(w, c, t), OwnCups.chance(w, c, t), GameData.regionOf(Amateur.home(w, t)) == region)
    }
    return CupPage(clubs, OwnCups.estimate(w, c), if (c.status == OwnCups.PLANNED) OwnCups.clash(w, c) else null)
}

/** A cup your organisation holds itself (see mgmt.OwnCups): the plan, the clubs, the money, and the editions so far. */
@Composable
internal fun OwnCupScreen(vm: GameVm, w: World, id: Int) {
    @Suppress("UNUSED_EXPRESSION") vm.version
    val c = OwnCups.of(w, id)?.takeIf { it.orgId == w.userOrg }
    if (c == null) { OwnCupsCard(vm, w); return }
    val page = steadyReport(vm, w, "own-cup-$id") { read(w, c) }
    val table = rememberTableState(3)
    var show by rememberSaveable(id) { mutableIntStateOf(0) }
    val comp = w.comps.getOrNull(c.compId)
    fun done(r: Academies.Result) { vm.toast = r.text; if (r.ok) vm.edit() }
    Workspace(vm, "A cup of your own", "Clubs", listOf(Screen.Business, Screen.Finances), .4f, bottom = 16, summary = {
        item(key = "plan") { Plan(vm, w, c, comp, page?.clash) }
        item(key = "money") { Money(w, c, page) }
        if (c.status == OwnCups.ASKING || c.status == OwnCups.SET && c.sponsor != null) item(key = "sponsor") { Sponsor(w, c) { done(OwnCups.sign(w, c, it)) } }
    }) {
        item(key = "field") { Field(w, c, comp) }
        if (c.years.isNotEmpty()) item(key = "years") { Years(vm, w, c) }
        item(key = "more") { More(vm, w, c, ::done) }
        // (The longest card last: it can have more than a hundred rows.)
        if (c.status != OwnCups.SET) clubs(vm, w, c, page, table, show, { show = it }, ::done)
    }
}

/** What you decided; a cup nobody has been asked to yet can be changed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Plan(vm: GameVm, w: World, c: OwnCup, comp: Competition?, clash: Competition?) {
    val o = w.orgs[c.orgId]; val open = OwnCups.open(c)
    fun set(f: () -> Unit) { f(); vm.edit() }
    Card(if (open) "Your plan" else c.name) {
        if (comp != null) CompLink(w, comp.id, label = comp.name, size = 16.sp, weight = FontWeight.Bold)
        if (open) {
            var text by rememberSaveable(c.id) { mutableStateOf(c.name) }
            OutlinedTextField(text, { t -> text = t.take(40); OwnCups.rename(w, c, text); vm.edit() }, label = { Text("Name of the cup") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("cup:name"))
            Gap(8)
            val games = remember(w, vm.version) { OwnCups.games(w, o) }
            if (games.size > 1) Tabs(games.map { Catalogue.get(it).short }, games.indexOf(c.titleId).coerceAtLeast(0)) { set { c.titleId = games[it] } }
            Tabs(listOf("4 clubs, 2 days", "8 clubs, 3 days"), if (c.size == 8) 1 else 0) { set { c.size = if (it == 1) 8 else 4 } }
            FlowRow {
                Select("When", OwnCups.DATES.indices.map { "${span(OwnCups.next(w, c, it), OwnCups.days(c))} · ${OwnCups.DATES[it].name.substringAfter(", ")}" }, c.date) { set { c.date = it } }
                if (clash != null) LinkedText("Your own team play in the ${clash.short} on these days.", Ui.loss, 12.sp, leagues = listOf(clash.leagueId).filter { it >= 0 })
                Select("Prize money", OwnCups.PRIZES.map { if (it <= 0) "none" else formatMoney(it) }, OwnCups.PRIZES.indexOf(c.prize).coerceAtLeast(0)) { set { c.prize = OwnCups.PRIZES[it] } }
            }
        } else {
            Gap(4)
            KV("Game", Catalogue.get(c.titleId).name)
            KV("Played", span(c.start, OwnCups.days(c)))
            if (c.status == OwnCups.ASKING) KV("The field closes", Dates.format(OwnCups.closes(w, c)))
            KV("Clubs", "${c.size}, yours included")
            KV("Prize money", if (c.prize <= 0) "none" else formatMoney(c.prize))
        }
        if (c.status != OwnCups.SET) {
            val halls = OwnCups.halls(o)
            FlowRow { Select("Hall", halls.map { i -> OwnCups.HALLS[i].let { "${it.name}, ${"%,d".format(it.seats)} seats" } }, halls.indexOf(c.hall).coerceAtLeast(0)) { set { c.hall = halls[it] } } }
        } else KV("Hall", OwnCups.hall(w, c).let { "${it.name}, ${"%,d".format(it.seats)} seats" })
        if (c.status != OwnCups.SET || w.day < c.start) FlowRow { Select("Ticket for a day", OwnCups.TICKETS.map { if (it <= 0) "free" else formatMoney(it) }, OwnCups.TICKETS.indexOf(c.ticket).coerceAtLeast(0)) { set { c.ticket = OwnCups.TICKETS[it] } } }
        else KV("Ticket for a day", if (c.ticket <= 0) "free" else formatMoney(c.ticket))
        KV("How known it is", OwnCups.fame(c.renown))
        Explain {
            Note("Your team plays in it, and the others come if you ask them. Every match is played in full, like one of a league, but it counts for nothing except this cup: no points, no coefficient.")
            Note("Bigger clubs ask for more money and say no more often. They come more readily to a cup that is known and has good prize money, and to a club with a name.")
            Note("A club cannot come when it plays elsewhere on these days. January before the season and the week before a split are the best times.")
            Note("With four clubs there are semi-finals and a final, with eight quarter-finals too. Series are best of three, the final best of five.")
            Note("A cup with good clubs and many visitors is better known the next time. It also brings new supporters and a little reputation.")
        }
    }
}

private fun span(first: Int, days: Int): String = (first + days - 1).let { last -> if (Dates.month(first) == Dates.month(last)) "${Dates.dom(first)}–${Dates.format(last)}" else "${Dates.short(first)} – ${Dates.format(last)}" }

/** What it should cost and bring in; once the field is complete, what it really did. */
@Composable
private fun Money(w: World, c: OwnCup, page: CupPage?) {
    val set = c.status == OwnCups.SET
    Card(if (set) "The money so far" else "What to expect") {
        val lines = if (set) c.book else page?.sums?.lines
        if (lines == null) { Muted("Working it out…"); return@Card }
        AccountLines(lines)
        if (!set) page?.let { Note("About ${"%,d".format((it.sums.visitors / 50).roundToInt() * 50)} visitors in ${OwnCups.days(c)} days, with ${if (OwnCups.places(c) > 0) "clubs the staff would ask" else "these clubs"}.") }
        KV("Your balance", formatMoney(w.orgs[c.orgId].balance))
    }
}

/** What an event cost and brought in, line by line, and what is left. */
@Composable
internal fun AccountLines(lines: List<CupLine>) {
    for (x in lines) KV(x.what, signed(x.sum), if (x.sum < 0) Ui.text else Ui.win)
    val sum = lines.sumOf { it.sum }
    KV("Result", signed(sum), if (sum < 0) Ui.loss else Ui.win)
}
private fun signed(x: Double) = (if (x < 0) "−" else "+") + formatMoney(abs(x))

/** The companies that want to pay for it. */
@Composable
private fun Sponsor(w: World, c: OwnCup, sign: (dev.uem.em.mgmt.CupSponsor) -> Unit) {
    val s = c.sponsor
    Card("Sponsor") {
        if (s != null) {
            Text(s.name, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Facts(terms(s))
            return@Card
        }
        Note("One company can pay for the cup. The offers stand until the field closes.")
        for (x in c.offers) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(x.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Facts(terms(x))
            }
            HGap(8)
            Pill("Sign", Ui.accentSoft, Ui.accent) { sign(x) }
        }
    }
}
private fun terms(s: dev.uem.em.mgmt.CupSponsor) = "${s.industry} · ${formatMoney(s.sum)}" + (if (s.bonus > 0) ", ${formatMoney(s.bonus)} more if ${(OwnCups.FULL * 100).roundToInt()} % of the seats are sold" else "") + (if (s.title) ", for its name in front of the cup's" else "")

/** Every year or not, and how to stop. */
@Composable
private fun More(vm: GameVm, w: World, c: OwnCup, done: (Academies.Result) -> Unit) {
    var ask by rememberSaveable { mutableIntStateOf(0) }
    Card("Later") {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(c.yearly, role = Role.Checkbox) { c.yearly = it; vm.edit() }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(c.yearly, null); HGap(8)
            Column(Modifier.weight(1f)) {
                Text("Hold it every year", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Facts("Your staff ask the clubs and take the best sponsor.")
            }
        }
        if (c.status == OwnCups.PLANNED) SecondaryButton("Give this cup up") { ask = 2 }
        else if (c.status == OwnCups.ASKING || w.day < c.start) SecondaryButton("Call it off") { ask = 1 }
    }
    if (ask != 0) AlertDialog(onDismissRequest = { ask = 0 }, containerColor = Ui.card2,
        title = { Text(if (ask == 1) "Call the ${c.name} off?" else "Give the ${c.name} up?", color = Ui.text) },
        text = { Text(if (ask == 2) "It is not held any more. Its editions stay in the clubs' records." else if (c.status == OwnCups.SET) "The clubs and the hall have been paid, and that money is gone. The prize money stays with you, the sponsor gets its money back." else "Nobody has to be paid. Clubs that said yes will remember it, and the cup is a little less known.", color = Ui.text, fontSize = 13.sp) },
        confirmButton = { TextButton(onClick = {
            val gone = ask == 2; ask = 0
            done(if (gone) OwnCups.close(w, c) else OwnCups.callOff(w, c))
            if (gone) vm.back()
        }) { Text(if (ask == 1) "Call it off" else "Give it up", color = Ui.loss) } },
        dismissButton = { TextButton(onClick = { ask = 0 }) { Text("Keep it", color = Ui.muted) } })
}

/** The clubs that play, the ones that have been asked and the ones that said no. */
@Composable
private fun Field(w: World, c: OwnCup, comp: Competition?) {
    val me = remember(w, c.titleId, w.day) { OwnCups.host(w, c) }
    val coming = c.guests.count { it.status == OwnCups.COMING } + (if (me != null) 1 else 0)
    Card("The field", right = { Muted("$coming of ${c.size}") }) {
        me?.let { Club(w, it.id, "the hosts") }
        for (g in c.guests.sortedBy { listOf(OwnCups.COMING, OwnCups.ASKED, OwnCups.NOT).indexOf(it.status) }) Club(w, g.team, said(g), g.status == OwnCups.NOT)
        if (c.guests.isEmpty()) Note("Nobody has been asked yet. Choose clubs from the list below, or let your staff do it.")
        else if (c.status == OwnCups.ASKING && OwnCups.places(c) > 0) Note("${counted(OwnCups.places(c), "place is", "places are")} open. Whatever is still open on ${Dates.short(OwnCups.closes(w, c))}, your staff fill.")
        if (comp != null) CompLink(w, comp.id, label = "Bracket, matches and statistics", color = Ui.accent, weight = FontWeight.SemiBold)
    }
}
private fun said(g: CupGuest) = when (g.status) { OwnCups.COMING -> "come for ${formatMoney(g.fee)}"; OwnCups.ASKED -> "asked for ${formatMoney(g.fee)}, answer by ${Dates.short(g.answer)}"; else -> g.why }

@Composable
private fun Club(w: World, team: Int, text: String, off: Boolean = false) = Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    HomeFlag(w, team)
    Column(Modifier.weight(1f)) {
        TeamLink(w, team, size = 14.sp, weight = FontWeight.SemiBold, color = if (off) Ui.muted else Ui.text)
        Facts(text)
    }
}

/** The clubs that are free on these days. */
private fun LazyListScope.clubs(vm: GameVm, w: World, c: OwnCup, page: CupPage?, table: TableState, show: Int, pick: (Int) -> Unit, done: (Academies.Result) -> Unit) {
    val all = page?.clubs.orEmpty()
    val rows = when (show) { 0 -> all.filter { it.chance >= .6 }; 1 -> all.filter { it.near }; else -> all }
    val open = OwnCups.places(c)
    longTable("clubs", "Whom to ask", table, rows, listOf(
        SCol("Club", 168.dp, false) { x -> Row(verticalAlignment = Alignment.CenterVertically) { HomeFlag(w, x.team.id); TeamChip(w, x.team.id, vm, 20.dp) } },
        SCol("", 66.dp, false) { x -> Pill("Ask", if (open > 0) Ui.accentSoft else Ui.card2, if (open > 0) Ui.accent else Ui.muted) { done(OwnCups.invite(w, c, x.team)) } },
        SCol("Offer", 62.dp, key = { it.offer }) { x -> Num(formatMoney(x.offer)) },
        SCol("Strength", 68.dp, key = { it.team.elo }) { x -> Num("${x.team.elo.roundToInt()}") },
        SCol("Will they come?", 104.dp, key = { it.chance }) { x -> Num(OwnCups.chanceText(x.chance), if (x.chance >= .6) Ui.win else if (x.chance < .4) Ui.muted else Ui.text) },
        SCol("Fans", 58.dp, key = { w.orgs[it.team.orgId].fans }) { x -> Num(formatMoney(w.orgs[x.team.orgId].fans).removePrefix("$")) },
        SCol("League", 92.dp, false) { x -> val l = w.leagues.getOrNull(x.team.leagueId); if (l != null) LeagueLink(w, l, 12) else Facts("—") },
    ), key = { it.team.id }, right = { Muted(if (open > 0) counted(open, "place") + " open" else "no place left") }, head = {
        Note("They answer within a few days. The offer is their start money, journey included.")
        Row(verticalAlignment = Alignment.CenterVertically) { Select("Offer", OwnCups.PURSES.map { it.second.replaceFirstChar { x -> x.uppercase() } }, c.purse.coerceIn(OwnCups.PURSES.indices)) { c.purse = it; vm.edit() } }
        if (c.staff) Note("Your staff ask clubs until the field is full.") else SecondaryButton("Let the staff ask") { done(OwnCups.leaveToStaff(w, c)) }
        Tabs(listOf("Likely to come", "Near", "All"), show) { pick(it) }
        if (page != null && rows.isEmpty()) EmptyNote(if (all.isEmpty()) "No club is free on these days." else if (show == 0) "Nobody is likely to come. Offer more, or look at all clubs." else "No club from around here is free.")
    })
}

/** The editions so far, the latest first. */
@Composable
private fun Years(vm: GameVm, w: World, c: OwnCup) {
    var open by rememberSaveable(c.id) { mutableIntStateOf(-1) }
    Card("Editions so far", right = { Muted("${c.years.size}") }) {
        for (y in c.years.asReversed()) {
            val on = open == y.compId
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        CompLink(w, y.compId, label = w.comps.getOrNull(y.compId)?.name ?: "${c.name} ${y.season}", color = Ui.text, weight = FontWeight.SemiBold)
                        if (w.comps.getOrNull(y.compId)?.let { Spoilers.settled(w, it) } == false) Facts("You have not seen its final yet.")
                        else Row(verticalAlignment = Alignment.CenterVertically) { Facts("Won by "); HomeFlag(w, y.clubs.first()); TeamLink(w, y.clubs.first(), size = 12.sp, weight = FontWeight.SemiBold) }
                        Facts("${"%,d".format(y.crowd)} visitors, ${(y.crowd * 100.0 / y.seats.coerceAtLeast(1)).roundToInt()} % of the seats")
                    }
                    Text(signed(y.income - y.costs), color = if (y.income < y.costs) Ui.loss else Ui.win, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    HGap(6)
                    Pill(if (on) "Close" else "Accounts") { open = if (on) -1 else y.compId }
                }
                if (on) {
                    AccountLines(y.lines)
                    if (y.won > 0) Note("${formatMoney(y.won)} of the prize money came back with your own team.")
                    KV("New supporters", "%,d".format(y.fans.roundToInt()))
                    Row { Facts("They played: "); TeamNames(w, y.clubs) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamNames(w: World, ids: List<Int>) = FlowRow { for (id in ids) TeamLink(w, id, size = 12.sp, color = Ui.muted, modifier = Modifier.padding(end = 10.dp, bottom = 3.dp)) }
