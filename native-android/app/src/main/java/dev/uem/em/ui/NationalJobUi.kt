package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.NationalJob
import dev.uem.em.mgmt.NationalJobs
import dev.uem.em.model.Competition
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/** Your job with a national team (see mgmt.NationalJobs): offers and open jobs, or the squad, the next event and what the federation thinks. */
@Composable
internal fun NationalScreen(vm: GameVm, w: World) {
    val job = NationalJobs.now(w)
    if (job == null) NoNationalJob(vm, w) else NationalDesk(vm, w, job)
}

/** What waits for you there: offers to answer, a squad to name. */
internal fun nationalWaiting(w: World): Int = w.nationalOffers.size + if (NationalJobs.now(w)?.let { NationalJobs.canName(w, it) } == true) 1 else 0

/** The home page's word on it, only when something is going on: an offer, a squad to name, an event under way. */
@Composable
internal fun NationalCard(vm: GameVm, w: World) {
    val job = NationalJobs.now(w)
    val team = w.teams.getOrNull(job?.teamId ?: w.nationalOffers.firstOrNull()?.teamId ?: -1) ?: return
    val event = w.comps.getOrNull(team.squadFor)?.takeIf { job != null && !it.done && team.roster.isNotEmpty() }
    val text = when {
        job == null -> if (w.nationalOffers.size == 1) "The federation wants you as head coach. Answer by ${Dates.format(w.nationalOffers[0].until)}." else "${w.nationalOffers.size} federations want you as head coach. Answer by ${Dates.format(w.nationalOffers.minOf { it.until })}."
        event == null -> return
        NationalJobs.canName(w, job) -> "Name your squad for ${event.short} by ${Dates.format(NationalJobs.lastDay(event))}."
        event.status == 0 -> "${event.short} starts ${Dates.format(event.startDay)}."
        else -> "${event.short} is under way."
    }
    Card("National team", onTitle = { vm.go(Screen.National) }) {
        Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.National) }, verticalAlignment = Alignment.CenterVertically) {
            TeamPic(team, 34.dp)
            HGap(10)
            Column(Modifier.weight(1f)) {
                TeamLink(w, team.id, size = 14.sp, weight = FontWeight.Bold)
                LinkedText(text, Ui.muted, 12.sp)
            }
            if (nationalWaiting(w) > 0) CountBubble(nationalWaiting(w), Ui.accent)
        }
    }
}

// ------------------------------------------------------------------------------------- without a job

@Composable
private fun NoNationalJob(vm: GameVm, w: World) {
    var title by rememberSaveable { mutableStateOf(w.orgs.getOrNull(w.userOrg)?.teams?.firstOrNull { w.teams[it].active }?.let { w.teams[it].titleId } ?: w.titles.firstOrNull() ?: "lol") }
    var all by rememberSaveable { mutableStateOf(false) }
    val posts = report(vm, w, "national-jobs|$title") { NationalJobs.posts(w, title) }
    Workspace(vm, "National team", "Open jobs", listOf(Screen.World, Screen.Rankings), summary = {
        item(key = "how") {
            Card("Coach a national team") {
                Facts("Beside your club you can be the head coach of one national team: you name its squad, choose its style and play its matches. " +
                    "The continental qualifiers are played in spring, the Nations Cup in November. The federation asks for a place at each event and looks at its coach on 1 December.", 13)
                if (w.userOrg < 0 || w.spectator) { Gap(6); EmptyNote("A job with a national team goes with a career at a club.") }
            }
        }
        for (o in w.nationalOffers) item(key = "offer${o.teamId}") {
            val team = w.teams[o.teamId]
            Card("Offer") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamPic(team, 44.dp)
                    HGap(10)
                    Column(Modifier.weight(1f)) {
                        TeamLink(w, team.id, size = 16.sp, weight = FontWeight.Bold, maxLines = 2)
                        Facts("The federation wants you as head coach. Answer by ${Dates.format(o.until)}.", 12)
                    }
                    HGap(8)
                    TitleTag(o.titleId)
                }
                Gap(8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Accept", Icons.Rounded.Done, Modifier.weight(1f)) {
                        if (NationalJobs.take(w, o.titleId, team.nationalOf) == null) vm.toast = NationalJobs.blocked(w, o.titleId, team.nationalOf) ?: "The job is not free." else vm.edit()
                    }
                    SecondaryButton("Decline", null, Modifier.weight(1f)) { NationalJobs.decline(w, o); vm.edit() }
                }
            }
        }
        if (w.nationalJobs.isNotEmpty()) item(key = "past") { PastJobs(w) }
    }) {
        item(key = "posts") {
            Card("Jobs by game") {
                Select("Game", w.titles.map { Catalogue.get(it).name }, w.titles.indexOf(title).coerceAtLeast(0)) { title = w.titles[it] }
                Facts("Your standing counts your club's name, your results in the game and at international events, and your work with national teams. In your club's country you are a little better known.", 12)
                Gap(6)
                if (posts == null) EmptyNote("Reading the nations…")
                else {
                    // (By strength: the last few you are not known enough for yet, then the strongest that would have you.)
                    val rows = if (all) posts else posts.filter { !it.open }.takeLast(4) + posts.filter { it.open }.take(12)
                    Table(listOf(Col("#", 24.dp), Col("Nation", 118.dp, false), Col("Strength", 58.dp), Col("You · asks", 66.dp), Col("", 52.dp)), rows.size,
                        onRow = { vm.go(Screen.Nation(title, rows[it].nat)) }) { r, c ->
                        val p = rows[r]
                        when (c) {
                            0 -> Num("${p.rank + 1}", Ui.muted)
                            1 -> LinkName("${flag(p.nat)} ${GameData.countries[p.nat]?.name ?: p.nat}", Screen.Nation(title, p.nat), Ui.text, 13.sp, FontWeight.SemiBold, 1, Modifier)
                            2 -> Num(dev.uem.em.sim.Scale.text(p.strength, 1))
                            3 -> Row { Num("${p.standing.roundToInt()}", if (p.open) Ui.win else Ui.loss, true); Num(" · ${p.demand.roundToInt()}", Ui.muted) }
                            // (Plain text, not a button of its own: it keeps the row's height, and the column fits a phone.)
                            else -> if (p.open && w.userOrg >= 0 && !w.spectator) Text("Take it", color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.clickable {
                                val (ok, text) = NationalJobs.apply(w, title, p)
                                vm.toast = text
                                if (ok) vm.edit()
                            }.padding(vertical = 8.dp)) else Facts("not yet", 11)
                        }
                    }
                    if (posts.none { it.open }) EmptyNote("No nation of this game would have you yet: win with your club first.")
                    TextButton(onClick = { all = !all }) { Text(if (all) "Show the jobs open to you" else "Show every nation", color = Ui.accent, fontSize = 13.sp) }
                }
            }
        }
    }
}

@Composable
private fun PastJobs(w: World) = Card("Your national teams") {
    for (j in w.nationalJobs.asReversed()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamPic(w.teams[j.teamId], 26.dp)
            HGap(8)
            Column(Modifier.weight(1f)) {
                TeamLink(w, j.teamId, weight = FontWeight.SemiBold)
                Facts("${j.season}${if (j.ended <= 0) "–" else if (Dates.year(j.ended) > j.season) "–${Dates.year(j.ended)}" else ""} · ${NationalJobs.record(j)}" + if (j.why.isNotEmpty()) " · ${j.why}" else "", 11)
            }
            HGap(8)
            TitleTag(j.titleId)
        }
    }
}

// ------------------------------------------------------------------------------------- the job

@Composable
private fun NationalDesk(vm: GameVm, w: World, job: NationalJob) {
    val team = w.teams[job.teamId]
    val event = w.comps.getOrNull(if (job.naming >= 0) job.naming else team.squadFor)?.takeIf { !it.done }
    var leaving by remember { mutableStateOf(false) }
    Workspace(vm, team.name, "Squad and plans", listOf(Screen.Team(team.id), Screen.Rankings), summary = {
        item(key = "job") {
            Card(null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamPic(team, 52.dp)
                    HGap(12)
                    Column(Modifier.weight(1f)) {
                        TeamLink(w, team.id, size = 18.sp, weight = FontWeight.Bold, maxLines = 2)
                        Facts("Head coach since ${Dates.format(job.day)} · contract until the end of ${job.until}", 12)
                    }
                    HGap(8)
                    TitleTag(job.titleId)
                }
                Gap(10)
                val ended = job.runs.filter { it.place > 0 }
                Tiles(listOf(
                    Tile("Federation's trust", "${job.trust.roundToInt()}/100", if (job.trust < NationalJobs.LOW) "your job is at risk" else if (job.trust < 40) "too low for a new contract" else null, Rate.color(job.trust)),
                    Tile("Series", "${ended.sumOf { it.won }}–${ended.sumOf { it.lost }}", dev.uem.em.core.counted(ended.size, "event")),
                    Tile("Best finish", ended.minByOrNull { it.place }?.let { ordinal(it.place) } ?: "—", ended.minByOrNull { it.place }?.let { r -> w.comps.getOrNull(r.compId)?.short }, subGo = ended.minByOrNull { it.place }?.let { Screen.Comp(it.compId) }),
                    Tile("Elo", "${team.elo.toInt()}", null),
                ))
            }
        }
        item(key = "event") { NationalEvent(vm, w, job, event) }
        if (job.runs.isNotEmpty()) item(key = "runs") { NationalRuns(w, job) }
        if (w.nationalJobs.size > 1) item(key = "past") { PastJobs(w) }
        item(key = "leave") {
            Card(null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Facts("You can give the job up at any time.", 12)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { leaving = true }) { Text("Step down", color = Ui.loss, maxLines = 1, softWrap = false) }
                }
            }
        }
    }) {
        if (team.roster.isNotEmpty() && event != null) item(key = "squad") { NationalSquad(vm, w, job, event) }
        item(key = "style") {
            val t = Catalogue.get(job.titleId)
            Card("Style of play") {
                val styles = listOf("") + t.styles
                Select("Style", styles.map { if (it.isEmpty()) "Your staff choose" else it.replaceFirstChar { c -> c.uppercase() } }, styles.indexOf(job.style).coerceAtLeast(0)) { NationalJobs.style(w, styles[it]); vm.edit() }
                Facts("How your nation plays its matches. A plan made for a match (Prepare) goes before it.", 12)
            }
        }
        if (event == null) wishes(vm, w, job)
    }
    if (leaving) AlertDialog(onDismissRequest = { leaving = false }, containerColor = Ui.card2,
        confirmButton = { TextButton(onClick = { leaving = false; NationalJobs.end(w, "you stepped down"); vm.edit() }) { Text("Step down", color = Ui.loss) } },
        dismissButton = { TextButton(onClick = { leaving = false }) { Text("Stay", color = Ui.muted) } },
        title = { Text("Leave ${team.name}?") },
        text = { Text("The federation looks for another coach. Your record stays on this page.") })
}

/** The event in front of the nation: what is asked, until when the squad can be changed, and its next match. */
@Composable
private fun NationalEvent(vm: GameVm, w: World, job: NationalJob, event: Competition?) {
    val run = event?.let { e -> job.runs.firstOrNull { it.compId == e.id } }
    Card(if (event == null) "Next event" else if (event.status == 1) "Under way" else "Next event") {
        if (event == null) {
            val c = nextNational(w, job)
            if (c != null) {
                CompLink(w, c.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2)
                Facts("Starts ${Dates.format(c.startDay)}. Your staff propose a squad on ${Dates.format(c.startDay - dev.uem.em.mgmt.Nations.SELECT_DAYS)}.", 12)
            } else Facts("No event with your nation is set. The continental qualifiers start in April, the Nations Cup in November.", 13)
            return@Card
        }
        CompLink(w, event.id, size = 15.sp, weight = FontWeight.Bold, maxLines = 2)
        if (run != null) KV("The federation asks you to", NationalJobs.goalText(event, run.goal))
        if (event.status == 0) KV("First match day", Dates.format(event.startDay))
        if (NationalJobs.canName(w, job)) KV("Squad to be named by", Dates.format(NationalJobs.lastDay(event)), Ui.gold)
        val next = Follow.upcoming(w, 2) { it == job.teamId }
        for (f in next) {
            Gap(6)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { vm.go(Screen.Match(f.id)) }.padding(vertical = 4.dp)) {
                Column(Modifier.width(62.dp)) { Facts(Dates.short(f.day), 12); Facts("Bo${f.bestOf}", 10) }
                val opp = if (f.a == job.teamId) f.b else f.a
                Box(Modifier.weight(1f)) { if (opp >= 0) TeamChip(w, opp, vm, 22.dp) else Facts("Opponent not known yet", 12) }
                TextButton(onClick = { vm.go(Screen.Prepare(f.id)) }) { Text("Prepare", color = Ui.accent, fontSize = 13.sp) }
            }
        }
        if (event.status == 1 && next.isEmpty()) Facts("No match of yours is set: wait for the other results.", 12)
        val due = dev.uem.em.game.Advance.userFixtureDue(w)?.takeIf { it.a == job.teamId || it.b == job.teamId }
        if (due != null) { Gap(8); PrimaryButton("Play live", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) { vm.startLive(due.id) } }
    }
}

/** The next event your nation can be at: its continent's qualifier of the season, or the Nations Cup. */
private fun nextNational(w: World, job: NationalJob): Competition? {
    val team = w.teams[job.teamId]
    val zone = GameData.countries[team.nationalOf]?.continent
    return w.comps.filter { it.titleId == job.titleId && it.status == 0 && (it.defKey == "${job.titleId}:enc" && (it.teamIds.isEmpty() || team.id in it.teamIds) || "continent:${job.titleId}:$zone" in it.entrants) }.minByOrNull { it.startDay }
}

@Composable
private fun NationalRuns(w: World, job: NationalJob) = Card("Events") {
    Table(listOf(Col("Season", 52.dp, false), Col("Event", 150.dp, false), Col("Asked", 54.dp), Col("Place", 50.dp), Col("Series", 52.dp)), job.runs.size) { r, c ->
        val x = job.runs[job.runs.size - 1 - r]
        val done = x.place > 0
        when (c) {
            0 -> Num("${x.season}", Ui.muted)
            1 -> CompLink(w, x.compId, w.comps.getOrNull(x.compId)?.short)
            2 -> Num(if (x.goal == 1) "win" else "top ${x.goal}", Ui.muted)
            3 -> Num(if (done) ordinal(x.place) else "—", if (!done) Ui.muted else if (x.place <= x.goal) Ui.win else Ui.loss, done)
            else -> Num(if (done) "${x.won}–${x.lost}" else "—")
        }
    }
}

/** The squad of the event: who starts where, who is on the bench; while it is being named, anybody can be exchanged. */
@Composable
private fun NationalSquad(vm: GameVm, w: World, job: NationalJob, event: Competition) {
    val team = w.teams[job.teamId]
    val t = Catalogue.get(job.titleId)
    val naming = NationalJobs.canName(w, job)
    val fielding = NationalJobs.canField(w, job)
    var swap by rememberSaveable(event.id) { mutableStateOf(-1) }
    var seat by rememberSaveable(event.id) { mutableStateOf(-1) }
    Card(if (naming) "Name your squad" else "Squad", right = {
        if (naming) TextButton(onClick = { if (NationalJobs.reset(w)) vm.edit(); swap = -1 }) { Text("Staff's proposal", color = Ui.accent, fontSize = 13.sp) }
    }) {
        Facts(if (naming) "Tap Change to call up somebody else, or a position to let another player of the squad start there. On ${Dates.format(NationalJobs.lastDay(event))} the squad is announced as it stands."
            else "The squad is registered. You can still choose who starts where.", 12)
        Gap(6)
        val bench = team.roster.filter { it !in team.lineup }
        @Composable fun line(id: Int, role: String, slot: Int) {
            val p = w.players.getOrNull(id)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(58.dp)) { Pill(role, if (seat == slot && slot >= 0) Ui.accentSoft else Ui.card2, if (slot >= 0) Ui.accent else Ui.muted, if (slot >= 0 && fielding) ({ seat = if (seat == slot) -1 else slot; swap = -1 }) else null) }
                HGap(6)
                if (p == null) { Facts("Vacant", 13); return@Row }
                PlayerPic(p, 32.dp)
                HGap(8)
                Column(Modifier.weight(1f)) {
                    PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.SemiBold)
                    Row { if (p.teamId >= 0) TeamLink(w, p.teamId, short = true, color = Ui.muted, size = 11.sp) else Facts("no club", 11)
                        if (slot >= 0 && p.mainRole != t.lineup[slot]) Facts("  out of position", 11)
                        if (!Lineups.available(w, p, team)) Text("  not available", color = Ui.loss, fontSize = 11.sp) }
                }
                Ovr(p.ca, 1)
                if (naming) TextButton(onClick = { swap = if (swap == id) -1 else id; seat = -1 }) { Text("Change", color = if (swap == id) Ui.gold else Ui.accent, fontSize = 13.sp) }
            }
            if (seat == slot && slot >= 0) SeatChoices(vm, w, team.roster.filter { it != id }) { NationalJobs.field(w, slot, it); seat = -1; vm.edit() }
            if (swap == id && naming) Replacements(vm, w, job, if (slot >= 0) t.lineup[slot] else p?.mainRole ?: t.lineup.first(), slot < 0) { if (NationalJobs.swap(w, id, it)) vm.edit() else vm.toast = "This player cannot join the squad"; swap = -1 }
        }
        team.lineup.forEachIndexed { i, id -> line(id, t.lineupRoles[i].short, i) }
        if (bench.isNotEmpty()) { SectionLabel("Substitutes"); for (id in bench) line(id, w.players.getOrNull(id)?.let { p -> if (p.mainRole in t.lineup) t.role(p.mainRole).short else p.mainRole.take(3).uppercase() } ?: "SUB", -1) }
        if (naming) {
            Gap(8)
            PrimaryButton("Announce the squad", Icons.Rounded.Done, Modifier.fillMaxWidth()) { NationalJobs.announce(w); vm.edit(); vm.toast = "The squad is announced" }
        }
    }
}

/** Another player of the squad for a place in the lineup. */
@Composable
private fun SeatChoices(vm: GameVm, w: World, ids: List<Int>, pick: (Int) -> Unit) = FlowRow(Modifier.fillMaxWidth().padding(start = 58.dp, bottom = 6.dp)) {
    for (id in ids) w.players.getOrNull(id)?.let { p -> Pill("${p.handle} · ${dev.uem.em.sim.Scale.text(p.ca, 0)}", Ui.accentSoft, Ui.accent) { pick(id) } }
}

/** Who else could be called up for a position, best first by the selectors' marks. */
@Composable
private fun Replacements(vm: GameVm, w: World, job: NationalJob, role: String, any: Boolean, pick: (Int) -> Unit) {
    val t = Catalogue.get(job.titleId)
    val roles = t.lineup.distinct()
    var at by rememberSaveable(role) { mutableStateOf(role.takeIf { it in roles } ?: roles.first()) }
    val team = w.teams[job.teamId]
    val list = report(vm, w, "national-pool|${job.teamId}|$at") { NationalJobs.candidates(w, job, at) }
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 8.dp)) {
        if (any) Select("Position", roles.map { t.role(it).name }, roles.indexOf(at).coerceAtLeast(0)) { at = roles[it] }
        if (list == null) { Facts("Looking for players…", 12); return@Column }
        val open = list.filter { it.player.id !in team.roster }
        if (open.isEmpty()) Facts("Nobody else of your nation plays here.", 12)
        for (x in open.take(12)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayerPic(x.player, 26.dp)
            HGap(8)
            Column(Modifier.weight(1f)) {
                PlayerLink(w, x.player.id, size = 13.sp, weight = FontWeight.SemiBold)
                Row { if (x.player.teamId >= 0) TeamLink(w, x.player.teamId, short = true, color = Ui.muted, size = 11.sp) else Facts("no club", 11); if (!x.main) Facts(" · 2nd position ", 11); if (x.hindrance.isNotEmpty()) LinkedText("  " + x.hindrance, Ui.loss, 11.sp) }
            }
            Ovr(x.player.ca, 1)
            if (x.hindrance.isEmpty()) TextButton(onClick = { pick(x.player.id) }) { Text("Call up", color = Ui.accent, fontSize = 13.sp) } else Spacer(Modifier.width(66.dp))
        }
    }
}

/** Between events: whom you want at the next naming, and whom you leave out. */
private fun LazyListScope.wishes(vm: GameVm, w: World, job: NationalJob) {
    item(key = "wishes") {
        val t = Catalogue.get(job.titleId)
        val roles = t.lineup.distinct()
        var at by rememberSaveable { mutableStateOf(roles.first()) }
        val list = report(vm, w, "national-pool|${job.teamId}|$at") { NationalJobs.candidates(w, job, at) }
        Card("Your next squad") {
            Facts("Your staff name the strongest players in form. Tell them whom you want in any case and whom you leave out; you can still change the squad when it is proposed.", 12)
            Gap(6)
            Tabs(roles.map { t.role(it).short }, roles.indexOf(at).coerceAtLeast(0)) { at = roles[it] }
            if (list == null) EmptyNote("Looking for players…")
            else if (list.isEmpty()) EmptyNote("Nobody of your nation plays this position.")
            else for ((i, x) in list.take(20).withIndex()) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(24.dp)) { Facts("${i + 1}", 12) }
                PlayerPic(x.player, 28.dp)
                HGap(8)
                Column(Modifier.weight(1f)) {
                    PlayerLink(w, x.player.id, size = 13.sp, weight = FontWeight.SemiBold)
                    Row { if (x.player.teamId >= 0) TeamLink(w, x.player.teamId, short = true, color = Ui.muted, size = 11.sp) else Facts("no club", 11); if (!x.main) Facts(" · 2nd position ", 11); if (x.hindrance.isNotEmpty()) LinkedText("  " + x.hindrance, Ui.loss, 11.sp) }
                }
                Ovr(x.player.ca, 1)
                HGap(4)
                val called = x.player.id in job.call; val left = x.player.id in job.leave
                Pill("Call up", if (called) Ui.accent else Ui.card2, if (called) Ui.onAccent else Ui.muted) { NationalJobs.wish(w, x.player.id, true); vm.edit() }
                Pill("Leave out", if (left) Ui.loss else Ui.card2, if (left) Ui.onAccent else Ui.muted) { NationalJobs.wish(w, x.player.id, false); vm.edit() }
            }
        }
    }
}
