package dev.uem.em.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.core.formatMoney
import dev.uem.em.titles.Catalogue

@Composable
internal fun DivisionBids(vm:GameVm,w:World,o:Org,title:String) {
    val offers=report(vm,w,"offers-$title") { Divisions.offers(w,o,title) } ?: return
    Card("Division market") {
        if(o.distress>0) Muted("Cash risk · ${o.distress}/12. Keep three months of costs in reserve to recover.")
        w.teams.getOrNull(o.slotTarget)?.let {
            TeamLink(w,it.id)
            KV("Your bid",formatMoney(o.slotBid))
            Pill("Withdraw bid") { Divisions.withdraw(o); vm.edit() }
        }
        if(offers.isEmpty()) Note("No eligible divisions for sale here. Choose a game outside your current portfolio.")
        else {
            var index by rememberSaveable(title) { mutableIntStateOf(0) }
            val t=offers.getOrElse(index) { offers.first() }
            Select("For sale",offers.map { it.name },offers.indexOf(t)) { index=it }
            TeamLink(w,t.id)
            val price=Divisions.reserve(w,t)
            KV("Minimum",formatMoney(price))
            KV("Annual player wages",formatMoney(dev.uem.em.mgmt.Economy.wages(w, t)))
            var level by rememberSaveable(t.id) { mutableIntStateOf(0) }
            val levels=listOf(1.0,1.25,1.5,2.0)
            Select("Bid",levels.map { formatMoney(price*it) },level) { level=it }
            Instructions("One bid at a time. Highest affordable bid at season close wins the division and its academy. Pay only on winning.")
            Pill(if (o.slotTarget<0) "Submit bid" else "Replace bid") {
                if (Divisions.submit(w,o,t,price*levels[level])) { vm.edit(); vm.toast="Bid submitted" }
                else vm.toast="Check available funds and eligibility."
            }
        }
    }
}

/**
 * On your organisation's page: a team in a game it is not in yet ([NewTeamCard]), or a second one in a game it plays, in another country ([AbroadCard]). A tap
 * on a game shows what it would take.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NewTeamDesk(vm: GameVm, w: World, o: Org) {
    val (open, mine) = w.titles.partition { Expansion.free(w, o, it) }
    val plays = mine.filter { id -> Abroad.teams(w, o, id).any { Expansion.senior(it) } }
    if (open.isEmpty() && plays.isEmpty()) return
    var game by rememberSaveable(o.id) { mutableStateOf(o.newTeam?.titleId ?: "") }
    @Composable fun pills(ids: List<String>) { FlowRow { for (id in ids) Pill(Catalogue.get(id).short, if (id == game) Ui.accent else Ui.card2) { game = if (game == id) "" else id } } }
    Card("Start another team") {
        @Composable fun head(text: String) = Text(text, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
        if (open.isNotEmpty()) { head("In a new game"); pills(open) }
        if (plays.isNotEmpty()) { head("In another country"); pills(plays) }
        if (game.isEmpty()) Muted("Tap a game to see what a team there would take.")
    }
    if (game in open) NewTeamCard(vm, w, o, game) else if (game in plays) AbroadCard(vm, w, o, game)
}

/** What was arranged for 1 January, with a button that calls it off. */
@Composable
private fun Arranged(vm: GameVm, w: World, o: Org, plan: NewTeam, here: Boolean) {
    KV("Arranged from 1 January", if (Expansion.free(w, o, plan.titleId)) Catalogue.get(plan.titleId).name else Abroad.name(w, o, plan.titleId, plan.country))
    Muted(Expansion.Way.entries[plan.way].label)
    w.teams.getOrNull(plan.clubId)?.let { TeamLink(w, it.id) }
    w.leagues.getOrNull(plan.leagueId)?.let { LeagueLink(w, it) }
    KV("Price", formatMoney(plan.cost))
    Pill("Call it off") { o.newTeam = null; vm.edit() }
    if (!here) Note("One new team at a time.")
}

/** A second team in a game your organisation plays, at home in another country ([Abroad]): for the strong and the popular. */
@Composable
internal fun AbroadCard(vm: GameVm, w: World, o: Org, title: String) {
    val game = Catalogue.get(title)
    val plan = o.newTeam
    val reach = steadyReport(vm, w, "reach-$title") { Abroad.reach(w, o, title) } ?: return
    val offers = steadyReport(vm, w, "abroad-$title") { if (reach.ok) Abroad.offers(w, o, title) else emptyList() } ?: return
    Card("${game.short} in another country") {
        for (t in Abroad.teams(w, o, title)) KV(countryName(Amateur.home(w, t))) { TeamLink(w, t.id) }
        if (plan != null) { Arranged(vm, w, o, plan, plan.titleId == title); return@Card }
        Muted(reach.why)
        if (offers.isEmpty()) { if (reach.ok) Note("No country has a place for you now."); return@Card }
        val moba = game.isMoba
        val countries = remember(offers) { offers.map { it.country }.distinct().sortedBy { countryName(it) } }
        var country by rememberSaveable(title) { mutableStateOf("") }
        // Countries with a place in a professional league are marked, and the biggest of them is shown first.
        val places = remember(offers) { offers.filter { it.way != Expansion.Way.AMATEUR }.mapTo(HashSet()) { it.country } }
        if (country !in countries) country = countries.maxBy { cc -> (dev.uem.em.data.GameData.countries[cc]?.let { (if (moba) it.moba else it.shooter) * it.weight } ?: 0) + if (cc in places) 100_000 else 0 }
        SearchSelect("Country", countries.map { "${flag(it)} ${countryName(it)}${if (it in places) " · league place" else ""}" }, countries.indexOf(country)) { country = countries[it] }
        KV("Name", Abroad.name(w, o, title, country))
        Ways(vm, w, o, "$title-$country", offers.filter { it.country == country })
        Explain("How it works") {
            Note("One team a country and four a game at most, and never two in the leagues that promote and relegate into each other.")
            Note("${o.name} stay at home in ${dev.uem.em.data.GameData.countryInText(o.country)}. While a team's transfer window is open, players can move to it from its sister teams without a fee: open the player's page.")
        }
    }
}

private fun countryName(code: String) = dev.uem.em.data.GameData.countries[code]?.name ?: code

/** A team of yours in a game your organisation is not in ([Expansion]): arranged at any time of the year, paid and started on 1 January. */
@Composable
internal fun NewTeamCard(vm: GameVm, w: World, o: Org, title: String) {
    val plan = o.newTeam
    val offers = steadyReport(vm, w, "new-team-$title") { Expansion.offers(w, o, title) } ?: return
    if (offers.isEmpty() && plan?.titleId != title) return
    Card("Start a team in ${Catalogue.get(title).short}") {
        if (plan != null) { Arranged(vm, w, o, plan, plan.titleId == title); return@Card }
        Ways(vm, w, o, title, offers)
    }
}

/** The ways to a new team, one at a time: what each brings and costs, and the button that arranges it. */
@Composable
private fun Ways(vm: GameVm, w: World, o: Org, key: String, offers: List<Expansion.Offer>) {
    val ways = Expansion.Way.entries.filter { x -> offers.any { it.way == x } }
    if (ways.isEmpty()) return
    var way by rememberSaveable(key) { mutableIntStateOf(0) }
    Tabs(ways.map { when (it) { Expansion.Way.CLUB -> "Take over a club"; Expansion.Way.PLACE -> "New place"; Expansion.Way.AMATEUR -> "From the bottom" } }, way.coerceIn(ways.indices)) { way = it }
    val pick = ways[way.coerceIn(ways.indices)]
    // (Teams their organisations give up first: they have to go before New Year.)
    fun given(x: Expansion.Offer) = x.club != null && dev.uem.em.mgmt.Exits.leaving(w, x.club.id)
    val list = offers.filter { it.way == pick }.sortedWith(compareByDescending<Expansion.Offer> { given(it) }.thenByDescending { it.cost })
    var index by rememberSaveable(key, pick) { mutableIntStateOf(0) }
    val x = list.getOrElse(index) { list.first() }
    when (pick) {
        Expansion.Way.CLUB -> {
            SearchSelect("Club", list.map { "${it.club!!.name} · ${it.league!!.short}" + if (given(it)) " · given up" else "" }, list.indexOf(x)) { index = it }
            TeamLink(w, x.club!!.id)
            LeagueLink(w, x.league!!)
            x.club.history.lastOrNull()?.takeIf { it.position > 0 }?.let { KV("Last season", "${dev.uem.em.core.ordinal(it.position)}, ${it.w}–${it.l}") }
            KV("Players' wages a year", formatMoney(x.wages))
            Instructions("You get its league place, players, staff and second team, and the team takes your name. ${if (given(x)) "${w.orgs[x.club.orgId].name} leave the game." else if (x.club.real) "${x.club.name} play on in the amateur leagues." else "The old club closes."}")
        }
        Expansion.Way.PLACE -> {
            Select("League", list.map { it.league!!.name }, list.indexOf(x)) { index = it }
            LeagueLink(w, x.league!!)
            KV("Usual wages a year", formatMoney(x.wages))
            Instructions("The league takes one more club. You start without players: sign them in January, or the staff fill the gaps with free agents.")
        }
        Expansion.Way.AMATEUR -> Instructions("A team of unsigned players in the amateur league of ${dev.uem.em.data.GameData.countryInText(x.country)}. They cost next to nothing; winning the Amateur Championship takes them up.")
    }
    KV("Price", formatMoney(x.cost), if (x.cost > o.balance) Ui.loss else Ui.text)
    KV("Your balance", formatMoney(o.balance))
    Pill("Arrange for 1 January") { vm.toast = Expansion.plan(w, o, x); vm.edit() }
}
