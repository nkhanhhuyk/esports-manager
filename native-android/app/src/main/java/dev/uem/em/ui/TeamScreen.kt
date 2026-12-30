package dev.uem.em.ui

import dev.uem.em.model.forTeam

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.AmateurAlumni
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Extras
import dev.uem.em.model.CompTier
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import dev.uem.em.model.linesWhere
import dev.uem.em.model.forEachHead
import dev.uem.em.model.anyLine
import dev.uem.em.model.gamesWhere
import kotlin.math.roundToInt

/** "…: plays the Singapore LoL Amateur League (unsigned players)" in the note of a club: true on the day its page was made. */
private val LEAGUE_OF_THE_DAY = Regex(": plays the [^()]* \\(")
private val ISO_DAY = Regex("\\b(20\\d\\d)-(\\d\\d)-(\\d\\d)\\b")

/** What the data says about a club. (Careers from before 23 Dec 2026 kept "5 player(s) listed", those from before 25 Dec the league a club was in when its page was made; an academy's day is stored as "2026-12-03".) */
internal fun noteOf(team: Team): String = team.dataNote.replace("player(s)", "players").replace(LEAGUE_OF_THE_DAY, " (")
    .replace(ISO_DAY) { m -> m.groupValues.drop(1).map { it.toInt() }.let { (y, month, d) -> Dates.format(Dates.day(y, month, d)) } }
/** The tabs of an amateur club without a full team: roster, staff, history, past rosters, transfers, organisation. */
private val LIGHT_TABS = listOf(0, 1, 3, 5, 6, 7, 8)
private val TEAM_TABS = listOf("Roster", "Schedule & Results", "Statistics", "Staff", "Training & scrims", "History", "Past rosters", "Transfer history", "Organisation", "Registration", "Development", "Road to pro", "Notable players")
/** The tab of an amateur club's way up (see [RoadToProCard]). */
internal const val TEAM_ROAD = 11
internal const val TEAM_NOTABLE = 12
internal const val TEAM_HISTORY = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamScreen(vm: GameVm, w: World, id: Int, open: Int = -1) {
    val team = w.teams[id]
    val t = Catalogue.get(team.titleId)
    val org = w.orgs[team.orgId]
    var tab by androidx.compose.runtime.saveable.rememberSaveable(id, open) { androidx.compose.runtime.mutableStateOf(if (open >= 0) open else UiDefaults.tab) }
    var training by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf(SCRIM_PLAN) }
    val staff = team.staffIds.map { w.staff[it] }
    val playerPay = dev.uem.em.mgmt.Economy.wages(w, team)
    val staffPay = staff.sumOf { it.salary }
    // A club of an amateur league: [light] ones have no full team (their players are the game's amateur prospects).
    val scene = remember(id, w.day, vm.version / 20) { dev.uem.em.mgmt.Amateur.leagueOf(w, team) }
    val light = scene != null && !team.active
    val am = report(vm, w, "amclub|$id") { listOfNotNull(AmateurView.page(w, team)) }?.firstOrNull()
    val amateur = scene != null || AmateurAlumni.eligible(w, team)
    val tabs = (if (light) LIGHT_TABS else (0 until TEAM_ROAD).toList()).let { if (scene == null) it else it.take(1) + TEAM_ROAD + it.drop(1) }
        .let { if (!amateur) it else it.toMutableList().apply { add(indexOf(6) + 1, TEAM_NOTABLE) } }
    if (tab !in tabs) tab = tabs.first()
    // The two long tabs are read for the page: their cards are single items of its list, built when they come into view.
    val story = if (tab == 5) rememberStory(vm, w, team) else null
    val rosters = if (tab == 6 || tab == TEAM_NOTABLE) steadyReport(vm, w, "team-rosters:$id") {
        rosterBook(w, team, amateur)
    } else null
    DetailPage(summary = {
        item {
            Passport("Club", Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(if (arena) Ui.shape else androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(if (w.isUserTeam(id)) Ui.heroGoldSoft else Ui.heroSoft).arenaLines(Ui.accent).padding(if (arena) 12.dp else 16.dp), portrait = {
                TeamPic(team, if(arena) 82.dp else 60.dp)
            }) {
                if(arena) TeamLink(w,id,size=23.sp,weight=FontWeight.Black,maxLines=3) else Text(team.name, color = if (w.isUserTeam(id)) Ui.gold else Ui.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                FlowRow {
                    TitleTag(t.id)
                    OrgLink(w, org.id, color = Ui.accent, size = 12.sp)
                    Text(" · ${GameData.regionName(team.region)}", color = Ui.muted, fontSize = 12.sp)
                }
                LevelTag(standing(w, team).let { if (it.isEmpty()) "" else if (team.parentId >= 0) "$it academy team" else "$it team" })
                val kind = listOfNotNull(
                    team.leagueId.takeIf { it >= 0 }?.let { w.leagues[it].name } ?: if (scene != null || team.nationalOf.isNotEmpty()) null else when (whereabouts(w, team)) { "amateur" -> "amateur circuit club"; "university" -> "university team"; else -> if (team.active) "no league" else "no league place now" },
                    if (dev.uem.em.mgmt.Farewells.isSide(team)) "a team for one evening" else if (team.nationalOf.startsWith("*")) "a league's or region's selection" else if (team.nationalOf.isNotEmpty()) "national team of ${GameData.countryInText(team.nationalOf)}" else null,
                    if (team.foundedDay >= 0 && team.parentId < 0) "started in ${dev.uem.em.core.Dates.year(team.foundedDay)}" else if (team.real) "real team" else null,
                ).joinToString(" · ")
                if (kind.isNotEmpty()) Muted(kind, 12)
                if (scene != null) Text(dev.uem.em.mgmt.Amateur.name(w, scene) + if (am != null && am.divisions > 1) " · Division ${am.division + 1}" else "", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { vm.go(Screen.Amateur(team.titleId, scene.country)) }.padding(vertical = 2.dp))
                CupLine(vm, w, team)
                if (team.dataNote.isNotBlank()) LinkedText(noteOf(team), color = if (team.dataNote.startsWith("Fictional") || team.dataNote.startsWith("Special") || team.dataNote.contains("historical") || team.dataNote.startsWith("Academy") || team.dataNote.startsWith("Real academy")) Ui.gold else Ui.muted, size = 11.sp)
                if (team.active && team.kind.isEmpty() && team.nationalOf.isEmpty()) Muted("Organisation strategy: ${dev.uem.em.mgmt.Ambitions.STRATEGY_LABEL[dev.uem.em.mgmt.Ambitions.strategy(w, team)]}", 11)
                if (dev.uem.em.mgmt.Ambitions.rebuilding(w, team)) Text("Rebuilding the roster: ${team.rebuildNote}", color = Ui.loss, fontSize = 11.sp)
                dev.uem.em.mgmt.Academies.parent(w, team)?.let { par -> Row(verticalAlignment = Alignment.CenterVertically) { Muted("Academy of ", 12); TeamChip(w, par.id, vm, 16.dp) } }
                dev.uem.em.mgmt.Academies.of(w, team)?.let { ac -> Row(verticalAlignment = Alignment.CenterVertically) { Muted("Academy: ", 12); TeamChip(w, ac.id, vm, 16.dp) } }
            }
            var editing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            FlowRow(Modifier.padding(horizontal = 12.dp)) {
                FollowButton(vm, w, team)
                RunClubPill(vm, w, team, am)
                Pill("Edit") { editing = true }
                if (team.nationalOf.isEmpty() && Pics.team(team) == null) Pill("Crest") { vm.go(Screen.Crest(org.id)) }
                if (w.isUserTeam(id)) Pill("Squad & tactics") { vm.visit(Screen.Squad) }
                if (id == w.nationalTeam) Pill("Your national team", Ui.accentSoft, Ui.accent) { vm.go(Screen.National) }
                if (team.active && team.nationalOf.isEmpty()) Pill("Road to the next events") { vm.go(Screen.Road(id)) }
                team.leagueId.takeIf { it >= 0 }?.let { lid -> w.comps.lastOrNull { it.leagueId == lid && it.season == w.season && it.status > 0 }?.let { c -> Pill("League table") { vm.go(Screen.Comp(c.id)) } } }
            }
            if (editing) EditTeamDialog(vm, w, team) { editing = false }
        }
        // Between events a national team has no squad: nothing to rate, nobody to pay (its page shows today's best squad instead).
        val national = team.nationalOf.isNotEmpty(); val empty = national && team.roster.isEmpty()
        if (dev.uem.em.mgmt.Exits.leaving(w, id)) item { LeavingCard(vm, w, team) }
        if(arena && !light && !empty) item { StartingFive(w,team) }
        item {
            val won = dev.uem.em.mgmt.Spoilers.trophies(w, team)
            if (light) { if (am != null) AmateurTiles(w, am) }
            else if (empty) Tiles(listOf(
                Tile("Squad", "—", if (team.nationalOf.startsWith("*")) "named before an event" else "named ${dev.uem.em.mgmt.Nations.SELECT_DAYS} days before an event"),
                Tile("Elo", "${team.elo.toInt()}", "from its matches"),
                Tile("Trophies", "${won.size}", won.lastOrNull()?.let { "last: ${dev.uem.em.mgmt.Legacy.yearOf(it.name, it.season)}" }),
            ))
            else Tiles(listOfNotNull(
                Tile("Strength", dev.uem.em.sim.Scale.text(Lineups.strength(w, team), 1), color = OvrStyle.color(Lineups.strength(w, team))),
                Tile("Elo", "${team.elo.toInt()}", if (!team.active || dev.uem.em.mgmt.Farewells.isSide(team)) "not ranked" else "rank ${w.teams.filter { it.titleId == team.titleId && it.active }.sortedByDescending { it.elo }.indexOf(team) + 1} in ${t.short}"),
                Tile("Chemistry", "%.0f".format(dev.uem.em.mgmt.Chemistry.lineup(w, team, team.lineup)), "cohesion %.0f".format(team.chemistry), color = Rate.color(dev.uem.em.mgmt.Chemistry.lineup(w, team, team.lineup))),
                dev.uem.em.mgmt.Morale.team(w, team).let { m -> Tile("Team morale", "%.0f".format(m), dev.uem.em.mgmt.Morale.label(m), color = Rate.color(m)) },
                Tile("Meta adaptation", "%.0f".format(team.metaAdapt), color = Rate.color(team.metaAdapt)),
                if (national) null else Tile("Payroll", formatMoney(playerPay), dev.uem.em.mgmt.SalaryCap.current(w, team)?.takeIf { it.cap != dev.uem.em.mgmt.SalaryCap.NONE }?.let { r -> "${if (r.cap == dev.uem.em.mgmt.SalaryCap.HARD) "hard" else "soft"} cap ${formatMoney(r.capAmount)}" } ?: if (playerPay <= 0 && team.roster.isNotEmpty()) "no contracts" else dev.uem.em.core.counted(team.roster.size, "player"),
                    color = dev.uem.em.mgmt.SalaryCap.current(w, team)?.takeIf { it.cap != dev.uem.em.mgmt.SalaryCap.NONE && dev.uem.em.mgmt.SalaryCap.payroll(w, team) > it.taxLine }?.let { Ui.loss } ?: Ui.text),
                if (national) null else Tile("Staff cost", formatMoney(staffPay), "${staff.size} staff"),
                Tile("Style", team.style.ifBlank { "balanced" }, "aggression ${team.aggression.roundToInt()}"),
                Tile("Coaching", "%.0f".format(Economy.coachQuality(w, team)), "training ${team.focus}"),
                Tile("Trophies", "${won.size}", won.lastOrNull()?.let { "last: ${dev.uem.em.mgmt.Legacy.yearOf(it.name, it.season)}" }),
            ))
        }
    }) {
        item { Tabs(tabs.map { TEAM_TABS[it] }, tabs.indexOf(tab)) { tab = tabs[it] } }
        if (story != null) {
            if (am != null) item(key = "h-amateur") { AmateurSeasons(am) }
            item(key = "h-pioneers") { PioneerCard(vm, w, team) }
            teamHistory(vm, w, team, story)
            item { Gap(16) }
        } else if (tab == 6 || tab == TEAM_NOTABLE) {
            if (rosters == null) item { EmptyNote(if (vm.sim != null) "Rosters refresh when simulation pauses." else "Reading rosters…") }
            else if (tab == TEAM_NOTABLE) notablePlayers(vm, w, rosters.amateur?.alumni.orEmpty())
            else pastRosters(vm, w, team, t, rosters)
            item { Gap(16) }
        } else if (tab == 4) {
            item(key = "s-parts") { Tabs(SCRIM_PARTS, training) { training = it } }
            teamScrims(vm, w, team, training)
            item { Gap(16) }
        } else if (tab == TEAM_ROAD) {
            item(key = "road") { if (am != null) RoadToProCard(vm, w, am.scene, am.club) }
            item { Gap(16) }
        } else item {
            if (light && tab in listOf(0, 3)) {
                if (am == null) Card { Note("The club refreshes when the simulation pauses.") }
                else if (tab == 0) { AmateurRoster(vm, w, team.titleId, am); AmateurTable(vm, w, team.titleId, am) }
                else Card("Staff") {
                    if (am.coach.isEmpty()) Note("No head coach yet.") else KV("Head coach") { CoachLink(vm, w, am) }
                    Note("An amateur club has no other staff.", 11)
                }
            } else when (tab) {
                0 -> { if (team.nationalOf.isNotEmpty() && !dev.uem.em.mgmt.Farewells.isSide(team)) NationalSquads(vm, w, team); if (team.nationalOf.isEmpty() || team.roster.isNotEmpty()) { TeamRoster(vm, w, team, t); TeamChemistryCard(vm, w, team) } }
                1 -> {
                    val plays = am != null && am.plays
                    if (am != null && plays) { AmateurTable(vm, w, team.titleId, am); ClubMatches(vm, w, team, am) }
                    TeamSchedule(vm, w, team, plays || light)
                    // (Its years in the amateur league, for a club that has moved up.)
                    if (am != null && !plays) ClubMatches(vm, w, team, am)
                }
                2 -> TeamStats(vm, w, team, t)
                3 -> TeamStaff(vm, w, team)
                7 -> TeamTransfers(vm, w, team)
                8 -> TeamOrg(vm, w, team)
                9 -> TeamRegistration(vm, w, team, t)
                else -> TeamDevelopment(vm, w, team)
            }
            Gap(16)
        }
    }
}

@Composable
private fun TeamRoster(vm: GameVm, w: World, team: Team, t: TitleDef) {
    val roster = team.roster.map { w.players[it] }
    fun slot(p: Player) = team.lineup.indexOf(p.id)
    val ip = inputOf(t)
    Card("Roster (${roster.size}) — ${dev.uem.em.core.counted(roster.count { slot(it) >= 0 }, "starter")}", right = { Note("tap a column to sort", 10) }) {
        SortTable(roster, listOf(
            SCol("Pos", 46.dp, false, { p -> slot(p).let { if (it < 0) 99.0 else it.toDouble() } }) { p -> val s = slot(p); if (s >= 0) Text(t.lineupRoles[s].short, color = Ui.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp) else Muted("sub", 11) },
            SCol("Player", 140.dp, false) { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    natFlags(p).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); HGap(3) }
                    PlayerChip(p, vm, 20.dp)
                }
            },
            SCol("Role", 44.dp, false) { p -> Instructions(t.role(p.roles[0]).short, 12) },
            SCol("Age", 36.dp, key = { p -> Dates.ageAt(p.birth, w.day).toDouble() }) { p -> Num("${Dates.ageAt(p.birth, w.day)}") },
            SCol("E (pos)", 52.dp, key = { p -> Ratings.effectiveness(p, t, if (slot(p) >= 0) t.lineupRoles[slot(p)] else t.role(p.roles[0])) }) { p ->
                Ovr(Ratings.effectiveness(p, t, if (slot(p) >= 0) t.lineupRoles[slot(p)] else t.role(p.roles[0])), 1)
            },
            SCol("CA", 40.dp, key = { it.ca }) { p -> Ovr(p.ca) },
            SCol("PA", 56.dp, key = { it.pa }) { p -> Num(if (w.userOrg >= 0) Extras.potentialText(w, p) else dev.uem.em.sim.Scale.text(p.pa), Ui.muted) },
            SCol("Input", 42.dp, key = { it.input[ip] }) { p -> Ovr(p.input[ip], bold = false) },
            SCol("Form", 42.dp, key = { it.form }) { p -> Num(dev.uem.em.core.plusMinus(p.form), if (p.form >= 0) Ui.win else Ui.loss) },
            SCol("Morale", 50.dp, key = { it.morale }) { p -> Rating(p.morale, bold = false) },
            SCol("Fatigue", 54.dp, key = { it.fatigue }) { p -> Num("%.0f".format(p.fatigue) + if (p.injuryUntil > w.day) " ✚" else "", if (p.fatigue > 60 || p.injuryUntil > w.day) Ui.loss else Ui.text) },
            SCol("Salary", 66.dp, key = { it.salary }) { p -> Num(formatMoney(p.salary)) },
            SCol("Until", 52.dp, key = { it.contractEnd.toDouble() }) { p -> Num("${p.contractEnd}${if (p.loanFrom >= 0) " L" else ""}") },
            SCol("Value", 66.dp, key = { Economy.marketValue(w, it) }) { p -> Num(formatMoney(Economy.marketValue(w, p)), Ui.muted) },
        ), initialSort = 0, initialDesc = false, onRow = { vm.go(Screen.Player(it.id)) }, highlight = { it.id in team.lineup })
        Gap(4)
        Note("✚ injured · L on loan · E = effectiveness in the position the player fills (or their main role).", 10)
    }
    val avgAge = roster.map { Dates.ageAt(it.birth, w.day) }.average()
    Card("Squad profile") {
        KV("Average age", if (roster.isEmpty()) "—" else "%.1f".format(avgAge))
        KV("Nationalities", roster.map { it.nat }.distinct().joinToString(" ") { flag(it).ifEmpty { it } })
        KV("Starting five average CA", team.lineup.filter { it >= 0 }.map { w.players[it].ca }.average().takeIf { !it.isNaN() }?.let { dev.uem.em.sim.Scale.text(it, 1) } ?: "—")
        KV("Bench", dev.uem.em.core.counted(roster.count { it.id !in team.lineup }, "player"))
        roster.filter { it.callUpFrom >= 0 }.takeIf { it.isNotEmpty() }?.let { up -> KV("Called up from the academy") { PlayerNames(w, up.map { it.id }, color = Ui.text, size = 13.sp, beside = true) { pid -> w.players.getOrNull(w.players[pid].callUpFor)?.let { " (for ${it.handle})" } ?: "" } } }
        KV("Injured", "${roster.count { it.injuryUntil > w.day }}")
        if (team.nationalOf.isEmpty()) {
            KV("Contracts ending this season", "${roster.count { it.contractEnd <= w.season }}")
            KV("Scrims per week", "${team.scrims}")
            KV("Training", "${team.focus} · intensity ${team.intensity}")
        }
    }
    LineupSynergy(vm, w, team)
}

/**
 * Lineup synergy (see sim.Composites.score): who stands out at each of the game's composite skills, the holes, and what
 * the cover is worth in matches.
 */
@Composable
private fun LineupSynergy(vm: GameVm, w: World, team: Team) {
    val t = Catalogue.get(team.titleId)
    val lineup = team.lineup.takeIf { it.size == t.lineupRoles.size && it.all { id -> id >= 0 } } ?: return
    val syn = remember(team.id, lineup.toList(), w.day) { dev.uem.em.sim.Composites.ofLineup(w, t, lineup) } ?: return
    val (_, factor, cover) = syn
    val pct = (factor - 1) * 100
    Card("Lineup synergy") {
        KV("In matches", dev.uem.em.sim.LineupFit.percent(pct), color = if (pct >= 0.05) Ui.win else if (pct <= -0.05) Ui.loss else Ui.text)
        // The league's lineups compared, off the main thread.
        val league = w.leagues.getOrNull(team.leagueId)?.takeIf { team.active && team.id in it.teamIds }
        val rank = if (league == null) null else report(vm, w, "synergy-rank-${team.id}") {
            val all = league.teamIds.mapNotNull { id -> dev.uem.em.sim.Composites.ofLineup(w, t, w.teams[id].lineup)?.let { id to it.first } }.sortedByDescending { it.second }
            all.indexOfFirst { it.first == team.id } + 1 to all.size
        }
        if (league != null && rank != null && rank.first > 0 && rank.second > 1) KV("In the league", "${dev.uem.em.core.ordinal(rank.first)} of ${rank.second}")
        Gap(4)
        for (c in cover) {
            val pid = lineup.getOrNull(c.leader) ?: -1
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(c.skill, color = Ui.text, fontSize = 13.sp, modifier = Modifier.width(132.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f)) {
                    if (c.stand < -dev.uem.em.sim.Composites.HOLE || pid < 0) Text("Nobody stands out", color = Ui.loss, fontSize = 13.sp)
                    else PlayerLink(w, pid, size = 13.sp)
                }
                Num(dev.uem.em.core.plusMinus(c.stand), if (c.stand >= 0.05) Ui.win else if (c.stand <= -0.05) Ui.loss else Ui.muted)
            }
        }
        Gap(4)
        if (w.isUserTeam(team.id) && dev.uem.em.mgmt.Roles.can(w, "transfers")) CardLink("Players who would lift it") { MarketMode.open(team.titleId, true); vm.go(Screen.Market) }
        Note("Every skill wants someone in the lineup who stands out at it: better at it than at the rest of their game and than the lineup's level, measured against players of the same position. The number compares the best of them with what the game's league lineups usually have. Specialists who cover each other lift the whole team (up to +3%), a skill nobody stands out at holds it back (down to -3%); stars with the same strengths gain nothing.")
    }
}

/** A team's series by season. An [amateur] club's league matches have their own list ([ClubMatches]): here are its cups and circuits, if it played any. */
@Composable
private fun TeamSchedule(vm: GameVm, w: World, team: Team, amateur: Boolean = false) {
    var picked by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.season) }
    val seasons = remember(vm.version, team.id) { w.comps.filter { team.id in it.teamIds }.map { it.season }.distinct().sortedDescending() }.ifEmpty { if (amateur) return; listOf(w.season) }
    // (Until the new season's first event has its teams, in January, the last season is shown.)
    val season = if (picked in seasons) picked else seasons.first()
    val all = remember(vm.version, team.id, season) { w.fixtures.filter { (it.a == team.id || it.b == team.id) && w.comps[it.compId].season == season }.sortedBy { it.day } }
    // One competition at a time when the season is long.
    val comps = listOf(-1) + all.map { it.compId }.distinct()
    var ci by androidx.compose.runtime.saveable.rememberSaveable(team.id, season) { androidx.compose.runtime.mutableStateOf(0) }
    val fx = all.filter { ci == 0 || it.compId == comps[ci.coerceIn(0, comps.size - 1)] }
    Card(if (amateur) "Other events" else "Fixtures", right = { Select("", seasons.map { "$it" }, seasons.indexOf(season)) { picked = seasons[it] } }) {
        if (comps.size > 2) Select("Competition", comps.map { if (it < 0) "All competitions" else w.comps[it].short }, ci.coerceIn(0, comps.size - 1)) { ci = it }
        SeriesList(vm, w, team.id, fx)
    }
}

/** The series [all] of the team [me], one a line: the day, the opponent and the result; a line opens the match. A round reached by a covered result waits. */
@Composable
internal fun SeriesList(vm: GameVm, w: World, me: Int, all: List<dev.uem.em.model.Fixture>) {
    val fx = dev.uem.em.mgmt.Spoilers.open(w, all)
    val done = fx.filter { it.done && !dev.uem.em.mgmt.Spoilers.hidden(w, it.id) }
    val covered = fx.count { dev.uem.em.mgmt.Spoilers.hidden(w, it.id) }
    val sw = done.count { it.winner == me }
    val gw = done.sumOf { if (it.a == me) it.scoreA else it.scoreB }
    val gl = done.sumOf { if (it.a == me) it.scoreB else it.scoreA }
    Muted("Series ${sw}-${done.size - sw} · games $gw-$gl · ${fx.size - done.size - covered} to play" + (if (covered > 0) " · $covered covered" else ""), 12)
    Gap(4)
    if (fx.isEmpty()) Note("No fixtures this season.")
    for (f in fx) {
        val opp = if (f.a == me) f.b else f.a
        val won = f.winner == me
        Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Match(f.id)) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(62.dp)) { Text(Dates.short(f.day), color = Ui.text, fontSize = 12.sp); Muted(w.comps[f.compId].short, 9) }
            Column(Modifier.weight(1f)) { if (opp >= 0) TeamChip(w, opp, vm, 18.dp) else Muted("TBD") }
            if (dev.uem.em.mgmt.Spoilers.hidden(w, f.id)) CoveredMark()
            else if (f.done) {
                Text(if (won) "W" else "L", color = if (won) Ui.win else Ui.loss, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                Text(if (f.a == me) "${f.scoreA}-${f.scoreB}" else "${f.scoreB}-${f.scoreA}", color = Ui.text, fontSize = 13.sp)
            } else Muted("Bo${f.bestOf}", 12)
        }
    }
}

/** A team's events of a season in order, with the series it won and played in each. */
internal fun seriesByEvent(w: World, team: Int, season: Int): List<Triple<dev.uem.em.model.Competition, Int, Int>> {
    val own = HashMap<Int, IntArray>()
    for (f in w.fixtures) if (f.done && (f.a == team || f.b == team) && !dev.uem.em.mgmt.Spoilers.hidden(w, f.id)) own.getOrPut(f.compId) { IntArray(2) }.let { it[1]++; if (f.winner == team) it[0]++ }
    return w.comps.filter { it.season == season && team in it.teamIds }.sortedBy { it.startDay }.map { c -> own[c.id].let { Triple(c, it?.get(0) ?: 0, it?.get(1) ?: 0) } }
}

@Composable
private fun TeamStats(vm: GameVm, w: World, team: Team, t: TitleDef) {
    var season by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.season) }
    // Read once a refresh, not at every redraw: both go through all players' statistics.
    val lines = remember(vm.version, team.id, season) { w.players.flatMap { p -> p.stats.linesWhere { s, _, te -> te == team.id && s == season }.map { p to it } } }
    val seasons = remember(vm.step(20), team.id, w.season) { HashSet<Int>().also { set -> set.add(w.season); for (p in w.players) p.stats.forEachHead { s, _, te, _ -> if (te == team.id) set.add(s) } }.sortedDescending() }
    val k = t.statIndex["k"] ?: 0
    val d = t.statIndex["d"] ?: 1
    val a = t.statIndex["a"] ?: 2
    Card("$season season statistics", right = { Select("", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it] } }) {
        if (lines.isEmpty()) Note("No games this season.")
        else SortTable(lines, listOf<SCol<Pair<Player, dev.uem.em.model.SeasonLine>>>(
            SCol("Player", 120.dp, false) { (p, _) -> PlayerChip(p, vm, 18.dp) },
            SCol("GP", 34.dp, key = { it.second.gp.toDouble() }) { Num("${it.second.gp}") },
            SCol("Win%", 44.dp, key = { it.second.w.toDouble() / maxOf(1, it.second.gp) }) { Num("${dev.uem.em.core.percent(it.second.w, it.second.gp)}%") },
            SCol("Rating", 50.dp, key = { it.second.ratingSum / maxOf(1, it.second.gp) }) { Num("%.2f".format(it.second.ratingSum / maxOf(1, it.second.gp)), bold = true) },
            SCol("KDA", 44.dp, key = { (it.second.s[k] + it.second.s[a]) / maxOf(1.0, it.second.s[d]) }) { Num("%.2f".format((it.second.s[k] + it.second.s[a]) / maxOf(1.0, it.second.s[d]))) },
        ) + t.stats.mapIndexed { i, st -> SCol<Pair<Player, dev.uem.em.model.SeasonLine>>(st.label + "/g", 56.dp, key = { it.second.s.getOrElse(i) { 0.0 } / maxOf(1, it.second.gp) }) { Num("%.1f".format(it.second.s.getOrElse(i) { 0.0 } / maxOf(1, it.second.gp))) } } +
            SCol("MVP", 38.dp, key = { it.second.mvps.toDouble() }) { Num("${it.second.mvps}") },
            initialSort = 3, onRow = { vm.go(Screen.Player(it.first.id)) })
    }
    TeamEarlyCard(vm, w, team, t, season)
    PartnershipCard(vm, w, team, season)
    // Series won and played in each event: one pass over the series instead of every stage of every event.
    val comps = remember(vm.version, team.id, season) { seriesByEvent(w, team.id, season) }
    if (comps.isNotEmpty()) Card("By competition") {
        for ((c, sw, played) in comps) {
            val place = if (c.done && !dev.uem.em.mgmt.Spoilers.settled(w, c)) "?" else c.placements.indexOf(team.id).takeIf { it >= 0 }?.let { "#${it + 1}" } ?: if (c.done) "—" else c.stages.getOrNull(c.current)?.name ?: "upcoming"
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(c.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(c.name, color = if (c.tier == CompTier.WORLDS) Ui.gold else Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Muted("$sw-${played - sw}  ", 12)
                Text(place, color = if (place == "#1") Ui.gold else Ui.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun TeamStaff(vm: GameVm, w: World, team: Team) {
    if (team.nationalOf.isNotEmpty()) { NationalCoaches(vm, w, team); return }
    Card("Staff") { StaffList(vm, w, team, manage = false) }
    Card("What the staff add") { StaffEffects(w, team) }
}

/** A national team's coaches: they are named with every squad and work for their clubs the rest of the year. */
@Composable
private fun NationalCoaches(vm: GameVm, w: World, team: Team) {
    val pick = remember(w, team.id, w.squads.size, w.squadArchive.size) {
        dev.uem.em.model.SquadArchive.years(w, team.id).maxOrNull()?.let { y -> dev.uem.em.model.SquadArchive.of(w, team.id, y).filter { it.coaches.isNotEmpty() }.maxByOrNull { it.day } }
    }
    Card("Coaches") {
        if (pick == null) { Muted("The coaches are named with the squad, ${dev.uem.em.mgmt.Nations.SELECT_DAYS} days before an event.", 12); return@Card }
        LinkedText("Named on ${Dates.format(pick.day)} for ${w.comps.getOrNull(pick.compId)?.name ?: "an event"}", Ui.muted, 12.sp)
        for ((k, sid) in pick.coaches.withIndex()) w.staff.getOrNull(sid)?.let { s ->
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { StaffChip(s, vm); Muted("${dev.uem.em.mgmt.Staffing.label(s)} · ${pick.coachNotes.getOrElse(k) { "" }}", 11) }
        }
        Note("Coaches are named with every squad, ${dev.uem.em.mgmt.Nations.SELECT_DAYS} days before an event. The rest of the year they work for their clubs.", 11)
    }
}

/** What a club's History tab shows, read once for the page, not once for every card that comes back into view. */
private class ClubStory(
    val rivals: List<Pair<Int, Double>>,
    /** Series won and lost against each opponent. */
    val record: Map<Int, IntArray>,
    /** The same by season, for the seasons without a league (a university's, an academy's without a place). */
    val seasons: Map<Int, IntArray>,
    /** The season's events the club finished among the first four, the biggest first. */
    val best: Map<Int, List<dev.uem.em.model.Competition>>,
    /** The real club's titles and lost finals before the save, and the real players by handle. */
    val past: List<Pair<dev.uem.em.mgmt.HistoryBook.Event, Boolean>>, val byHandle: Map<String, Player>,
    /** Who played those finals and is not in the club now, with titles and finals; who played for it in the save. */
    val before: List<Triple<String, Int, Int>>, val alumni: List<Player>,
    /** Where the game's unsigned players play. */
    val homes: Map<Int, dev.uem.em.mgmt.Amateur.Home>,
)

/** Where somebody who left is now, in a word, and the club it names. */
private fun nowAt(w: World, p: Player, homes: Map<Int, dev.uem.em.mgmt.Amateur.Home>): Pair<String, Int> =
    w.teams.getOrNull(p.teamId)?.let { it.short to it.id } ?: if (p.retired) "retired" to -1 else homes[p.id]?.let { it.name to it.team } ?: ("free agent" to -1)

@Composable
private fun rememberStory(vm: GameVm, w: World, team: Team): ClubStory {
    // The real club's record before the save: titles and lost finals with the rosters that played them.
    val org = w.orgs[team.orgId]
    // (A generated club has none; a second team, an academy or a side in a lower league, only what it won under its own name.)
    val past = remember(team.id) {
        fun tier(t: Team) = w.leagues.getOrNull(t.leagueId)?.tier ?: 9
        val second = team.parentId >= 0 || org.teams.map { w.teams[it] }.any { it.id != team.id && it.active && it.titleId == team.titleId && it.parentId < 0 && it.kind.isEmpty() && it.nationalOf.isEmpty() && tier(it) < tier(team) }
        if (w.fictional || !team.real || team.nationalOf.isNotEmpty()) emptyList()
        else dev.uem.em.mgmt.HistoryBook.forTeam(team.titleId, if (second) listOf(team.name) else listOf(team.name, team.short, org.name), exact = second)
    }
    val byHandle = remember(team.titleId) { dev.uem.em.mgmt.HistoryBook.people(w, team.titleId) }
    // Former players from that real history (who played its finals), with their finals there.
    val before = remember(team.id) {
        val current = team.roster.map { dev.uem.em.mgmt.HistoryBook.norm(w.players[it].handle) }.toSet()
        past.flatMap { (e, won) -> (if (won) e.winners else e.runners).map { it to won } }.groupBy { dev.uem.em.mgmt.HistoryBook.norm(it.first) }
            .filter { it.key !in current }.map { (k, v) -> Triple(v.first().first, v.count { it.second }, v.size) }.sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenByDescending { it.third }).take(30)
    }
    return remember(vm.version, team.id) {
        // One pass over the series and one over the events, not one for each rival and each season.
        val record = HashMap<Int, IntArray>()
        val seasons = HashMap<Int, IntArray>()
        for (f in w.fixtures) if (f.done && (f.a == team.id || f.b == team.id) && !dev.uem.em.mgmt.Spoilers.hidden(w, f.id)) {
            val side = if (f.winner == team.id) 0 else 1
            record.getOrPut(if (f.a == team.id) f.b else f.a) { IntArray(2) }[side]++
            w.comps.getOrNull(f.compId)?.let { seasons.getOrPut(it.season) { IntArray(2) }[side]++ }
        }
        val best = w.comps.filter { it.done && it.placements.indexOf(team.id) in 0..3 && dev.uem.em.mgmt.Spoilers.settled(w, it) }.groupBy { it.season }.mapValues { (_, l) -> l.sortedByDescending { it.tier.ordinal } }
        // (Players of an amateur club have no contract with it: they are on its roster only.)
        val homes = dev.uem.em.mgmt.Amateur.homes(w, team.titleId)
        val alumni = w.players.filter { p -> p.teamId != team.id && homes[p.id]?.team != team.id && p.stats.anyLine { _, _, te -> te == team.id } }.sortedByDescending { p -> p.stats.gamesWhere { _, _, te -> te == team.id } }.take(12)
        ClubStory(dev.uem.em.mgmt.Deals.rivalsOf(w, team.id), record, seasons, best, past, byHandle, before, alumni, homes)
    }
}

/** A club's history: every card, and every row of the long ones, is a single item of the page's list ([longCard]). */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.teamHistory(vm: GameVm, w: World, team: Team, b: ClubStory) {
    item(key = "h-skins") { ChampionshipCard(vm, w, team = team.id) }
    item(key = "h-reputation") { ReputationCard(vm, w, team = team.id) }
    if (b.rivals.isNotEmpty()) item(key = "h-rivals") {
        Card("Rivalries") {
            for ((rid, v) in b.rivals) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Column(Modifier.weight(1f)) { TeamChip(w, rid, vm, 18.dp) }
                val (won, lost) = b.record[rid] ?: IntArray(2)
                Muted("$won-$lost h2h · ", 11)
                Bar(v, modifier = Modifier.width(50.dp), color = Ui.loss)
                Muted(" ${v.toInt()}", 11)
            }
        }
    }
    val rows = team.history.reversed()
    if (team.active || rows.isNotEmpty()) item(key = "h-seasons") {
        Card("Season records") {
            if (rows.isEmpty()) Note("First season in progress.")
            else Table(listOf(Col("Season", 52.dp, false), Col("League", 110.dp, false), Col("W-L", 50.dp), Col("Rank", 40.dp), Col("Elo", 46.dp), Col("Best results", 220.dp, false)), rows.size) { r, c ->
                val h = rows[r]
                when (c) {
                    0 -> Num("${h.season}")
                    1 -> LinkedText(w.leagues.getOrNull(h.leagueId)?.short ?: "—", Ui.text, 12.sp, maxLines = 1)
                    // (Without a league nothing was counted at the season's end: every series of the year.)
                    2 -> Num(if (h.leagueId >= 0 || h.compId >= 0) "${h.w}-${h.l}" else b.seasons[h.season]?.let { "${it[0]}-${it[1]}" } ?: "—")
                    3 -> Num(if (h.position > 0) "#${h.position}" else "—", bold = true)
                    4 -> Num("${h.elo.toInt()}", Ui.muted)
                    else -> {
                        val best = b.best[h.season].orEmpty()
                        if (best.isEmpty()) Muted("—", 11)
                        else FlowRow { best.forEachIndexed { i, c -> CompLink(w, c.id, c.short, Ui.muted, 11.sp); Text(": #${c.placements.indexOf(team.id) + 1}${if (i < best.size - 1) ", " else ""}", color = Ui.muted, fontSize = 11.sp) } }
                    }
                }
            }
        }
    }
    val cups = dev.uem.em.mgmt.Spoilers.trophies(w, team).reversed()
    if (team.active || cups.isNotEmpty()) longCard("h-trophies", "Trophies", cups.size, { it }, head = if (cups.isEmpty()) ({ Note("No trophies yet.") }) else null) { i ->
        val tr = cups[i]
        val to = trophyScreen(w, tr)
        Row(Modifier.fillMaxWidth().clickable(enabled = to != null) { to?.let { vm.go(it) } }.padding(vertical = 3.dp)) {
            Text("🏆 ", fontSize = 13.sp); Text("${dev.uem.em.mgmt.Legacy.yearOf(tr.name, tr.season)}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(40.dp)); Text(tr.name, color = Ui.gold, fontSize = 13.sp)
        }
    }
    item(key = "h-kin") { KinCard(vm, w, team) }
    if (b.past.isNotEmpty()) longCard("h-past", "Titles and finals before the save", b.past.size, { it }, head = {
        Muted("${count(b.past.count { it.second }, "title")} · ${count(b.past.count { !it.second }, "lost final")} (real history: Leaguepedia for League of Legends, compiled for CS, Dota 2 and VALORANT)", 11)
    }) { i ->
        val (e, won) = b.past[i]
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (won) "🏆 " else "🥈 ", fontSize = 13.sp)
                Text("${dev.uem.em.mgmt.HistoryBook.playedIn(e)}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(40.dp))
                LinkedText(e.name, if (won) Ui.gold else Ui.text, 13.sp, modifier = Modifier.weight(1f))
            }
            val roster = if (won) e.winners else e.runners
            if (roster.isNotEmpty()) FlowRow(Modifier.padding(start = 56.dp)) {
                for (h in roster) b.byHandle[dev.uem.em.mgmt.HistoryBook.norm(h)]?.let { p -> Box(Modifier.padding(end = 6.dp)) { PlayerChip(p, vm, 14.dp) } } ?: Muted("$h  ", 11)
            }
            if (won && e.finalsMvp.isNotBlank()) Muted("Finals MVP ${e.finalsMvp}", 10)
        }
    }
    if (b.before.isNotEmpty()) longCard("h-before", "Former players (before the save)", b.before.size, { it }) { i ->
        val (h, titles, finals) = b.before[i]
        val now = b.byHandle[dev.uem.em.mgmt.HistoryBook.norm(h)]
        val at = now?.let { nowAt(w, it, b.homes) }
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { now?.let { PlayerChip(it, vm, 18.dp) } ?: Text(h, color = Ui.text, fontSize = 13.sp) }
            Muted("${count(titles, "title")} · ${count(finals, "final")}" + (at?.let { " · now ${it.first}" } ?: " · not in the game"), 11, listOfNotNull(at?.second?.takeIf { it >= 0 }))
        }
    }
    if (b.alumni.isNotEmpty()) longCard("h-alumni", "Former players (in the save)", b.alumni.size, { it }) { i ->
        val p = b.alumni[i]; val at = nowAt(w, p, b.homes)
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PlayerChip(p, vm, 18.dp) }
            Muted("${count(p.stats.gamesWhere { _, _, te -> te == team.id }, "game")} · now ${at.first}", 11, listOf(at.second))
        }
    }
}

/** What the club was called before, or became: teams of their own in this game (SK Telecom T1 and T1), each with its own titles and rosters. */
@Composable
private fun KinCard(vm: GameVm, w: World, team: Team) {
    val lines = remember(team.id, team.name) {
        if (w.fictional || !team.real || team.nationalOf.isNotEmpty() || team.parentId >= 0) emptyList() else {
            val kin = dev.uem.em.mgmt.PastRosters.earlier(team.titleId, team.name).map { "Before" to it } + listOfNotNull(dev.uem.em.mgmt.PastRosters.later(team.titleId, team.name)?.let { "Became" to it })
            val ids = if (kin.isEmpty()) emptyMap() else dev.uem.em.gen.PastTeams.byRecord(w, team.titleId, dev.uem.em.mgmt.Careers::norm)
            kin.mapNotNull { (label, k) -> ids[dev.uem.em.mgmt.Careers.norm(k.name)]?.takeIf { it != team.id }?.let { Triple(label, it, if (k.from == k.to) "${k.from}" else "${k.from}–${k.to}") } }
        }
    }
    if (lines.isEmpty()) return
    Card("Earlier and later names") {
        for ((label, tid, years) in lines) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(56.dp))
            Column(Modifier.weight(1f)) { TeamChip(w, tid, vm, 18.dp) }
            Muted(years, 11)
        }
        Note("The same club under another name: a team of its own in this game, with its own titles and rosters.", 11)
    }
}

@Composable
private fun TeamOrg(vm: GameVm, w: World, team: Team) = OrgDetails(vm, w, team.orgId, team.id)

/** Where a trophy was won: its competition, or a country's open cup that was kept as a bracket. */
internal fun trophyScreen(w: World, tr: dev.uem.em.model.Trophy): Screen? =
    if (tr.compId in w.comps.indices) Screen.Comp(tr.compId) else dev.uem.em.mgmt.OpenCups.sceneOf(w, tr)?.let { Screen.OpenCup(it.titleId, it.country, tr.season) }

/** An organisation's page: all its teams across the games, supporters, trophies. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrgScreen(vm: GameVm, w: World, number: Int) {
    val id = dev.uem.em.gen.Brands.now(w, number)
    val org = w.orgs[id]
    Workspace(vm, "Organisation", "Club details", listOf(Screen.Teams), .40f, summary = {
        item {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (org.teams.isNotEmpty()) OrgPic(w, org, 60.dp) else {
                    val kit = TeamColors.of(org)
                    val c1 = GenArt.parse(kit[0]); val c2 = GenArt.parse(kit[1])
                    val mine = Crest.saved(w, id)
                    val own: @Composable () -> Unit = { if (mine != null) CrestLogo(mine, 60.dp, org.name) else GenTeamLogo(org.look * 17 + org.name.hashCode(), 60.dp, org.name, org.short, c1, c2) }
                    if (mine == null) ArtPool.logo(org)?.let { OrgEmblem(it, 60.dp, c1, c2, own) } ?: own() else own()
                }
                HGap(12)
                Column(Modifier.weight(1f)) {
                    Text(org.name, color = if (id == w.userOrg) Ui.gold else Ui.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    // (A region that is one country, Korea or China, needs no second mention.)
                    val home = GameData.countries[org.country]?.name ?: org.country; val region = GameData.regionName(org.region)
                    Muted("${flag(org.country)} $home" + if (home.endsWith(region)) "" else " · $region", 12)
                    // Professional as soon as one of its teams is; then how many of each.
                    val by = org.teams.map { standing(w, w.teams[it]) }
                    val pro = by.count { it == "Professional" }; val am = by.count { it == "Amateur" }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelTag(if (pro > 0) "Professional organisation" else if (am > 0) "Amateur organisation" else "")
                        if (pro + am > 0) HGap(8)
                        Muted(if (pro + am == 0) "No team plays now" else listOfNotNull(if (pro > 0) "${count(pro, "pro team")}" else null, if (am > 0) "${count(am, "amateur team")}" else null).joinToString(", "), 12)
                    }
                    FlowRow { for (game in gamesOf(w, org)) TitleTag(game) }
                }
            }
            if (Crest.editable(org, w)) FlowRow(Modifier.padding(horizontal = 12.dp)) { Pill("Crest") { vm.go(Screen.Crest(id)) } }
        }
    }) {
        item { OrgDetails(vm, w, id, -1); Gap(16) }
    }
}

/** The games an organisation has an active team in, each once. */
internal fun gamesOf(w: World, org: dev.uem.em.model.Org): List<String> = org.teams.map { w.teams[it] }.filter { it.active }.map { it.titleId }.distinct()

@Composable
fun OrgDetails(vm: GameVm, w: World, orgId: Int, currentTeam: Int) {
    val org = w.orgs[orgId]
    val mine = orgId == w.userOrg
    Card(org.name, right = { if (currentTeam >= 0) Pill("Organisation page") { vm.go(Screen.Org(orgId)) } }) {
        // (The country opens its national team in the game of the team, or of the organisation's first one.)
        val game = (w.teams.getOrNull(currentTeam) ?: org.teams.firstOrNull { w.teams[it].active }?.let { w.teams[it] })?.titleId
        if (game != null) KV("Country") { NationLink(game, org.country, color = Ui.accent, weight = FontWeight.SemiBold) }
        else KV("Country", "${flag(org.country)} ${GameData.countries[org.country]?.name ?: org.country}")
        KV("Region", GameData.regionName(org.region))
        KV("Reputation") { Rating(org.rep) }
        KV("Fans", "%,.0f".format(org.fans))
        if (mine) KV("Balance", formatMoney(org.balance), if (org.balance >= 0) Ui.win else Ui.loss)
        KV("Facilities", "training ${org.facilities.getOrElse(0) { 0 }} · performance ${org.facilities.getOrElse(1) { 0 }} · academy ${org.facilities.getOrElse(2) { 0 }}")
        if (org.sponsors.isNotEmpty()) KV("Sponsors", org.sponsors.joinToString { it.name })
        KV("Data", if (org.real) "Real organisation" else if (dev.uem.em.mgmt.OwnClub.of(w, orgId) != null) "Founded by you" else "Generated")
    }
    FirstFiveCard(w, orgId)
    ShirtCard(vm, w, org)
    Card("Divisions") {
        // Game by game, each club's first team before its academy; the teams without a league place last.
        val games = org.teams.map { w.teams[it].titleId }.distinct()
        for (tid in org.teams.sortedWith(compareBy({ !w.teams[it].active }, { games.indexOf(w.teams[it].titleId) }, { w.teams[it].parentId >= 0 }))) {
            val x = w.teams[tid]
            if (x.kind == dev.uem.em.gen.PastTeams.ALIAS) continue
            val amateur = !x.active && dev.uem.em.mgmt.Amateur.placeOf(w, x) != null
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Team(tid)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TitleTag(x.titleId)
                TeamPic(x, 22.dp); HGap(6)
                Column(Modifier.weight(1f)) {
                    Text(x.name, color = if (tid == currentTeam) Ui.accent else Ui.text, fontSize = 13.sp)
                    val level = standing(w, x)
                    val place = dev.uem.em.mgmt.Amateur.leagueOf(w, x)?.let { dev.uem.em.mgmt.Amateur.leagueName(it) } ?: whereabouts(w, x).takeIf { it != "amateur" || level.isEmpty() }
                    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                        Muted(if (amateur) place.orEmpty() else if (!x.active) "no league place now" else listOfNotNull(place, "Elo ${x.elo.toInt()}", count(x.roster.size, "player")).joinToString(" · "), 10)
                        if (level.isNotEmpty()) { Muted(" · ", 10); Text(if (level == "Amateur") "Amateur" else "Pro", color = if (level == "Amateur") Ui.gold else Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                if (x.active || amateur) Ovr(strengthOf(w, x), 1)
            }
        }
    }
    if (mine && dev.uem.em.mgmt.Roles.can(w, "expansion")) { NewTeamDesk(vm, w, org); GiveUpDesk(vm, w, org) }
    OrgHistory(vm, w, org)
    if (org.fanSeg.size == 4) Card("Supporters") {
        val labels = listOf("Core", "Casual", "Local", "International")
        val total = org.fanSeg.sum().coerceAtLeast(1.0)
        for (i in 0..3) Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(labels[i], color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(96.dp))
            Bar(org.fanSeg[i], total, Ui.accent, Modifier.weight(1f))
            Text("%,.0f".format(org.fanSeg[i]), color = Ui.text, fontSize = 12.sp, modifier = Modifier.width(70.dp).padding(start = 6.dp))
        }
    }
    val trophies = org.teams.flatMap { tid -> dev.uem.em.mgmt.Spoilers.trophies(w, w.teams[tid]).map { tid to it } }.sortedByDescending { dev.uem.em.mgmt.Legacy.yearOf(it.second.name, it.second.season) }
    if (trophies.isNotEmpty()) Card("Organisation trophy cabinet (${trophies.size})") {
        var shown by androidx.compose.runtime.saveable.rememberSaveable(org.id) { androidx.compose.runtime.mutableStateOf(30) }
        for ((tid, tr) in trophies.take(shown)) Row(Modifier.fillMaxWidth().clickable { vm.go(trophyScreen(w, tr) ?: Screen.Team(tid)) }.padding(vertical = 2.dp)) { TitleTag(w.teams[tid].titleId); Text("${dev.uem.em.mgmt.Legacy.yearOf(tr.name, tr.season)} · ${tr.name}", color = Ui.gold, fontSize = 12.sp) }
        if (trophies.size > shown) CardLink("Show all ${trophies.size}") { shown = trophies.size }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamRegistration(vm: GameVm, w: World, team: Team, t: TitleDef) {
    val comps = w.comps.filter { it.season == w.season && team.id in it.teamIds && !it.done }.sortedBy { it.startDay }
    Card("Competition registration", right = { Muted("${t.teamSize + 4} players · 2 changes", 10) }) {
        Note("Rosters are registered when a competition starts; only registered players can play. Up to two amendments per competition.", 11)
        if (comps.isEmpty()) Note("No current or upcoming competitions.")
        for (c in comps) {
            Gap(6)
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(c.id)) }, verticalAlignment = Alignment.CenterVertically) {
                Text(c.name, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Muted(if (c.status == 0) "starts ${Dates.short(c.startDay)}" else "in progress", 11)
            }
            val reg = c.registrations[team.id]
            if (reg == null) Muted("Not registered yet (registers at the start: the ${t.teamSize + 4} best players).", 11)
            else {
                Muted("Amendments used: ${reg.amendments} of 2", 11)
                FlowRow { for (pid in reg.players) Pill(w.players[pid].handle + if (pid !in team.roster) " (left)" else "") { vm.go(Screen.Player(pid)) } }
                val missing = team.roster.filter { it !in reg.players }
                if (missing.isNotEmpty()) PlayerNames(w, missing, "Not registered: ")
            }
        }
    }
}


/** Lineup chemistry (pairs and drilled cohesion) and the league's import rule. */
@Composable
private fun TeamChemistryCard(vm: GameVm, w: World, team: Team) {
    val pairs = remember(team.id, vm.version) { dev.uem.em.mgmt.Chemistry.pairs(w, team) }
    val mood = dev.uem.em.mgmt.Morale.team(w, team)
    Card("Team morale", right = { Muted(dev.uem.em.mgmt.Morale.label(mood), 11) }) {
        val lm = dev.uem.em.mgmt.Morale.lineup(w, team.lineup)
        val chem = dev.uem.em.mgmt.Chemistry.lineup(w, team, team.lineup)
        KV("Team morale (regulars count double)") { Text("%.0f".format(mood), color = Rate.color(mood), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        KV("Starting lineup", "%.0f".format(lm))
        val mEff = (dev.uem.em.mgmt.Morale.teamFactor(lm) / dev.uem.em.mgmt.Morale.teamFactor(65.0) - 1) * 100
        val cEff = (dev.uem.em.mgmt.Morale.chemFactor(chem) / dev.uem.em.mgmt.Morale.chemFactor(60.0) - 1) * 100
        val aEff = (dev.uem.em.mgmt.Morale.chemAll(chem) - 1) * 100
        KV("In matches (vs a typical team)", "%s%% everything from morale · chemistry %s%% everything and %s%% team play".format(dev.uem.em.core.plusMinus(mEff), dev.uem.em.core.plusMinus(aEff), dev.uem.em.core.plusMinus(cEff)), if (mEff + aEff + cEff >= 0) Ui.win else Ui.loss)
        Note("Results, playing time, the staff's man management, the dressing room's mood, chemistry, contracts and pay move morale every week. Each player's own morale also changes their individual performance.", 11)
        val byMood = team.roster.map { w.players[it] }.filter { !it.retired }.sortedBy { it.morale }
        if (byMood.isNotEmpty()) {
            Gap(4)
            for (p in (byMood.take(2) + byMood.takeLast(2)).distinct()) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerLink(w, p.id, size = 12.sp)
                Text("  %.0f".format(p.morale), color = Rate.color(p.morale), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("  " + listOfNotNull(if (p.id in team.lineup) "starter" else "bench", if (p.wantsOutDay > 0) "wants to leave" else if (p.unhappy > 25) "unsettled" else null).joinToString(", "), color = Ui.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
    Card("Chemistry", right = { Muted("lineup %.0f".format(dev.uem.em.mgmt.Chemistry.lineup(w, team, team.lineup)), 11) }) {
        Muted("Time together, a shared language, personalities and settled duos build chemistry; scrims and a settled roster build cohesion (%.0f). Better chemistry means better teamfights, rotations and trades.".format(team.chemistry), 11)
        @Composable fun line(pr: dev.uem.em.mgmt.Chemistry.Pair) = Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayerLink(w, pr.a, size = 12.sp); Text(" & ", color = Ui.muted, fontSize = 12.sp); PlayerLink(w, pr.b, size = 12.sp)
            Text("  ${pr.value.roundToInt()}", color = Rate.color(pr.value), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("  " + pr.reasons.joinToString(", "), color = Ui.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        if (pairs.isNotEmpty()) {
            Gap(4); Text("Strongest pairs", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            for (pr in pairs.take(3)) line(pr)
            Text("Weakest pairs", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            for (pr in pairs.takeLast(3).reversed()) line(pr)
        }
        if (team.leagueId >= 0) {
            Gap(6)
            val imports = team.roster.filter { dev.uem.em.mgmt.Imports.isImport(w, w.players[it], team) }
            val cap = dev.uem.em.mgmt.Imports.cap(w, team)
            val counted = dev.uem.em.mgmt.Imports.onRoster(w, team)
            KV("Imports", "${imports.size} on the roster${if (counted > imports.size) " + ${counted - imports.size} out on loan" else ""}${if (cap >= 0) " (limit $cap)" else ""} · league rule: ${dev.uem.em.mgmt.Imports.ruleText(w, team)}")
            if (imports.isNotEmpty()) PlayerNames(w, imports, "Imports: ")
            if (dev.uem.em.mgmt.Imports.inGrace(w, team)) {
                val o = dev.uem.em.mgmt.Imports.outlook(w, team)
                Muted("Over the limit: a season of grace until the end of ${team.importGrace}. All the imports can play until then, but none can be signed or renewed; " +
                    "any still over the limit when ${team.importGrace + 1} begins are released by the league (the substitutes first, then the weakest)" +
                    (if (o == null || o.released.isEmpty()) ". Contracts ending bring the roster within it." else "."), 11)
                if (o != null && o.released.isNotEmpty()) PlayerNames(w, o.released.map { it.id }, "As things stand: ", tail = ".")
            } else if (cap >= 0 && counted > cap) Muted("Over the limit: no import can be signed or renewed, and only $cap can play in a lineup until the club's season of grace begins (within a week).", 11)
            dev.uem.em.mgmt.SalaryCap.rules(w, team.leagueId, w.season)?.importsNext?.takeIf { it != -2 }?.let { Muted("Announced for ${w.season + 1}: ${dev.uem.em.mgmt.Imports.capText(it)}${if (it >= 0) " (substitutes included)" else ""}.", 11) }
            val waiting = team.roster.filter { w.players[it].visaUntil > w.day }
            if (waiting.isNotEmpty()) PlayerNames(w, waiting, "Waiting for a work visa: ") { " (until ${Dates.short(w.players[it].visaUntil)})" }
            if (w.role == "commissioner") Row(verticalAlignment = Alignment.CenterVertically) {
                Note("Commissioner: imports allowed on a roster ", 11)
                for (v in dev.uem.em.mgmt.Imports.STEPS) Pill(if (v < 0) "no limit" else "$v") { dev.uem.em.mgmt.Imports.setByCommissioner(w, team.leagueId, v); vm.edit() }
            }
        }
    }
}


/** What the Past rosters tab shows, read once for the page: each season's and each year's roster is an item of the page's list. */
private class RosterBook(
    val amateur: AmateurAlumni.Record?,
    /** Games for the team by season and player. */
    val played: Map<Int, Map<Int, Int>>,
    /** National teams: who was called up each season. */
    val calls: Map<Int, Map<Int, dev.uem.em.mgmt.NationalRosters.Line>>,
    /** Transfers out of the team by season. */
    val out: Map<Int, List<dev.uem.em.model.Transfer>>,
    /** The real rosters before the save, and the real players and staff of the game by handle. */
    val years: List<dev.uem.em.mgmt.PastRosters.Year>, val people: Map<String, List<Player>>, val staff: Map<String, List<dev.uem.em.model.Staff>>,
)

private fun rosterBook(w: World, team: Team, amateur: Boolean): RosterBook {
    // Read packed seasons once, on the report worker, for both tabs.
    val played = HashMap<Int, HashMap<Int, Int>>()
    for (p in w.players) p.stats.forEachHead { year, _, id, games ->
        if (id == team.id && games > 0) played.getOrPut(year) { HashMap() }.merge(p.id, games, Int::plus)
    }
    val nat = team.nationalOf
    val calls = if (nat.isEmpty()) emptyMap() else dev.uem.em.mgmt.NationalRosters.bySeason(w, team,
        played.mapValues { it.value.keys }).mapValues { (_, l) -> l.associateBy { it.playerId } }
    val seasonsOut = if (nat.isNotEmpty()) emptyMap() else w.transfers.forTeam(team.id).filter { it.fromTeam == team.id }.groupBy { it.season }
    val years = if (!team.real || nat.isNotEmpty()) emptyList() else dev.uem.em.mgmt.PastRosters.of(team.titleId, team.name).filter { it.year < w.firstSeason }
    val people = if (years.isEmpty()) emptyMap() else w.players.filter { it.real && dev.uem.em.mgmt.GameChanges.home(it) == team.titleId }.groupBy { dev.uem.em.mgmt.Careers.norm(it.handle) }
    val staff = if (years.isEmpty()) emptyMap() else w.staff.filter { it.real && it.titleId == team.titleId }.groupBy { dev.uem.em.mgmt.Careers.norm(it.handle) }
    return RosterBook(if (amateur) AmateurAlumni.read(w, team, played) else null, played, calls, seasonsOut, years, people, staff)
}

/** The roster of every season: the current one, then each season's roster at its end (and who left during it), then the real years before the save. */
private fun LazyListScope.pastRosters(vm: GameVm, w: World, team: Team, t: TitleDef, b: RosterBook) {
    val nat = team.nationalOf
    fun roster(title: String, ids: List<Int>, sub: String?, stay: Collection<Int>, season: Int) =
        item(key = "r-$season") { SeasonRoster(vm, w, team, t, b, title, ids, sub, dev.uem.em.mgmt.PastRosters.left(b.out[season].orEmpty(), stay, b.played[season].orEmpty(), season), season) }
    // A national (all-star, select) team's season: its events and placings ("ENC #2 · NC #5").
    fun eventsLine(s: Int) = dev.uem.em.mgmt.NationalRosters.events(team, s).joinToString(" · ") { h -> (w.comps.getOrNull(h.compId)?.short ?: "event") + if (h.position > 0) " #${h.position}" else "" }.ifBlank { null }
    if (nat.isEmpty()) { if (team.active || team.roster.isNotEmpty() || w.season in b.amateur?.years.orEmpty()) roster("Season ${w.season} (current)", team.roster.toList(), team.leagueId.takeIf { it >= 0 }?.let { w.leagues[it].short }, team.roster, w.season) }
    else roster("Season ${w.season} (current)", (team.roster.toList() + b.calls[w.season]?.keys.orEmpty()).distinct(), eventsLine(w.season), emptyList(), w.season)
    // Earlier seasons: the end-of-season snapshot, or (older saves) the players who played for the team that season.
    // National teams: everyone called up that season.
    val seasons = (team.history.map { it.season } + b.played.keys + b.calls.keys + b.amateur?.years.orEmpty().keys).filter { it < w.season }.distinct().sortedDescending()
    if (seasons.isEmpty() && b.amateur?.years.isNullOrEmpty()) item(key = "r-none") { Card { Note(if (team.active) "Rosters of the seasons you play appear here from the end of the first season." else "No past line-ups were recorded for this club. Current players are on the Roster tab.") } }
    for (s in seasons) {
        val h = team.history.lastOrNull { it.season == s }
        if (nat.isNotEmpty()) { roster("Season $s", b.calls[s]?.keys?.toList().orEmpty(), eventsLine(s), emptyList(), s); continue }
        val ids = h?.roster?.toList()?.takeIf { it.isNotEmpty() } ?: b.played[s].orEmpty().filter { it.value > 0 }.keys.toList()
        roster("Season $s", ids, h?.let { hh -> listOfNotNull(w.leagues.getOrNull(hh.leagueId)?.short, if (hh.position > 0) "#${hh.position}" else null).joinToString(" · ").ifBlank { null } }, ids, s)
    }
    if (b.years.isEmpty()) return
    item(key = "y-head") {
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)) {
            Text("Before the save: real rosters", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Note("${count(b.years.size, "year")}, ${if (b.years.size > 1) "${b.years.last().year}–" else ""}${b.years.first().year}: who played for ${team.name} each year (and the staff where known)", 11)
        }
    }
    // (By number: a name that two clubs have had gives a year twice.)
    for ((i, y) in b.years.withIndex()) item(key = "y-$i") { RealYear(vm, w, t, b, y) }
    item(key = "y-sources") {
        Aside("Real records before the save: League of Legends from Games of Legends season pages and Leaguepedia tenures; Dota 2 from OpenDota pro matches (5+ games); VALORANT from vlr.gg transactions; CS2 from Valve Regional Standings and Major rosters; MLBB from the MPL sites; Wild Rift from the 2021 wiki. Earlier names of the club are joined in. Not every year is complete: smaller teams and early seasons have fewer records.", 10)
    }
}

/** One season's roster of a team. */
@Composable
private fun SeasonRoster(vm: GameVm, w: World, team: Team, t: TitleDef, b: RosterBook, title: String, ids0: List<Int>, sub: String?, left: Pair<List<Int>, List<Int>>, season: Int) {
    // National teams: only players of the nationality; day stand-ins from older versions are listed apart. All-star
    // and select squads ("*…") have no nationality.
    val nat = team.nationalOf
    fun eligible(pid: Int) = nat.isEmpty() || nat.startsWith("*") || w.players.getOrNull(pid)?.let { nat in it.nats() } == true
    fun callLine(season: Int, pid: Int): String? = b.calls[season]?.get(pid)?.let { c ->
        listOfNotNull(c.named.takeIf { it > 0 }?.let { "named $it×" }, c.events.takeIf { it > 0 }?.let { "$it event${if (it == 1) "" else "s"}" }).joinToString(" · ").ifEmpty { null }
    }
    Card(title, right = { if (sub != null) Muted(sub, 11) }) {
        val members = b.amateur?.years?.get(season)
        val extra = members.orEmpty().filter { it.pid < 0 }
        val positions = members.orEmpty().associate { it.pid to it.role }
        val ids = (ids0.filter { eligible(it) } + positions.keys.filter { it >= 0 }).distinct()
        val old = ids0.filterNot { eligible(it) }
        if (ids.isEmpty() && extra.isEmpty()) Note(if (members != null) "This season predates the saved line-ups." else "No players recorded.", 11)
        // Their position in this game (someone who changed games since has another one now).
        fun position(p: Player) = positions[p.id]?.takeIf { it.isNotEmpty() } ?: dev.uem.em.mgmt.Champions.rolesIn(p, t.id).firstOrNull()
        for (pid in ids.sortedBy { t.lineup.indexOf(position(w.players[it])).let { i -> if (i < 0) 9 else i } }) {
            val p = w.players.getOrNull(pid) ?: continue
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Player(pid)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(position(p)?.let { t.role(it).short }.orEmpty(), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                PlayerPic(p, 22.dp, round = true); HGap(6)
                Column(Modifier.weight(1f)) {
                    Text(p.handle, color = Ui.text, fontSize = 13.sp)
                    // (Their own name, no link: a first or family name can be somebody else's in-game name.)
                    Facts("${flag(p.nat)} ${p.name()}", 10)
                }
                // Games for the team that season, and the player's peak current ability that season (recorded weekly;
                // seasons before it was kept show the end-of-season rating, marked ≈).
                val gp = b.played[season]?.get(pid) ?: 0
                val peak = dev.uem.em.mgmt.Peaks.of(p, season)?.let { dev.uem.em.sim.Scale.text(it.toDouble()) }
                    ?: (if (season == w.season) dev.uem.em.sim.Scale.text(p.ca) else dev.uem.em.mgmt.Yearly.rows(p).lastOrNull { it.season == season }?.ca?.let { "≈" + dev.uem.em.sim.Scale.text(it.toDouble()) })
                Column(horizontalAlignment = Alignment.End) {
                    if (gp == 0 && pid in positions) Muted("Amateur", 10)
                    else Muted((callLine(season, pid)?.let { "$it · " } ?: "") + count(gp, "game"), 10)
                    if (peak != null) Text("peak CA $peak", color = Ui.text, fontSize = 11.sp)
                }
            }
        }
        for (member in extra) ArchivedAmateur(vm, w, team.titleId, season, member)
        if (left.first.isNotEmpty()) { Gap(4); PlayerNames(w, left.first, "Left before the season: ") }
        if (left.second.isNotEmpty()) { Gap(4); PlayerNames(w, left.second, "Left during the season: ") }
        if (old.isNotEmpty()) { Gap(4); PlayerNames(w, old, "Day stand-ins from an older version (not of this nationality; no longer possible): ") { " ${flag(w.players[it].nat)}" } }
    }
}

/** One real year of the club before the save (pastRosters.json). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealYear(vm: GameVm, w: World, t: TitleDef, b: RosterBook, y: dev.uem.em.mgmt.PastRosters.Year) {
    val srcs = (y.players + y.staff).flatMap { it.sources }.distinct().sorted().map { dev.uem.em.mgmt.PastRosters.sourceName(it) }.filter { it.isNotBlank() }
    Card("${y.year}" + if (y.names.isNotEmpty()) " · as ${y.names.joinToString(" / ")}" else "", right = { Note(count(y.players.size, "player"), 11) }) {
        val sorted = y.players.sortedWith(compareBy({ e -> t.lineup.indexOf(e.role.ifEmpty { b.people[dev.uem.em.mgmt.Careers.norm(e.handle)]?.firstOrNull()?.let { dev.uem.em.mgmt.Champions.rolesIn(it, t.id).firstOrNull() } ?: "" }).let { if (it < 0) 9 else it } }, { it.handle.lowercase() }))
        for (e in sorted) {
            val p = b.people[dev.uem.em.mgmt.Careers.norm(e.handle)]?.let { l -> if (l.size == 1) l[0] else l.firstOrNull { it.nat == e.nat } ?: l[0] }
            val role = e.role.takeIf { r -> t.roles.any { it.id == r } } ?: p?.let { dev.uem.em.mgmt.Champions.rolesIn(it, t.id).firstOrNull() }?.takeIf { e.role.isEmpty() }
            Row(Modifier.fillMaxWidth().then(if (p != null) Modifier.clickable { vm.go(Screen.Player(p.id)) } else Modifier).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(role?.let { t.role(it).short } ?: when (e.role) { "sub" -> "Sub"; "stand-in" -> "Stand-in"; "trial" -> "Trial"; "loan" -> "Loan"; else -> "" }, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                if (p != null) { PlayerPic(p, 22.dp, round = true); HGap(6) }
                Column(Modifier.weight(1f)) {
                    Text(p?.handle ?: e.handle, color = if (p != null) Ui.accent else Ui.text, fontSize = 13.sp)
                    val natCode = e.nat.ifEmpty { p?.nat ?: "" }
                    val line = listOfNotNull(natCode.takeIf { it.isNotEmpty() }?.let { flag(it) }, p?.name()?.takeIf { it.isNotBlank() }).joinToString(" ")
                    if (line.isNotBlank()) OwnName(line, 10)
                }
                val m = e.months()
                if (m.isNotEmpty()) Note(m, 10)
            }
        }
        if (y.staff.isNotEmpty()) {
            Gap(4)
            Row(verticalAlignment = Alignment.Top) {
                Text("Staff", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    for (e in y.staff) {
                        val s = b.staff[dev.uem.em.mgmt.Careers.norm(e.handle)]?.firstOrNull()
                        Row(Modifier.fillMaxWidth().then(if (s != null) Modifier.clickable { vm.go(Screen.Staff(s.id)) } else Modifier).padding(vertical = 1.dp)) {
                            Text(s?.handle ?: e.handle, color = if (s != null) Ui.accent else Ui.text, fontSize = 12.sp)
                            Note("  ${dev.uem.em.mgmt.PastRosters.staffLabel(e.role)}" + e.months().let { if (it.isNotEmpty()) " · $it" else "" }, 11)
                        }
                    }
                }
            }
        }
        if (srcs.isNotEmpty()) { Gap(2); Muted("Source: " + srcs.joinToString(", "), 10) }
    }
}

/** Transfers in and out of the team, by season. */
@Composable
private fun TeamTransfers(vm: GameVm, w: World, team: Team) {
    val all = report(vm, w, team.id) { w.transfers.forTeam(team.id) }
    if (all == null) {
        Card("Transfer history") { Instructions(if (vm.sim != null) "History updates after simulation." else "Reading transfers…") }
        return
    }
    val seasons = (all.map { it.season } + w.season).distinct().sortedDescending()
    var season by androidx.compose.runtime.saveable.rememberSaveable(team.id) { androidx.compose.runtime.mutableStateOf(w.season) }
    Card("Transfer history") {
        Select("Season", seasons.map { "$it" }, seasons.indexOf(season).coerceAtLeast(0)) { season = seasons[it] }
        val list = all.filter { it.season == season }.sortedBy { it.day }
        @Composable fun line(tr: dev.uem.em.model.Transfer, incoming: Boolean) {
            val p = w.players.getOrNull(tr.playerId) ?: return
            val other = if (incoming) tr.fromTeam else tr.toTeam
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerPic(p, 22.dp, round = true); HGap(6)
                Column(Modifier.weight(1f)) {
                    PlayerLink(w, p.id, weight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Muted(if (incoming) "from " else "to ", 11)
                        if (other >= 0) TeamLink(w, other, size = 11.sp, color = Ui.accent) else Muted(when (tr.kind) { "promoted", "demoted" -> "academy"; "youth" -> "youth intake"; "retired" -> "retirement"; else -> "free agency" }, 11)
                        Muted(" · ${tr.kind} · ${Dates.format(tr.day)}", 11)
                    }
                }
                Text(if (tr.fee > 0) formatMoney(tr.fee) else "free", color = if (tr.fee > 0) Ui.gold else Ui.muted, fontSize = 12.sp)
            }
        }
        val ins = list.filter { it.toTeam == team.id }
        val outs = list.filter { it.fromTeam == team.id }
        Gap(4); Text("In (${ins.size})", color = Ui.win, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (ins.isEmpty()) Muted("No arrivals.", 11)
        for (tr in ins) line(tr, true)
        Gap(6); Text("Out (${outs.size})", color = Ui.loss, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (outs.isEmpty()) Muted("No departures.", 11)
        for (tr in outs) line(tr, false)
    }
    ClubStaffMoves(vm, w, team, season)
}

/** Between events: the squad the selectors would name today, each position's first and second choice. */
@Composable
private fun TodaysSquad(vm: GameVm, w: World, team: Team) {
    // (A league's or continent's selection names its best by this season's form, a nation by its selectors' marks.)
    val stars = team.nationalOf.startsWith("*")
    val likely = report(vm, w, "nat-today|${team.id}") { if (stars) dev.uem.em.comp.AllStars.today(w, team) else dev.uem.em.mgmt.Nations.today(w, team.titleId, team.nationalOf) } ?: return
    if (likely.isEmpty()) return
    val t = Catalogue.get(team.titleId)
    Gap(4)
    Text("If the squad were named today", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    for (x in likely) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t.role(x.role).short, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
        val p = w.players.getOrNull(x.starter)
        if (p == null) Note(if (stars) "nobody fit to play" else "an amateur would be called up", 11)
        else {
            Column(Modifier.weight(1f)) {
                PlayerChip(p, vm, 20.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val club = w.teams.getOrNull(p.teamId)
                    if (club != null) TeamLink(w, club.id, label = club.short, color = Ui.accent, size = 10.sp) else Muted(if (p.amateur) "amateur" else "without a club", 10)
                    w.players.getOrNull(x.bench)?.let { Muted(if (stars) " · and " else " · then ", 10); PlayerLink(w, it.id, color = Ui.accent, size = 10.sp) }
                }
            }
            Ovr(p.ca)
        }
    }
    Note(if (stars) "By this season's form. Who is injured or at another event is left out." else "By today's form and ability. Who is injured or at another event is left out.", 10)
    Gap(4)
}

/** A national team: the current squad's announcement (or when the next one is named) and earlier squads, with the selectors' reasons. */
@Composable
private fun NationalSquads(vm: GameVm, w: World, team: Team) {
    // The squads of one year at a time, the latest first: every year is kept (older years packed, model.SquadArchive).
    // Years in which the nation played an event count too: before 22 Dec 2026 a smaller nation's squad for a continental
    // qualifier was not recorded, so those years show the squads that played.
    val years = remember(team.id, w.squads.size, w.squadArchive.size, team.history.size) {
        (dev.uem.em.model.SquadArchive.years(w, team.id) + team.history.filter { it.compId >= 0 }.map { w.comps.getOrNull(it.compId)?.season ?: it.season }).distinct().sortedDescending()
    }
    var yi by androidx.compose.runtime.saveable.rememberSaveable(team.id) { androidx.compose.runtime.mutableIntStateOf(0) }
    val year = years.getOrNull(yi) ?: years.firstOrNull()
    val picks = remember(team.id, year, w.squads.size, w.squadArchive.size) { year?.let { dev.uem.em.model.SquadArchive.of(w, team.id, it).reversed() }.orEmpty() }
    // (A league's or continent's selection has no selectors' reasons to show: its best by this season's form play.)
    val stars = team.nationalOf.startsWith("*")
    Card("Squad selections") {
        if (team.roster.isEmpty()) Muted("No squad between events: ${if (stars) "it is named shortly before an event" else "the selectors name one ${dev.uem.em.mgmt.Nations.SELECT_DAYS} days before each event this nation plays"}, and it steps down when the event ends.", 12)
        if (years.isEmpty()) Note("No squad named yet.", 12)
        if (team.roster.isEmpty()) TodaysSquad(vm, w, team)
        if (years.size > 1) Select("Year", years.map { "$it" }, years.indexOf(year)) { yi = it }
        if (year != null && picks.isEmpty() && !stars) Muted("The selections of $year were not recorded (until 22 Dec 2026 only the stronger nations' squads for continental qualifiers were kept). The squads that played that year are below.", 11)
        for ((i, sp) in picks.withIndex()) {
            val t = Catalogue.get(sp.titleId)
            LinkedText("${Dates.format(sp.day)} · ${w.comps.getOrNull(sp.compId)?.name ?: "an event"}", if (i == 0) Ui.text else Ui.muted, 13.sp, FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            for ((k, pid) in sp.players.withIndex()) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                Text(t.role(sp.roles.getOrElse(k) { "" }).short, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                Column(Modifier.weight(1f)) {
                    w.players.getOrNull(pid)?.let { PlayerChip(it, vm, 16.dp) }
                    Muted(sp.notes.getOrElse(k) { "" }, 10)
                }
            }
            for ((k, sid) in sp.coaches.withIndex()) w.staff.getOrNull(sid)?.let { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text("Staff", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                    Column(Modifier.weight(1f)) { StaffChip(s, vm); Muted("${dev.uem.em.mgmt.Staffing.label(s)} · ${sp.coachNotes.getOrElse(k) { "" }}", 10) }
                }
            }
            // Who came in, who dropped out and who was left out: each name opens the player.
            @Composable fun names(label: String, ids: List<Int>) = FlowRow(Modifier.fillMaxWidth()) {
                Text("$label: ", color = Ui.muted, fontSize = 11.sp)
                if (ids.isEmpty()) Text("none", color = Ui.muted, fontSize = 11.sp)
                ids.forEachIndexed { j, pid -> PlayerLink(w, pid, color = Ui.accent, size = 11.sp); if (j < ids.size - 1) Text(", ", color = Ui.muted, fontSize = 11.sp) }
            }
            if (sp.newIn.isNotEmpty() || sp.dropped.isNotEmpty()) { names("In", sp.newIn); names("Out", sp.dropped) }
            if (sp.snubs.isNotEmpty()) names("Left out", sp.snubs)
        }
        val past = team.history.filter { it.compId >= 0 }.reversed()
        if (past.isNotEmpty()) {
            Gap(6)
            Text("Squads that played", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            // Each name opens the player (by id: a handle like "ON", "13" or "Viper" would not link as free text).
            for (h in past.filter { year == null || it.season == year || w.comps.getOrNull(it.compId)?.season == year }.take(8))
                PlayerNames(w, h.roster.asList(), "${w.comps.getOrNull(h.compId)?.short ?: h.season.toString()}: ${if (h.position > 0) "${dev.uem.em.core.ordinal(h.position)} · " else ""}${h.w}-${h.l} · ")
        }
    }
}
