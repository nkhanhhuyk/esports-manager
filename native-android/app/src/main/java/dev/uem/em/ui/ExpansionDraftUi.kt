package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.DraftTurn
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.ExpansionDraft
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.LeagueDraft
import dev.uem.em.model.Competition
import dev.uem.em.model.League
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlin.math.ceil

/** On a league's page: the expansion draft that is coming, goes on or was held this season. */
@Composable
internal fun ExpansionDraftCard(vm: GameVm, w: World, c: Competition) {
    val l = w.leagues.getOrNull(c.leagueId)?.takeIf { c.season == w.season } ?: return
    val d = ExpansionDraft.near(w, l) ?: return
    val open = { vm.go(Screen.ExpansionDraft(l.id, d.season)) }
    Card("Expansion draft ${d.season}", onTitle = open) {
        Note(when (d.status) {
            ExpansionDraft.OPEN -> "Two clubs join on 1 January ${d.season} and pick players from the others. Until then every club names whom it keeps."
            ExpansionDraft.PICKING -> "The new clubs are picking: ${d.done.size} of ${d.turns.size} turns are over."
            else -> "${counted(d.done.count { it.player >= 0 }, "player")} went to the new clubs on ${Dates.format(d.day)}."
        })
        CardLink(if (d.status == ExpansionDraft.DONE) "See the picks" else "Open the draft", open)
    }
}

/** A league's expansion draft (see mgmt.ExpansionDraft): whom your club keeps and what your organisation offers for a place, then the picks, yours included. */
@Composable
internal fun ExpansionDraftScreen(vm: GameVm, w: World, leagueId: Int, season: Int) {
    val l = w.leagues.getOrNull(leagueId)
    val d = w.drafts.lastOrNull { it.leagueId == leagueId && it.season == season && it.status != ExpansionDraft.OFF }
    if (l == null || d == null) { Card { EmptyNote("There is no expansion draft for this season.") }; return }
    val t = Catalogue.get(l.titleId)
    val mine = ExpansionDraft.mine(w, l)
    val turn = ExpansionDraft.turn(w, d)
    val yours = turn != null && ExpansionDraft.waits(w) === d
    Workspace(vm, "Expansion draft", "Players", listOf(Screen.Transfers, Screen.Regions), .37f, summary = {
        item(key = "about") { About(w, l, d, t, turn) }
        if (d.status == ExpansionDraft.OPEN && ExpansionDraft.mayBid(w, l)) item(key = "bid") { Bid(vm, w, l, d, t) }
        if (yours) item(key = "team") { Lineup(w, turn!!, t) }
        if (d.status == ExpansionDraft.PICKING && d.done.isNotEmpty()) item(key = "so far") { SoFar(w, d, t) }
        if (w.drafts.any { it !== d && it.status == ExpansionDraft.DONE }) item(key = "others") { Others(vm, w, d) }
    }) {
        if (d.status == ExpansionDraft.OPEN) {
            if (mine != null) item(key = "keep") { Keep(vm, w, d, mine, t) }
            item(key = "open") { Likely(w, l, d, t) }
        }
        if (yours) item(key = "pool") { Pool(vm, w, d, turn!!, t) }
        if (d.status == ExpansionDraft.DONE) picks(vm, w, d, t)
        if (d.status != ExpansionDraft.OPEN) item(key = "kept") { Kept(w, d) }
    }
}

@Composable
private fun About(w: World, l: League, d: LeagueDraft, t: TitleDef, turn: Team?) {
    val fresh = d.turns.distinct()
    Card("${t.short} · ${d.season}") {
        LeagueLink(w, l, 16, FontWeight.Bold)
        Gap(4)
        when (d.status) {
            ExpansionDraft.OPEN -> { KV("The lists close", Dates.format(Dates.day(d.season - 1, 12, 31))); KV("The draft", Dates.format(Dates.day(d.season, 1, 1))) }
            ExpansionDraft.PICKING -> { KV("The draft", Dates.format(d.day)); KV("Turns", "${d.done.size} of ${d.turns.size}"); turn?.let { KV("Next to pick") { TeamLink(w, it.id, weight = FontWeight.SemiBold) } } }
            else -> { KV("The draft", Dates.format(d.day)); KV("Players picked", "${d.done.count { it.player >= 0 }}") }
        }
        for ((i, id) in fresh.withIndex()) KV("New club ${i + 1}") { TeamLink(w, id, weight = FontWeight.SemiBold) }
        Explain {
            Note("When a top league takes in two clubs, each of the others keeps ${ExpansionDraft.keeps(t.id)} players. On New Year's Day the new clubs pick from the rest in turns; who begins is drawn, and the order turns round after each round.")
            Note("A club loses one player at most, and the league pays it ${"%.0f".format(ExpansionDraft.PAID * 100)} % of the market value. The player brings the contract they have. A club that comes up with its own players picks ${ExpansionDraft.EXTRA} at most.")
            Note("Only players under contract for ${d.season} count. Whatever a new club still needs afterwards it signs on the market.")
        }
    }
}

/** Your list: who stays, who can be picked, and what the league pays for them. */
@Composable
private fun Keep(vm: GameVm, w: World, d: LeagueDraft, team: Team, t: TitleDef) {
    val named = d.kept.firstOrNull { it.team == team.id }?.players.orEmpty()
    val list = ExpansionDraft.squad(w, team, d.season).sortedByDescending { ExpansionDraft.worth(w, it) }
    val kept = ExpansionDraft.kept(w, d, team)
    val n = ExpansionDraft.keeps(t.id)
    Card("Whom ${team.name} keep", right = { Muted("${named.count { id -> list.any { it.id == id } }} of $n") }) {
        if (list.size <= n) { Note("Nobody of yours can be picked: you have ${counted(list.size, "player")} under contract for ${d.season}."); return@Card }
        Note("Tick up to $n players. The new clubs can take one of the others. Places you leave open go to the best of the rest.")
        for (p in list) {
            val on = p.id in named
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Checkbox) { val r = ExpansionDraft.name(w, d, team, p); if (r.ok) vm.edit() else vm.toast = r.text }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(on, null)
                HGap(8); PlayerPic(p, 32.dp); HGap(8)
                Column(Modifier.weight(1f)) {
                    PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.Bold)
                    Facts("${t.role(p.mainRole).name} · ${Dates.ageAt(p.birth, w.day)} · until ${p.contractEnd}")
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Ovr(p.ca); Facts(" · ${Extras.potentialText(w, p)}") }
                    Text(if (on) "stays" else if (p.id in kept) "stays as it is now" else "can be picked for ${formatMoney(ExpansionDraft.pays(w, p))}", color = if (p.id in kept) Ui.muted else Ui.loss, fontSize = 11.sp)
                }
            }
        }
        if (named.isNotEmpty()) SecondaryButton("Leave it to the staff") { ExpansionDraft.leaveToStaff(d, team); vm.edit() }
    }
}

/** Whom the other clubs would leave open if the lists closed today. */
@Composable
private fun Likely(w: World, l: League, d: LeagueDraft, t: TitleDef) {
    val rows = remember(w.day, d.kept.sumOf { it.players.sum() + 1 }, l.teamIds.size) {
        l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }.map { team -> team to ExpansionDraft.kept(w, d, team).let { k -> ExpansionDraft.squad(w, team, d.season).filter { it.id !in k } } }
    }
    Card("If the lists closed today") {
        Note("Who could be picked from each club. The others name their players on the last day.")
        for ((team, open) in rows) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamLink(w, team.id, size = 13.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            HGap(8)
            Column(horizontalAlignment = Alignment.End) {
                // (Not "nobody": there is a player of that name.)
                if (open.isEmpty()) Facts("all of them stay")
                for (p in open) Row(verticalAlignment = Alignment.CenterVertically) { PlayerLink(w, p.id, size = 13.sp); Facts(" · ${t.role(p.mainRole).short} · "); Ovr(p.ca, size = 12) }
            }
        }
    }
}

/** An amount to one or two digits ("$1.2M"): what others will offer is a guess. */
private fun about(x: Double): Double { var unit = 1000.0; while (x / unit >= 100) unit *= 10; return ceil(x / unit) * unit }

/** What your organisation offers for one of the places. */
@Composable
private fun Bid(vm: GameVm, w: World, l: League, d: LeagueDraft, t: TitleDef) {
    val o = w.orgs[w.userOrg]
    val least = Leagues.entryFee(l)
    val others = remember(w.day, l.id) { Leagues.bids(w, l).entries.sortedByDescending { it.value } }
    Card("A place for ${o.name}?") {
        Muted("One of the two places goes to the organisation that offers most. You have no ${t.short} team, and ${l.name} is at home where you are.")
        KV("At least", formatMoney(least))
        KV("Your balance", formatMoney(o.balance))
        KV("Expected from others", if (others.isEmpty()) "no offers" else "up to about ${formatMoney(about(others.first().value))}")
        if (others.isNotEmpty()) FlowRow { for ((org, _) in others.take(4)) OrgLink(w, org.id, color = Ui.muted, size = 12.sp, modifier = Modifier.padding(end = 10.dp, bottom = 4.dp)) }
        if (d.bid > 0) {
            KV("Your offer", formatMoney(d.bid), Ui.accent)
            Pill("Take it back") { vm.toast = ExpansionDraft.offer(w, d, 0.0).text; vm.edit() }
            return@Card
        }
        val sums = listOf(1.0, 1.25, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 7.0, 10.0).map { ceil(least * it / 10_000) * 10_000 }.distinct().filter { it <= o.balance }
        if (sums.isEmpty()) { Note("That is more than you have."); return@Card }
        var pick by rememberSaveable(d.season) { mutableIntStateOf(0) }
        Gap(4)
        Select("Offer", sums.map { formatMoney(it) }, pick.coerceIn(sums.indices)) { pick = it }
        PrimaryButton("Offer ${formatMoney(sums[pick.coerceIn(sums.indices)])}", Icons.Rounded.Done, Modifier.fillMaxWidth()) {
            val r = ExpansionDraft.offer(w, d, sums[pick.coerceIn(sums.indices)]); vm.toast = r.text; if (r.ok) vm.edit()
        }
        Note("You pay on 1 January, and only if you get the place. The team then picks its first players in this draft.")
    }
}

/** The team of yours that picks: who is there, which positions are open. */
@Composable
private fun Lineup(w: World, team: Team, t: TitleDef) {
    val here = team.roster.map { w.players[it] }.filter { !it.retired }
    Card(team.name, right = { Muted(counted(here.size, "player")) }) {
        for (role in t.lineup.distinct()) KV(t.role(role).name) {
            Column(horizontalAlignment = Alignment.End) {
                val all = here.filter { it.mainRole == role }
                if (all.isEmpty()) Facts("open") else for (p in all) Row(verticalAlignment = Alignment.CenterVertically) { PlayerLink(w, p.id, weight = FontWeight.SemiBold); HGap(6); Ovr(p.ca) }
            }
        }
        KV("Wages a season", formatMoney(here.sumOf { it.salary }))
    }
}

/** Your turn: everybody who can be picked. */
@Composable
private fun Pool(vm: GameVm, w: World, d: LeagueDraft, team: Team, t: TitleDef) {
    val turn = d.done.size
    val pool = remember(d, turn, w.day) { ExpansionDraft.pool(w, d).sortedByDescending { it.ca } }
    var chosen by rememberSaveable(turn) { mutableIntStateOf(-1) }
    val p = pool.firstOrNull { it.id == chosen }
    val left = (turn until d.turns.size).count { d.turns[it] == team.id }
    Card("Your turn", right = { Muted("${counted(left, "pick")} left") }) {
        if (pool.isEmpty()) Note("Nobody is left who could be picked.")
        else {
            Note("Tap a row, then pick. The player brings the contract they have.")
            SortTable(pool, listOf(
                SCol("Player", 132.dp, false) { x -> PlayerChip(x, vm, 24.dp) },
                SCol("Role", 44.dp, false, key = { t.lineup.indexOf(it.mainRole).toDouble() }) { x -> Instructions(t.role(x.mainRole).short, 11) },
                SCol("CA", 38.dp, key = { it.ca }) { x -> Ovr(x.ca) },
                SCol("PA", 54.dp, key = { it.pa }) { x -> Num(Extras.potentialText(w, x), Ui.muted) },
                SCol("Age", 36.dp, key = { Dates.ageAt(it.birth, w.day).toDouble() }) { x -> Num("${Dates.ageAt(x.birth, w.day)}") },
                SCol("From", 64.dp, false) { x -> TeamLink(w, x.teamId, short = true, size = 12.sp) },
                SCol("Salary", 66.dp, key = { it.salary }) { x -> Num(formatMoney(x.salary)) },
                SCol("Until", 44.dp, key = { it.contractEnd.toDouble() }) { x -> Num("${x.contractEnd}", Ui.muted) },
            ), onRow = { chosen = it.id }, highlight = { it.id == chosen })
        }
        Gap(8)
        val no = p?.let { ExpansionDraft.refuses(w, team, it) }
        if (no != null) Muted(no)
        fun done(r: dev.uem.em.mgmt.Academies.Result) { vm.toast = r.text; if (r.ok) vm.edit() }
        if (p != null && no == null) PrimaryButton("Pick ${p.handle}", Icons.Rounded.Done, Modifier.fillMaxWidth()) { done(ExpansionDraft.pick(w, d, p)) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (pool.isNotEmpty()) SecondaryButton("Let the staff pick") { done(ExpansionDraft.staffPick(w, d)) }
            SecondaryButton("Pass") { done(ExpansionDraft.pick(w, d, null)) }
        }
    }
}

/** The turns so far, the latest first. */
@Composable
private fun SoFar(w: World, d: LeagueDraft, t: TitleDef) = Card("So far") {
    for (i in d.done.indices.reversed()) { val x = d.done[i]
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Facts("${i + 1}"); HGap(8)
            TeamLink(w, x.team, size = 12.sp, modifier = Modifier.weight(1f))
            if (x.player < 0) Facts("pass") else Column(horizontalAlignment = Alignment.End) {
                Row { PlayerLink(w, x.player, weight = FontWeight.SemiBold); Facts(" · ${t.role(w.players[x.player].mainRole).short}") }
                TeamLink(w, x.from, size = 11.sp, color = Ui.muted)
            }
        }
    }
}

/** Every pick, and what came of it. */
private fun LazyListScope.picks(vm: GameVm, w: World, d: LeagueDraft, t: TitleDef) = item(key = "picks") {
    val rows = remember(d, w.day) { d.done.withIndex().filter { it.value.player >= 0 }.map { (i, x) -> Pick(i + 1, x, w.players[x.player], ExpansionDraft.since(w, d, x)) } }
    Card("The picks") {
        if (rows.isEmpty()) { EmptyNote("The new clubs took nobody."); return@Card }
        SortTable(rows, listOf(
            SCol("Turn", 40.dp, false, key = { it.turn.toDouble() }) { x -> Num("${x.turn}", Ui.muted) },
            SCol("Player", 132.dp, false) { x -> PlayerChip(x.p, vm, 24.dp) },
            SCol("Role", 44.dp, false) { x -> Instructions(t.role(x.p.mainRole).short, 11) },
            SCol("To", 118.dp, false) { x -> TeamChip(w, x.x.team, vm, 18.dp) },
            SCol("From", 118.dp, false) { x -> TeamChip(w, x.x.from, vm, 18.dp) },
            SCol("Paid", 64.dp, key = { it.x.paid }) { x -> Num(formatMoney(x.x.paid)) },
            SCol("Games", 48.dp, key = { it.since.first.toDouble() }) { x -> Num("${x.since.first}") },
            SCol("Rating", 52.dp, key = { it.since.second }) { x -> if (x.since.first > 0) Num("%.2f".format(x.since.second)) else Num("—", Ui.muted) },
            SCol("Now at", 118.dp, false) { x -> if (x.p.teamId >= 0) TeamChip(w, x.p.teamId, vm, 18.dp) else Facts(if (x.p.retired) "retired" else "no club") },
        ))
        Note("Games and rating are the ones for the club that picked them.")
    }
}
private class Pick(val turn: Int, val x: DraftTurn, val p: Player, val since: Pair<Int, Double>)

/** Whom each club kept. */
@Composable
private fun Kept(w: World, d: LeagueDraft) = Card("Who was kept") {
    for (k in d.kept.filter { it.team in d.members }) Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        TeamLink(w, k.team, size = 13.sp, weight = FontWeight.SemiBold)
        PlayerNames(w, k.players, color = Ui.muted)
    }
}

/** The other drafts of the career, the latest first. */
@Composable
private fun Others(vm: GameVm, w: World, d: LeagueDraft) = Card("Other expansion drafts") {
    for (x in w.drafts.filter { it !== d && it.status == ExpansionDraft.DONE }.reversed().take(12)) {
        val l = w.leagues[x.leagueId]
        CardLink("${Catalogue.get(l.titleId).short} · ${l.short} ${x.season}") { vm.go(Screen.ExpansionDraft(l.id, x.season)) }
    }
}
