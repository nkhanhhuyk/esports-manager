package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Ecosystem
import dev.uem.em.comp.Rulesets
import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.model.Competition
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * A team's road through its game's competitions this season: what it is in, what it can still reach
 * and how (each route with the team's standing on it), pending invitations to answer, and why it got
 * every place it had — with the ruleset each edition used.
 */
@Composable
fun RoadScreen(vm: GameVm, w: World, teamId: Int) {
    val team = w.teams[teamId]
    val t = Catalogue.get(team.titleId)
    val rules = Rulesets.of(team.titleId, w.season)
    val road = Ecosystem.road(w, team)
    val invites = w.invites.filter { it.teamId == teamId && w.comps[it.compId].season >= w.season - 1 }.sortedByDescending { it.day }
    Workspace(vm, "Qualification route", "Next events", listOf(Screen.Comps, Screen.Schedule), .44f, summary = {
        item {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                TeamPic(team, 44.dp); HGap(10)
                Column {
                    Text("Road to the next events", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Muted("${team.name} · ${w.leagues.getOrNull(team.leagueId)?.let { "${it.name} (tier ${it.tier})" } ?: "no league place"} · season ${w.season}", 12)
                }
            }
        }
        item {
            Card("Ruleset ${w.season}: ${rules.label}") {
                Muted(rules.status, 11)
                if (rules.source.isNotBlank()) Muted("Source: ${rules.source}", 10)
            }
        }
        if (dev.uem.em.comp.Formats.applies(team.titleId)) item { FormatCard(w, team.titleId) }
    }) {
        val pending = invites.filter { it.status == "pending" }
        if (pending.isNotEmpty()) item {
            Card("Invitations to answer") {
                for (inv in pending) {
                    val c = w.comps[inv.compId]
                    Text(c.name, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.Comp(c.id)) })
                    Muted("Invited as ${dev.uem.em.core.ordinal(inv.rank)} in the regional standings. Answer by ${Dates.format(inv.deadline)} (unanswered: the staff accept). Starts ${Dates.format(c.startDay)}. Declining passes the place to the next team in the standings and cannot be undone.", 11)
                    if (w.isUserTeam(teamId)) Row {
                        TextButton(onClick = { Ecosystem.respond(w, inv, true, null); vm.edit() }) { Text("Accept", color = Ui.win) }
                        TextButton(onClick = { Ecosystem.respond(w, inv, false, "declined by ${team.short}"); vm.edit() }) { Text("Decline", color = Ui.loss) }
                    }
                }
            }
        }
        item {
            Card("This season") {
                if (road.isEmpty()) Muted("No competition of ${t.short} this season concerns ${team.short} (no league place, no ranking position, no open qualifier in its region).", 11)
                for (r in road) RoadRow(vm, w, r)
            }
        }
        item {
            // The latest seasons first, stopping once 20 events are found (older events keep their ledgers packed).
            val past = remember(w.season, teamId) {
                val found = ArrayList<dev.uem.em.model.Competition>()
                for (s in w.season - 1 downTo (w.comps.minOfOrNull { it.season } ?: w.season)) {
                    if (found.size >= 20) break
                    for (c in w.comps) if (c.season == s && c.titleId == team.titleId && c.entries.any { it.teamId == teamId }) found.add(c)
                }
                found.sortedByDescending { it.startDay }.take(20)
            }
            if (past.isNotEmpty()) Card("Earlier seasons — why ${team.short} were in") {
                for (c in past) {
                    val e = c.entries.lastOrNull { it.teamId == teamId } ?: continue
                    Text("${c.name}", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.go(Screen.Comp(c.id)) })
                    Muted(Ecosystem.whyText(w, e) + (if (e.status != "in") " (${e.status})" else "") + " · ruleset ${Rulesets.get(c.rules)?.label ?: "game calendar"}", 10)
                }
            }
        }
    }
}

@Composable
private fun RoadRow(vm: GameVm, w: World, r: Ecosystem.Road) {
    val col = when (r.good) { true -> Ui.win; false -> Ui.loss; null -> Ui.gold }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Ui.card2, RoundedCornerShape(8.dp)).clickable { vm.go(Screen.Comp(r.comp.id)) }.padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.comp.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(r.status, color = col, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Muted("${Dates.short(r.comp.startDay)} · ${tierName(r.comp)}", 10)
        for (line in r.detail.split("\n")) Text(line, color = Ui.text, fontSize = 11.sp)
    }
}

private fun tierName(c: Competition) = when (c.tier) {
    dev.uem.em.model.CompTier.WORLDS -> "world championship"; dev.uem.em.model.CompTier.INTERNATIONAL -> "international"
    dev.uem.em.model.CompTier.LEAGUE -> "top league"; dev.uem.em.model.CompTier.CHALLENGER -> "qualifier / lower tier"; else -> "custom"
}

@Composable
private fun Ledger(vm: GameVm, w: World, entries: List<dev.uem.em.model.QualEntry>) {
    // By league (the leagues with more places first, then the stronger), each league's entries in the order they were
    // recorded: the 1st seed first (the owner, 22 Dec 2026, found the ledger in no visible order).
    val groups = entries.withIndex().groupBy { (_, e) -> Ecosystem.entryLeague(w, e) }.entries
        .sortedWith(compareByDescending<Map.Entry<Int, List<IndexedValue<dev.uem.em.model.QualEntry>>>> { g -> g.value.count { it.value.status == "in" } }
            .thenByDescending { g -> (w.leagues.getOrNull(g.key)?.teamIds?.takeIf { it.isNotEmpty() } ?: g.value.map { it.value.teamId }).map { w.teams[it].elo }.average() })
    for ((lid, list) in groups) {
        val ins = list.count { it.value.status == "in" }
        // (Clubs without a league: their region, unless they come from several, as the national champions of the amateur finals do.)
        val label = w.leagues.getOrNull(lid)?.short ?: list.map { w.teams[it.value.teamId].region }.distinct().let { if (it.size == 1) GameData.regionName(it[0]) else "All regions" }
        LinkedText("$label · $ins place${if (ins == 1) "" else "s"}", color = Ui.accent, size = 11.sp, weight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        var seed = 0
        for ((_, e) in list.sortedBy { it.index }) Row(Modifier.padding(vertical = 2.dp).clickable { vm.go(Screen.Team(e.teamId)) }, verticalAlignment = Alignment.CenterVertically) {
            if (e.status == "in") seed++
            Text(if (e.status == "in") "#$seed" else "–", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(26.dp))
            TeamPic(w.teams[e.teamId], 18.dp); HGap(6)
            Column(Modifier.weight(1f)) {
                Text(w.teams[e.teamId].name + (if (e.status != "in") "  (${e.status})" else ""), color = if (e.status == "in") Ui.text else Ui.muted, fontSize = 12.sp)
                LinkedText(Ecosystem.whyText(w, e), size = 10.sp, color = Ui.muted)
            }
        }
    }
}

/** A competition's entry routes (before it starts) and its qualification ledger (after): who got in, how, from which result. */
@Composable
fun QualificationCard(vm: GameVm, w: World, c: Competition) {
    Card("How teams get in") {
        Rulesets.get(c.rules)?.let { Muted("Ruleset: ${it.label}. ${it.status}", 10) }
        Muted("Format: ${dev.uem.em.comp.Formats.stagesText(c)}", 10)
        for (rule in c.entrants) LinkedText("• " + Ecosystem.describe(w, c, rule), size = 12.sp)
        if (c.entries.isNotEmpty()) {
            Gap(6)
            Text(if (c.defKey.endsWith(":playin")) "Qualification ledger" else "Qualification ledger — main event", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Ledger(vm, w, c.entries)
        }
        // The event's play-in / wildcard (its own competition, played first): its routes and ledger too.
        if (c.defKey.isNotBlank() && !c.defKey.endsWith(":playin")) for (pi in w.comps.filter { it.season == c.season && it.defKey == c.defKey + ":playin" }) {
            Gap(8)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("How teams get into the ", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                CompLink(w, pi.id, Ecosystem.shortLabel(w, pi), color = Ui.accent, size = 13.sp, weight = FontWeight.Bold)
            }
            for (rule in pi.entrants) LinkedText("• " + Ecosystem.describe(w, pi, rule), size = 12.sp)
            if (pi.entries.isEmpty()) Note("Its entrants are decided when it starts.", 10) else Ledger(vm, w, pi.entries)
        }
        val inv = w.invites.filter { it.compId == c.id }
        if (inv.isNotEmpty()) {
            Gap(6)
            Text("Invitations", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            for (i in inv.sortedBy { it.rank }) Muted("${dev.uem.em.core.ordinal(i.rank)} ${w.teams[i.teamId].name}: ${i.status} (${Dates.short(i.day)})", 11)
        }
        // Where this event's places lead.
        val next = w.comps.filter { o -> o.season == c.season && o.entrants.any { r -> r.split(':').getOrNull(1) == c.id.toString() && r.split(':')[0] in setOf("top", "qual", "promo", "bottom", "msiwin", "msiseed", "msiregion", "winregion") } }
        if (next.isNotEmpty()) {
            Gap(6)
            Text("Places lead to", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            for (o in next) for (r in o.entrants.filter { it.split(':').getOrNull(1) == c.id.toString() }) Text("• ${o.name}: ${Ecosystem.describe(w, o, r)}", color = Ui.accent, fontSize = 12.sp, modifier = Modifier.clickable { vm.go(Screen.Comp(o.id)) })
        }
    }
}

/**
 * A game's competition structure (as the latest major patch left it), the reforms announced for later seasons with a
 * read-only preview of their effect, the archive of every change (by year and type, with ids and status) and the
 * leagues' lineage (mergers, splits).
 */
@Composable
fun FormatCard(w: World, titleId: String) {
    val lines = dev.uem.em.comp.Formats.summary(w, titleId)
    if (lines.isEmpty()) return
    val tf = w.formats[titleId]
    Card("Competition structure — ${Catalogue.get(titleId).short}") {
        Note("Next season's calendar, as the latest major patch left it. Formats change only with a major patch after the world championship, at most every two seasons — announced for next season or, sometimes, a season further ahead. Fictional future decisions, not real announcements.", 10)
        // (A tag of two letters, as Brazil's second division "CD", is a link where the text is known to be about the game's leagues.)
        val tiny = remember(w, titleId, w.leagues.size) { w.leagues.filter { it.titleId == titleId && it.until == 0 && it.short.length == 2 }.map { it.id } }
        for (l in lines) LinkedText("• $l", size = 11.sp, leagues = tiny)
        // Announced for later seasons: what will change, and a preview.
        val pend = tf?.pending?.filter { it.status == "announced" }.orEmpty()
        if (pend.isNotEmpty()) {
            Gap(6)
            Text("Announced", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            for (p in pend) {
                Text("From ${p.effective}: ${p.text}", color = Ui.accent, fontSize = 11.sp)
                val next = dev.uem.em.comp.Formats.pendingFormat(p)
                if (next != null) for (d in dev.uem.em.comp.Formats.preview(w, titleId, next)) Muted("   · $d", 10)
                else Muted("   · Carried out before the ${p.effective} season starts.", 10)
            }
        }
        val log = tf?.log.orEmpty()
        if (log.isNotEmpty()) {
            Gap(6)
            Text("Reform archive", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            val years = listOf("All years") + log.map { it.season }.distinct().sortedDescending().map { "$it" }
            val types = listOf("All changes", "Seeds", "Event size", "Play-ins", "Stage format", "Best-of", "Qualification", "Leagues", "Promotion / franchising", "Other")
            fun typeOf(k: String) = when (k) { "seeds" -> 1; "expand", "shrink" -> 2; "playin+", "playin-", "playin~" -> 3; "group", "bracket" -> 4; "bo" -> 5; "qual", "winner", "runner", "lcq" -> 6
                "expandleague", "merge", "split", "recognize", "associate", dev.uem.em.comp.Unions.OUT, dev.uem.em.comp.Unions.JOIN, dev.uem.em.comp.Unions.APART -> 7; "prorel+", "prorel-", "promofmt" -> 8; else -> 9 }
            var yi by androidx.compose.runtime.saveable.rememberSaveable(titleId) { androidx.compose.runtime.mutableStateOf(0) }
            var ti by androidx.compose.runtime.saveable.rememberSaveable(titleId) { androidx.compose.runtime.mutableStateOf(0) }
            Row { Select("", years, yi) { yi = it }; Select("", types, ti) { ti = it } }
            val shown = log.asReversed().filter { (yi == 0 || "${it.season}" == years[yi]) && (ti == 0 || typeOf(it.kind) == ti) }
            if (shown.isEmpty()) Note("No change of that kind.", 10)
            for (ch in shown.take(30)) {
                LinkedText("${ch.season} · ${ch.text}", Ui.accent, 11.sp)
                Muted("Effective ${if (ch.effective > 0) ch.effective else ch.season + 1} · ${ch.status.ifEmpty { "effective" }}${if (ch.why.isNotBlank()) " · ${ch.why}" else ""}", 10)
            }
        }
        // Leagues that ended in a merger or a split: their seasons stay in their own history.
        val former = w.leagues.filter { it.titleId == titleId && it.until > 0 && !it.academy }
        if (former.isNotEmpty()) {
            Gap(6)
            Text("Former leagues", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            for (l in former) Muted("${l.name}: until ${l.until} → ${l.successors.mapNotNull { w.leagues.getOrNull(it)?.short }.joinToString().ifEmpty { "—" }}", 10)
        }
    }
}

/**
 * Qualification race toward the world championship for a league (the Worlds page: pick the league): each team's
 * circuit points and status — locked, a berth, the regional finals, the best of the rest, still alive or out.
 * Projections are labelled; nothing here changes the save.
 */
@Composable
fun RaceCard(vm: GameVm, w: World, c: Competition) {
    val evolving = dev.uem.em.comp.Formats.applies(c.titleId)
    // The top leagues, and a league below them in the years it has earned a place of its own (see Coefficients). A league without one races for the
    // Wildcard Championship: on its own page, and on the event's.
    val below = androidx.compose.runtime.remember(c.id, w.day) { if (evolving) dev.uem.em.comp.Race.below(w, c.titleId, c.season) else emptyList() }
    val wild = androidx.compose.runtime.remember(c.id, w.day) { dev.uem.em.comp.Race.wildLeagues(w, c.titleId, c.season) }
    val event = dev.uem.em.comp.Wildcard.isIt(c)
    val leagues = if (event) wild else if (c.leagueId >= 0) listOfNotNull(w.leagues.getOrNull(c.leagueId)?.takeIf { evolving && (it.tier == 1 || it in below) || it in wild })
        else if (evolving) dev.uem.em.comp.Formats.tier1(w, c.titleId) + below else emptyList()
    if (leagues.isEmpty() || (c.tier != dev.uem.em.model.CompTier.WORLDS && !event && c.leagueId < 0)) return
    var li by androidx.compose.runtime.saveable.rememberSaveable(c.id) { androidx.compose.runtime.mutableIntStateOf(0) }
    val league = leagues[li.coerceIn(0, leagues.size - 1)]
    // What-if (in memory only): a team's result in the next points event.
    val next = androidx.compose.runtime.remember(league.id, c.season, vm.version) { dev.uem.em.comp.Race.nextEvent(w, league, c.season) }
    val cands = league.teamIds.filter { w.teams[it].active }
    var who by androidx.compose.runtime.remember(league.id) { mutableIntStateOf(0) }
    var what by androidx.compose.runtime.remember(league.id) { mutableIntStateOf(0) }
    val bonus = if (next == null || what == 0 || who == 0) emptyMap() else mapOf(cands[who - 1] to if (what == 1) next.second else next.third)
    val rows = androidx.compose.runtime.remember(league.id, c.season, vm.version, bonus) { dev.uem.em.comp.Race.league(w, league, c.season, bonus) }
    val target = if (league in wild) dev.uem.em.comp.Wildcard.of(w, c.titleId, c.season) else dev.uem.em.comp.Race.worldsOf(w, c.titleId, c.season)
    Card("Qualification race: ${target?.short ?: "Worlds"} ${c.season}") {
        if (leagues.size > 1) Select("League", leagues.map { it.short }, li) { li = it }
        if (next != null) Row {
            Select("What if", listOf("—") + cands.map { w.teams[it].short }, who.coerceIn(0, cands.size)) { who = it }
            Select("", listOf("no scenario", "wins ${next.first.short}", "is runner-up in ${next.first.short}"), what) { what = it }
        }
        if (bonus.isNotEmpty()) Text("What-if preview (not saved): ${w.teams[bonus.keys.first()].short} +${bonus.values.first().toInt()} points from ${next!!.first.short}. Results already decided do not change.", color = Ui.gold, fontSize = 11.sp)
        Note("Circuit points this season and each team's route. \"Projected\" and \"Conditional\" lines follow today's table and can change; \"Locked\" and \"Eliminated\" are settled.", 10)
        for (r in rows) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Team(r.teamId)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamPic(w.teams[r.teamId], 18.dp); HGap(6)
            Column(Modifier.weight(1f)) {
                Text(w.teams[r.teamId].short + "  ·  ${r.points} pts", color = Ui.text, fontSize = 12.sp)
                Muted(r.detail, 10)
            }
            Text(r.status, color = when (r.good) { true -> Ui.win; false -> Ui.loss; null -> Ui.gold }, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

