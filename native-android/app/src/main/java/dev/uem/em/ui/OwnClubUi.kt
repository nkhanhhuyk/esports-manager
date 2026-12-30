package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.data.Cities
import dev.uem.em.data.GameData
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.OwnClub
import dev.uem.em.mgmt.RoadToPro
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/** A new crest for the club that is being founded, and its colours from it. */
internal fun OwnClub.Plan.withCrest(seed: Long): OwnClub.Plan = wearing(Crest.random(seed, emptyList(), short))
private fun OwnClub.Plan.wearing(c: Crest) = copy(crest = c.encode(), colors = listOf(c.c1, c.c2, c.c3))

/** The face a friend will have as a player of the club (the same rule as [FaceArt.player]). */
private fun faceOf(f: OwnClub.Friend, colors: List<String>): FaceConfig {
    val seed = FaceGen.seed("amateur", f.face)
    val who = FaceGen.Identity(((f.face ushr 1) % 1_900_000L).toInt(), false, seed, FaceArt.profile(seed, f.nat, f.first.trim(), f.last.trim()))
    return FaceGen.person(who, f.age, colors, null)
}

/**
 * Found your own club (see mgmt.OwnClub): its game, home and name, its crest, and the first five, in three steps with the club as it stands on top. In a new
 * career it is part of the club chooser, after a dismissal of the job offers, otherwise a page of its own (Screen.Found) that leaves the club you run.
 */
@Composable
internal fun FoundClubScreen(vm: GameVm, w: World) {
    val plan = vm.plan
    if (plan == null) { LaunchedEffect(Unit) { vm.draftClub() }; return }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var ask by remember { mutableStateOf(false) }
    val known = remember(w, w.players.size) { OwnClub.Known(w) }
    val crest = remember(plan.crest) { Crest.parse(plan.crest) ?: Crest() }
    val why = remember(plan) { OwnClub.problem(w, plan, known) }
    // Without a club the page fills the screen by itself; otherwise it stands between the app's bars.
    val alone = (w.userOrg < 0 && !w.spectator) || w.sacked
    val leaves = w.orgs.getOrNull(w.userOrg)?.takeIf { !w.sacked }
    val page = Modifier.fillMaxSize().let { if (alone && !w.sacked) it.windowInsetsPadding(WindowInsets.safeDrawing) else it }
    fun change(edit: (OwnClub.Plan) -> OwnClub.Plan) { vm.plan = edit(vm.plan ?: return) }
    Workbench("Your own club", page, preview = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(Ui.heroSoft).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B2233)).padding(6.dp)) { CrestLogo(crest, 68.dp, plan.name) }
            HGap(12)
            Column(Modifier.weight(1f)) {
                Text("FOUND YOUR OWN CLUB", color = Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(plan.name.ifBlank { "Your club" }, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = if (plan.name.length > 18) 17.sp else 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${plan.short.uppercase()} · ${flag(plan.country)} ${GameData.countries[plan.country]?.name ?: plan.country} · ${Catalogue.get(plan.titleId).short}", color = Ui.muted, fontSize = 12.sp)
            }
        }
        Tabs(STEPS, step) { step = it }
    }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            when (step) {
                0 -> ClubStep(vm, w, plan, known, ::change)
                1 -> {
                    Card("New crest") { Pill("Random crest") { change { it.withCrest(System.nanoTime()) } } }
                    CrestChoices(crest, emptyList()) { edit -> change { it.wearing(crest.copy().also(edit)) } }
                }
                else -> FiveStep(vm, w, plan, ::change)
            }
            Gap(16)
        }
        Row(Modifier.fillMaxWidth().background(Ui.card).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (step > 0) step-- else if (alone) vm.founding = false else vm.back() }) { Text("Back", color = Ui.muted) }
            Text(if (why != null) why else if (step == STEPS.lastIndex) "Everything is ready." else "", color = if (why != null) Ui.loss else Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            if (step < STEPS.lastIndex) PrimaryButton("Next") { step++ }
            else PrimaryButton("Found the club") { if (why != null) vm.toast = why else ask = true }
        }
    }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = Ui.card2,
        title = { Text("Found ${plan.name.trim()}?", color = Ui.text) },
        text = {
            Column {
                if (leaves != null) { Text("You leave ${leaves.name} today.", color = Ui.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold); Gap(6) }
                val si = remember(plan.titleId, plan.country) { Amateur.scene(w, plan.titleId, plan.country) }
                w.amScenes.getOrNull(si)?.let { s ->
                    Text("The club starts at the bottom of the ${Amateur.leagueName(s)}. The way up: ${remember(si) { RoadToPro.sentence(w, si) }}", color = Ui.text, fontSize = 13.sp)
                }
                Gap(6)
                Text("It has no board: nobody can dismiss you.", color = Ui.text, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { ask = false; vm.foundClub() }) { Text("Found the club", color = Ui.accent) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Cancel", color = Ui.muted) } })
}

private val STEPS = listOf("Club", "Crest", "First five")

/** Game, home, name and money. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClubStep(vm: GameVm, w: World, plan: OwnClub.Plan, known: OwnClub.Known, change: ((OwnClub.Plan) -> OwnClub.Plan) -> Unit) {
    val list = remember(plan.titleId) { OwnClub.countries(w, plan.titleId) }
    var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    /** The five follow the game and the country until you change one of them. */
    fun moved(p: OwnClub.Plan) = if (vm.planTouched) p else p.copy(friends = OwnClub.friends(w, p.titleId, p.country, seed))
    Tabs(w.titles.map { Catalogue.get(it).short }, w.titles.indexOf(plan.titleId).coerceAtLeast(0)) { i -> if (w.titles[i] != plan.titleId) change { moved(it.copy(titleId = w.titles[i])) } }
    Card("Home") {
        SearchSelect("Country", list.map { "${flag(it)} ${GameData.countries[it]?.name ?: it}" }, list.indexOf(plan.country)) { i ->
            if (list[i] != plan.country) change { p ->
                val town = Cities.of(list[i]).first()
                val name = OwnClub.names(w, list[i], town, seed, 1).firstOrNull() ?: town
                moved(p.copy(country = list[i], town = town, name = name, short = OwnClub.shortOf(name))).let { x -> x.relettered(x.short) }
            }
        }
        OutlinedTextField(plan.town, { t -> change { it.copy(town = t.take(OwnClub.NAME_MAX)) } }, label = { Text("Home town") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("own:town"))
        Gap(6)
        FlowRow { for (c in remember(plan.country) { Cities.of(plan.country).take(6) }) Pill(c, if (c == plan.town) Ui.accentSoft else Ui.card2) { change { it.copy(town = c) } } }
    }
    Card("Name") {
        OutlinedTextField(plan.name, { t -> change { p -> p.copy(name = t.take(OwnClub.NAME_MAX)).let { if (p.short == OwnClub.shortOf(p.name)) it.relettered(OwnClub.shortOf(it.name)) else it } } },
            label = { Text("Club name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("own:name"))
        Gap(6)
        OutlinedTextField(plan.short, { t -> change { it.relettered(t.filter { c -> c.isLetterOrDigit() }.take(OwnClub.SHORT_MAX).uppercase()) } },
            label = { Text("Short name (2 to 5 letters)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("own:short"))
        Gap(8)
        val ideas = remember(plan.country, plan.town, seed) { OwnClub.names(w, plan.country, plan.town, seed, 4) }
        FlowRow {
            for (n in ideas) Pill(n) { change { it.copy(name = n).relettered(OwnClub.shortOf(n)) } }
            Pill("More ideas", Ui.accentSoft) { seed = seed * 6364136223846793005L + 1442695040888963407L }
        }
    }
    Card("What you start with") {
        val rate = 0.4 + GameData.economy(GameData.regionOf(plan.country))
        for (p in OwnClub.Purse.entries) Pick(p == plan.purse, p.label, p.about, formatMoney((OwnClub.money(p) * rate / 100).roundToInt() * 100.0)) { change { it.copy(purse = p) } }
    }
}

/** A crest with letters carries the club's short name. */
private fun OwnClub.Plan.relettered(short: String): OwnClub.Plan {
    val c = Crest.parse(crest) ?: return copy(short = short)
    val was = Crest.cleanText(this.short)
    return copy(short = short).let { if (c.text == was) it.wearing(c.copy().also { x -> x.text = Crest.cleanText(short) }) else it }
}

/** One of a few choices, with what it means and what it brings. */
@Composable
private fun Pick(on: Boolean, label: String, about: String, value: String = "", pick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Ui.accentSoft else Color.Transparent)
        .border(1.dp, if (on) Ui.accent else Ui.line, RoundedCornerShape(12.dp)).selectable(on, role = Role.RadioButton, onClick = pick).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(about, color = Ui.muted, fontSize = 12.sp)
        }
        if (value.isNotEmpty()) { HGap(10); Text(value, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** The five friends: each a line that opens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiveStep(vm: GameVm, w: World, plan: OwnClub.Plan, change: ((OwnClub.Plan) -> OwnClub.Plan) -> Unit) {
    val t = Catalogue.get(plan.titleId)
    var open by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    val list = remember(plan.titleId) { OwnClub.countries(w, plan.titleId) }
    fun next(): Long { seed = seed * 6364136223846793005L + 1442695040888963407L; return seed }
    fun edit(k: Int, f: (OwnClub.Friend) -> OwnClub.Friend) { vm.planTouched = true; change { p -> p.copy(friends = p.friends.mapIndexed { i, x -> if (i == k) f(x) else x }) } }
    Card("Your friends") {
        Note("They are as good as the clubs you will meet, and they have played together for years. What they are like decides what each of them is good at.")
        Gap(6)
        Pill("Another five", Ui.accentSoft) { val s = next(); vm.planTouched = false; change { it.copy(friends = OwnClub.friends(w, it.titleId, it.country, s)) } }
    }
    for ((k, f) in plan.friends.withIndex()) {
        val face = remember(f.face, f.nat, f.age, f.first, f.last, plan.colors) { faceOf(f, plan.colors.ifEmpty { TeamColors.FREE }) }
        FoldCard(open == k, { open = if (open == k) -1 else k }, "friend:$k", head = {
            Box(Modifier.clip(CircleShape).background(FaceArt.BG)) { FaceImage(face, 42.dp) }
            HGap(10)
            Column(Modifier.weight(1f)) {
                Text(f.handle.ifBlank { "No name yet" }, color = Ui.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${t.role(t.lineup[k]).name} · ${f.age} · ${f.gift.label}", color = Ui.muted, fontSize = 12.sp)
            }
        }) {
            OutlinedTextField(f.handle, { x -> edit(k) { it.copy(handle = x.filter { c -> !c.isWhitespace() }.take(OwnClub.HANDLE_MAX)) } }, label = { Text("Player name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("friend:$k:handle"))
            Gap(6)
            OutlinedTextField(f.name, { x -> edit(k) { it.copy(first = x.take(40).substringBeforeLast(' ', ""), last = x.take(40).substringAfterLast(' ')) } }, label = { Text("Real name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Gap(6)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Age", color = Ui.text, fontSize = 13.sp)
                val ages = OwnClub.ages(plan.titleId)
                TextButton(onClick = { if (f.age > ages.first) edit(k) { it.copy(age = it.age - 1) } }) { Text("◀") }
                Text("${f.age}", color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { if (f.age < ages.last) edit(k) { it.copy(age = it.age + 1) } }) { Text("▶") }
            }
            SearchSelect("From", list.map { "${flag(it)} ${GameData.countries[it]?.name ?: it}" }, list.indexOf(f.nat)) { i -> edit(k) { it.copy(nat = list[i]) } }
            for (g in OwnClub.Gift.entries) {
                val other = if (g.once) plan.friends.withIndex().firstOrNull { it.index != k && it.value.gift == g }?.value else null
                Pick(f.gift == g, g.label, if (other != null) "${g.about} Now ${other.handle}: they change places." else g.about) {
                    vm.planTouched = true
                    // There is one of these among the five: whoever had it takes this one's.
                    change { p -> p.copy(friends = p.friends.mapIndexed { i, x -> if (i == k) x.copy(gift = g) else if (g.once && x.gift == g) x.copy(gift = f.gift) else x }) }
                }
            }
            Gap(4)
            FlowRow {
                Pill("Another face") { val s = next(); edit(k) { it.copy(face = OwnClub.face(s)) } }
                Pill("Somebody else") { val s = next(); edit(k) { OwnClub.other(w, plan.titleId, it.nat, it.gift, s) } }
            }
        }
    }
}

/** Where the first five of a club you founded are today (its organisation's page). */
@Composable
internal fun FirstFiveCard(w: World, orgId: Int) {
    val club = remember(orgId, w.ownClubs.size) { OwnClub.of(w, orgId) } ?: return
    val org = w.orgs[orgId]
    Card("The first five") {
        Muted("${org.name} was founded on ${Dates.format(club.day)}" + (if (club.town.isEmpty()) "" else " in ${club.town}") + " as a ${Catalogue.get(club.titleId).short} club.")
        Gap(4)
        for (id in club.first) {
            val p = w.players.getOrNull(id) ?: continue
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerPic(p, 34.dp)
                HGap(10)
                Column(Modifier.weight(1f)) {
                    PlayerLink(w, p.id, size = 14.sp, weight = FontWeight.SemiBold)
                    val team = w.teams.getOrNull(p.teamId)
                    when {
                        p.retired -> Muted("Stopped playing", 11)
                        team == null -> Muted("Without a club", 11)
                        team.orgId == orgId -> Muted("Still here", 11)
                        else -> TeamLink(w, team.id, color = Ui.muted, size = 11.sp)
                    }
                }
                if (!p.retired) Rating(p.ca)
            }
        }
    }
}
