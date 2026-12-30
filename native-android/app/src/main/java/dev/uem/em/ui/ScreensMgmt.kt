package dev.uem.em.ui

import dev.uem.em.model.gameAtMove

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Clauses
import dev.uem.em.mgmt.Development
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.Roles
import dev.uem.em.mgmt.Academies
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

private val BOARD_NOTE = Regex("(.+?: )(.+?): (\\d+\\w+) in (.+?) (\\([+-]\\d+\\))")

/** "19 Jul: T1: 8th in EWC LoL (+0)": the club and the very event of that result open their pages. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BoardNote(w: World, note: String, mine: List<Team>) {
    val found = remember(note, w.day) {
        BOARD_NOTE.matchEntire(note)?.let { m ->
            val (_, team, place, event) = m.destructured
            // (One tag for all games of a club: the team is the one that played there.)
            mine.filter { it.short == team }.firstNotNullOfOrNull { t ->
                w.comps.lastOrNull { it.done && it.short == event && it.titleId == t.titleId && dev.uem.em.core.ordinal(it.placements.indexOf(t.id) + 1) == place }?.let { Triple(m, t, it) }
            }
        }
    }
    if (found == null) { LinkedText(note, size = 12.sp, clubs = mine.map { it.id }); return }
    val (m, t, c) = found
    androidx.compose.foundation.layout.FlowRow {
        Text(m.groupValues[1], color = Ui.text, fontSize = 12.sp)
        TeamLink(w, t.id, short = true, color = LINK_COLOR, size = 12.sp)
        Text(": ${m.groupValues[3]} in ", color = Ui.text, fontSize = 12.sp)
        CompLink(w, c.id, c.short, color = LINK_COLOR, size = 12.sp)
        Text(" ${m.groupValues[5]}", color = Ui.text, fontSize = 12.sp)
    }
}

/** Your teams' tabs: game and tag, with the country where two clubs of one brand play the same game. */
internal fun teamTabs(w: World, teams: List<Team>): List<String> {
    val names = teams.map { Catalogue.get(it.titleId).short + " · " + it.short }
    return names.mapIndexed { i, n -> if (names.count { it == n } < 2) n else dev.uem.em.mgmt.Naturalise.clubCountry(w, teams[i])?.let { "$n $it" } ?: teams[i].name }
}

private fun userTeams(w: World) = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it] }?.filter { it.active } ?: emptyList()

@Composable
private fun Btn(text: String, onClick: () -> Unit) = Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = Ui.accent), shape = RoundedCornerShape(10.dp), modifier = Modifier.padding(end = 6.dp)) { Text(text, fontSize = 13.sp) }

@Composable
private fun Ghost(text: String, color: androidx.compose.ui.graphics.Color = Ui.accent, onClick: () -> Unit) = TextButton(onClick = onClick) { Text(text, color = color, fontSize = 13.sp) }

// ----------------------------------------------------------------------------------------- squad

private val SQUAD_TABS = listOf("Lineup", "Tactics", "Training", "Staff", "Contracts")

@Composable
fun SquadScreen(vm: GameVm, w: World) {
    val teams = userTeams(w)
    if (teams.isEmpty()) { Card { Note("Your organisation has no active team.") }; return }
    var ti by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(UiDefaults.start(SQUAD_TABS)) }
    val team = teams[ti.coerceIn(0, teams.size - 1)]
    val t = Catalogue.get(team.titleId)
    var pickSlot by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
    var training by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(SCRIM_PLAN) }
    Workspace(vm, "Team operations", "Squad management", listOf(Screen.Schedule, Screen.Market), .40f, summary = {
        if (teams.size > 1) item { Tabs(teamTabs(w, teams), ti) { ti = it } }
        item {
            Tiles(listOf(
                Tile("Strength", dev.uem.em.sim.Scale.text(dev.uem.em.sim.Lineups.strength(w, team), 1), color = OvrStyle.color(dev.uem.em.sim.Lineups.strength(w, team))),
                dev.uem.em.mgmt.Chemistry.lineup(w, team, team.lineup).let { Tile("Chemistry", "%.0f".format(it), "cohesion %.0f".format(team.chemistry), color = Rate.color(it)) },
                Tile("Meta adaptation", "%.0f".format(team.metaAdapt), color = Rate.color(team.metaAdapt)),
            ))
        }
        if(arena) item { StartingFive(w,team) }
        item { LoanCard(vm, w, team) }
        if (dev.uem.em.mgmt.AmateurJobs.runs(w, team)) item { OpenTrialCard(vm, w, team) }
    }) {
        item { Tabs(SQUAD_TABS, tab) { tab = it } }
        if (tab == 0) item { Leaders(vm,w,team) }
        val coach = Roles.can(w, "tactics")
        if (!coach && (tab == 1 || tab == 2)) item { Card { Muted(Roles.denyReason(w, "tactics") + " You can see the plan but not change it.", 12) } }
        if (tab == 3 && !Roles.can(w, "staff")) item { Card { Muted(Roles.denyReason(w, "staff"), 12) } }
        // Each tab's parts are items of the page's list: they stand under each other and are built when they come into view.
        when (tab) {
            0 -> {
                item { SquadLineup(vm, w, team, t) { if (coach && Roles.handles(w, "lineups")) pickSlot = it else vm.toast = if (!coach) Roles.denyReason(w, "tactics") else "Lineups are delegated to your head coach (Settings → Your job → Delegation)" } }
                item { AcademyCard(vm, w, team) }
            }
            1 -> item { Locked(!coach) { SquadTactics(vm, w, team, t) } }
            2 -> {
                item(key = "s-parts") { Tabs(SCRIM_PARTS + "Players", training) { training = it } }
                if (training == SCRIM_PLAN) item { Locked(!coach) { SquadTraining(vm, w, team) } }
                if (training == SCRIM_PARTS.size) item { Locked(!coach) { SquadProgress(vm, w, team, t) } }
                teamScrims(vm, w, team, training, showTraining = false, locked = !coach)
                if (training == SCRIM_PLAN) item { PracticeCard(vm, w, team, -1) }
            }
            3 -> item { SquadStaffPanel(vm, w, team) }
            else -> item { SquadContracts(vm, w, team) }
        }
        item { Gap(16) }
    }
    if (pickSlot >= 0) {
        val role = t.lineupRoles[pickSlot]
        // Players who play the position first (main, then second), each group by fit.
        val cands = team.roster.map { w.players[it] }.sortedWith(compareBy({ dev.uem.em.sim.Subs.tier(it, role.id) }, { -dev.uem.em.sim.Ratings.effectiveness(it, t, role) }))
        AlertDialog(onDismissRequest = { pickSlot = -1 }, confirmButton = { Ghost("Close") { pickSlot = -1 } }, title = { Text(role.name) }, text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                for (p in cands) Row(Modifier.fillMaxWidth().clickable {
                    val lu = team.lineup.toMutableList()
                    while (lu.size < t.teamSize) lu.add(-1)
                    val prev = lu.indexOf(p.id)
                    if (prev >= 0) lu[prev] = lu[pickSlot]
                    lu[pickSlot] = p.id
                    team.lineup = lu
                    team.manualLineup = true
                    pickSlot = -1
                    vm.edit()
                }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerPic(p, 28.dp, round = true); HGap(8)
                    Column(Modifier.weight(1f)) { Text(p.handle, color = Ui.text); Muted("${t.role(p.mainRole).short}${when (dev.uem.em.sim.Subs.tier(p, role.id)) { 0 -> ""; 1 -> " · second position"; else -> " · out of position" }} · fit here %.1f · CA %.1f · fatigue %.0f${if (p.injuryUntil > w.day) " · injured" else ""}".format(dev.uem.em.sim.Scale.show(dev.uem.em.sim.Ratings.effectiveness(p, t, role)), dev.uem.em.sim.Scale.show(p.ca), p.fatigue)) }
                    if (p.id == team.lineup.getOrNull(pickSlot)) Text("✓", color = Ui.win)
                }
            }
        })
    }
}

@Composable
private fun SquadLineup(vm: GameVm, w: World, team: Team, t: dev.uem.em.titles.TitleDef, pick: (Int) -> Unit) {
    Card("Starting lineup · ${team.name}", right = { Ghost(if (team.manualLineup) "Auto-pick" else "Coach picks") { team.manualLineup = false; team.lineupSig = 0; dev.uem.em.sim.Lineups.ensure(w, team); vm.edit() } }) {
        Note(if (team.manualLineup) "Your lineup (kept while everyone is available)." else "The coach picks the strongest available lineup. Tap a position to choose yourself.", 11)
        Gap(6)
        if (arena) PositionBoard(w, team, t, pick) else {
        Row(Modifier.padding(bottom = 2.dp)) {
            Text("Pos", color = Ui.muted, fontSize = 10.sp, modifier = Modifier.width(40.dp)); Text("Player", color = Ui.muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            for (h in listOf("E", "CA", "Form", "Fat.")) Text(h, color = Ui.muted, fontSize = 10.sp, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        t.lineupRoles.forEachIndexed { i, role ->
            val pid = team.lineup.getOrNull(i) ?: -1
            Row(Modifier.fillMaxWidth().clickable { pick(i) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(role.short, color = Ui.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(40.dp))
                if (pid >= 0) {
                    val p = w.players[pid]
                    Column(Modifier.weight(1f)) { PlayerChip(p, vm, 24.dp); if (p.mainRole != role.id) Muted("plays ${t.role(p.mainRole).short} usually", 9) }
                    Column(Modifier.width(40.dp), horizontalAlignment = Alignment.End) { Ovr(dev.uem.em.sim.Ratings.effectiveness(p, t, role), 1, 12) }
                    Column(Modifier.width(40.dp), horizontalAlignment = Alignment.End) { Ovr(p.ca, size = 12, bold = false) }
                    Text(dev.uem.em.core.plusMinus(p.form), color = if (p.form >= 0) Ui.win else Ui.loss, fontSize = 12.sp, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    Text("%.0f".format(p.fatigue) + if (p.injuryUntil > w.day) "✚" else "", color = if (p.fatigue > 60 || p.injuryUntil > w.day) Ui.loss else Ui.text, fontSize = 12.sp, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                } else Text("— empty —", color = Ui.loss, modifier = Modifier.weight(1f))
            }
        }
        }
    }
    val bench = team.roster.filter { it !in team.lineup }.map { w.players[it] }
    Card("Bench (${bench.size})") {
        if (bench.isEmpty()) Note("No substitutes — sign one in the market.")
        for (p in bench) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Player(p.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.role(p.mainRole).short, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(40.dp))
            Column(Modifier.weight(1f)) { PlayerChip(p, vm, 22.dp); Muted("age ${Dates.ageAt(p.birth, w.day)} · potential ${dev.uem.em.mgmt.Extras.potentialText(w, p)}${if (p.injuryUntil > w.day) " · injured" else ""}", 10) }
            Ovr(p.ca)
        }
    }
}

@Composable
private fun SquadTactics(vm: GameVm, w: World, team: Team, t: dev.uem.em.titles.TitleDef) {
    Card("Team preferences (pre-match)") {
        Muted("Playstyle")
        Row(Modifier.fillMaxWidth()) { Tabs(t.styles, t.styles.indexOf(team.style).coerceAtLeast(0)) { team.style = t.styles[it]; vm.edit() } }
        val styleMeta = (((dev.uem.em.sim.Patch.of(w, t).styles[team.style] ?: 1.0) - 1) * 100).roundToInt()
        Muted(if (styleMeta == 0) "On this patch ${team.style} strategies are as strong as usual." else "On this patch ${team.style} strategies are ${kotlin.math.abs(styleMeta)}% ${if (styleMeta > 0) "stronger" else "weaker"} than usual.", 11)
        Gap(4)
        Muted("Aggression ${team.aggression.roundToInt()} — higher fights more often: more kills and objectives, more risk", 12)
        Slider(value = team.aggression.toFloat(), onValueChange = { team.aggression = it.toDouble(); vm.edit() }, valueRange = 10f..90f)
    }
    if (t.characters.isNotEmpty()) {
        val patch = dev.uem.em.sim.Patch.of(w, t)
        val lanes = dev.uem.em.titles.LaneFit.now(w, t)
        Card("${t.charLabel} pools & ban priorities (current meta order)") {
            team.lineup.forEachIndexed { i, pid ->
                if (pid < 0) return@forEachIndexed
                val p = w.players[pid]
                val role = t.lineupRoles[i]
                val pool = t.characters.filter { lanes.plays(it, role) }.sortedByDescending { (p.profChar[it.id] ?: 0.0) * 0.6 + (patch.charMeta[it.id] ?: 0.0) * 4 }.take(5)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Column(Modifier.width(70.dp)) { PlayerLink(w, pid, size = 12.sp); Instructions(role.short, 10) }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        for (c in pool) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
                            CharPic(c.id, c.name, 32.dp, round = true)
                            Text("${(p.profChar[c.id] ?: 0.0).roundToInt()}", color = Rate.color(p.profChar[c.id] ?: 0.0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Gap(6)
            Note("Ban priorities (strongest in the meta)", 11)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp)) {
                for (c in t.characters.sortedByDescending { patch.charMeta[it.id] ?: 0.0 }.take(10)) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp)) {
                    CharPic(c.id, c.name, 34.dp)
                    Text(c.name, color = Ui.text, fontSize = 8.sp, maxLines = 1)
                    Text(dev.uem.em.core.plusMinus(patch.charMeta[c.id] ?: 0.0), color = Ui.win, fontSize = 9.sp)
                }
            }
        }
    }
    if (t.maps.size > 1 && !t.isMoba) Card("Map preferences (used in vetoes)") {
        val players = team.lineup.filter { it >= 0 }.ifEmpty { team.roster }.map { w.players[it] }
        // (An academy before its first signing has nobody to ask.)
        if (players.isEmpty()) Note("No players yet.", 11)
        val maps = if (players.isEmpty()) emptyList() else t.maps.map { m -> m to players.map { it.profMap[m.id] ?: 40.0 }.average() }.sortedByDescending { it.second }
        maps.forEachIndexed { i, (m, v) ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, color = Ui.text, fontSize = 12.sp, modifier = Modifier.width(90.dp))
                Bar(v, color = Rate.color(v), modifier = Modifier.weight(1f))
                Text(" %.0f ".format(v), color = Ui.text, fontSize = 12.sp)
                Text(if (i < 2) "pick" else if (i >= maps.size - 2) "ban" else "", color = if (i < 2) Ui.win else Ui.loss, fontSize = 11.sp, modifier = Modifier.width(32.dp))
            }
        }
    }
}

@Composable
private fun SquadTraining(vm: GameVm, w: World, team: Team) {
    Card("Development objective & sessions") {
        Muted("Focus")
        Tabs(Development.FOCUS.map { Development.FOCUS_LABEL[it]!! }, Development.FOCUS.indexOf(team.focus).coerceAtLeast(0)) { team.focus = Development.FOCUS[it]; vm.edit() }
        Muted("Intensity ${team.intensity} — higher grows players faster but tires them", 12)
        Slider(value = team.intensity.toFloat(), onValueChange = { team.intensity = it.roundToInt(); vm.edit() }, valueRange = 30f..95f)
        Muted("Scrims per week: ${team.scrims} — sharper and better drilled, but more tired", 12)
        Slider(value = team.scrims.toFloat(), onValueChange = { team.scrims = it.roundToInt(); vm.edit() }, valueRange = 0f..6f, steps = 5)
        Note("Solo queue practice — more queue time sharpens mechanics and widens character pools, but tires players", 12)
        Tabs(listOf("Light", "Normal", "Heavy"), team.soloFocus.coerceIn(0, 2)) { team.soloFocus = it; vm.edit() }
        KV("Coaching quality", "%.0f".format(Economy.coachQuality(w, team)))
        KV("Training facilities", "level ${w.orgs[team.orgId].facilities[0]} (Finances)")
    }
    val roster = team.roster.map { w.players[it] }
    Card("Team condition") {
        if (roster.isNotEmpty()) {
            KV("Average fatigue", "%.0f".format(roster.map { it.fatigue }.average()), if (roster.map { it.fatigue }.average() > 50) Ui.loss else Ui.text)
            KV("Average morale") { Rating(roster.map { it.morale }.average()) }
        }
        KV("Cohesion") { Rating(team.chemistry) }
        KV("Meta adaptation") { Rating(team.metaAdapt) }
        KV("Injured", "${roster.count { it.injuryUntil > w.day }}")
    }
}

/** Every player's progress: ability, last season's change, condition, learning. */
@Composable
private fun SquadProgress(vm: GameVm, w: World, team: Team, t: dev.uem.em.titles.TitleDef) {
    val roster = team.roster.map { w.players[it] }
    Card("Individual development") {
        val ip = inputOf(t)
        SortTable(roster, listOf(
            SCol("Player", 120.dp, false) { p -> PlayerChip(p, vm, 18.dp) },
            SCol("Role", 40.dp, false) { p -> Instructions(t.role(p.mainRole).short, 11) },
            SCol("Age", 36.dp, key = { Dates.ageAt(it.birth, w.day).toDouble() }) { p -> Num("${Dates.ageAt(p.birth, w.day)}") },
            SCol("CA", 40.dp, key = { it.ca }) { p -> Ovr(p.ca) },
            SCol("PA", 54.dp, key = { it.pa }) { p -> Num(dev.uem.em.mgmt.Extras.potentialText(w, p), Ui.muted) },
            SCol("Last season", 70.dp, key = { p -> p.caHistory.lastOrNull()?.let { p.ca - it } }) { p -> p.caHistory.lastOrNull()?.let { val d = dev.uem.em.sim.Scale.delta(it.toDouble(), p.ca); Num(dev.uem.em.core.plusMinus(d), if (d >= 0) Ui.win else Ui.loss) } ?: Muted("—") },
            SCol("Fatigue", 52.dp, key = { it.fatigue }) { p -> Num("%.0f".format(p.fatigue), if (p.fatigue > 60) Ui.loss else Ui.text) },
            SCol("Morale", 50.dp, key = { it.morale }) { p -> Rating(p.morale, bold = false) },
            SCol(listOf("Touch", "M&K", "Pad")[ip], 46.dp, key = { it.input[ip] }) { p -> Ovr(p.input[ip], bold = false) },
            SCol("Learning", 58.dp, key = { it.attrs[dev.uem.em.model.Attrs.LEARNING] }) { p -> Ovr(p.attrs[dev.uem.em.model.Attrs.LEARNING], bold = false) },
        ), initialSort = 3, onRow = { vm.go(Screen.Player(it.id)) })
        Note("Players develop monthly by the team focus, intensity, coaching, facilities, age, work ethic and learning speed.", 10)
    }
}


@Composable
private fun SquadContracts(vm: GameVm, w: World, team: Team) {
    Card("Contracts") {
        val roster = team.roster.map { w.players[it] }
        SortTable(roster, listOf(
            SCol("Player", 130.dp, false) { p -> PlayerChip(p, vm, 20.dp) },
            SCol("Salary", 70.dp, key = { it.salary }) { p -> Num(formatMoney(p.salary)) },
            SCol("Until", 46.dp, key = { it.contractEnd.toDouble() }) { p -> Num("${p.contractEnd}${if (p.loanFrom >= 0) " L" else ""}", if (p.contractEnd <= w.season) Ui.loss else Ui.text) },
            SCol("Value", 70.dp, key = { Economy.marketValue(w, it) }) { p -> Num(formatMoney(Economy.marketValue(w, p)), Ui.muted) },
            SCol("Market", 70.dp, key = { Economy.expectedSalary(it, it.titleId, team.region) }) { p -> Num(formatMoney(Economy.expectedSalary(p, p.titleId, team.region)), Ui.muted) },
            SCol("Morale", 52.dp, key = { it.morale }) { p -> Num("${p.morale.roundToInt()}", if (p.morale < 40) Ui.loss else Ui.text) },
            SCol("Listed", 46.dp, key = { if (it.listed) 1.0 else 0.0 }) { p -> Num(if (p.listed) "yes" else "", Ui.gold) },
        ), initialSort = 1, onRow = { vm.go(Screen.Player(it.id)) })
        Gap(4)
        KV("Player payroll", formatMoney(Economy.wages(w, team)) + " / season")
        // The league's salary cap and luxury tax this season (see the league's Rule changes tab).
        dev.uem.em.mgmt.SalaryCap.status(w, team)?.let { Muted(it, 11) }
        w.capTax["${w.season - 1}:${team.id}"]?.let { v -> Muted(if (v > 0) "Luxury tax paid for ${w.season - 1}: ${formatMoney(v)}" else "Share of the league's luxury tax for ${w.season - 1}: ${formatMoney(-v)}", 11) }
        KV("Contracts ending this season", "${roster.count { it.contractEnd <= w.season }}")
        Note("Market = what the player would expect on the open market. Renew from the player's page.", 10)
        if (team.active && team.parentId < 0) CardLink("Your lineup on 1 January") { vm.go(Screen.Planner) }
    }
}

// ----------------------------------------------------------------------------------------- market

/** Columns of the players' table the page sorts by itself: ability, and right after it what a player would change in your lineup. */
private const val ABILITY_COL = 4
private const val SYNERGY_COL = 5
private const val GAIN_COL = 6

private val MARKET_TABS = listOf("Free agents", "Transfer list", "Shortlist", "Player search", "Offers", "Transfer history")

/** The market page last open (players or staff), kept while the app runs. */
object MarketMode {
    var mode = 0
    /** A page that sends you to the market names the game it is about, and whether its list starts with the players who would lift your lineup. */
    internal var title: String? = null
    internal var byFit = false
    internal fun open(titleId: String, fit: Boolean) { mode = 0; title = titleId; byFit = fit }
}

@Composable
fun MarketScreen(vm: GameVm, w: World) {
    val teams = userTeams(w)
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(MarketMode.title?.takeIf { it in w.titles } ?: teams.firstOrNull()?.titleId ?: "lol") }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(UiDefaults.tab.coerceAtMost(MARKET_TABS.size - 1)) }
    var role by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var q by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var maxAge by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val t = Catalogue.get(title)
    val ages = listOf(99, 19, 21, 23, 26)
    fun onTab(p: Player) = when (tab) { 0 -> p.teamId < 0; 1 -> p.listed && !w.isUserTeam(p.teamId); 2 -> p.id in w.shortlist; else -> !w.isUserTeam(p.teamId) }
    // The table is made anew for a page that asked for the lineup's order (then the wish is spent).
    val table = rememberTableState(if (MarketMode.byFit) SYNERGY_COL else ABILITY_COL)
    androidx.compose.runtime.LaunchedEffect(Unit) { MarketMode.title = null; MarketMode.byFit = false }
    // What each of them would change in your lineup (the whole list, not only the players shown).
    val lineups = lineupsOf(w, title)
    var lineupPick by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(0) }
    val lineup = lineups.getOrNull(lineupPick) ?: lineups.firstOrNull()
    val book = if (tab < 4) fitBook(vm, w, lineup, "market-$title-$tab") { w.players.asSequence().filter { !it.retired && it.titleId == title && onTab(it) } } else null
    val byFit = if (lineup == null) null else when (table.sort) { SYNERGY_COL -> { c: dev.uem.em.sim.LineupFit.Change -> c.synergy }; GAIN_COL -> { c: dev.uem.em.sim.LineupFit.Change -> c.strength }; else -> null }
    val list = remember(title, tab, role, q, maxAge, vm.version, book, table.sort == SYNERGY_COL, table.sort == GAIN_COL) {
        w.players.asSequence().filter { p ->
            !p.retired && (tab == 2 || p.titleId == title) && (role == null || p.mainRole == role) && (q.isBlank() || p.handle.contains(q, true) || "${p.first} ${p.last}".contains(q, true)) &&
                Dates.ageAt(p.birth, w.day) <= ages[maxAge] && onTab(p)
        }.sortedByDescending { p -> if (byFit == null || book == null) p.ca else book[p.id]?.let(byFit) ?: -1000.0 }.take(300).toList()
    }
    val pendingIn = w.offers.count { it.status == "pending" && w.isUserTeam(it.toTeam) && !w.isUserTeam(it.fromTeam) }
    val historyTable = rememberTableState(0)
    val history = if (tab == 5) report(vm, w, title) {
        w.transfers.asReversed().asSequence().filter { it.gameAtMove(w) == title }.take(300).toList()
    } else null
    // Players or staff: the same market screen, two pages.
    var mode by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(MarketMode.mode) }
    val staffTable = rememberTableState(4)
    var staffRole by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var staffStatus by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var staffQ by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    Workspace(vm, "Recruitment", "Market desk", listOf(Screen.Players, Screen.Transfers), .40f, summary = controls@{
        item { RaceFeed(vm,w) }
        item { Row(Modifier.padding(horizontal = 8.dp)) { CardLink("Transfer planner") { vm.go(Screen.Planner) } } }
        item { Tabs(listOf("Players", "Staff"), mode) { mode = it; MarketMode.mode = it } }
        if (mode == 1) {
            item { Tabs(Catalogue.IDS.map { Catalogue.get(it).short }, Catalogue.IDS.indexOf(title)) { title = Catalogue.IDS[it] } }
            item { Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Note("Free agents sign at once; staff under contract need their club to accept compensation. Former and retired coaches are free agents. Coaching roles are for one game; support and organisation roles work in any.", 11) } }
            return@controls
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Muted(if (dev.uem.em.comp.Season.over(w)) "The season is over: agree terms now with free agents, and with players whose contracts end on 31 December. They join on 1 January."
                    else Market.windowLabel(w,teams.firstOrNull { it.titleId==title }) + " · buyer’s window applies. Outside it, only short rosters may sign free agents.", 12)
                Pill("Scout the solo queue ladders (unsigned talent)") { vm.go(Screen.SoloQ) }
            }
        }
        item {
            val myTeam = teams.firstOrNull { it.titleId == title }
            val open=myTeam?.let { Market.inWindow(w,it) } ?: Market.inWindow(w)
            Tiles(listOfNotNull(
                Tile("Window", if (open) "Open" else "Closed", Market.windowLabel(w,myTeam), if (open) Ui.win else Ui.muted),
                Tile("Balance", formatMoney(w.orgs.getOrNull(w.userOrg)?.balance ?: 0.0)),
                myTeam?.let { Tile("Squad", "${it.roster.size}", "payroll ${formatMoney(Economy.wages(w, it))}") },
                Tile("Offers", "$pendingIn", "for your players"),
            ), perRow = 4)
        }
        item { Tabs(Catalogue.IDS.map { Catalogue.get(it).short }, Catalogue.IDS.indexOf(title)) { title = Catalogue.IDS[it]; role = null } }
        item { Tabs(MARKET_TABS.mapIndexed { i, l -> when (i) { 2 -> "$l (${w.shortlist.size})"; 4 -> "$l ($pendingIn)"; else -> l } }, tab) { tab = it } }
        if (lineup != null && tab < 4) item(key = "lineup-fit") {
            LineupNeeds(vm, w, lineups, lineup, book, byFit != null, { lineupPick = it }) { table.sort = if (byFit != null) ABILITY_COL else SYNERGY_COL; table.desc = true }
        }
        if (arena && tab < 4) item { ScoutBench(vm, w, list, book) }
    }) results@{
        if (mode == 1) {
            staffMarket(vm, w, title, staffTable, staffRole, staffStatus, staffQ, { staffRole = it }, { staffStatus = it }, { staffQ = it })
            return@results
        }
        if (tab == 4) { item { OffersList(vm, w) }; return@results }
        if (tab == 5) { transferHistory(vm, w, title, historyTable, history); return@results }
        item { Tabs(listOf("All roles") + t.lineupRoles.map { it.short }, if (role == null) 0 else t.lineup.indexOf(role) + 1) { role = if (it == 0) null else t.lineup[it - 1] } }
        item {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.OutlinedTextField(q, { q = it }, label = { Text("Search name") }, singleLine = true, modifier = Modifier.weight(1f))
                HGap(6)
                Select("Age", listOf("any", "≤19", "≤21", "≤23", "≤26"), maxAge) { maxAge = it }
            }
        }
        item {
            Text("${MARKET_TABS[tab]} · ${count(list.size, "player")}", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
            if (list.isEmpty()) Card { Note(if (tab == 2) "Shortlist players from their pages (☆ Shortlist)." else "Nobody matches.") }
        }
        lazySortTable(table, list, listOf(
                    SCol<Player>("Player", 130.dp, false) { p -> Row(verticalAlignment = Alignment.CenterVertically) { natFlags(p).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); HGap(3) }; PlayerChip(p, vm, 20.dp) } },
                    SCol("Role", 40.dp, false) { p -> Instructions(Catalogue.get(p.titleId).role(p.mainRole).short, 11) },
                    SCol("Age", 34.dp, key = { Dates.ageAt(it.birth, w.day).toDouble() }) { p -> Num("${Dates.ageAt(p.birth, w.day)}") },
                    SCol("Club", 56.dp, false) { p -> Muted(p.teamId.takeIf { it >= 0 }?.let { w.teams[it].short } ?: "free", 11, listOf(p.teamId)) },
                    SCol("CA", 38.dp, key = { it.ca }) { p -> Ovr(p.ca) },
                ) + (if (lineup != null) fitColumns(book) else emptyList()) + listOf(
                    SCol<Player>("PA", 54.dp, key = { it.pa }) { p -> Num(dev.uem.em.mgmt.Extras.potentialText(w, p), Ui.muted) },
                    SCol("Value", 64.dp, key = { Economy.marketValue(w, it) }) { p -> Num(formatMoney(Economy.marketValue(w, p))) },
                    SCol("Salary", 64.dp, key = { it.salary }) { p -> Num(if (p.teamId >= 0) formatMoney(p.salary) else "—", Ui.muted) },
                    SCol("Until", 42.dp, key = { it.contractEnd.toDouble() }) { p -> Num(if (p.teamId >= 0) "${p.contractEnd}" else "—", Ui.muted) },
                    // Release clause: any club may pay it in a window (Clauses).
                    SCol("Clause", 64.dp, key = { if (it.teamId >= 0) it.buyout else 0.0 }) { p -> Num(if (p.teamId >= 0 && p.buyout > 0) formatMoney(p.buyout) else "—", if (p.teamId >= 0 && p.buyout > 0) Ui.gold else Ui.muted) },
                    SCol("Status", 80.dp, false) { p ->
                        val bid = w.offers.lastOrNull { it.playerId == p.id && w.isUserTeam(it.fromTeam) }
                        Text(when { bid != null -> "bid ${bid.status}"; p.listed -> "listed"; p.teamId < 0 -> "free agent"; p.contractEnd <= w.season -> "expiring"; else -> "" }, color = if (bid != null) Ui.accent else Ui.muted, fontSize = 11.sp)
                    },
                ), key = { it.id }, onRow = { vm.go(Screen.Player(it.id)) })
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.transferHistory(vm: GameVm, w: World, title: String, table: TableState, list: List<dev.uem.em.model.Transfer>?) =
    longTable("history", "Recent transfers · ${Catalogue.get(title).short}", table, list.orEmpty(), listOf(
        SCol<dev.uem.em.model.Transfer>("Date", 84.dp, false, key = { it.day.toDouble() }) { x -> Muted(Dates.format(x.day), 11) },
        SCol("Player", 120.dp, false) { x -> PlayerChip(w.players[x.playerId], vm, 18.dp) },
        SCol("Type", 70.dp, false) { x -> Muted(x.kind, 11) },
        SCol("From", 64.dp, false) { x -> Muted(w.teams.getOrNull(x.fromTeam)?.short ?: "—", 11, listOf(x.fromTeam)) },
        SCol("To", 64.dp, false) { x -> Muted(w.teams.getOrNull(x.toTeam)?.short ?: "—", 11, listOf(x.toTeam)) },
        SCol("Fee", 66.dp, key = { it.fee }) { x -> Num(if (x.fee > 0) formatMoney(x.fee) else "", Ui.gold) },
    ), key = { x -> "${x.day}|${x.playerId}|${x.fromTeam}|${x.toTeam}|${x.kind}" }, onRow = { vm.go(Screen.Player(it.playerId)) }, highlight = { w.isUserTeam(it.toTeam) || w.isUserTeam(it.fromTeam) }, head = {
        if (list == null) Instructions(if (vm.sim != null) "History updates after simulation." else "Reading transfers…")
        else if (list.isEmpty()) Note("No transfers yet.")
    })

@Composable
private fun OffersList(vm: GameVm, w: World) {
    val mine = w.offers.filter { w.isUserTeam(it.fromTeam) || w.isUserTeam(it.toTeam) }.sortedByDescending { it.day }.take(60)
    if (mine.isEmpty()) { Card { Note("No offers yet. Bid for a player from the player's page.") }; return }
    for ((label, group) in listOf("Offers for your players" to mine.filter { w.isUserTeam(it.toTeam) && !w.isUserTeam(it.fromTeam) }, "Your bids and offers" to mine.filter { w.isUserTeam(it.fromTeam) })) {
        if (group.isEmpty()) continue
        Card(label) {
            for (o in group) {
                val p = w.players[o.playerId]
                val incoming = w.isUserTeam(o.toTeam) && !w.isUserTeam(o.fromTeam)
                if(incoming && o.status=="pending" && Roles.can(w,"transfers")) {
                    val rights=dev.uem.em.mgmt.TransferTerms.labels
                    Select("Sale terms",rights,o.packageId) { choice ->
                        if(o.status=="pending") {
                            // An AI bidder offers a non-cash package for a reduced fee.
                            val cash=if(o.packageId==0) o.fee else o.fee/.9
                            o.fee=if(choice==0) cash else cash*.9
                            o.packageId=choice
                            vm.edit()
                        }
                    }
                    if(o.packageId!=0) Instructions("You receive 90% now plus the selected right.")
                }
                if(!incoming && o.status=="accepted" && o.kind=="bid") Instructions("Agree by ${Dates.short(o.expiresDay+5)}")
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerPic(p, 30.dp, round = true); HGap(8)
                    Column(Modifier.weight(1f).clickable { vm.go(Screen.Player(p.id)) }) {
                        if(incoming) TeamLink(w,o.fromTeam,color=Ui.accent)
                        PlayerLink(w,p.id,color=Ui.text,weight=FontWeight.SemiBold)
                        Muted("${Dates.short(o.day)} · fee ${formatMoney(o.fee)} · value ${formatMoney(Economy.marketValue(w, p))} · ${o.status}", 11)
                    }
                    if (incoming && o.status == "pending" && Roles.can(w, "transfers")) {
                        Ghost("Accept", Ui.win) { vm.toast = Market.answerBid(w, o, true).text; vm.edit() }
                        Ghost("Reject", Ui.loss) { vm.toast = Market.answerBid(w, o, false).text; vm.edit() }
                    }
                    if (!incoming && o.kind == "bid" && dev.uem.em.mgmt.BidRace.active(o) && Roles.can(w,"transfers"))
                        Ghost("Raise") { vm.toast = dev.uem.em.mgmt.BidRace.raise(w,o); vm.edit() }
                    if (!incoming && o.status == "accepted") Ghost("Agree terms") { vm.go(Screen.Player(o.playerId)) }
                }
            }
        }
    }
}

/** Actions on a player's page for the user's organisation. */
@Composable
fun PlayerActions(vm: GameVm, w: World, p: Player) {
    if (w.userOrg < 0 || p.retired) return
    val ofTitle = userTeams(w).filter { it.titleId == p.titleId }
    val own = w.isUserTeam(p.teamId)
    val accepted = w.offers.lastOrNull { it.playerId == p.id && w.isUserTeam(it.fromTeam) && it.status == "accepted" }
    // With several first teams in the game (see mgmt.Abroad) you say which one signs.
    val firsts = ofTitle.filter { it.parentId < 0 }
    var buyer by androidx.compose.runtime.saveable.rememberSaveable(p.titleId) { androidx.compose.runtime.mutableIntStateOf(-1) }
    val myTeam = (if (own) w.teams[p.teamId] else accepted?.let { w.teams[it.fromTeam] } ?: firsts.firstOrNull { it.id == buyer } ?: firsts.firstOrNull() ?: ofTitle.firstOrNull()) ?: return
    var dialog by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val canT = Roles.can(w, "transfers")
    val canC = Roles.can(w, "contracts")
    var packageId by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableIntStateOf(0) }
    Card("Actions") {
        p.saleRights?.let { right ->
            Muted(dev.uem.em.mgmt.TransferTerms.describe(right))
            TeamLink(w,right.seller,color=Ui.accent)
            if(canT && w.isUserTeam(right.seller) && right.kind==2)
                Ghost("Exercise buyback") { vm.toast=dev.uem.em.mgmt.TransferTerms.repurchase(w,p); vm.edit() }
        }
        if(p.loanPrice>0) Muted("Loan option · ${formatMoney(p.loanPrice)}")
        if (!own && canT && accepted == null && firsts.size > 1) Select("Your team", firsts.map { it.name }, firsts.indexOf(myTeam).coerceAtLeast(0)) { buyer = firsts[it].id }
        if (own) {
            Muted("Contract: ${formatMoney(p.salary)} per season until 31 December ${p.contractEnd} · value ${formatMoney(Economy.marketValue(w, p))}${if (p.listed) " · transfer listed" else ""}")
            Clauses.describe(p) { formatMoney(it) }.takeIf { it.isNotEmpty() }?.let { Muted(it.replaceFirstChar { c -> c.uppercase() }, 11) }
            Row {
                if (canC) Btn("Renew") { dialog = "renew" }
                if (canT) Ghost(if (p.listed) "Unlist" else "Transfer list") { p.listed = !p.listed; vm.edit() }
                if (canC) Ghost("Release", Ui.loss) { dialog = "release" }
            }
            if (canT && p.loanFrom<0 && Dates.ageAt(p.birth,w.day)<=22)
                Ghost("Loan with option · ${formatMoney(Economy.marketValue(w,p)*1.1)}") {
                    vm.toast=dev.uem.em.mgmt.Deals.loanOut(w,p.id,true).text; vm.edit()
                }
            if (canT && Dates.ageAt(p.birth, w.day) <= 22) Ghost("Loan out until 31 December") { vm.toast = dev.uem.em.mgmt.Deals.loanOut(w, p.id).text; vm.edit() }
            if (canT && p.loanFrom < 0 && Dates.ageAt(p.birth, w.day) <= 22) Ghost("Choose the loan club") { vm.go(Screen.Loans(p.id)) }
            val other = if (Academies.isAcademy(myTeam)) Academies.parent(w, myTeam) else Academies.of(w, myTeam)
            val squad = canT || Roles.can(w, "tactics")
            if (p.callUpFrom >= 0) {
                // Called up from the academy: back when the player they cover returns, unless kept.
                val cover = w.players.getOrNull(p.callUpFor)
                val until = when {
                    cover != null -> " while ${cover.handle} is out: back to the academy when ${cover.handle} is available again"
                    p.callUpFor < -1 -> ": back to the academy on ${Dates.format(-p.callUpFor)} unless you keep them"
                    else -> ""
                }
                Muted("Called up from ${w.teams.getOrNull(p.callUpFrom)?.name ?: "the academy"}$until.", 11)
                if (squad) Row {
                    Ghost("Keep full-time") { vm.toast = Academies.keep(w, p).text; vm.edit() }
                    Ghost("Send back to the academy") { vm.toast = Academies.sendBack(w, p).text; vm.edit() }
                }
            } else if (other != null && squad) {
                Row {
                    Ghost(if (Academies.isAcademy(myTeam)) "Promote to ${other.short}" else "Move to ${other.short}") { vm.toast = Academies.move(w, p).text; vm.edit() }
                    // From the academy for the main team's matches while a regular of the position is out.
                    if (Academies.isAcademy(myTeam)) Ghost("Call up for matches") {
                        val cover = other.roster.map { w.players[it] }.filter { it.roles.firstOrNull() in p.roles.take(2) && !dev.uem.em.sim.Lineups.available(w, it) }.minByOrNull { maxOf(it.injuryUntil, it.visaUntil) }
                        vm.toast = Academies.callUp(w, p, other, cover?.id ?: -1, permanent = false).text + if (cover == null) " They stay until you send them back." else ""
                        vm.edit()
                    }
                }
            }
            // A sister team in another country: no fee, the same contract.
            if (canT) for (s in dev.uem.em.mgmt.Abroad.sisters(w, p)) Ghost("Move to ${s.name}") { vm.toast = dev.uem.em.mgmt.Abroad.move(w, p, s).text; vm.edit() }
            if (!canT && !canC) Muted(Roles.denyReason(w, "transfers"), 11)
        } else if (!canT) {
            Muted(Roles.denyReason(w, "transfers"), 12)
        } else if (p.teamId < 0) {
            Muted("Free agent · asks about ${formatMoney(Market.asking(w, myTeam, p))} per season from ${myTeam.name}")
            if (p.preContractTeam >= 0) Muted("Joins ${w.teams[p.preContractTeam].name} on 1 January ${w.season + 1}.", clubs = listOf(p.preContractTeam))
            else if (dev.uem.em.comp.Season.over(w)) Muted("The ${w.season} season is over: who signs now joins on 1 January.")
            // Your academy signs young players off the solo queue ladder (a youth deal at a low wage).
            val acad = ofTitle.firstOrNull { Academies.isAcademy(it) && it.active }
            Row {
                Btn("Offer contract") { dialog = "sign" }
                if (acad != null && Academies.canSign(w, p)) Ghost("Sign to ${acad.short} (youth deal)") { vm.toast = Academies.userSign(w, p, acad).text; vm.edit() }
            }
        } else if (accepted != null) {
            Muted("${w.teams[p.teamId].name} accepted ${formatMoney(accepted.fee)}${if (accepted.kind == "clause") " (the release clause)" else ""}. Agree personal terms (asks about ${formatMoney(Market.asking(w, myTeam, p))}).")
            Muted(dev.uem.em.mgmt.TransferTerms.labels[accepted.packageId])
            Btn("Agree terms") { dialog = "terms" }
        } else {
            Muted("${w.teams[p.teamId].name} · value ${formatMoney(Economy.marketValue(w, p))} · ${Market.windowLabel(w, myTeam)}${if (p.loanFrom >= 0) " · on loan from ${w.teams[p.loanFrom].short}" else ""}", clubs = listOf(p.loanFrom))
            Clauses.describe(p) { formatMoney(it) }.takeIf { it.isNotEmpty() }?.let { Muted(it.replaceFirstChar { c -> c.uppercase() }, 11) }
            Select("Seller rights",dev.uem.em.mgmt.TransferTerms.labels,packageId) { packageId=it }
            Row {
                Btn("Make a bid") { dialog = "bid" }
                Ghost("Propose trade") { dialog = "trade" }
                if (dev.uem.em.mgmt.Deals.mayAgree(w, p)) Ghost("Pre-contract") { dialog = "pre" }
            }
            if (p.buyout > 0 && p.loanFrom < 0) Ghost("Pay release clause (${formatMoney(p.buyout)})", Ui.gold) { dialog = "clause" }
        }
    }
    when (dialog) {
        "sign", "renew", "terms", "pre" -> ContractDialog(w, p, myTeam,
            title = when (dialog) { "terms" -> "Personal terms: ${p.handle}"; "renew" -> "Extend ${p.handle}"; "pre" -> "Pre-contract: ${p.handle}"; else -> "Sign ${p.handle}" },
            afterTransfer = dialog == "terms",
            // A pre-contract begins on 1 January; so does whoever signs once the season is over.
            first = if (dialog == "pre") w.season + 1 else Market.firstSeason(w), dearer = if (dialog == "pre") 1.05 else 1.0,
            onCancel = { dialog = null },
        ) { money, years, terms ->
            // A second tap made before the dialog closed: the same offer again would extend the new contract at once.
            if (dialog == null) return@ContractDialog
            val r = when (dialog) {
                "terms" -> Market.completeTransfer(w, accepted!!, money, years, terms)
                "pre" -> dev.uem.em.mgmt.Deals.preContract(w, p.id, myTeam.id, money, years, terms).let { Market.Reply(it.ok, it.text) }
                else -> Market.offerContract(w, p.id, myTeam.id, money, years, terms)
            }
            vm.toast = r.text
            dialog = null
            vm.edit()
        }
        "bid" -> MoneyDialog("Bid for ${p.handle}", "Transfer fee", Economy.marketValue(w, p), false, { dialog = null }) { money, _ ->
            vm.toast = Market.bid(w, p.id, myTeam.id, money, packageId).text
            dialog = null
            vm.edit()
        }
        "trade" -> {
            val mine = myTeam.roster.map { w.players[it] }.filter { it.loanFrom < 0 }
            var pick by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(mine.firstOrNull()?.id ?: -1) }
            var cash by remember { mutableDoubleStateOf(0.0) }
            AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Trade for ${p.handle}") }, text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Note("Offer one of your players (value) plus cash:")
                    for (m in mine) Row(Modifier.fillMaxWidth().clickable { pick = m.id }.padding(vertical = 4.dp)) {
                        Text((if (pick == m.id) "● " else "○ ") + m.handle, color = Ui.text)
                        Muted("  ${Catalogue.get(m.titleId).role(m.mainRole).short} · ${dev.uem.em.sim.Scale.text(m.ca)} · ${formatMoney(Economy.marketValue(w, m))}")
                    }
                    Text("Cash: ${formatMoney(cash)}", color = Ui.text)
                    Slider(value = cash.toFloat(), onValueChange = { cash = (it / 10000).roundToInt() * 10000.0 }, valueRange = 0f..(Economy.marketValue(w, p) * 1.5).toFloat().coerceAtLeast(10000f))
                }
            }, confirmButton = { Ghost("Propose") { if (pick >= 0) vm.toast = dev.uem.em.mgmt.Deals.trade(w, pick, p.id, cash).text; dialog = null; vm.edit() } }, dismissButton = { Ghost("Cancel") { dialog = null } })
        }
        "clause" -> AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Pay ${whose(p.handle)} release clause?") },
            text = { Text("${formatMoney(p.buyout)} to ${w.teams.getOrNull(p.teamId)?.name ?: "their club"}, who cannot refuse. ${p.handle} must still agree personal terms; the fee is paid when they sign.") },
            confirmButton = { Ghost("Pay the clause", Ui.gold) { vm.toast = Market.payClause(w, p.id, myTeam.id).text; dialog = null; vm.edit() } }, dismissButton = { Ghost("Cancel") { dialog = null } })
        "release" -> AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Release ${p.handle}?") },
            text = { Text("You pay half of the remaining contract (${formatMoney(Market.releaseCost(w, p))}).") },
            confirmButton = { Ghost("Release", Ui.loss) { vm.toast = Market.release(w, p.id).text; dialog = null; vm.edit() } }, dismissButton = { Ghost("Cancel") { dialog = null } })
    }
}

/**
 * A contract offer with its clauses (mgmt.Clauses): salary, length, signing bonus, performance bonus and an optional
 * release clause, with what the package is worth to the player against what they ask. [afterTransfer]: personal terms
 * after an agreed fee (the player expects no signing bonus then). [first]: the season it counts from; [dearer]: how much more
 * than usual the player asks.
 */
@Composable
private fun ContractDialog(w: World, p: Player, team: Team, title: String, afterTransfer: Boolean, first: Int, dearer: Double, onCancel: () -> Unit, onOk: (Double, Int, Clauses.Terms) -> Unit) {
    val ask = Market.asking(w, team, p) * dearer
    var factor by remember { mutableDoubleStateOf(1.0) }
    var years by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(2) }
    var signShare by remember { mutableDoubleStateOf(if (afterTransfer) 0.0 else Clauses.USUAL_SIGNING) }
    var perfShare by remember { mutableDoubleStateOf(0.0) }
    var clauseOn by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var clauseX by remember { mutableDoubleStateOf(2.5) }
    // (An amateur club's allowances are counted in hundreds.)
    val step = if (ask < 10_000) 100.0 else 1000.0
    val salary = maxOf(step, (ask * factor / step).roundToInt() * step)
    val value = Clauses.valueSigned(w, p, team, years)
    val terms = Clauses.Terms(
        signing = (salary * signShare / (step / 2)).roundToInt() * step / 2,
        perf = (salary * perfShare / (step / 2)).roundToInt() * step / 2,
        buyout = if (clauseOn) (value * clauseX / 10000).roundToInt().coerceAtLeast(1) * 10000.0 else 0.0,
    )
    val worth = salary + Clauses.extraPerSeason(salary, years, terms, if (afterTransfer) 0.0 else salary * Clauses.USUAL_SIGNING)
    val discount = Clauses.clauseDiscount(w, p, value, terms.buyout)
    AlertDialog(onDismissRequest = onCancel, title = { Text(title) }, text = {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            Text("Salary per season: ${formatMoney(salary)}", color = Ui.text)
            Slider(value = factor.toFloat(), onValueChange = { factor = it.toDouble() }, valueRange = 0.6f..1.8f)
            Text("Length: $years season${if (years > 1) "s" else ""}, until 31 December ${first + years - 1}", color = Ui.text)
            Slider(value = years.toFloat(), onValueChange = { years = it.roundToInt() }, valueRange = 1f..4f, steps = 2)
            Text("Signing bonus (paid now): ${if (terms.signing > 0) formatMoney(terms.signing) else "none"}", color = Ui.text)
            Slider(value = signShare.toFloat(), onValueChange = { signShare = it.toDouble() }, valueRange = 0f..1f)
            Text("Performance bonus per trophy or award: ${if (terms.perf > 0) formatMoney(terms.perf) else "none"}", color = Ui.text)
            Slider(value = perfShare.toFloat(), onValueChange = { perfShare = it.toDouble() }, valueRange = 0f..0.3f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(clauseOn, { clauseOn = it })
                Text(if (clauseOn) "Release clause: ${formatMoney(terms.buyout)}" else "Release clause: none", color = Ui.text)
            }
            if (clauseOn) {
                Slider(value = clauseX.toFloat(), onValueChange = { clauseX = it.toDouble() }, valueRange = 1f..5f)
                Muted("%.1f × the value once signed (${formatMoney(value)}). Any club may pay it in a transfer window once ${p.handle} has spent a season with you.".format(clauseX), 11)
            }
            Gap(6)
            Muted("Worth about ${formatMoney(worth)} a season to ${p.handle}, who asks about ${formatMoney(ask)}${if (discount > 0) " (a low clause takes about ${(discount * 100).roundToInt()}% off)" else ""}.", 12)
        }
    }, confirmButton = { Ghost("Offer") { onOk(salary, years, terms) } }, dismissButton = { Ghost("Cancel") { onCancel() } })
}

@Composable
private fun MoneyDialog(title: String, label: String, start: Double, withYears: Boolean, onCancel: () -> Unit, onOk: (Double, Int) -> Unit) {
    var factor by remember { mutableDoubleStateOf(1.0) }
    var years by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(2) }
    val money = (start * factor / 1000).roundToInt() * 1000.0
    AlertDialog(onDismissRequest = onCancel, title = { Text(title) }, text = {
        Column {
            Text("$label: ${formatMoney(money)}", color = Ui.text)
            Slider(value = factor.toFloat(), onValueChange = { factor = it.toDouble() }, valueRange = 0.6f..1.8f)
            if (withYears) {
                Text("Length: $years season${if (years > 1) "s" else ""}", color = Ui.text)
                Slider(value = years.toFloat(), onValueChange = { years = it.roundToInt() }, valueRange = 1f..4f, steps = 2)
            }
        }
    }, confirmButton = { Ghost("Offer") { onOk(money, years) } }, dismissButton = { Ghost("Cancel") { onCancel() } })
}

// ----------------------------------------------------------------------------------------- office

@Composable
fun InboxScreen(vm: GameVm, w: World) {
    var filter by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val all = w.inbox.asReversed()
    val msgs = all.filter { m ->
        when (filter) { 1 -> !m.read; 2 -> m.offerId >= 0; 3 -> m.offerId < 0 && m.from != "Board"; 4 -> m.from == "Board"; else -> true }
    }.take(200)
    Workspace(vm, "Mailbox", "Messages", listOf(Screen.Schedule), .36f, summary = {
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Muted("${all.count { !it.read }} unread · ${dev.uem.em.core.counted(all.size, "message")}", 12)
                }
                Pill("Mark all read") { w.inbox.forEach { it.read = true }; vm.edit() }
            }
        }
        item { Tabs(listOf("All", "Unread", "Offers", "Reports", "Board"), filter) { filter = it } }
    }) {
        if (msgs.isEmpty()) item { Card { Muted("No messages.") } }
        items(msgs.size) { i ->
            val m = msgs[i]
            var open by androidx.compose.runtime.saveable.rememberSaveable(m) { androidx.compose.runtime.mutableStateOf(false) }
            val about = remember(m, w) { MessagePeople.of(w, m) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(if (m.read) Ui.card else Ui.card2, RoundedCornerShape(10.dp)).clickable { open = !open; if (!m.read) { m.read = true; vm.touch() } }.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!m.read) Text("● ", color = Ui.accent, fontSize = 12.sp)
                    LinkedText(m.subject, Ui.text, 14.sp, if (m.read) FontWeight.Normal else FontWeight.Bold, modifier = Modifier.weight(1f), people = about)
                    if (m.offerId >= 0) Tag("offer", Ui.accent.copy(alpha = 0.3f))
                }
                Muted("${m.from} · ${Dates.format(m.day)}", 11)
                if (open) {
                    Gap(6)
                    LinkedText(m.body, Ui.text, 13.sp, people = remember(m, about) { MessagePeople.inBody(w, m, about) })
                    if (dev.uem.em.mgmt.NationalJobs.wrote(m)) Ghost("National team") { vm.go(Screen.National) }
                    if (dev.uem.em.mgmt.OpenTrials.wrote(m)) w.openTrials.lastOrNull { it.day == m.day }?.let { x -> Ghost("See who came") { vm.go(Screen.OpenTrials(x.teamId)) } }
                    if (dev.uem.em.mgmt.Pickem.wrote(m)) Ghost("Pick'em") { vm.go(Screen.Pickem()) }
                    if (dev.uem.em.mgmt.Shirts.wrote(m)) Ghost("Shirt") { vm.go(Screen.Shirt()) }
                    dev.uem.em.mgmt.OwnCups.wrote(w, m)?.takeIf { it.orgId == w.userOrg }?.let { c -> Ghost("Your cup") { vm.go(Screen.OwnCup(c.id)) } }
                    dev.uem.em.mgmt.Farewells.wrote(w, m)?.takeIf { it.orgId == w.userOrg }?.let { f -> Ghost("Farewell match") { vm.go(Screen.Farewell(f.id)) } }
                    dev.uem.em.mgmt.ExpansionDraft.wrote(w, m)?.let { d -> Ghost("Expansion draft") { vm.go(Screen.ExpansionDraft(d.leagueId, d.season)) } }
                    if (dev.uem.em.mgmt.LoanCheck.wrote(m)) Ghost("Month by month") { vm.go(Screen.Loans()) }
                    dev.uem.em.mgmt.Pioneers.wrote(w, m)?.let { x -> Ghost("The squad that went up") { vm.go(Screen.Team(x.id, TEAM_HISTORY)) } }
                    if (dev.uem.em.mgmt.AmateurJobs.wroteUp(m)) w.wentUp.lastOrNull { it.day == m.day }?.let { x -> if (dev.uem.em.mgmt.FirstPro.open(w, w.teams[x.teamId]) != null) Ghost("Plan the first season") { vm.go(Screen.FirstPro(x.teamId)) } }
                    val o = Market.offerOf(w, m)
                    if (o != null) {
                        val p = w.players[o.playerId]
                        Gap(6)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlayerChip(p, vm, 22.dp)
                            Muted("  fee ${formatMoney(o.fee)} · value ${formatMoney(Economy.marketValue(w, p))} · CA ${dev.uem.em.sim.Scale.text(p.ca)} · ${o.status}", 11)
                        }
                        if (o.status == "pending" && w.isUserTeam(o.toTeam) && !w.isUserTeam(o.fromTeam) && Roles.handles(w, "sales")) Row {
                            Ghost("Accept", Ui.win) { vm.toast = Market.answerBid(w, o, true).text; vm.edit() }
                            Ghost("Reject", Ui.loss) { vm.toast = Market.answerBid(w, o, false).text; vm.edit() }
                        }
                        if (o.status == "accepted" && w.isUserTeam(o.fromTeam)) Ghost("Agree personal terms") { vm.go(Screen.Player(o.playerId)) }
                    }
                }
            }
        }
    }
}

/** The parts of the finances (one page of twelve cards until 30 Dec 2026). */
internal val FINANCE_TABS = listOf("Overview", "Planning", "Sponsors", "Facilities", "Accounts")

@Composable
fun FinancesScreen(vm: GameVm, w: World) {
    if (w.userOrg < 0) { Card { Note("Spectator mode: no club finances.") }; return }
    val org = w.orgs[w.userOrg]
    val b = Economy.monthly(w, org)
    val prizes = org.ledger.filter { it.kind == "prize" }.sumOf { it.amount }
    val ledgerTable = rememberTableState(0)
    val ledger = remember(org.id, org.ledger.size, org.ledger.lastOrNull()) { org.ledger.asReversed().take(200) }
    var part by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(UiDefaults.start(FINANCE_TABS)) }
    Workspace(vm, "Financial position", "Accounts and facilities", listOf(Screen.Business, Screen.Board), .43f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Muted("${org.name} — organisation-wide accounts", 12)
            }
            Tiles(listOf(
                Tile("Balance", formatMoney(org.balance), color = if (org.balance >= 0) Ui.win else Ui.loss),
                Tile("Monthly revenue", formatMoney(b.income), "projected", Ui.win),
                Tile("Monthly costs", formatMoney(b.costs), "projected", Ui.loss),
                Tile("Net / month", (if (b.income - b.costs >= 0) "+" else "") + formatMoney(b.income - b.costs), color = if (b.income >= b.costs) Ui.win else Ui.loss),
                Tile("Prize money", formatMoney(prizes), "in the ledger"),
                Tile("Months in the red", "${org.months.count { it.balance < 0 }}", "of ${org.months.size}"),
            ))
        }
    }) {
        item { Tabs(FINANCE_TABS, part) { part = it } }
        when (part) {
            0 -> {
                item {
                    for ((label, map, col) in listOf(Triple("Revenue breakdown (projected month)", b.revenue, Ui.win), Triple("Expenditure breakdown (projected month)", b.expenses, Ui.loss))) {
                        val total = map.values.sum().coerceAtLeast(1.0)
                        Card(label, right = { Text(formatMoney(map.values.sum()), color = col, fontSize = 13.sp, fontWeight = FontWeight.Bold) }) {
                            for ((k, v) in map.entries.sortedByDescending { it.value }) Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(k.replaceFirstChar { it.uppercase() }, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(110.dp))
                                Bar(v, total, col, Modifier.weight(1f))
                                Text(formatMoney(v), color = Ui.text, fontSize = 12.sp, modifier = Modifier.width(72.dp).padding(start = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            }
                        }
                    }
                }
                item {
                    Card("Cash forecast (next 12 months)") {
                        var bal = org.balance
                        val net = b.income - b.costs
                        var shortfall: Int? = null
                        val startMonth = Dates.month(w.day)
                        for (i in 1..12) {
                            val m = (startMonth - 1 + i) % 12 + 1
                            val seasonOf = Dates.year(w.day) + (startMonth - 1 + i) / 12
                            bal += Economy.forecastNet(w, org, net, i)
                            if (bal < 0 && shortfall == null) shortfall = i
                            if (i % 3 == 0 || (shortfall == i)) KV("Month $m/${seasonOf}", formatMoney(bal), if (bal >= 0) Ui.text else Ui.loss)
                        }
                        Muted(if (shortfall != null) "Shortfall projected in ${count(shortfall, "month")}: cut wages or sell players." else "No shortfall projected (sponsors that expire are removed from the forecast).", 11)
                    }
                }
                item {
                    Card("Balance history") {
                        // (The months' ends, then today.)
                        val now = Dates.year(w.day) * 12 + Dates.month(w.day) + (Dates.dom(w.day) - 1) / 31f
                        val pts = org.months.map { (it.month.toFloat()) to (it.balance / 1000).toFloat() } + (maxOf(now, (org.months.lastOrNull()?.month ?: 0) + 0.1f) to (org.balance / 1000).toFloat())
                        val mn = pts.minOf { it.second }
                        val mx = pts.maxOf { it.second }
                        val pad = ((mx - mn) * 0.15f).coerceAtLeast(kotlin.math.abs(mx) * 0.05f + 1f)
                        val lo = mn - pad
                        val hi = mx + pad
                        LineChart(listOf(Series("Balance (thousands)", Ui.accent, pts)), lo, hi, { m -> "${(m.toInt() - 1) % 12 + 1}/${(m.toInt() - 1) / 12}" }, 160.dp)
                    }
                }
                item {
                    Card("Divisions") {
                        for (tid in org.teams) {
                            val tm = w.teams[tid]
                            val pay = Economy.wages(w, tm)
                            val st = tm.staffIds.sumOf { w.staff[it].salary }
                            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Team(tid)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TitleTag(tm.titleId)
                                Column(Modifier.weight(1f)) { Text(tm.name, color = Ui.text, fontSize = 13.sp); Muted("players ${formatMoney(pay)} · staff ${formatMoney(st)} per season", 10) }
                                Text(formatMoney((pay + st) / 12), color = Ui.loss, fontSize = 12.sp)
                                Muted(" /mo", 10)
                            }
                        }
                    }
                }
            }
            1 -> item { FinancialPlanning(vm, w, org) }
            2 -> {
                item { CommercialCard(vm, w, org) }
                item {
                    Card("Sponsors") {
                        for (s in org.sponsors) Muted("${s.name}: ${formatMoney(s.perMonth)}/month until ${s.untilSeason}", 13)
                        if (org.sponsors.isEmpty()) Note("Sponsors sign at the start of each month.")
                    }
                }
                item {
                    Card("Supporters") {
                        dev.uem.em.mgmt.Supporters.ensure(org)
                        Text("${(org.fans / 1000).roundToInt()}K fans", color = Ui.text, fontWeight = FontWeight.Bold)
                        dev.uem.em.mgmt.Supporters.SEGMENTS.forEachIndexed { i, n -> Muted("$n: ${formatMoney(org.fanSeg[i]).removePrefix("$")}", 13) }
                        Note("Core fans buy merchandise; casual fans follow results; local fans follow the league; international fans follow internationals.", 11)
                    }
                }
            }
            3 -> {
                item {
                    Card("Facilities") {
                        val names = listOf("Training centre (player growth)", "Analytics (match preparation)", "Academy (youth intake)")
                        names.forEachIndexed { i, n ->
                            val lvl = org.facilities[i]
                            val cost = (40000 * Math.pow(lvl + 1.0, 1.7) * (0.4 + dev.uem.em.data.GameData.economy(org.region)) / 1000).roundToInt() * 1000.0
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(n, color = Ui.text, fontSize = 13.sp); Muted("Level $lvl / 10") }
                                if (lvl < 10 && Roles.can(w, "facilities")) Ghost("Upgrade ${formatMoney(cost)}") {
                                    if (org.balance < cost) vm.toast = "Not enough money" else { Economy.ledger(w, org, "facility", -cost, "$n level ${lvl + 1}"); org.facilities[i]++; vm.edit() }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                item {
                    Card("Months") {
                        val rows = org.months.asReversed()
                        Table(listOf(Col("Month", 70.dp, false), Col("Income", 80.dp), Col("Expenses", 80.dp), Col("Balance", 86.dp)), rows.size) { r, c ->
                            val m = rows[r]
                            when (c) {
                                0 -> Num("${(m.month - 1) % 12 + 1}/${(m.month - 1) / 12}")
                                1 -> Num(formatMoney(m.income), Ui.win)
                                2 -> Num(formatMoney(m.expenses), Ui.loss)
                                else -> Num(formatMoney(m.balance), bold = true)
                            }
                        }
                    }
                }
                longTable("ledger", "Ledger", ledgerTable, ledger, listOf(
                    SCol<dev.uem.em.model.LedgerLine>("Date", 64.dp, false, key = { it.day.toDouble() }) { l -> Muted(Dates.short(l.day), 11) },
                    SCol("Type", 70.dp, false) { l -> Muted(l.kind, 11) },
                    SCol("Amount", 76.dp, key = { it.amount }) { l -> Num(formatMoney(l.amount), if (l.amount >= 0) Ui.win else Ui.loss) },
                    SCol("Note", 200.dp, false) { l -> LinkedText(l.note, Ui.text, 11.sp, maxLines = 2) },
                ), key = { "${it.day}|${it.kind}|${it.amount}|${it.note}" })
            }
        }
        item { Gap(16) }
    }
}

@Composable
fun BoardScreen(vm: GameVm, w: World) {
    val b = w.board
    Workspace(vm, "Board review", "Objectives", listOf(Screen.Finances, Screen.Business), .42f, summary = {
        item {
            val own = b == null && dev.uem.em.mgmt.OwnClub.mine(w)
            Card(if (own) "No board" else "Board confidence") {
                if (b == null) {
                    Note(if (own) "${w.orgs[w.userOrg].name} is your own club: there is no board above you, and nobody can dismiss you." else if (!dev.uem.em.mgmt.Roles.hasBoard(w)) "Your job has no board above it." else "No board yet.")
                    return@Card
                }
                val shown = b.confidence.roundToInt() // 49.6 reads "50" and is judged as 50
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$shown", color = if (shown >= 50) Ui.win else if (shown >= 25) Ui.gold else Ui.loss, fontWeight = FontWeight.Black, fontSize = 30.sp)
                    Text(" / 100", color = Ui.muted, fontSize = 14.sp)
                    HGap(12)
                    Bar(b.confidence, color = if (shown >= 50) Ui.win else if (shown >= 25) Ui.gold else Ui.loss, modifier = Modifier.weight(1f), h = 10.dp)
                }
                Gap(4)
                Text(when { shown >= 70 -> "The board is delighted with your work."; shown >= 50 -> "The board is satisfied."; shown >= 35 -> "The board expects improvement."; shown >= 20 -> "Your job is under threat."; else -> "The board is ready to dismiss you." }, color = Ui.text, fontSize = 13.sp)
                KV("Your contract", "until the end of ${b.contractEnd}")
                KV("Renewal", "two more seasons when it ends, unless the board dismisses you")
                KV("Dismissal", "below 20 at the end of a season")
                KV("Difficulty", w.difficulty)
            }
        }
    }) {
        if (b != null) {
            item {
                Card("Objectives ${b.season}") {
                    for (o in b.objectives) {
                        val progress = when (o.kind) {
                            "league" -> {
                                val team = w.teams.getOrNull(o.teamId)
                                val comp = team?.let { tm -> w.comps.lastOrNull { it.leagueId == tm.leagueId && it.season == w.season && it.status > 0 } }
                                val st = comp?.stages?.firstOrNull { it.type == dev.uem.em.model.StageType.RR || it.type == dev.uem.em.model.StageType.DRR }
                                val pos = st?.let { s2 -> dev.uem.em.comp.Stages.sortStandings(w, s2.standings).indexOfFirst { it.teamId == o.teamId } + 1 }
                                if (pos != null && pos > 0) "now ${dev.uem.em.core.ordinal(pos)} in ${comp.short} (target: top ${o.target})" else "target: top ${o.target}"
                            }
                            "amleague" -> {
                                val st = w.teams.getOrNull(o.teamId)?.let { dev.uem.em.mgmt.AmateurJobs.event(w, it) }?.stages?.firstOrNull()?.takeIf { it.standings.any { r -> r.w + r.l > 0 } }
                                val pos = st?.let { s2 -> dev.uem.em.comp.Stages.sortStandings(w, s2.standings).indexOfFirst { it.teamId == o.teamId } + 1 } ?: 0
                                if (pos > 0) "now ${dev.uem.em.core.ordinal(pos)} of ${st!!.standings.size} (target: top ${o.target})" else "target: top ${o.target} (the league runs from February to June)"
                            }
                            "balance" -> "balance ${formatMoney(w.orgs[w.userOrg].balance)} (floor ${formatMoney(o.target.toDouble())})"
                            "worlds" -> "Worlds qualification decided by the last split's playoffs (and circuit points for a third place)"
                            else -> ""
                        }
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                            Text(when (o.status) { "met" -> "✔"; "missed", "failed" -> "✖"; else -> "•" }, color = when (o.status) { "met" -> Ui.win; "missed", "failed" -> Ui.loss; else -> Ui.muted }, fontSize = 15.sp, modifier = Modifier.width(22.dp))
                            Column(Modifier.weight(1f)) {
                                LinkedText(o.text, size = 13.sp)
                                if (progress.isNotEmpty()) Muted(progress, 11)
                            }
                            Tag(o.status, when (o.status) { "met" -> Ui.win.copy(alpha = 0.3f); "missed", "failed" -> Ui.loss.copy(alpha = 0.3f); else -> Ui.card2 })
                        }
                    }
                }
            }
            item {
                Card("Board reactions") {
                    val mine = remember(w.day, w.userOrg) { w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().map { w.teams[it] } }
                    for (n in b.notes.asReversed()) Row(Modifier.padding(vertical = 2.dp)) { Text("• ", color = Ui.muted); BoardNote(w, n, mine) }
                    if (b.notes.isEmpty()) Muted("None yet.")
                }
            }
        }
        if (!dev.uem.em.mgmt.OwnClub.mine(w)) item {
            Card("Your own club") {
                Note("Leave your job and start again at the bottom: a club with your name, your crest and a first five of friends, in your country's amateur league. No board can dismiss you there.")
                Gap(6)
                PrimaryButton("Found your own club") { vm.openFounding() }
            }
        }
    }
}

@Composable
fun JobOffersScreen(vm: GameVm, w: World) {
    if (vm.pickingAmateur) { AmateurPickScreen(vm, w); return }
    if (vm.founding) { FoundClubScreen(vm, w); return }
    val offers = Career.jobOffers(w)
    Workspace(vm, "Next job", "Offers", listOf(), .38f, summary = {
        item { Card("You have been dismissed") { Note(if (offers.isEmpty()) "No professional organisation would hire you at the moment. Any amateur club would:" else "These organisations would hire you:") } }
        item {
            Card("Amateur clubs") {
                Note("Or start again at the bottom: run any country's amateur club, and climb back to a professional league.")
                Gap(6)
                PrimaryButton("Choose an amateur club") { vm.chooseAmateur() }
            }
        }
        item {
            Card("Your own club") {
                Note("Nobody can dismiss you from a club of your own: give it a name, a crest and a first five, and start in your country's amateur league.")
                Gap(6)
                PrimaryButton("Found your own club") { vm.openFounding() }
            }
        }
    }) {
        items(offers) { oid ->
            val o = w.orgs[oid]
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(o.name, color = Ui.text, fontWeight = FontWeight.SemiBold)
                        Muted(o.teams.map { w.teams[it] }.filter { it.active }.joinToString { "${Catalogue.get(it.titleId).short} ${it.leagueId.takeIf { l -> l >= 0 }?.let { l -> w.leagues[l].short } ?: ""}" } + " · reputation ${o.rep.roundToInt()}")
                    }
                    Btn("Accept") { Career.takeJob(w, oid); vm.tab(Screen.Home); vm.edit() }
                }
            }
        }
    }
}

@Composable
fun PatchesScreen(vm: GameVm, w: World) {
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(userTeams(w).firstOrNull()?.titleId ?: "lol") }
    val t = Catalogue.get(title)
    val recs = w.patches.filter { it.titleId == title }
    // History by season: every patch of the chosen season, or one patch with its meta as it stood then.
    val seasons = (recs.map { dev.uem.em.mgmt.PatchState.seasonOf(it) } + w.season).distinct().sortedDescending()
    var year by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(w.season) }
    val yearRecs = recs.filter { dev.uem.em.mgmt.PatchState.seasonOf(it) == year }
    var pick by androidx.compose.runtime.saveable.rememberSaveable(title, year) { androidx.compose.runtime.mutableStateOf(0) } // 0 = all patches of the season
    val rec = yearRecs.getOrNull(pick - 1)
    Workspace(vm, "Patch archive", "Patch report", listOf(Screen.Tiers, Screen.Stats), .36f, summary = {
        item { Tabs(Catalogue.IDS.map { Catalogue.get(it).short }, Catalogue.IDS.indexOf(title)) { title = Catalogue.IDS[it] } }
        item {
            Row(Modifier.padding(horizontal = 12.dp)) {
                Select("Year", seasons.map { "$it" }, seasons.indexOf(year).coerceAtLeast(0)) { year = seasons[it] }
                if (yearRecs.isNotEmpty()) Select("Patch", listOf("All patches in $year") + yearRecs.map { "${it.version.substringAfterLast(' ')} · ${it.kind}" }, pick.coerceIn(0, yearRecs.size)) { pick = it }
            }
        }
    }) {
        if (rec == null) {
            // The season's patches; the live meta for the current season.
            if (year == w.season) item { MetaCard(w, t, recs.size, recs.lastOrNull(), "Current meta · ${recs.lastOrNull()?.version ?: "launch"}") }
            if (yearRecs.isEmpty()) item { Card { Muted(if (year == w.season) "No patches yet this season. Minor patches come every few weeks, a bigger one before each international event, and a major patch after Worlds." else "No ${t.short} patches in $year.") } }
            items(yearRecs.size) { i ->
                val p = yearRecs[yearRecs.size - 1 - i]
                PatchNotesCard(vm, w, t, p, recs)
            }
        } else {
            val k = recs.indexOf(rec) + 1
            item { MetaCard(w, t, k, rec, "Meta on ${rec.version}" + if (rec === recs.last()) " (current)" else "") }
            item { PatchNotesCard(vm, w, t, rec, recs) }
        }
        item { Gap(16) }
    }
}

/** A patch's notes and the competitions played on it. */
@Composable
private fun PatchNotesCard(vm: GameVm, w: World, t: dev.uem.em.titles.TitleDef, p: dev.uem.em.model.PatchRec, recs: List<dev.uem.em.model.PatchRec>) {
    val next = recs.getOrNull(recs.indexOf(p) + 1)
    val until = next?.day ?: Int.MAX_VALUE
    val comps = w.comps.filter { c -> c.titleId == t.id && c.customId < 0 && c.status != 0 && c.startDay < until && dev.uem.em.mgmt.Rankings.endDay(w, c) >= p.day && c.teamIds.isNotEmpty() }
        .sortedByDescending { it.tier.ordinal * 100000 + it.prestige }.take(8)
    Card("${p.version} · ${p.kind} patch", right = { Muted(Dates.format(p.day)) }) {
        for (n in p.notes) LinkedText("• ${dev.uem.em.mgmt.Patches.tidy(n)}", size = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
        if (comps.isNotEmpty()) {
            Gap(4)
            Muted("Played on this patch (${Dates.short(p.day)} – ${next?.let { Dates.short(it.day) } ?: "now"}):", 11)
            androidx.compose.foundation.layout.FlowRow { for (c in comps) Pill(c.short) { vm.go(Screen.Comp(c.id)) } }
        }
    }
}

/**
 * The meta after a game's first [k] patches: strongest and weakest characters (reproduced from the patch
 * records, as the engines used them), playstyles, objectives, the role metas in force and what was played.
 */
@Composable
private fun MetaCard(w: World, t: dev.uem.em.titles.TitleDef, k: Int, rec: dev.uem.em.model.PatchRec?, label: String) {
    val live = rec == null || rec === w.patches.lastOrNull { it.titleId == t.id }
    val patch = if (live) dev.uem.em.sim.Patch.of(w, t) else dev.uem.em.mgmt.PatchState.patchAt(w, t, k)
    val at = remember(t.id, k, rec) { if (live) null else dev.uem.em.mgmt.TierList.view(w, t, rec) }
    val op = remember(t.id, k, rec, patch) { dev.uem.em.mgmt.Overpowered.of(w, t, at) }
    Card(label) {
        if (t.characters.isNotEmpty()) {
            // Pick or ban: often nobody, now and then several.
            Muted("Overpowered", 11)
            if (op.isEmpty()) Muted("Nobody on this patch.", 12)
            for ((id, hero) in op) Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = t.charIndex[id]?.name ?: id
                CharPic(id, name, 28.dp, round = true); HGap(6)
                Text(name, color = OP_COLOR, fontSize = 13.sp, fontWeight = FontWeight.Bold); HGap(6)
                Muted(hero.text(), 11)
            }
            // (Half of all games looks little for a pick-or-ban hero; under Fearless rules it is not.)
            if (op.values.any { it.presence in 0.0..0.8 && !it.free }) {
                val year = rec?.let { dev.uem.em.mgmt.PatchState.seasonOf(it) } ?: w.season
                val gone = remember(t.id, year) { w.comps.any { it.titleId == t.id && it.season == year && it.status > 0 && dev.uem.em.comp.Fearless.locksPicks(dev.uem.em.comp.Fearless.modeOf(it)) } }
                if (gone) Note("Fearless drafts: a team cannot pick a ${t.charLabel.lowercase()} twice in a series, so even one that is always taken is missing from many later games.", 10)
            }
            Gap(4)
            val sorted = t.characters.sortedByDescending { patch.charMeta[it.id] ?: 0.0 }
            for ((lbl, group) in listOf("Strongest" to sorted.take(10), "Weakest" to sorted.takeLast(6).reversed())) {
                Muted(lbl, 11)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
                    for (c in group) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(54.dp)) {
                        CharPic(c.id, c.name, 36.dp, round = true)
                        NameUnder(c.name, Ui.text, 8.sp, 54.dp)
                        val m = patch.charMeta[c.id] ?: 0.0
                        Text(dev.uem.em.core.plusMinus(m), color = if (m >= 0) Ui.win else Ui.loss, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        // Characters played away from their own positions on it: a patch or a role meta opened the position to them.
        val lanes = remember(t.id, k, rec, patch) { dev.uem.em.mgmt.TierList.lanes(w, t, at) }
        val away = t.lineupRoles.filter { it.id != "flex" }.distinctBy { it.id }.map { role -> role to lanes.guests(role).filter { (lanes.guest(it, role)?.fit ?: 1.0) < 1.0 } }.filter { it.second.isNotEmpty() }
        if (away.isNotEmpty()) {
            Muted("Playable off-role", 11)
            for ((role, list) in away) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(role.name, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(92.dp))
                for (c in list) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) { CharPic(c.id, c.name, 24.dp, round = true); HGap(4); Text(c.name, color = Ui.text, fontSize = 12.sp) }
            }
        }
        // What was played on it (a past patch: archived when the next patch came; the current one: so far).
        val use = dev.uem.em.mgmt.PatchState.usage(w, rec, t.id).entries.filter { ':' !in it.key && '|' !in it.key && '@' !in it.key && it.value[0] > 0 }.sortedByDescending { it.value[0] }.take(8)
        if (use.isNotEmpty()) {
            Note(if (live) "Most played so far on this patch" else "Most played on this patch", 11)
            for ((id, u) in use) {
                val said = "${count(u[0], "game")} · ${dev.uem.em.core.percent(u[1], u[0])}% wins${if (u[2] > 0) " · ${count(u[2], "ban")}" else ""}"
                val hero = t.charIndex[id]
                if (hero == null) KV(id, said)
                else Row(Modifier.fillMaxWidth().clickable { Sheets.openChar(id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CharPic(id, hero.name, 24.dp, round = true, tap = false); HGap(8)
                    Text(hero.name, color = Ui.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(said, color = Ui.muted, fontSize = 12.sp)
                }
            }
        } else if (!live && rec != null && rec.usage.isEmpty()) Note("Picks on this patch were not recorded (older save).", 10)
        if (patch.styles.isNotEmpty()) {
            Muted("Playstyles", 11)
            for ((st, v) in patch.styles.entries.sortedByDescending { it.value }) Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(st, color = Ui.text, fontSize = 12.sp, modifier = Modifier.width(100.dp))
                val pct = ((v - 1) * 100).roundToInt()
                Text(if (pct == 0) "as usual" else "%+d %%".format(pct), color = if (pct > 0) Ui.win else if (pct < 0) Ui.loss else Ui.muted, fontSize = 12.sp)
            }
        }
        if (patch.obj.isNotEmpty()) {
            Muted(if (t.isMoba) "Objectives" else "Round rules", 11)
            for ((o, v) in patch.obj) {
                val what = t.moba?.objectives?.firstOrNull { it.id == o.substringBefore('@') }
                when {
                    what != null && '@' in o -> if (what.respawn < dev.uem.em.mgmt.Patches.ONCE) KV("${what.name}: respawn", "%.1f min".format(what.respawn * v))
                    what != null -> KV("${what.name}: reward", "×%.2f".format(v))
                    o == "defender" -> KV("Defenders’ edge", "${dev.uem.em.core.plusMinus(v * 100)}%")
                    o == "fullbuy" -> KV("Cost of a full buy", "${dev.uem.em.core.plusMinus((v - 1) * 100, 0)}%")
                    else -> KV(o, "×%.2f".format(v))
                }
            }
        }
        // Role metas: what each position does on this patch (the match engine plays them).
        val metas = if (live) dev.uem.em.titles.RoleMeta.current(w, t.id) else rec?.roleMetas?.split(',')?.filter { it.isNotBlank() }.orEmpty()
        if (metas.isNotEmpty()) {
            Muted("Role metas", 11)
            for ((i, id) in metas.withIndex()) Column(Modifier.padding(vertical = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(dev.uem.em.titles.RoleMeta.GROUPS.getOrNull(i)?.let { dev.uem.em.titles.RoleMeta.GROUP_LABEL[it] } ?: "", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(64.dp))
                    Text(dev.uem.em.titles.RoleMeta.label(t.id, id), color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Muted(dev.uem.em.titles.RoleMeta.desc(id), 10)
            }
            if (live) {
                val prio = dev.uem.em.titles.RoleMeta.killPriority(w, t.id).entries.sortedByDescending { it.value }
                Muted("Kill share expected: " + prio.joinToString(" > ") { dev.uem.em.titles.RoleMeta.posName(t.id, it.key) }, 10)
            }
        } else if (!live && t.isMoba) Note("Role metas of this patch were not recorded (older save); see its notes.", 10)
    }
}

@Composable
fun TeamTitleTabs(w: World, teams: List<Team>, selected: Int, onSelect: (Int) -> Unit) = Tabs(teams.map { Catalogue.get(it.titleId).short }, selected, onSelect = onSelect)


/** The team's academy (or its parent team): players, league, founding a new one. */
@Composable
private fun AcademyCard(vm: GameVm, w: World, team: Team) {
    if (team.nationalOf.isNotEmpty()) return
    val parent = Academies.parent(w, team)
    val academy = Academies.of(w, team)
    val league = { tm: Team -> w.leagues.getOrNull(tm.leagueId)?.name ?: "development squad (no league)" }
    if (parent != null) {
        Card("Academy of ${parent.name}") {
            Muted("Plays in ${league(team)}. Players move up to ${parent.short} from their page (no fee, same contract). Academy players train with the academy facility (level ${w.orgs[team.orgId].facilities.getOrElse(2) { 3 }}) and develop faster.", 12, listOf(parent.id))
            Row { TextButton(onClick = { vm.go(Screen.Team(parent.id)) }) { Text("Open ${parent.short}", color = Ui.accent, fontSize = 13.sp) } }
        }
    } else if (academy != null) {
        Card("Academy · ${academy.name}") {
            val best = Academies.prospects(w, academy, null).take(3)
            PlayerNames(w, best.map { it.id }, "${league(academy)} · ${academy.roster.size} players · best prospects: ", size = 12.sp) { pid -> w.players[pid].let { " (${Catalogue.get(it.titleId).role(it.mainRole).short}, %.0f, age ${Dates.ageAt(it.birth, w.day)})".format(dev.uem.em.sim.Scale.show(it.ca)) } }
            var closing by remember(academy.id) { mutableStateOf(false) }
            Row {
                TextButton(onClick = { vm.go(Screen.Team(academy.id)) }) { Text("Open academy", color = Ui.accent, fontSize = 13.sp) }
                if (w.isUserTeam(team.id) && Roles.can(w, "expansion")) TextButton(onClick = { Academies.closeBlocked(w, academy)?.let { vm.toast = it } ?: run { closing = true } }) { Text("Close the academy", color = Ui.muted, fontSize = 13.sp) }
            }
            if (closing) AlertDialog(onDismissRequest = { closing = false }, title = { Text("Close ${academy.name}?") },
                text = { Text("Its ${dev.uem.em.core.counted(academy.roster.size, "player")} and staff leave, and you pay half of what is left of their contracts (${formatMoney(Academies.closeCost(w, academy))}). Players you called up stay with ${team.name}. You can found an academy again later.") },
                confirmButton = { Ghost("Close the academy", Ui.loss) { vm.toast = Academies.userClose(w, academy).text; closing = false; vm.edit() } }, dismissButton = { Ghost("Cancel") { closing = false } })
        }
    } else {
        Card("Academy") {
            val cost = Academies.cost(w, team)
            val where = Academies.newLeague(w, team)?.let { "It would play in ${it.name}." } ?: "${Academies.noLeague(w, team)}, so it would train and scrim as a development squad."
            Muted("Found an academy team of young prospects for ${team.name}. $where Each year it signs the best of the region's youth intake.", 12)
            if (Roles.can(w, "expansion")) TextButton(onClick = { val r = Academies.found(w, team); vm.toast = r.text; if (r.ok) vm.edit() }) { Text("Found academy · ${formatMoney(cost)}", color = Ui.accent, fontSize = 13.sp) }
            else Muted("As ${Roles.LABEL[w.role]} you cannot found academies — the owner or sporting director decides.", 11)
        }
    }
}

/** Sponsorship offers (accept, decline, negotiate), current deals, streaming and merchandise. */
@Composable
fun CommercialCard(vm: GameVm, w: World, org: dev.uem.em.model.Org) {
    var note by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Card("Commercial") {
        BrandOffers(vm,w,org)
        val offers = w.sponsorOffers.filter { it.orgId == org.id }
        if (offers.isEmpty()) Muted(if (Roles.delegated(w, "sponsors")) "Your commercial director signs sponsorship offers as they come." else "No sponsorship offers right now. New offers arrive at the start of a month when a slot is free.", 11)
        for (o in offers) {
            Gap(4)
            dev.uem.em.mgmt.ClubProjects.sponsorRival(w,o)?.let { rival ->
                OrgLink(w,rival.id,color=Ui.accent)
                Instructions("Competing sponsor pitch · ${formatMoney(o.rivalPrice)} per month. Above ${formatMoney(o.rivalPrice*1.18)} the rival wins.")
            }
            Text("${o.name} · ${o.industry}", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Muted("${formatMoney(o.perMonth)} per month · ${count(o.seasons, "season")} · ${formatMoney(o.bonus)} per trophy · answer by ${dev.uem.em.core.Dates.short(o.expires)}${if (o.note.isNotEmpty()) " · " + o.note else ""}", 11)
            androidx.compose.foundation.layout.FlowRow {
                Pill("Accept", Ui.win.copy(alpha = 0.35f)) { note = dev.uem.em.mgmt.Commerce.accept(w, o.id); vm.edit() }
                Pill("Ask +10%") { note = dev.uem.em.mgmt.Commerce.negotiate(w, o.id, 0.10, false); vm.edit() }
                Pill("Ask +25%") { note = dev.uem.em.mgmt.Commerce.negotiate(w, o.id, 0.25, false); vm.edit() }
                Pill("Longer deal") { note = dev.uem.em.mgmt.Commerce.negotiate(w, o.id, 0.0, true); vm.edit() }
                Pill("Performance clauses") { note = dev.uem.em.mgmt.Commerce.negotiateBonus(w, o.id); vm.edit() }
                Pill("Decline", Ui.loss.copy(alpha = 0.3f)) { dev.uem.em.mgmt.Commerce.decline(w, o.id); note = "Declined ${o.name}"; vm.edit() }
            }
        }
        note?.let { Text(it, color = Ui.gold, fontSize = 12.sp) }
        val current = org.sponsors.filter { it.untilSeason >= w.season }
        if (current.isNotEmpty()) {
            Gap(6); Text("Current sponsors", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            // (Companies and their trades, "Volta Cloud (Cloud)": no one's in-game name.)
            for (s in current) Text("${s.name}${if (s.industry.isNotEmpty()) " (${s.industry})" else ""}: ${formatMoney(s.perMonth)}/month until ${s.untilSeason}${if (s.bonus > 0) " · ${formatMoney(s.bonus)} per trophy" else ""}", color = Ui.muted, fontSize = 11.sp)
        }
        Gap(8)
        Text("Players' streaming", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Muted("The club takes a share of streaming income and gains fans; heavy streaming tires players, and some players dislike a ban. Expected: ${formatMoney(dev.uem.em.mgmt.Commerce.streaming(w, org))} per month.", 11)
        Tabs(dev.uem.em.mgmt.Commerce.STREAM_LABEL, org.streamPolicy.coerceIn(0, 2)) { org.streamPolicy = it; vm.edit() }
        Text("Merchandise range", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Muted("Bigger ranges sell more (jerseys sell best after trophies and with star players) but cost ${formatMoney(dev.uem.em.mgmt.Commerce.merchCost(org))} per month to run at this level.", 11)
        Tabs(dev.uem.em.mgmt.Commerce.MERCH_LABEL, org.merchLevel.coerceIn(0, 3)) { org.merchLevel = it; vm.edit() }
    }
}
