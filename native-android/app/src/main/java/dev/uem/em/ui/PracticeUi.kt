package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import dev.uem.em.comp.Fearless
import dev.uem.em.core.counted
import dev.uem.em.model.PrepPlan
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.DraftSession
import dev.uem.em.sim.Rehearsal
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.TitleDef
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A mock draft on the practice page (see sim.Rehearsal): it lives with the app, never in the save. */
internal class PracticeDraft(val room: Rehearsal.Room) {
    val steps = mutableStateListOf<Rehearsal.Step>()
    /** Somebody thinks (worked out beside the page). */
    var busy by mutableStateOf(false)
    /** The draft as it stands. */
    var view by mutableStateOf<DraftSession?>(null)
    /** Your chance before the first step. */
    var start by mutableStateOf(-1.0)
    private val codes get() = steps.map { it.code }
    val chance: Double get() = steps.lastOrNull()?.chance ?: start
    val over: Boolean get() = view?.done == true
    val yours: Boolean get() = view?.current()?.first == room.me

    /** Takes your step ([id], for [slot]), then the other side's until it is your turn again; [both]: your staff finish it for you. */
    fun go(vm: GameVm, id: String? = null, slot: Int = -1, both: Boolean = false) = think(vm) {
        if (view == null) { val (v, c) = withContext(Dispatchers.Default) { room.session(emptyList()) to room.chance(emptyList()) }; view = v; start = c }
        if (id != null) codes.let { x -> withContext(Dispatchers.Default) { room.mine(x, id, slot) } }?.let { push(it) }
        while (true) push(codes.let { x -> withContext(Dispatchers.Default) { room.auto(x, both) } } ?: break)
    }

    /** Takes back your last step and what followed it. */
    fun back(vm: GameVm) = think(vm) {
        val last = steps.indexOfLast { it.side == room.me }
        if (last >= 0) {
            val v = codes.take(last).let { x -> withContext(Dispatchers.Default) { room.session(x) } }
            steps.removeRange(last, steps.size); view = v
        }
    }

    /** One thought at a time, beside the page. */
    private fun think(vm: GameVm, block: suspend () -> Unit) {
        if (busy || vm.sim != null) return
        busy = true
        vm.viewModelScope.launch {
            try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: RuntimeException) {
                // (The season went on in the middle of a thought: the step is not taken.)
                vm.toast = "The draft was interrupted: go on from here."
            } finally { busy = false }
        }
    }

    private suspend fun push(s: Rehearsal.Step) {
        val next = codes + s.code
        val v = withContext(Dispatchers.Default) { room.session(next) }
        steps.add(s); view = v
    }
}

private fun pct(p: Double) = "${(p * 100).roundToInt()}%"
/** The difference of two chances in points: +2, −1, ±0. */
private fun points(d: Double) = (d * 100).roundToInt().let { if (it > 0) "+$it" else if (it < 0) "−${-it}" else "±0" }

/** The teams somebody can practise with: the clubs' and the national team of a manager, the followed ones of a spectator. */
private fun practisers(w: World): List<Team> {
    val own = if (w.userOrg >= 0) w.orgs[w.userOrg].teams.map { w.teams[it] } + listOfNotNull(w.teams.getOrNull(w.nationalTeam)) else w.followed.mapNotNull { w.teams.getOrNull(it) }
    return own.filter { it.active || it.id == w.nationalTeam }.distinctBy { it.id }.ifEmpty { w.titles.mapNotNull { x -> w.teams.filter { it.titleId == x && it.active && it.leagueId >= 0 }.maxByOrNull { it.elo } } }
}

/** The practice room: a mock draft, the pools of a Fearless series, or a map veto, against any club. Nothing here counts. */
@Composable
internal fun PracticeScreen(vm: GameVm, w: World, teamId: Int, opponent: Int) {
    val mine = remember(w, vm.version) { practisers(w) }
    if (mine.isEmpty()) { Card { EmptyNote("No team to practise with.") }; return }
    var me by rememberSaveable(teamId) { mutableIntStateOf(if (teamId >= 0) teamId else mine[0].id) }
    val team = w.teams.getOrNull(me)?.takeIf { x -> mine.any { it.id == x.id } } ?: mine[0]
    val t = Catalogue.get(team.titleId)
    // (The next opponents first, then everybody else of the game by rating.)
    val rivals = remember(team.id, w.day, vm.version) {
        val near = Rehearsal.opponents(w, team.id)
        val national = team.nationalOf.isNotEmpty()
        near + w.teams.filter { x -> x.titleId == team.titleId && x.id != team.id && x.id !in near && (if (national) x.nationalOf.isNotEmpty() && x.roster.size >= t.teamSize else x.active && x.nationalOf.isEmpty() && x.roster.size >= t.teamSize) }
            .sortedByDescending { it.elo }.map { it.id }
    }
    var other by rememberSaveable(teamId, opponent) { mutableIntStateOf(opponent) }
    val opp = other.takeIf { it in rivals } ?: rivals.firstOrNull()
    if (opp == null) { Card { EmptyNote("No other team of this game.") }; return }
    val match = remember(team.id, opp, w.day, vm.version) { Rehearsal.match(w, team.id, opp) }
    if (match == null) { Card { EmptyNote("No event whose rules could be used.") }; return }
    val side = if (match.a == team.id) 0 else 1
    val plan = remember(match, vm.version) { Rehearsal.plan(w, match, side) }
    val c = w.comps[match.compId]
    val mode = Fearless.played(t, c)
    val draft = Fearless.applies(t)
    var tab by rememberSaveable(t.id) { mutableIntStateOf(0) }
    val room = vm.practice?.takeIf { it.room.w === w && it.room.match == match && it.room.me == side }
    Workspace(vm, "Practice room", if (draft) "Draft" else "Map veto", listOf(Screen.Schedule, Screen.Tiers), .44f, summary = {
        item(key = "who") {
            Card("Practice room") {
                Facts("Try things out against any club. Nothing here counts, costs anything or reaches the other side.")
                Gap(6)
                if (mine.size > 1) Select("Team", mine.map { "${it.name} · ${Catalogue.get(it.titleId).short}" }, mine.indexOfFirst { it.id == team.id }.coerceAtLeast(0)) { me = mine[it].id; other = -1 }
                SearchSelect("Against", rivals.map { w.teams[it].name }, rivals.indexOf(opp)) { other = rivals[it] }
                Row(verticalAlignment = Alignment.CenterVertically) { Facts("Rules of "); CompLink(w, c.id, size = 12.sp) }
                Facts("Best of ${match.bestOf}" + if (draft) " · ${Fearless.LABEL[mode]}" else "")
            }
        }
        if (draft && Fearless.locksPicks(mode) && match.bestOf > 1) item(key = "tabs") { Tabs(listOf("Draft", "Fearless pools"), tab) { tab = it } }
        if (draft && (tab == 0 || !Fearless.locksPicks(mode) || match.bestOf < 2)) {
            item(key = "setup") { DraftSetup(vm, w, match, side, plan, room, mode) }
            if (room != null && room.view != null) { item(key = "board") { DraftBoardCard(w, room) } }
        }
    }) {
        when {
            !draft -> vetoPart(vm, w, match, side, plan, t)
            Fearless.locksPicks(mode) && match.bestOf > 1 && tab == 1 -> item(key = "pools") { PoolPath(vm, w, match, side, plan, t, mode) }
            room != null && room.view != null -> draftPart(vm, w, room, t, mode)
            else -> item(key = "none") { Card { LinkedText("Start a draft: you ban and pick for ${team.name}, the other side answers as it usually drafts.", Ui.muted, 13.sp, align = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), clubs = listOf(team.id)) } }
        }
    }
}

// ---------------------------------------------------------------------- the mock draft

@Composable
private fun DraftSetup(vm: GameVm, w: World, m: Rehearsal.Match, side: Int, plan: PrepPlan?, room: PracticeDraft?, mode: String) {
    var partner by rememberSaveable { mutableIntStateOf(0) }
    var first by rememberSaveable { mutableIntStateOf(0) }
    fun open(before: List<Rehearsal.Finished>) {
        val seed = ((room?.room?.seed ?: (w.day * 13 + side)) * 31 + 7) and 0xFFFFFF
        vm.practice = PracticeDraft(Rehearsal.Room(w, m, side, partner == 1, if (first == 0) side else 1 - side, seed, before, plan)).also { it.go(vm) }
    }
    Card("Mock draft", right = { if (room != null && room.room.before.isNotEmpty()) Facts("game ${room.room.before.size + 1}", 12) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Select("They draft like", listOf("the club itself", "my analyst"), partner) { partner = it }
            if (mode != Fearless.BLIND) Select("First pick", listOf("us", "them"), first) { first = it }
        }
        Facts(if (partner == 0) "The club's own taste: its reading of the patch, its bans, what it played in its last matches." else "Your analyst sits in the opponent's seat, with your staff's reading of the patch and none of the club's habits.", 11)
        Gap(6)
        PrimaryButton(if (room == null) "Start the draft" else "Start again", if (room == null) Icons.Rounded.PlayArrow else Icons.Rounded.Refresh, Modifier.fillMaxWidth()) { open(emptyList()) }
        if (room != null && room.over && Fearless.locksPicks(mode) && room.room.before.size + 1 < m.bestOf) {
            Gap(6)
            SecondaryButton("Go on to game ${room.room.before.size + 2}", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) { open(room.room.before + room.room.finished(room.steps.map { it.code })) }
            Facts("What was ${if (mode == "insane") "picked or banned" else "picked"} so far is locked, as in the real series.", 11)
        }
    }
}

/** Both sides' picks by position, the bans, and your chance. */
@Composable
private fun DraftBoardCard(w: World, room: PracticeDraft) {
    val d = room.view ?: return
    val r = room.room; val t = r.t
    // Blind pick: what the other side has picked, and what it means for your chance, stays covered until both are done.
    val covered = r.blind && !d.done
    Card("Your chance", right = { if (room.busy) Facts("thinking…", 12) }) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (covered || room.chance < 0) "—" else pct(room.chance), color = Ui.text, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.testTag("practice:chance"))
            HGap(10)
            if (!covered && room.start >= 0) Facts("to win this game · ${pct(room.start)} before the draft", 12)
        }
        Facts("If both sides finish the draft as they usually would, and nobody has a special day.", 11)
        for (side in listOf(r.me, 1 - r.me)) {
            Gap(8)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLink(w, r.s.teams[side].id, color = if (side == r.me) Ui.gold else Ui.text, size = 14.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (r.first == side && !r.blind) Facts("first pick", 11)
            }
            Gap(4)
            Row(Modifier.fillMaxWidth()) {
                for (p in d.lineups[side]) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val id = d.assign[side][p.id]
                    if (id != null && !(covered && side != r.me)) CharPic(id, t.charIndex[id]?.name ?: id, 44.dp)
                    else Box(Modifier.size(44.dp).background(Ui.card2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { if (covered && side != r.me && d.picks[side].isNotEmpty()) Text("?", color = Ui.muted, fontSize = 15.sp) }
                    NoNames { NameUnder(id?.takeIf { !(covered && side != r.me) }?.let { t.charIndex[it]?.name ?: it } ?: "", Ui.muted, 10.sp, 62.dp) }
                    PlayerLink(w, p.id, size = 11.sp)
                }
            }
            val bans = d.order.mapNotNull { o -> o.split('|').takeIf { it[0] == "b" && it[1] == "$side" }?.get(2) }
            if (bans.isNotEmpty()) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) { Facts("Bans ", 11); for (b in bans) { Box(Modifier.alpha(0.6f)) { CharPic(b, t.charIndex[b]?.name ?: b, 26.dp) }; HGap(3) } }
        }
    }
}

private fun LazyListScope.draftPart(vm: GameVm, w: World, room: PracticeDraft, t: TitleDef, mode: String) {
    val d = room.view ?: return
    val cur = d.current()
    when {
        d.done -> item(key = "end") { DraftEnd(vm, room, t) }
        room.yours -> { item(key = "turn") { YourTurn(vm, w, room, d, cur!!.second, t) } }
        else -> item(key = "wait") { Card { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Facts(if (room.busy) "The other side is thinking…" else "It is the other side's turn.") }; if (!room.busy) CardLink("Go on") { room.go(vm) } } } }
    }
    if (room.steps.isNotEmpty()) {
        item(key = "log") { SectionLabel("Step by step") }
        items(room.steps.size, key = { "s${room.steps.size - 1 - it}" }) { k -> val i = room.steps.size - 1 - k; StepRow(w, room, t, i) }
    }
}

/** What you can ban or pick now, by position: how comfortable the player is on it and how strong it is on this patch. */
@Composable
private fun YourTurn(vm: GameVm, w: World, room: PracticeDraft, d: DraftSession, ban: Boolean, t: TitleDef) {
    val me = room.room.me; val side = if (ban) 1 - me else me
    val openSlots = d.open[side].toList()
    var role by remember(room.steps.size) { mutableIntStateOf(if (ban) -1 else openSlots.firstOrNull() ?: -1) }
    var tips by remember(room.steps.size) { mutableStateOf(false) }
    var all by remember(room.steps.size, role) { mutableStateOf(false) }
    Card("Your turn: ${if (ban) "ban" else "pick"}", right = { if (room.steps.any { it.side == me }) TextButton(onClick = { room.back(vm) }) { Text("Take back", color = Ui.accent, fontSize = 13.sp) } }) {
        Row {
            TextButton(onClick = { tips = !tips }) { Text(if (tips) "Hide the analyst's advice" else "Ask my analyst", color = Ui.accent, fontSize = 13.sp) }
            TextButton(onClick = { room.go(vm, both = true) }) { Text("Staff finish it", color = Ui.accent, fontSize = 13.sp) }
        }
        if (tips) {
            val list = remember(room.steps.size, ban) { d.suggest(me, ban) }
            if (list.isEmpty()) Facts("No strong opinion here: nothing stands out.")
            for ((i, tip) in list.withIndex()) tip.let { (c, why) -> Row(Modifier.fillMaxWidth().clickable { room.go(vm, c.id) }.testTag("advice:$i").padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                CharPic(c.id, c.name, 34.dp, tap = false); HGap(8)
                Column(Modifier.weight(1f)) { NoNames { Text(c.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }; Facts(why.joinToString(" · "), 11) }
                HGap(8)
                Text(if (ban) "Ban" else "Pick", color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            } }
        }
        Tabs(listOf("All") + t.lineupRoles.map { it.short }, role + 1) { role = it - 1 }
        // Comfort counts for whoever would play it: your player for a pick, theirs for a ban.
        val who = if (role >= 0) d.lineups[side].getOrNull(role) else null
        fun comfort(c: CharDef): Double = if (role >= 0) d.comfort(side, role, c) else openSlots.ifEmpty { d.lineups[side].indices.toList() }.maxOf { i -> if (d.lanes.plays(c, t.lineupRoles[i])) d.comfort(side, i, c) else 0.0 }
        val list = remember(room.steps.size, role, ban) {
            t.characters.filter { c -> d.legal(me, ban, c.id) && (role < 0 || d.lanes.plays(c, t.lineupRoles[role])) }
                .map { Triple(it, comfort(it), d.patch.charMeta[it.id] ?: 0.0) }.sortedByDescending { it.second * 0.04 + it.third }
        }
        if (who != null) Row(verticalAlignment = Alignment.CenterVertically) { Facts(if (ban) "What " else "Comfort of "); PlayerLink(w, who.id, size = 12.sp); if (ban) Facts(" plays best") }
        val n = LocalConfiguration.current.screenWidthDp.let { x -> ((if (arena && x >= 680) x * 0.56f else x.toFloat()) - 56).div(66).toInt().coerceIn(4, 12) }
        val shown = if (all) list else list.take(n * 4)
        for (row in shown.chunked(n)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            for ((c, cf, meta) in row) Column(Modifier.weight(1f).clickable(enabled = !room.busy) { room.go(vm, c.id, if (ban) -1 else role) }.testTag("practice:${c.id}"), horizontalAlignment = Alignment.CenterHorizontally) {
                CharPic(c.id, c.name, 44.dp, tap = false)
                NoNames { NameUnder(c.name, Ui.text, 10.sp, 62.dp) }
                Row { Text("%.0f".format(cf), color = Rate.color(cf), fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(if (meta >= 0) " ▲%.1f".format(meta) else " ▼%.1f".format(-meta), color = if (meta >= 0) Ui.win else Ui.loss, fontSize = 10.sp) }
            }
            repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
        }
        if (list.size > shown.size) CardLink("Show all ${list.size}") { all = true }
    }
}

@Composable
private fun StepRow(w: World, room: PracticeDraft, t: TitleDef, i: Int) {
    val s = room.steps[i]; val mine = s.side == room.room.me
    val hidden = room.room.blind && !room.over && !mine
    val before = if (i > 0) room.steps[i - 1].chance else room.start
    fun name(id: String) = t.charIndex[id]?.name ?: id
    Card(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hidden) Box(Modifier.size(34.dp).background(Ui.card2, RoundedCornerShape(8.dp))) else Box(Modifier.alpha(if (s.ban) 0.6f else 1f)) { CharPic(s.id, name(s.id), 34.dp) }
            HGap(8)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLink(w, room.room.s.teams[s.side].id, short = true, color = if (mine) Ui.gold else Ui.text, size = 13.sp, weight = FontWeight.Bold)
                    NoNames { Text(if (hidden) " picks" else " ${if (s.ban) "ban" else "pick"} ${name(s.id)}", color = Ui.text, fontSize = 13.sp) }
                    if (!s.ban && !hidden && s.player >= 0) { Facts(" · "); PlayerLink(w, s.player, size = 12.sp, color = Ui.muted) }
                }
                if (mine) NoNames { LinkedText(if (!s.own) "Your staff's choice." else if (s.other.isEmpty()) (if (s.why.isEmpty()) "Your analyst had no strong opinion." else "Your analyst would have done the same: ${s.why}.") else "Your analyst: ${name(s.other)} (${s.why})" + if (room.room.blind && !room.over) "." else " · ${pct(s.otherChance)}.",
                    Ui.muted, 11.sp, people = room.room.s.players.flatMap { l -> l.map { it.id } }) }
            }
            if (!room.room.blind || room.over) Column(horizontalAlignment = Alignment.End) {
                Text(pct(s.chance), color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                val x = s.chance - before
                Text(points(x), color = if (x >= 0.005) Ui.win else if (x <= -0.005) Ui.loss else Ui.muted, fontSize = 11.sp)
            }
        }
    }
}

/** What the draft came to, beside what your analyst would have done. */
@Composable
private fun DraftEnd(vm: GameVm, room: PracticeDraft, t: TitleDef) {
    Card("The draft is over", right = { TextButton(onClick = { room.back(vm) }) { Text("Take back", color = Ui.accent, fontSize = 13.sp) } }) {
        val mine = room.steps.filter { it.own }
        val diff = room.chance - room.start
        Facts("Your chance went from ${pct(room.start)} to ${pct(room.chance)}: ${if (diff >= 0.03) "a good draft" else if (diff <= -0.03) "they had the better of it" else "an even draft"}.")
        val same = mine.count { it.other.isEmpty() && it.why.isNotEmpty() }
        if (mine.isEmpty()) Facts("Your staff drafted the whole game.") else Facts(when { mine.size == 1 -> if (same == 1) "Your analyst would have made the same choice." else "Your analyst would have made another choice."; same == mine.size -> "Your analyst would have made the same choices."; else -> "Your analyst would have made $same of your ${mine.size} choices." })
        fun name(id: String) = t.charIndex[id]?.name ?: id
        NoNames {
            mine.filter { it.other.isNotEmpty() }.minByOrNull { it.chance - it.otherChance }?.takeIf { it.chance - it.otherChance <= -0.01 }?.let { s ->
                Facts("Furthest from the advice: ${name(s.id)} instead of ${name(s.other)} (${s.why}), about ${counted(((s.otherChance - s.chance) * 100).roundToInt(), "point")} less.")
            }
            mine.filter { it.other.isNotEmpty() }.maxByOrNull { it.chance - it.otherChance }?.takeIf { it.chance - it.otherChance >= 0.01 }?.let { s ->
                Facts("Better than the advice: ${name(s.id)} instead of ${name(s.other)}, about ${counted(((s.chance - s.otherChance) * 100).roundToInt(), "point")} more.")
            }
        }
    }
}

// ---------------------------------------------------------------------- the pools of a Fearless series

/** Spend a pick in game one and see who still has something comfortable to play when the series goes the distance. */
@Composable
private fun PoolPath(vm: GameVm, w: World, m: Rehearsal.Match, side: Int, plan: PrepPlan?, t: TitleDef, mode: String) {
    val line = remember(m, vm.version) { Rehearsal.series(w, m).lineups[side].toList() }
    var slot by rememberSaveable(m.a, m.b) { mutableIntStateOf(0) }
    val sl = slot.coerceIn(0, line.size - 1)
    val picks = remember(m, sl, vm.version) { if (line[sl] >= 0) Rehearsal.comfort(w, t, line[sl], sl).take(5) else emptyList() }
    var spent by rememberSaveable(m.a, m.b, sl) { mutableStateOf("") }
    val opener = spent.takeIf { it in picks } ?: picks.firstOrNull().orEmpty()
    fun name(id: String) = t.charIndex[id]?.name ?: id
    Card("Fearless pools") {
        Facts("${Fearless.LABEL[mode]}: ${Fearless.desc(mode, t)}. Spend a pick in game one and see who still has something comfortable to play in the last game.")
        Gap(6)
        Tabs(t.lineupRoles.map { it.short }, sl) { slot = it }
        if (line[sl] < 0 || picks.isEmpty()) { EmptyNote("Nobody comfortable at this position."); return@Card }
        Row(verticalAlignment = Alignment.CenterVertically) { PlayerPic(w.players[line[sl]], 30.dp); HGap(8); PlayerLink(w, line[sl], size = 14.sp, weight = FontWeight.Bold); Facts(" opens with:") }
        Gap(4)
        Row(Modifier.fillMaxWidth()) {
            for (id in picks) Column(Modifier.weight(1f).clickable { spent = id }.testTag("spend:$id"), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.background(if (id == opener) Ui.accent else Ui.card, RoundedCornerShape(10.dp)).padding(3.dp)) { CharPic(id, name(id), 44.dp, tap = false) }
                NoNames { NameUnder(name(id), if (id == opener) Ui.accent else Ui.text, 10.sp, 62.dp) }
            }
            repeat(5 - picks.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    val paths = report(vm, w, "fearless-${m.a}-${m.b}-${m.bestOf}-$sl") { picks.map { Rehearsal.path(w, m, side, sl, it, plan = plan) } }
    if (paths == null) { Card { EmptyNote("Your staff draft the series…") }; return }
    val now = paths.firstOrNull { it.opener == opener } ?: return
    Card("After ${name(opener)} in game one", right = { Facts("picks left, best comfort", 11) }) {
        Table(listOf(Col("", 34.dp, false), Col("Player", 104.dp, false)) + List(m.bestOf) { Col(dev.uem.em.core.ordinal(it + 1), 34.dp) }, now.seats.size) { r, k ->
            val seat = now.seats[r]
            when (k) {
                0 -> Facts(t.lineupRoles[seat.slot].short)
                1 -> PlayerLink(w, seat.player)
                else -> Column(horizontalAlignment = Alignment.End) {
                    seat.left[k - 2].let { v -> Num("${v.roundToInt()}", if (v < 1.0) Ui.loss else if (v < 3.0) Ui.gold else Ui.text, v < 3.0) }
                    seat.best[k - 2].let { v -> Text(if (v <= 0) "—" else "%.0f".format(v), color = Rate.color(v), fontSize = 11.sp) }
                }
            }
        }
        val out = now.empty
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (out.isEmpty()) Facts("Everybody still has a comfortable pick in the last game.")
            else PlayerNames(w, out.map { it.player }, "Nothing comfortable left in the last game: ", tail = ".")
        }
        if (now.banned >= 0.5) NoNames { Facts("${name(opener)} was banned first in ${pct(now.banned)} of the drafts: have something else ready.", 11) }
    }
    Card("Another opener?") {
        val best = paths.maxByOrNull { value(it, sl) }
        Table(listOf(Col("Opener", 112.dp, false), Col("Game 1", 52.dp), Col("Best at the end", 74.dp), Col("Run out", 54.dp)), paths.size, onRow = { spent = paths[it].opener }, highlight = { paths[it].opener == opener }) { r, k ->
            val p = paths[r]
            when (k) {
                0 -> Row(verticalAlignment = Alignment.CenterVertically) { CharPic(p.opener, name(p.opener), 24.dp); HGap(6); NoNames { Text(name(p.opener), color = if (p === best) Ui.accent else Ui.text, fontSize = 13.sp, maxLines = 1) } }
                1 -> Num(pct(p.chance))
                2 -> (p.seats.firstOrNull { it.slot == sl }?.best?.last() ?: 0.0).let { v -> Num(if (v <= 0) "—" else "%.0f".format(v), Rate.color(v)) }
                else -> Num("${p.empty.size}", if (p.empty.isEmpty()) Ui.text else Ui.loss)
            }
        }
        if (best != null) NoNames { Facts(if (best.opener == opener) "${name(opener)} is a good opener: nothing in this pool costs less later for what it brings now." else "${name(best.opener)} looks better: ${pct(best.chance)} in game one and enough left for the last game.") }
        Facts("The whole series drafted four times by both staffs. Comfortable means 60 or more. “Run out”: positions with nothing comfortable left before the last game.", 11)
    }
}
/** What an opener is worth: the first game, how good a pick it leaves the position for the last one, and nobody without a pick. */
private fun value(p: Rehearsal.Path, slot: Int) = p.chance * 100 + 0.1 * (p.seats.firstOrNull { it.slot == slot }?.best?.last() ?: 0.0) - 4.0 * p.empty.size

// ---------------------------------------------------------------------- the map veto

private class VetoRead(val odds: Map<String, Double>, val routes: Map<String, Rehearsal.Route>)

private fun LazyListScope.vetoPart(vm: GameVm, w: World, m: Rehearsal.Match, side: Int, plan: PrepPlan?, t: TitleDef) {
    if (t.maps.size < 3) { item(key = "nomaps") { Card { EmptyNote("${t.name} is played on one map.") } }; return }
    item(key = "veto") { VetoRehearsal(vm, w, m, side, plan, t) }
}

@Composable
private fun VetoRehearsal(vm: GameVm, w: World, m: Rehearsal.Match, side: Int, plan: PrepPlan?, t: TitleDef) {
    val us = if (side == 0) m.a else m.b; val them = if (side == 0) m.b else m.a
    val s = remember(m, vm.version) { Rehearsal.series(w, m) }
    val read = report(vm, w, "veto-${m.a}-${m.b}-${m.bestOf}") {
        val odds = Rehearsal.mapOdds(w, m, side, plan)
        VetoRead(odds, t.maps.associate { it.id to Rehearsal.veto(w, m, side, it.id, odds, plan = plan) })
    }
    if (read == null) { Card { EmptyNote("Your staff go through the maps…") }; return }
    fun feel(sd: Int, map: String) = s.lineups[sd].filter { it >= 0 }.map { w.players[it].profMap[map] ?: 40.0 }.average()
    val best = read.routes.values.sortedByDescending { it.chance }
    var a by rememberSaveable(m.a, m.b) { mutableStateOf(best[0].ban) }
    var b by rememberSaveable(m.a, m.b) { mutableStateOf(best.getOrNull(1)?.ban ?: best[0].ban) }
    val games = t.maps.sumOf { Rehearsal.played(w, them, it.id)[0] }
    Card("The maps") {
        Facts("Comfort is how well the lineup knows a map; the record counts this season's official maps.")
        Gap(4)
        NoNames {
            Table(listOf(Col("Map", 78.dp, false), Col("Us", 34.dp), Col("Record", 50.dp), Col("Them", 38.dp), Col("Record", 50.dp), Col("Chance", 50.dp)), t.maps.size) { r, k ->
                val map = t.maps[r]
                fun record(team: Int) = Rehearsal.played(w, team, map.id).let { if (it[0] == 0) "—" else "${it[1]}–${it[0] - it[1]}" }
                when (k) {
                    0 -> Text(map.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    1 -> feel(side, map.id).let { Num("%.0f".format(it), Rate.color(it)) }
                    2 -> Num(record(us), Ui.muted)
                    3 -> feel(1 - side, map.id).let { Num("%.0f".format(it), Rate.color(it)) }
                    4 -> Num(record(them), Ui.muted)
                    else -> read.odds[map.id]?.let { Num(pct(it), bold = true) }
                }
            }
        }
    }
    Card("Your first ban") {
        val names = t.maps.map { it.name }; val ids = t.maps.map { it.id }
        NoNames {
            Row {
                Select("Route one", names, ids.indexOf(a).coerceAtLeast(0)) { a = ids[it] }
                Select("Route two", names, ids.indexOf(b).coerceAtLeast(0)) { b = ids[it] }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            for ((i, id) in listOf(a, b).withIndex()) { if (i > 0) HGap(14); Box(Modifier.weight(1f)) { RouteColumn(t, read.routes[id] ?: return@Row, m.bestOf) } }
        }
        Gap(6)
        Facts(when {
            games >= 15 -> "They have played ${counted(games, "map")} of this pool this season: their replies are fairly well known."
            games >= 6 -> "They have played only ${counted(games, "map")} of this pool this season: take the replies as a tendency."
            games > 0 -> "They have played just ${counted(games, "map")} of this pool this season: the replies are little more than a guess."
            else -> "They have not played a map of this pool this season: the replies are a guess from what the players know."
        }, 11)
        if (best.size > 1 && best[0].chance - read.routes.getValue(a).chance >= 0.01) NoNames { Facts("The best first ban by these numbers: ${t.mapName(best[0].ban)}, ${pct(best[0].chance)}.", 12) }
    }
}

@Composable
private fun RouteColumn(t: TitleDef, r: Rehearsal.Route, bestOf: Int) = NoNames {
    Column {
        Text("Without ${t.mapName(r.ban)}", color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(pct(r.chance), color = Ui.accent, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Facts("to win the series", 11)
        @Composable fun part(title: String, list: List<Pair<String, Double>>) {
            if (list.isEmpty()) return
            Gap(6); Text(title, color = Ui.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            for ((map, p) in list) Row { Text(t.mapName(map), color = Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(pct(p), color = Ui.muted, fontSize = 13.sp, textAlign = TextAlign.End) }
        }
        if (r.taken < 0.05) Facts("They ban it themselves.", 11) else part(if (bestOf == 1) "Their next ban" else "Their reply", r.replies.take(3))
        part(if (bestOf == 1) "The map" else "The decider", r.deciders.take(3))
    }
}

/** The way into the practice room, on the preparation page of a match. */
@Composable
internal fun PracticeCard(vm: GameVm, w: World, team: Team, opponent: Int) {
    val t = Catalogue.get(team.titleId)
    if (!Fearless.applies(t) && t.maps.size < 3) return
    Card("Practice room", onTitle = { vm.go(Screen.Practice(team.id, opponent)) }) {
        Facts(if (Fearless.applies(t)) "Draft against ${if (opponent >= 0) "this opponent" else "any club"} as often as you like, with your chance after every pick, and see how deep a Fearless series would go." else "Try a first ban and see how they usually answer, and what the decider would be.")
        CardLink(if (Fearless.applies(t)) "Practise the draft" else "Rehearse the map veto") { vm.go(Screen.Practice(team.id, opponent)) }
    }
}
