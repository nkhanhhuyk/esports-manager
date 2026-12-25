package dev.uem.em.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.clamp
import dev.uem.em.mgmt.Extras
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/**
 * What a day of the calendar says: W and L of the teams shown and • for a match to come, up to three signs; else, and always for all
 * teams of a game (where every match has a winner), how many matches the day has.
 */
internal fun dayMark(day: List<dev.uem.em.model.Fixture>, ids: Set<Int>, all: Boolean, covered: (Int) -> Boolean = { false }): String {
    val signs = if (all) "" else day.joinToString("") { f -> if (!f.done) "•" else if (covered(f.id)) "?" else listOf(f.a, f.b).filter { it in ids }.joinToString("") { if (it == f.winner) "W" else "L" } }
    return if (signs.length in 1..3) signs else "${day.size}"
}

@Composable
fun ScheduleScreen(vm: GameVm, w: World) {
    // A spectator has no teams of their own: the followed ones first.
    var scope by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(if (w.userOrg < 0) 1 else ScheduleMode.scope.also { ScheduleMode.scope = 0 }) }
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId ?: "lol") }
    val ids: Set<Int> = remember(vm.version, scope, title) {
        when (scope) {
            0 -> w.teams.filter { w.isUserTeam(it.id) }.map { it.id }.toSet()
            1 -> w.followed.toSet()
            else -> w.teams.filter { it.titleId == title }.map { it.id }.toSet()
        }
    }
    // (The teams stay the same from day to day: without the version the lists would stand still while days are played.)
    val upcoming = remember(vm.version, ids) { Follow.upcoming(w, 80) { it in ids } }
    // A cup's draw is known on 1 December, days before its matches come onto the calendar (those of other clubs than yours never do).
    val drawn = remember(vm.version, ids, scope) { if (scope == 2) emptyList() else CupView.drawn(w, ids) }
    val recent = remember(vm.version, ids) { w.fixtures.filter { it.done && (it.a in ids || it.b in ids) }.sortedByDescending { it.day }.take(40) }
    var monthOffset by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    Workspace(vm, "Calendar", "Fixtures and results", listOf(Screen.Watch, Screen.Comps), .44f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                // (The lists stop at 80 matches and 40 results: a whole game has more than that in two days.)
                Muted((if (upcoming.size >= 80) "the next 80 matches" else "${upcoming.size + drawn.size} upcoming") + (if (recent.size >= 40) " · the last 40 results" else " · ${recent.size} recent"), 12)
            }
        }
        item { Tabs(listOf("My teams", "Followed", "All teams of a game"), scope) { scope = it } }
        if (scope == 2) item { Tabs(Catalogue.IDS.map { Catalogue.get(it).short }, Catalogue.IDS.indexOf(title)) { title = Catalogue.IDS[it] } }
        item {
            // Month calendar with match days marked.
            val today = Dates.day(Dates.year(w.day), Dates.month(w.day), 1)
            var y = Dates.year(today)
            var m = Dates.month(today) + monthOffset
            while (m > 12) { m -= 12; y++ }
            while (m < 1) { m += 12; y-- }
            val first = Dates.day(y, m, 1)
            val days = (1..31).takeWhile { d -> d == 1 || Dates.month(first + d - 1) == m }.size
            val matchDays = remember(vm.version, ids, first) { w.fixtures.filter { it.day in first until first + days && (it.a in ids || it.b in ids) }.groupBy { it.day } }
            Card("${listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")[m - 1]} $y", right = {
                Row { Pill("‹") { monthOffset-- }; Pill("Today") { monthOffset = 0 }; Pill("›") { monthOffset++ } }
            }) {
                Row { for (d in listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) Text(d, color = Ui.muted, fontSize = 10.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                val lead = (Dates.dow(first) + 6) % 7
                val cells = lead + days
                for (row in 0 until (cells + 6) / 7) Row {
                    for (col in 0..6) {
                        val idx = row * 7 + col - lead
                        val day = first + idx
                        Column(Modifier.weight(1f).padding(1.dp).background(if (idx in 0 until days && day == w.day) Ui.accent.copy(alpha = 0.35f) else Ui.card2.copy(alpha = if (idx in 0 until days) 1f else 0f), RoundedCornerShape(4.dp)).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (idx in 0 until days) {
                                Text("${idx + 1}", color = Ui.text, fontSize = 11.sp)
                                val fx = matchDays[day]
                                Text(if (fx == null) (if (drawn.any { it.m.day == day }) "•" else " ") else dayMark(fx, ids, scope == 2) { dev.uem.em.mgmt.Spoilers.hidden(w, it) }, color = if (fx?.all { it.done } == true) Ui.gold else Ui.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            } else Text(" ", fontSize = 11.sp)
                        }
                    }
                }
                if (scope == 2) { Gap(4); Muted("The small numbers are the matches of each day.", 11) }
            }
        }
    }) {
        if (upcoming.isEmpty() && drawn.isEmpty()) item { Card { Note("Nothing scheduled yet: competitions add their matches as they start.") } }
        val byDay = upcoming.groupBy { it.day }
        for (day in (byDay.keys + drawn.map { it.m.day }).sorted()) {
            val list = byDay[day].orEmpty()
            item(key = "ud$day") { Text(when (day - w.day) { 0 -> "Today"; 1 -> "Tomorrow"; else -> Dates.format(day, true) }, color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 8.dp)) }
            for (x in drawn) if (x.m.day == day) item(key = "cup-${x.titleId}-${x.country}-${x.m.a}-${x.m.b}") { DrawnRow(vm, w, x) }
            items(list, key = { "u${it.id}" }) { FixtureRow(vm, w, it) }
        }
        item { Text("Recent results", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp)) }
        if (recent.isEmpty()) item { Card { Note("No results yet.") } }
        items(recent, key = { "r${it.id}" }) { FixtureRow(vm, w, it) }
        item { Gap(16) }
    }
}

@Composable
fun SettingsScreen(vm: GameVm, w: World) {
    Workspace(vm, "Display and performance", "Career and storage", listOf(Screen.More), .41f, summary = {
        item { AppearanceCard(vm) }
        item {
            Card("Simulation detail") {
                Instructions("Full: every match in the world on the full match engines, Nations Cup qualifiers included (most detailed, slowest, warmest). Balanced (default): the top leagues of the games you manage or follow and every international event on the full engines; second-tier leagues (Challengers, academies), the other games' regular leagues and Nations Cup qualifiers on a quick model. Fast: the quick model for everything else. In every mode your and followed teams' matches, World Championships, international events and league finals use the full engines, and matches you watch live play on the 2D engines. No mode keeps 2D replays.", 11)
                val modes = listOf("full", "balanced", "fast")
                Tabs(listOf("Full", "Balanced", "Fast"), modes.indexOf(w.simDetail).coerceAtLeast(0)) { w.simDetail = modes[it]; vm.edit() }
                Gap(8)
                SpeedSetting(vm)
            }
        }
        item { PerfLogCard(vm) }
    }) {
        item { DatabaseEditorCard(vm, w) }
        item {
            Card("Career") {
                KV("Save", w.name)
                KV("Seed", w.seed)
                KV("Season", "${w.season} · ${Dates.format(w.day)}")
                KV("World", "${w.players.size} players · ${w.teams.count { it.active }} active teams · ${w.leagues.size} leagues")
                KV("Competitions", "${w.comps.size} (${w.comps.count { it.done }} finished)")
                KV("Transfers", "${w.transfers.size}")
                KV("Games", w.titles.joinToString { Catalogue.get(it).short })
            }
        }
        if (w.userOrg >= 0) item {
            Card("Your job") {
                val R = dev.uem.em.mgmt.Roles
                Text(R.LABEL[w.role] ?: w.role, color = Ui.text, fontWeight = FontWeight.SemiBold)
                Muted(R.DESC[w.role] ?: "", 12)
                Gap(4)
                for ((perm, label) in R.PERM_LABEL) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (R.can(w, perm)) "✓" else "—", color = if (R.can(w, perm)) Ui.win else Ui.muted, fontSize = 13.sp, modifier = Modifier.width(22.dp))
                    Muted(label, 12)
                }
                Gap(6)
                Instructions("Change job (the club's staff take over what you no longer control):", 11)
                Tabs(listOf("Coach & GM", "Head coach", "General manager", "Sporting director", "Owner", "Commissioner"), R.IDS.indexOf(w.role).coerceAtLeast(0)) {
                    w.role = R.IDS[it]
                    if (!R.hasBoard(w)) w.board = null else if (w.board == null) dev.uem.em.mgmt.Career.setupBoard(w)
                    vm.edit()
                }
            }
        }
        if (w.userOrg >= 0) item {
            Card("Delegation") {
                val R = dev.uem.em.mgmt.Roles
                Instructions("Hand any area you control to your staff. Areas outside your job are always run by the staff.", 11)
                Gap(4)
                for (a in R.AREAS) {
                    val allowed = R.can(w, a.perm)
                    val on = !allowed || R.delegated(w, a.id)
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = Ui.text, fontSize = 13.sp)
                            Muted(if (!allowed) "${a.staff} (not your job) · ${a.desc}" else if (on) "${a.staff}: ${a.desc}" else "You", 11)
                        }
                        androidx.compose.material3.Switch(checked = on, enabled = allowed, onCheckedChange = { v ->
                            w.delegation[a.id] = v
                            if (a.id == "sales") w.delegateBids = v
                            if (a.id == "renewals") w.delegateRenewals = v
                            vm.edit()
                        })
                    }
                }
                Instructions("On = staff handle it. When you simulate several seasons at once the staff run every area until it ends.", 10)
            }
        }
        item {
            val exporter = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) vm.exportSave(uri) }
            Card("Back up this career") {
                Instructions("Exports the save and its box scores / replays as one file (with checksums) that you can keep or move to another phone; import it from the title screen. Useful before reinstalling or updating the app.", 11)
                TextButton(onClick = { exporter.launch("${w.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}-S${w.season}.uemsave.zip") }) { Text("Export save…", color = Ui.accent) }
            }
        }
        item {
            Card("2D matches") {
                Instructions("No 2D replays are kept, to save storage and memory: matches are simulated exactly as before (the same engines; Simulation detail above chooses which use the full ones), but only their box scores, drafts and statistics are stored. To see a match on the 2D engine, watch it live (Watch, or a fixture's Watch live); its replay goes when you leave the result screen. Replays saved before this change go on 1 January (Save old box scores below), or now:", 11)
                TextButton(onClick = { vm.deleteAllReplays() }) { Text("Delete all stored 2D replays now", color = Ui.accent) }
                if (w.userOrg < 0) {
                    Gap(6)
                    Tabs(listOf("Stop before followed teams play", "Do not stop"), if (w.stopForFollowed) 0 else 1) { w.stopForFollowed = it == 0; vm.edit() }
                    Gap(6)
                    Tabs(listOf("Show their results", "Cover them until I have seen them"), w.spoilers.coerceIn(0, 1)) { w.spoilers = it; if (it == 0) w.covered.clear(); vm.edit() }
                    Note("Covered: a simulated match of a followed team shows no score in match lists, news and posts until you go through it game by game or ask for the result. Player statistics and rankings still count it.", 11)
                    Instructions("Stopping lets you watch your followed teams' matches live.", 10)
                }
            }
        }
        item {
            Card("Difficulty") {
                Tabs(listOf("Easy", "Normal", "Hard"), listOf("easy", "normal", "hard").indexOf(w.difficulty).coerceAtLeast(0)) { w.difficulty = listOf("easy", "normal", "hard")[it]; vm.edit() }
                Instructions("Easy: 25% more income and a more patient board. Hard: 15% less income and a stricter board.")
            }
        }
        item {
            Card("Autosave") {
                val opts = listOf("advance" to "Every change and every Continue", "off" to "Off")
                Tabs(opts.map { it.second }, if (w.autosave == "off") 1 else 0) { w.autosave = opts[it].first; vm.edit() }
                Instructions("Every change you make (signings, lineups, tactics, settings, staff…) is saved a few seconds later — at most every 15 seconds, so several quick changes go in one save — and every Continue saves when it ends, whatever its length (a day, a month, to a date, seasons, infinite); long runs also save every two months (three on endless and multi-season runs) and at each season's end. The game also saves when you leave the app.")
            }
        }
        item { BoxScoreSettings(vm, w) }
        item { AiPicturesCard(vm, w) }
        item {
            Card("Pictures offline") {
                Instructions("Pictures you have seen stay on the phone (up to 400 MB). Download them all now to see them without internet:", 11)
                val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.toSet() ?: w.followed.mapNotNull { w.teams.getOrNull(it)?.titleId }.toSet()
                Row {
                    if (mine.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { vm.downloadPictures(mine) }) { Text("My games", color = Ui.accent) }
                    androidx.compose.material3.TextButton(onClick = { vm.downloadPictures(w.titles.toSet()) }) { Text("All seven games", color = Ui.accent) }
                }
            }
        }
        item {
            Card("Pictures") {
                Tabs(listOf("Online pictures on", "Off (badges only)"), if (Pics.online) 0 else 1) { Pics.online = it == 0; vm.setPicturesOnline(it == 0); vm.touch() }
                Instructions("Pictures load from their owners' servers, large ones as small copies through the public picture service wsrv.nl. Without a connection the game shows its own badges.")
            }
        }
        item {
            Card("Faces") {
                Tabs(FaceArt.MODE_LABELS, FaceArt.MODES.indexOf(FaceArt.mode).coerceAtLeast(0)) { vm.setFaceMode(FaceArt.MODES[it]) }
                Instructions("Players and staff without a photo get cartoon faces made on the phone with facesjs (the zengm face editor's faces), without internet: a face of their own, in their club's colours and shirt, that changes as they age. Photos, else faces (the default): real players and coaches keep their photos. Faces for all: cartoon faces instead of photos. Painted: the painted portraits of earlier versions. Tap the picture of someone without a photo on their page to change their face or bring one from the zengm face editor.", 11)
            }
        }
        item {
            Card("Manager") {
                var name by remember { mutableStateOf(w.managerName) }
                OutlinedTextField(name, { name = dev.uem.em.core.typedName(it.take(30)); w.managerName = name }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Follow / unfollow a team (followed teams' matches appear on Home and in the Schedule). */
@Composable
fun FollowButton(vm: GameVm, w: World, team: Team) {
    if (w.isUserTeam(team.id)) return
    val on = team.id in w.followed
    Pill(if (on) "★ Following" else "☆ Follow", if (on) Ui.gold else Ui.card2, if (on) androidx.compose.ui.graphics.Color.Black else Ui.text) { if (on) w.followed.remove(team.id) else w.followed.add(team.id); vm.edit() }
}

/** Scouting line on a player's page. */
@Composable
fun ScoutLine(vm: GameVm, w: World, p: Player) {
    if (w.userOrg < 0 || w.isUserTeam(p.teamId)) return
    val k = Extras.knowledge(w, p)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Muted("Scouting knowledge $k% · potential ${Extras.potentialText(w, p)}", 12)
        if (k < 90) TextButton(onClick = { Extras.scout(w, p.id); vm.edit(); vm.toast = "Added to the scouting list" }) { Text(if (p.id in w.scoutQueue) "Being scouted" else "Scout", color = Ui.accent, fontSize = 12.sp) }
    }
}

/** Database editor: rename a player or team, change a player's ability and position. */
@Composable
fun EditPlayerDialog(vm: GameVm, w: World, p: Player, onClose: () -> Unit) {
    val t = Catalogue.get(p.titleId)
    var handle by remember { mutableStateOf(p.handle) }
    var nat by remember { mutableStateOf(p.nat) }
    var role by remember { mutableIntStateOf(t.lineup.indexOf(p.mainRole).coerceAtLeast(0)) }
    var ca by remember { mutableFloatStateOf(p.ca.toFloat()) }
    var pa by remember { mutableFloatStateOf(p.pa.toFloat()) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Edit ${p.handle}") }, text = {
        Column {
            OutlinedTextField(handle, { handle = dev.uem.em.core.typedName(it.take(16)) }, label = { Text("Handle") }, singleLine = true)
            OutlinedTextField(nat, { nat = it.uppercase().take(2) }, label = { Text("Nationality (code)") }, singleLine = true)
            Tabs(t.lineupRoles.map { it.short }, role) { role = it }
            Text("Current ability ${dev.uem.em.sim.Scale.text(ca.toDouble())}", color = Ui.text)
            Slider(value = ca, onValueChange = { ca = it }, valueRange = 30f..95f)
            Text("Potential ${dev.uem.em.sim.Scale.text(maxOf(pa, ca).toDouble())}", color = Ui.text)
            Slider(value = pa, onValueChange = { pa = it }, valueRange = 30f..99f)
        }
    }, confirmButton = {
        TextButton(onClick = {
            if (handle != p.handle && dev.uem.em.mgmt.ClubHonours.reserved(w,p,handle)) {
                vm.toast="This organisation has retired that handle."
                return@TextButton
            }
            // A real player keeps their photo under a new handle (photos are found by the handle).
            val photo = Pics.player(p)
            p.handle = handle.ifBlank { p.handle }
            if (photo != null && Pics.player(p) == null) w.images["player:${p.id}"] = photo
            if (dev.uem.em.data.GameData.countries.containsKey(nat)) p.nat = nat
            val newRole = t.lineup[role]
            if (newRole != p.mainRole) p.roles = listOf(newRole, p.mainRole)
            val delta = (ca - p.ca) / 0.66
            for (i in 0 until Attrs.COUNT) if (Attrs.ALL[i].group != AttrGroup.Development) p.attrs[i] = clamp(p.attrs[i] + delta, 1.0, 99.0)
            p.attrVersion++
            p.ca = Ratings.computeCA(p, t)
            p.pa = maxOf(p.ca, pa.toDouble())
            Links.forget()
            vm.edit()
            onClose()
        }) { Text("Save", color = Ui.accent) }
    }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel", color = Ui.muted) } })
}

@Composable
fun EditTeamDialog(vm: GameVm, w: World, team: Team, onClose: () -> Unit) {
    var name by remember { mutableStateOf(team.name) }
    var short by remember { mutableStateOf(team.short) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Edit ${team.name}") }, text = {
        Column {
            OutlinedTextField(name, { name = dev.uem.em.core.typedName(it.take(30)) }, label = { Text("Name") }, singleLine = true)
            OutlinedTextField(short, { short = dev.uem.em.core.typedName(it.uppercase().take(6)) }, label = { Text("Short name") }, singleLine = true)
        }
    }, confirmButton = { TextButton(onClick = { team.name = name.ifBlank { team.name }; team.short = short.ifBlank { team.short }
        dev.uem.em.mgmt.Amateur.clubOf(w, team)?.let { (si, ci) -> w.amScenes[si].clubs[ci].let { it.name = team.name; it.short = team.short } }; Links.forget(); vm.edit(); onClose() }) { Text("Save", color = Ui.accent) } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel", color = Ui.muted) } })
}

/** What the schedule opens with next: 0 your teams, 1 the ones you follow, 2 all teams of a game. */
object ScheduleMode { var scope = 0 }

/** Followed teams on Home: the dozen that play next (or played last); the schedule has all of them. */
@Composable
fun FollowedCard(vm: GameVm, w: World) {
    if (w.followed.isEmpty()) return
    val shown = 12
    val rows = remember(vm.version, w.followed.size) {
        Follow.lines(w, w.followed).entries.map { (tid, l) -> Triple(tid, l.results.firstOrNull(), l.next) }
            .sortedWith(compareBy<Triple<Int, dev.uem.em.model.Fixture?, dev.uem.em.model.Fixture?>> { it.third?.day ?: Int.MAX_VALUE }.thenByDescending { it.second?.day ?: 0 })
    }
    Card(if (rows.size > shown) "Following · ${rows.size}" else "Following", right = {
        CardLink(if (rows.size > shown) "All matches" else "Schedule") { ScheduleMode.scope = 1; vm.go(Screen.Schedule) }
    }) {
        for ((tid, last, next) in rows.take(shown)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TeamChip(w, tid, vm, 18.dp)
                    Muted(listOfNotNull(last?.let { "last: ${if (dev.uem.em.mgmt.Spoilers.hidden(w, it.id)) "covered" else if (it.winner == tid) "W" else "L"} ${if (dev.uem.em.mgmt.Spoilers.hidden(w, it.id)) "" else if (it.a == tid) "${it.scoreA}-${it.scoreB}" else "${it.scoreB}-${it.scoreA}"} vs ${w.teams[if (it.a == tid) it.b else it.a].short}" }, next?.let { "next: ${Dates.short(it.day)} vs ${w.teams[if (it.a == tid) it.b else it.a].short}" }).joinToString(" · "), 11, listOfNotNull(last, next).map { if (it.a == tid) it.b else it.a })
                }
            }
        }
    }
}


/** Export the database to a spreadsheet, edit it (Google Sheets, Excel), import it back. */
@Composable
fun DatabaseEditorCard(vm: GameVm, w: World) {
    var forNew by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri -> if (uri != null) vm.exportDatabase(uri) }
    val importer = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importDatabase(uri, forNew) }
    Card("Database editor") {
        Note("Export every player, team, organisation, league, competition, staff member and character picture to a spreadsheet. Open it in Google Sheets (File → Import → Upload) or Excel, fill in what is missing — names, IGNs, nationalities, dates of birth, roles, attributes, potential, teams, picture links — then download it as .xlsx and import it here. Every value is checked; problems are listed.", 11)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { exporter.launch("esports-manager-database-S${w.season}.xlsx") }) { Text("Export spreadsheet…", color = Ui.accent) }
            TextButton(onClick = { importer.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "*/*")) }) { Text("Import edited file…", color = Ui.accent) }
        }
        Tabs(listOf("Apply to this save and new games", "This save only"), if (forNew) 0 else 1) { forNew = it == 0 }
        if (vm.hasDatabaseEdits()) Row(verticalAlignment = Alignment.CenterVertically) {
            Note("New real-world games use your edited database.", 11)
            TextButton(onClick = { vm.clearDatabaseEdits() }) { Text("Use the original", color = Ui.muted, fontSize = 12.sp) }
        }
        vm.dbReport?.let { r ->
            Gap(4)
            Text("Last import: " + r.text(), color = if (r.errors.isEmpty()) Ui.win else Ui.gold, fontSize = 12.sp)
            for (e in r.errors.take(12)) Muted("• $e", 10)
            if (r.errors.size > 12) Muted("… and ${r.errors.size - 12} more", 10)
            for (n in r.notes.take(5)) Muted("• $n", 10)
        }
    }
}

/** Theme and the first-career tips. */
@Composable
fun AppearanceCard(vm: GameVm) {
    Card("Appearance") {
        Instructions("Dark suits the broadcast-style 2D matches; light is easier to read outdoors. Follow phone switches with the phone's setting.", 11)
        val modes = listOf("dark", "light", "system")
        Tabs(listOf("Dark", "Light", "Follow phone"), modes.indexOf(vm.themeMode).coerceAtLeast(0)) { vm.setTheme(modes[it]) }
        Gap(4)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Instructions("Tips for a new career on Home", 12)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.resetTips(); vm.toast = "Tips will show on Home again" }) { Text("Show tips again", color = Ui.accent) }
        }
    }
}


/**
 * Save old box scores (like Basketball GM): for each kind of event keep its box scores for good (All), only this
 * season (None) or a number of past seasons (Custom); your and followed teams' games can be kept longer; 2D replays
 * have their own setting. Applied at each season's end, or now.
 */
@Composable
internal fun BoxScoreSettings(vm: GameVm, w: World) {
    val kinds = dev.uem.em.game.BoxRetention.KINDS + dev.uem.em.game.BoxRetention.REPLAYS
    var bytes by remember { mutableStateOf(-1L) }
    LaunchedEffect(vm.version) { bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vm.boxBytes() } }
    Card("Save old box scores") {
        Instructions("Per-game box scores (and the 2D replays of matches you watched) are kept on the phone beside the save, in weekly files" +
            (if (bytes >= 0) " (now %.1f MB)".format(bytes / 1_048_576.0) else "") +
            ". Results, tables, statistics, awards and history always stay; only the per-game pages of older matches go. Applied each New Year, or now. Deleting cannot be undone.", 11)
        Gap(6)
        for (k in kinds) {
            val v = dev.uem.em.game.BoxRetention.keep(w, k.key)
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text(k.label, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Muted(k.note, 10)
                val mode = when { v == dev.uem.em.game.BoxRetention.ALL -> 0; v == 0 -> 1; else -> 2 }
                Tabs(listOf("All", "None", "Custom"), mode) { i ->
                    w.boxKeep[k.key] = when (i) { 0 -> dev.uem.em.game.BoxRetention.ALL; 1 -> 0; else -> if (v > 0) v else 2 }
                    vm.edit()
                }
                // Custom: how many past seasons, on a line of its own (the choices fill the width).
                if (mode == 2) Row(Modifier.padding(start = 12.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("−") { w.boxKeep[k.key] = (v - 1).coerceAtLeast(1); vm.edit() }
                    Text("$v past season${if (v == 1) "" else "s"}", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, modifier = Modifier.padding(end = 6.dp, bottom = 6.dp))
                    Pill("+") { w.boxKeep[k.key] = (v + 1).coerceAtMost(50); vm.edit() }
                }
                Muted(when { v == dev.uem.em.game.BoxRetention.ALL -> "Kept for good"; v == 0 -> "Only this season's (removed when it ends)"; else -> "This season's and the past $v" }, 10)
            }
        }
        Gap(4)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("Apply now", Ui.accent, androidx.compose.ui.graphics.Color.White) { vm.applyBoxRetention() }
            Pill("Keep everything") { for (k in dev.uem.em.game.BoxRetention.KINDS) w.boxKeep[k.key] = dev.uem.em.game.BoxRetention.ALL; vm.edit() }
        }
    }
}

/**
 * AI pictures (optional): the player's own OpenAI or Google Gemini key draws pictures of their own for fictional
 * characters, items, runes, spells, neutral objectives and guns that have no official art (see AiArt); without one
 * they show the painted pictures that come with the game (see ArtPool).
 */
@Composable
internal fun AiPicturesCard(vm: GameVm, w: World) {
    var key by remember { mutableStateOf(vm.aiKey) }
    var model by remember { mutableStateOf(vm.aiModel) }
    val missing = remember(vm.aiKinds, dev.uem.em.ui.AiArt.revision, vm.version) { AiArt.missing(w, vm.aiKinds).size }
    val stored = remember(AiArt.revision) { AiArt.stored() }
    Card("AI pictures (optional)") {
        Instructions("Fictional characters, items, runes, spells, objectives, guns, players and clubs show painted pictures that come with the game (drawn once with open image models; similar ones share a picture). With your own key for an image model, each fictional character, item, rune, spell, objective or gun can get a picture of its own instead: drawn once, kept on the phone (about 20 KB each), shown everywhere. It costs a few cents per picture on your account with the provider. Only the fictional entity's name and game details are sent; the key stays on this phone.", 11)
        Gap(6)
        val providers = listOf("off" to "Off", "openai" to "OpenAI", "gemini" to "Google Gemini")
        Tabs(providers.map { it.second }, providers.indexOfFirst { it.first == vm.aiProvider }.coerceAtLeast(0)) { vm.setAi(provider = providers[it].first) }
        if (vm.aiProvider != "off") {
            Gap(6)
            var help by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            TextButton(onClick = { help = !help }) { Text(if (help) "Hide: how to get a key" else "How to get a key (step by step)", color = Ui.accent) }
            if (help) Muted(if (vm.aiProvider == "openai")
                "1. On a browser, go to platform.openai.com and sign in or create an account. This is the developer platform: a ChatGPT Plus subscription does not include it.\n" +
                "2. Settings → Billing: add a card and buy a little credit (5 dollars draws hundreds of low-quality pictures).\n" +
                "3. Image models may ask you to verify your organisation once: Settings → Organization → General → Verify (an ID check).\n" +
                "4. API keys → Create new secret key → copy it (it starts with sk- and is shown only once).\n" +
                "5. Paste it below, tap Save key and model, keep Low quality, and draw.\n" +
                "Tip: Settings → Limits sets a monthly spending cap. Model: gpt-image-1 (default) or gpt-image-1-mini (cheaper)."
            else
                "1. On a browser, go to aistudio.google.com and sign in with a Google account.\n" +
                "2. Get API key → Create API key (this makes a Google Cloud project for it).\n" +
                "3. Image generation needs billing on that project: next to the key, Set up billing (a Google Cloud billing account with a card); the free tier may not draw images.\n" +
                "4. Copy the key (it starts with AIza).\n" +
                "5. Paste it below, tap Save key and model, and draw.\n" +
                "Tip: in Google Cloud → Billing → Budgets & alerts, set a budget. Model: gemini-2.5-flash-image (default).", 11)
            androidx.compose.material3.OutlinedTextField(key, { key = it }, label = { Text("API key") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            androidx.compose.material3.OutlinedTextField(model, { model = it }, label = { Text("Model (blank: default)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (vm.aiProvider == "openai") {
                Gap(4)
                Tabs(listOf("Low quality", "Medium", "High"), listOf("low", "medium", "high").indexOf(vm.aiQuality).coerceAtLeast(0)) { vm.setAi(quality = listOf("low", "medium", "high")[it]) }
            }
            TextButton(onClick = { vm.setAi(key = key, model = model) }) { Text("Save key and model", color = Ui.accent) }
            Gap(4)
            Text("Draw pictures for", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            androidx.compose.foundation.layout.FlowRow {
                for ((k, label) in AiArt.KINDS) Pill(label, if (k in vm.aiKinds) Ui.accent else Ui.card2, if (k in vm.aiKinds) androidx.compose.ui.graphics.Color.White else Ui.text) {
                    vm.setAi(kinds = if (k in vm.aiKinds) vm.aiKinds - k else vm.aiKinds + k)
                }
            }
            val per = AiArt.costPer(vm.aiProvider, model, vm.aiQuality)
            Instructions("$missing without a picture of their own · about \$${"%.3f".format(per)} each" + (if (missing > 0) " (all: about \$${"%.2f".format(per * missing)})" else ""), 11)
            Row {
                // (The first number that covers all of them is the last button.)
                val steps = listOf(10, 50, 500)
                for ((i, n) in steps.withIndex()) if (missing > (if (i == 0) 0 else steps[i - 1])) TextButton(onClick = { vm.setAi(key = key, model = model); vm.generateAiArt(n) }, enabled = key.isNotBlank()) { Text(if (n >= missing) "Draw all ($missing)" else "Draw $n", color = Ui.accent) }
            }
        }
        if (stored.first > 0) {
            Instructions("${stored.first} AI pictures kept (%.1f MB).".format(stored.second / 1_048_576.0), 11)
            TextButton(onClick = { vm.clearAiArt() }) { Text("Remove AI pictures", color = Ui.muted) }
        }
    }
}
