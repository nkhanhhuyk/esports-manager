package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.model.Fixture
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** The day the rosters of the real leagues were read ("as_of" of `rosters.json`; RealDataTest compares the two). */
internal const val ROSTERS_OF = "3 December 2026"

/** Primary action button (filled accent). */
@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, container: Color = Ui.accent, content: Color = Color.White, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier, colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = if (arena && container == Ui.accent && content == Color.White) Ui.onAccent else content), shape = if (arena) Ui.shape else RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
        if (icon != null) { Icon(icon, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

/** Secondary action button (outlined). */
@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, color: Color = Ui.text, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, shape = if (arena) Ui.shape else RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.35f)), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun StartScreen(vm: GameVm) {
    var name by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("Career") }
    var fictional by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var saves by remember(vm.slot, vm.unsaved, vm.busy) { mutableStateOf(vm.saves()) }
    CareerLibrary(play = {
        if (!arena) item {
            Column(Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(20.dp)).background(Ui.hero).padding(horizontal = 20.dp, vertical = 24.dp)) {
                Text("ESPORTS", color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = 4.sp)
                Text("MANAGER", color = Color.White, fontWeight = FontWeight.Black, fontSize = 32.sp, letterSpacing = 2.sp)
                Gap(6)
                Text("Seven games · real teams and players · live 2D matches", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Gap(12)
                Row(Modifier.horizontalScroll(rememberScrollState())) { for (id in Catalogue.IDS) TitleTag(id) }
            }
        }
        // The last crash, if the app closed on an error: copy it to report it.
        CrashLog.read()?.let { crash ->
            item(key = "crash") {
                var shown by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
                if (shown) Card("The app closed unexpectedly last time") {
                    Note("If it happens again, copy this and send it so it can be fixed.", 12)
                    Gap(6)
                    CopyableError(crash)
                    TextButton(onClick = { CrashLog.clear(); shown = false }) { Text("Dismiss", color = Ui.muted) }
                }
            }
        }
        // No career open (the app was closed, or closed on an error): the save open last, one tap away.
        if (vm.world == null && vm.busy == null) saves.firstOrNull { it.slot == vm.lastSlot() }?.let { last ->
            item(key = "last") {
                Card("Continue your career") {
                    Text(last.name, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (last.season > 0) Muted("Season ${last.season} · ${Dates.format(last.day)}", 12)
                    Gap(10)
                    PrimaryButton("Continue", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) { vm.load(last.slot) }
                }
            }
        }
        vm.world?.let { cur ->
            item {
                Card("Continue your career") {
                    Text(cur.name, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Muted("Season ${cur.season} · ${Dates.format(cur.day)}${if (vm.unsaved) " · unsaved changes" else ""}", 12)
                    Gap(10)
                    PrimaryButton("Back to the game", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) { vm.tab(Screen.Home) }
                    Gap(6)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Save", Icons.Rounded.Done, Modifier.weight(1f)) { vm.save(); saves = vm.saves() }
                        SecondaryButton("Save as…", Icons.Rounded.Add, Modifier.weight(1f)) { vm.saveAsOpen = true }
                    }
                }
            }
        }
    }, create = {
        if (arena) item {
            val importer = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importSave(uri) { saves = vm.saves() } }
            Card("Compare a career") {
                Text("Export a save from Esports Manager and open a copy here. Progress stays separate.", color = Ui.muted, fontSize = 13.sp)
                Gap(8)
                SecondaryButton("Import a save", Icons.Rounded.Add, Modifier.fillMaxWidth()) { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
            }
        }
        item {
            Card("New career") {
                OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, label = { Text("Save name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Gap()
                Tabs(listOf("Real world", "Fictional world"), if (fictional) 1 else 0) { fictional = it == 1 }
                Gap(6)
                if (!fictional) Note("Real leagues, teams and players of LoL, Valorant, CS2, Dota 2 and MLBB as of $ROSTERS_OF, second leagues and academies included. Wild Rift has the last rosters that could be found (early 2021, marked historical). The professional teams and players of Honor of Kings are fictional: no current verified source could be used. Team and player pages show what is verified, estimated or generated.")
                else Note("Every league, organisation, team, player and coach is generated, with generated crests and faces. The seven games, their characters, maps, patches and the competition calendar stay the same.")
                Gap(10)
                PrimaryButton("Generate world", Icons.Rounded.Add, Modifier.fillMaxWidth()) { vm.newGame(name, fictional) }
            }
        }
    }, archive = {
        if (arena) item { SectionLabel("Arena saves on this phone (${saves.size})") } else item {
            val importer = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importSave(uri) { saves = vm.saves() } }
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Saves on this phone (${saves.size})", Modifier.weight(1f))
                CardLink("Import a save") { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
            }
            Text("Import checks a save exported from this or another phone before adding it; nothing is overwritten.", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 18.dp))
            Gap(4)
        }
        if (saves.isEmpty()) item { Card { EmptyNote("No saves yet: generate a world above.") } }
        items(saves, key = { it.slot }) { s ->
            var renaming by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            var deleting by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            val open = s.slot == vm.slot && vm.world != null
            var recovery by remember(s.slot) { mutableStateOf(false) }
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(if (open) Ui.accentSoft else Ui.card2, CircleShape), contentAlignment = Alignment.Center) {
                        Text(s.name.take(1).uppercase(), color = if (open) Ui.accent else Ui.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    HGap(12)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, color = Ui.text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (open) { HGap(6); Tag("OPEN", Ui.accentSoft, Ui.accent) }
                        }
                        if (s.career.isNotBlank() || s.club.isNotBlank()) Text(listOf(s.club, s.career).filter { it.isNotBlank() }.distinct().joinToString(" · "), color = Ui.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Muted((if (s.season > 0) "Season ${s.season} · ${Dates.format(s.day)} · " else "") + "saved ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(s.modified))} · ${if (s.bytes >= 1_048_576) "${s.bytes / 1_048_576} MB" else "${s.bytes / 1024} KB"}", 11)
                    }
                    HGap(8)
                    PrimaryButton("Load") { vm.load(s.slot) }
                }
                Row {
                    TextButton(onClick = { renaming = true }) { Text("Rename", color = Ui.muted) }
                    TextButton(onClick = { recovery=!recovery }) { Text("Backups",color=Ui.accent) }
                    TextButton(onClick = { deleting = true }) { Text("Delete", color = Ui.loss) }
                }
                if (recovery) {
                    val backups=remember(s.slot,s.modified) { vm.store.history(s.slot) }
                    Note("Up to three previous saves. Recovery creates a separate career using available box scores. Save current changes first.")
                    if (backups.isEmpty()) Note("No previous saves yet.")
                    for ((generation,modified) in backups) {
                        val stamp=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(modified))
                        TextButton(enabled=vm.busy==null && vm.sim==null && !vm.unsaved,
                            onClick={ vm.load(s.slot,generation) }) { Text("Recover copy · $stamp", color=Ui.accent) }
                    }
                    vm.store.lastLoad?.takeIf { it.slot==s.slot }?.let { last ->
                        Muted("Last load · "+last.source+" · "+last.problems.size+" integrity warnings")
                        for (problem in last.problems) LinkedText(problem)
                    }
                }
            }
            if (renaming) {
                var label by remember { mutableStateOf(s.name) }
                androidx.compose.material3.AlertDialog(onDismissRequest = { renaming = false }, containerColor = Ui.card2,
                    confirmButton = { TextButton(onClick = { vm.renameSave(s.slot, label.ifBlank { s.name }); renaming = false; saves = vm.saves() }) { Text("Rename", color = Ui.accent) } },
                    dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel", color = Ui.muted) } },
                    title = { Text("Rename save") },
                    text = { OutlinedTextField(value = label, onValueChange = { label = it.take(40) }, singleLine = true) })
            }
            if (deleting) androidx.compose.material3.AlertDialog(onDismissRequest = { deleting = false }, containerColor = Ui.card2,
                confirmButton = { TextButton(onClick = { vm.store.delete(s.slot); deleting = false; saves = vm.saves() }) { Text("Delete", color = Ui.loss) } },
                dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel", color = Ui.muted) } },
                title = { Text("Delete ${s.name}?") },
                text = { Text("This save file is removed from the phone. Other save files of the same career are not affected.") })
        }
        item {
            var online by remember { mutableStateOf(Pics.online) }
            val stored = remember(vm.busy) { PictureStore.count() to PictureStore.bytes() }
            SectionLabel("Settings")
            Card("Pictures") {
                Note("Download every picture the game knows — characters, weapons, team and league logos, player photos, all country flags and your database-editor links — into the app for good. They show without internet. A full download can take a few hundred MB and a quarter of an hour.", 11)
                Gap(4)
                Muted("Stored now: ${stored.first} pictures (${stored.second / (1024 * 1024)} MB)", 11)
                val missed = remember(vm.busy) { PictureStore.missedLines() }
                if (missed.isNotEmpty()) { Gap(4); Muted("The last download missed some; the game shows drawings for them:", 11); for (line in missed) Muted("• $line", 11) }
                Gap(8)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton("Download all pictures", Icons.Rounded.Refresh) { vm.downloadAllPictures() }
                    HGap(8)
                    TextButton(onClick = { PictureStore.clear(); vm.toast = "Stored pictures deleted" }) { Text("Delete stored", color = Ui.muted) }
                }
                Tabs(listOf("Load pictures online", "Game art only"), if (online) 0 else 1) { online = it == 0; Pics.online = online; vm.setPicturesOnline(online) }
            }
            Card("Performance") { SpeedSetting(vm) }
            PerfLogCard(vm)
            AppearanceCard(vm)
        }
    })
}

/**
 * Spectator mode: pick the teams to follow, game by game (like choosing a club, but any number of teams). The
 * followed teams get the schedule strip and the quick switcher while simulating; more can be followed later.
 */
@Composable
fun SpectatorPickScreen(vm: GameVm, w: World) {
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.titles.firstOrNull() ?: "lol") }
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val picked = remember { androidx.compose.runtime.mutableStateListOf<Int>().apply { addAll(w.followed) } }
    val teams = remember(title, query) {
        val q = query.trim().lowercase()
        w.teams.filter { it.titleId == title && it.active && it.nationalOf.isEmpty() && (q.isEmpty() || it.name.lowercase().contains(q) || it.short.lowercase().contains(q)) }
            .sortedWith(compareBy<dev.uem.em.model.Team> { t -> if (t.kind.isNotEmpty()) 9 else if (t.parentId >= 0) 5 else w.leagues.getOrNull(t.leagueId)?.tier ?: 4 }
                .thenBy { t -> w.leagues.getOrNull(t.leagueId)?.name ?: "~" }.thenByDescending { it.elo })
    }
    Workbench("Follow teams", Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), preview = {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp)) {
            Text("SPECTATOR MODE", color = Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Choose the teams to follow", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Note("Pick as many as you like in every game. Followed teams get the schedule strip and the quick switcher while the days simulate; you can follow more from any team page later.", 12)
            Gap(6)
            OutlinedTextField(value = query, onValueChange = { query = it.take(30) }, singleLine = true, placeholder = { Text("Search teams") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, modifier = Modifier.fillMaxWidth())
        }
        Tabs(w.titles.map { id -> Catalogue.get(id).short + (picked.count { w.teams[it].titleId == id }.takeIf { it > 0 }?.let { " ($it)" } ?: "") }, w.titles.indexOf(title).coerceAtLeast(0)) { title = w.titles[it] }
    }) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 8.dp)) {
            var lastGroup = ""
            for (t in teams) {
                val group = if (t.kind.isNotEmpty()) "Development circuits" else if (t.parentId >= 0) "Academies" else w.leagues.getOrNull(t.leagueId)?.name ?: "Without a league"
                if (group != lastGroup) { lastGroup = group; item(key = "h$group") { SectionLabel(group) } }
                item(key = t.id) {
                    val on = t.id in picked
                    Row(Modifier.fillMaxWidth().clickable { if (on) picked.remove(t.id) else picked.add(t.id) }.padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TeamPic(t, 34.dp)
                        HGap(10)
                        Column(Modifier.weight(1f)) {
                            Text(t.name, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Muted("${t.region} · Elo ${t.elo.toInt()}", 11)
                        }
                        androidx.compose.material3.Checkbox(checked = on, onCheckedChange = { if (it) picked.add(t.id) else picked.remove(t.id) })
                    }
                }
            }
            if (teams.isEmpty()) item { Card { EmptyNote("No team matches.") } }
        }
        Row(Modifier.fillMaxWidth().background(Ui.card).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.pickingSpectator = false }) { Text("Back", color = Ui.muted) }
            Column(Modifier.weight(1f)) {
                Text("${picked.size} team${if (picked.size == 1) "" else "s"} followed", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                if (picked.isEmpty()) Note("None picked: the strongest team of each game is followed", 10)
            }
            PrimaryButton("Start") { vm.chooseSpectator(picked.toList()) }
        }
    }
}

@Composable
fun PickOrgScreen(vm: GameVm, w: World) {
    if (vm.pickingSpectator) { SpectatorPickScreen(vm, w); return }
    if (vm.pickingAmateur) { AmateurPickScreen(vm, w); return }
    if (vm.founding) { FoundClubScreen(vm, w); return }
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>("lol") }
    val role = vm.pickRole
    val orgs = remember(title) {
        w.orgs.filter { o -> o.teams.any { w.teams[it].active && (title == null || w.teams[it].titleId == title) } }
            // Clubs in a professional league first: teams of the past are real too, but they play amateur leagues now.
            .sortedWith(compareByDescending<dev.uem.em.model.Org> { o -> o.real && o.teams.any { w.teams[it].active && w.teams[it].leagueId >= 0 } }.thenByDescending { it.real }.thenByDescending { it.rep })
    }
    Workbench("Club selection", Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), preview = {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp)) {
            Text("STEP 1 OF 2", color = Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Choose your job", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        }
        val ids = dev.uem.em.mgmt.Roles.IDS
        Tabs(listOf("Coach & GM", "Head coach", "General manager", "Sporting director", "Owner", "Commissioner"), ids.indexOf(role)) { vm.pickRole = ids[it] }
        Column(Modifier.padding(horizontal = 18.dp)) {
            Text(dev.uem.em.mgmt.Roles.LABEL[role]!!, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Muted(dev.uem.em.mgmt.Roles.DESC[role]!! + if (!dev.uem.em.mgmt.Roles.hasBoard(role)) "" else " The board judges your results.", 12)
            Gap(14)
            Text("STEP 2 OF 2", color = Ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Choose your organisation", color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Muted(if (w.fictional) "By reputation" else "Real organisations first, by reputation")
            Gap(8)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ui.hero).clickable { vm.pickingSpectator = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.PlayArrow, Color.White, 40.dp)
                HGap(12)
                Column(Modifier.weight(1f)) {
                    Text("Spectator mode", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("No club to manage: follow any teams, watch any match live on the 2D map, browse the whole world.", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White)
            }
            Gap(8)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ui.card2).clickable { vm.openFounding() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Home, Ui.accent, 40.dp)
                HGap(12)
                Column(Modifier.weight(1f)) {
                    Text("Found your own club", color = Ui.text, fontWeight = FontWeight.Bold)
                    Text("Your name, your crest, your colours, and a first five of friends in your country's amateur league.", color = Ui.muted, fontSize = 12.sp)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
            }
            Gap(8)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ui.card2).clickable { vm.chooseAmateur() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Person, Ui.accent, 40.dp)
                HGap(12)
                Column(Modifier.weight(1f)) {
                    Text("Amateur clubs", color = Ui.text, fontWeight = FontWeight.Bold)
                    Text("Start at the bottom: a team of the past (SK Telecom T1, Moscow Five) or a club of your home town, and climb to the world championship.", color = Ui.muted, fontSize = 12.sp)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
            }
        }
        Gap(4)
        Tabs(listOf("All") + Catalogue.IDS.map { Catalogue.get(it).short }, if (title == null) 0 else Catalogue.IDS.indexOf(title) + 1) { i -> title = if (i == 0) null else Catalogue.IDS[i - 1] }
    }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(orgs, key = { it.id }) { o ->
                val teams = o.teams.map { w.teams[it] }.filter { it.active }
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OrgPic(w, o, 44.dp)
                        HGap(12)
                        Column(Modifier.weight(1f)) {
                            Text(o.name, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Gap(2)
                            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                            androidx.compose.foundation.layout.FlowRow { for (t in teams.distinctBy { it.titleId }) TitleTag(t.titleId) }
                            Gap(2)
                            val main = teams.filter { it.parentId < 0 }
                            Muted((main.map { t ->
                                when { t.leagueId >= 0 -> w.leagues[t.leagueId].short; t.kind == "amateur" -> "amateur club"; t.kind == "collegiate" -> "university team"; else -> "no league" }
                            } + listOfNotNull((teams.size - main.size).takeIf { it > 0 }?.let { count(it, "second team") })).joinToString(" · "), 11)
                            Muted("Reputation ${o.rep.roundToInt()} · balance ${formatMoney(o.balance)}", 11)
                        }
                        HGap(8)
                        PrimaryButton("Manage") { vm.chooseOrg(o.id, role) }
                    }
                }
            }
        }
    }
}

/** The next fixture of one of your teams (today first), or null. */
internal fun nextUserFixture(w: World): Fixture? =
    dev.uem.em.game.Advance.userFixtureDue(w) ?: Follow.upcoming(w, 1) { w.isMine(it) }.firstOrNull()

internal fun whenText(w: World, day: Int): String {
    val d = day - w.day
    return when { d <= 0 -> "Today"; d == 1 -> "Tomorrow"; else -> "In $d days · ${Dates.short(day)}" }
}

/** Big next-match card: both teams, when, and what to do (play live, prepare, simulate). */
/** What the weeks between the season's end and New Year are for. */
internal fun offSeasonText(w: World): String =
    "Every roster stays as it is until the year ends. Contracts end on 31 December. On 1 January the ${w.season + 1} season and the transfer window begin" +
        (if (w.day < dev.uem.em.mgmt.OpenCups.finalDay(Dates.year(w.day))) "; the national open cups are played in December." else ".")

@Composable
private fun NextMatchHero(vm: GameVm, w: World) {
    val f = nextUserFixture(w)
    val due = f != null && f.day <= w.day + 1
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(if (arena) Ui.shape else RoundedCornerShape(20.dp)).background(if (due) Ui.heroGold else Ui.hero).arenaLines()
            .border(1.dp, Color.White.copy(alpha = 0.08f), if (arena) Ui.shape else RoundedCornerShape(20.dp)).padding(if (arena) 12.dp else 16.dp),
    ) {
        if (f == null && dev.uem.em.comp.Season.over(w)) {
            Text("THE ${w.season} SEASON IS OVER", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Gap(4)
            Text(offSeasonText(w), color = Color.White, fontSize = 13.sp)
            MyCups(vm, w)
            Gap(10)
            PrimaryButton("Go to 1 January", Icons.Rounded.PlayArrow, container = if (arena) sea else Color.White, content = Color(0xFF111827)) { vm.advance(GameVm.Span.SEASON_END) }
            return@Column
        }
        if (f == null) {
            Text("NO MATCH SCHEDULED", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Gap(4)
            Text("Your teams have no fixture yet. Continue the calendar to the next event, or check the road to qualify.", color = Color.White, fontSize = 13.sp)
            Gap(10)
            PrimaryButton("Continue", Icons.Rounded.PlayArrow, container = if (arena) sea else Color.White, content = Color(0xFF111827)) { vm.advance(GameVm.Span.NEXT_MATCH) }
            return@Column
        }
        val mine = if (w.isMine(f.a)) f.a else f.b
        val comp = w.comps[f.compId]
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (due) (if (f.day <= w.day) "MATCH DAY · TODAY" else "MATCH DAY · TOMORROW") else "NEXT MATCH", color = if (arena) sea else if (due) Ui.DARK.gold else Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            TitleTag(w.teams[mine].titleId)
        }
        Text(comp.name, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { vm.go(Screen.Comp(comp.id)) })
        Gap(12)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HeroTeam(vm, w, f.a, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                Text("VS", color = if (arena) sea else Color.White, fontSize = if (arena) 26.sp else 20.sp, fontWeight = FontWeight.Black)
                Text("Bo${f.bestOf}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }
            HeroTeam(vm, w, f.b, Modifier.weight(1f))
        }
        Gap(10)
        Text(whenText(w, f.day), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Gap(12)
        val coach = dev.uem.em.mgmt.NationalJobs.mayPlay(w, f)
        val pp = dev.uem.em.mgmt.Prep.planFor(w, f.id, mine)
        if (due) {
            PrimaryButton(if (coach) "Play live" else "Watch live", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(), container = if (arena) sea else Color.White, content = Color(0xFF111827)) { vm.startLive(f.id) }
            Gap(6)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Prepare", Icons.Rounded.Create, Modifier.weight(1f), Color.White) { vm.go(Screen.Prepare(f.id)) }
                SecondaryButton("Simulate", Icons.Rounded.Refresh, Modifier.weight(1f), Color.White) { vm.advance(GameVm.Span.DAY) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Go to match day", Icons.Rounded.PlayArrow, Modifier.weight(1f), container = if (arena) sea else Color.White, content = Color(0xFF111827)) { vm.advance(GameVm.Span.NEXT_MATCH) }
                SecondaryButton("Prepare", Icons.Rounded.Create, Modifier.weight(1f), Color.White) { vm.go(Screen.Prepare(f.id)) }
            }
        }
        Gap(8)
        Text(
            "Plan: " + (pp?.let { dev.uem.em.mgmt.Prep.LABEL[it.emphasis] } ?: "none yet") + " · " +
                (if (coach) "Live: you draft (or veto maps) and watch each game on the 2D map." else "Your head coach drafts and plays; you watch from the box on the 2D map."),
            color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp,
        )
    }
}

@Composable
private fun HeroTeam(vm: GameVm, w: World, id: Int, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = id >= 0) { vm.go(Screen.Team(id)) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val t = w.teams.getOrNull(id)
        if (t != null) TeamPic(t, if (arena) 48.dp else 56.dp) else Box(Modifier.size(56.dp).background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("?", color = Color.White, fontSize = 22.sp) }
        Gap(6)
        Text(t?.name ?: "TBD", color = if (t != null && w.isMine(id)) Ui.DARK.gold else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (t != null) Text("Elo ${t.elo.toInt()}", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
    }
}

private class Shortcut(val label: String, val icon: ImageVector, val screen: Screen, val badge: Int = 0, val tint: Color = Ui.accent)

/** One row of the screens a manager opens most. */
@Composable
internal fun QuickActions(vm: GameVm, w: World, spectator: Boolean = false) {
    val unread = w.inbox.count { !it.read }
    val items = if (spectator) listOf(
        Shortcut("Watch", Icons.Rounded.PlayArrow, Screen.Watch, tint = Ui.red), Shortcut("Events", Icons.Rounded.Star, Screen.Comps, tint = Ui.gold),
        Shortcut("Teams", Icons.Rounded.AccountCircle, Screen.Teams), Shortcut("Players", Icons.Rounded.Face, Screen.Players, tint = Ui.accent2),
        Shortcut("Schedule", Icons.Rounded.DateRange, Screen.Schedule, tint = Ui.gold), Shortcut("Stats", Icons.AutoMirrored.Rounded.List, Screen.Stats, tint = Ui.win),
        Shortcut("Social", Icons.Rounded.ThumbUp, Screen.Social, tint = Ui.accent2), Shortcut("Rankings", Icons.Rounded.Star, Screen.Rankings, tint = Ui.gold),
    ) else listOf(
        Shortcut("Squad", Icons.Rounded.Person, Screen.Squad), Shortcut("Market", Icons.Rounded.ShoppingCart, Screen.Market, tint = Ui.win),
        Shortcut("Inbox", Icons.Rounded.Email, Screen.Inbox, unread, Ui.accent2), Shortcut("Schedule", Icons.Rounded.DateRange, Screen.Schedule, tint = Ui.gold),
        Shortcut("Finances", Icons.Rounded.Build, Screen.Finances, tint = Ui.win), Shortcut("Matches", Icons.Rounded.PlayArrow, Screen.Watch, tint = Ui.red),
        Shortcut("Social", Icons.Rounded.ThumbUp, Screen.Social, tint = Ui.accent2), Shortcut("Stats", Icons.AutoMirrored.Rounded.List, Screen.Stats, tint = Ui.gold),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    if (arena) {
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=6.dp).clip(Ui.shape).background(Ui.card)
            .horizontalScroll(rememberScrollState()).padding(horizontal=5.dp)) {
            for (s in items) Row(Modifier.clickable {vm.go(s.screen)}.padding(horizontal=10.dp,vertical=14.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(s.icon,null,tint=s.tint,modifier=Modifier.size(17.dp))
                HGap(6)
                Text(s.label,color=Ui.text,fontSize=13.sp,fontWeight=FontWeight.Bold)
                if(s.badge>0) { HGap(4); CountBubble(s.badge) }
            }
        }
        return@BoxWithConstraints
    }
    // Wide screens: the shortcuts share the whole width; phones: a row that scrolls sideways.
    val fill = maxWidth >= (items.size * 84 + 24).dp
    Row(Modifier.fillMaxWidth().let { if (fill) it else it.horizontalScroll(rememberScrollState()) }.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (s in items) Column(
            (if (fill) Modifier.weight(1f) else Modifier.width(76.dp)).clip(RoundedCornerShape(14.dp)).background(Ui.card).border(1.dp, Ui.line.copy(alpha = 0.7f), RoundedCornerShape(14.dp)).clickable { vm.go(s.screen) }.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                IconBadge(s.icon, s.tint, 38.dp)
                if (s.badge > 0) Box(Modifier.align(Alignment.TopEnd)) { CountBubble(s.badge) }
            }
            Gap(6)
            Text(s.label, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
    }
}

@Composable
private fun ClubHeader(vm: GameVm, w: World, org: dev.uem.em.model.Org, teams: List<Team>) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // The club's crest opens the organisation page.
        Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.go(Screen.Org(org.id)) }) { if (teams.isNotEmpty()) TeamPic(if (arena) teams.first() else teams.firstOrNull { Pics.team(it) != null } ?: teams.first(), 46.dp) else Pic(teams.firstNotNullOfOrNull { Pics.team(it) }, org.short, 48.dp) }
        HGap(12)
        Column(Modifier.weight(1f)) {
            Text(org.name, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { vm.go(Screen.Org(org.id)) })
            Text("${dev.uem.em.mgmt.Roles.LABEL[w.role] ?: "Manager"} · season ${w.season}", color = Ui.muted, fontSize = 12.sp)
            Gap(3)
            Row(Modifier.horizontalScroll(rememberScrollState())) { for (t in teams.distinctBy { it.titleId }) TitleTag(t.titleId) }
        }
        if (arena) {
            Column(horizontalAlignment = Alignment.End) {
                Text("BALANCE", color = Ui.muted, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                Text(formatMoney(org.balance), color = if (org.balance < 0) Ui.loss else Ui.accent,
                    fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.clickable { vm.go(Screen.Finances) })
            }
        }
    }
}

@Composable
fun HomeScreen(vm: GameVm, w: World) {
    if (w.userOrg < 0) { SpectatorHome(vm, w); return }
    val org = w.orgs[w.userOrg]
    val teams = org.teams.map { w.teams[it] }.filter { it.active }
    val lines = remember(vm.version, w.userOrg) { Follow.lines(w, teams.map { it.id }, 5) }
    // Where each team stands for the season's events: its road, and what it can play next while no match is set.
    val roads = remember(vm.version, w.userOrg) { teams.filter { it.nationalOf.isEmpty() }.associate { it.id to dev.uem.em.comp.Ecosystem.road(w, it) } }
    @Composable fun tilesBlock() {
        val fin = dev.uem.em.mgmt.Economy.monthly(w, org)
        val net = fin.income - fin.costs
        val unread = w.inbox.count { !it.read }
        val pending = w.offers.count { it.status == "pending" && w.isUserTeam(w.players[it.playerId].teamId) }
        val b = w.board
        SectionLabel("Club at a glance")
        Tiles(listOfNotNull(
            Tile("Balance", formatMoney(org.balance), "${if (net >= 0) "+" else ""}${formatMoney(net)} / month", if (org.balance >= 0) Ui.text else Ui.loss),
            Tile("Reputation", "${org.rep.roundToInt()}", "%,.0f fans".format(org.fans), Rate.color(org.rep)),
            teams.partition { it.parentId < 0 }.let { (first, second) ->
                Tile("Divisions", "${first.size}", first.map { Catalogue.get(it.titleId).short }.distinct().joinToString() + if (second.isNotEmpty()) " + ${count(second.size, "second team")}" else "")
            },
            Tile("Trophies", "${teams.sumOf { it.trophies.size }}", "prestige ${org.prestige.roundToInt()}", Ui.gold),
            Tile("Unread inbox", "$unread", if (pending > 0) "${count(pending, "offer")} for your players" else null, if (unread > 0) Ui.accent else Ui.text),
            if (b != null) Tile("Board confidence", "${b.confidence.roundToInt()}/100", if (b.contractEnd > 0) "your contract: end of ${b.contractEnd}" else null, Rate.color(b.confidence)) else null,
        ))
    }
    @Composable fun roadBlock() {
        // Qualification: invitations waiting for an answer, and each team's road to the next events.
        val inv = dev.uem.em.comp.Ecosystem.pending(w)
        Card("Road to the next events", right = { if (inv.isNotEmpty()) Tag(count(inv.size, "invitation").uppercase(), Ui.goldSoft, Ui.gold) }) {
            for (tm in teams.filter { it.nationalOf.isEmpty() }) {
                val road = roads[tm.id].orEmpty().firstOrNull { !it.comp.done && it.good != false && it.comp.tier != dev.uem.em.model.CompTier.LEAGUE }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Road(tm.id)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TeamPic(tm, 24.dp); HGap(10)
                    Column(Modifier.weight(1f)) {
                        Text(road?.comp?.name ?: if (dev.uem.em.comp.Season.over(w)) "The events of ${w.season + 1} open on 1 January" else "No upcoming event in reach", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Muted(road?.let { "${it.status}: ${it.detail.lineSequence().first()}" } ?: tm.name, 11)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
                }
            }
        }
    }
    @Composable fun upcomingBlock() {
        val next = Follow.upcoming(w, 6) { w.isMine(it) }
        if (next.isNotEmpty()) Card("Upcoming matches", right = { CardLink("Schedule") { vm.go(Screen.Schedule) } }) {
            for (f in next) {
                val mine = if (w.isMine(f.a)) f.a else f.b
                val opp = if (mine == f.a) f.b else f.a
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Match(f.id)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(54.dp)) { Text(Dates.short(f.day), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Muted(w.comps[f.compId].short, 9) }
                    TitleTag(w.teams[mine].titleId)
                    Text("vs ", color = Ui.muted, fontSize = 12.sp)
                    Column(Modifier.weight(1f)) { if (opp >= 0) TeamChip(w, opp, vm, 20.dp) else Muted("TBD") }
                    Tag("Bo${f.bestOf}")
                }
            }
        }
    }
    @Composable fun divisionBlock(team: Team) {
        val t = Catalogue.get(team.titleId)
        Card(null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Team(team.id)) }) {
                TeamPic(team, 36.dp)
                HGap(10)
                Column(Modifier.weight(1f)) {
                    Text(team.name, color = Ui.gold, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) { TitleTag(team.titleId); Muted("Strength ${dev.uem.em.sim.Scale.text(Lineups.strength(w, team), 1)} · Elo ${team.elo.toInt()}", 11) }
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
            }
            val upcoming = lines[team.id]?.next
            val recent = lines[team.id]?.results.orEmpty()
            Gap(10)
            if (upcoming != null) {
                val opp = if (upcoming.a == team.id) upcoming.b else upcoming.a
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(Ui.card2, RoundedCornerShape(10.dp)).clickable { vm.go(Screen.Comp(upcoming.compId)) }.padding(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Muted("NEXT · ${Dates.format(upcoming.day, true)} · ${w.comps[upcoming.compId].short} · Bo${upcoming.bestOf}", 10)
                        Gap(2)
                        TeamChip(w, opp, vm, 20.dp, bold = true)
                    }
                }
            } else {
                val next = roads[team.id].orEmpty().firstOrNull { it.comp.status == 0 && it.good != false }?.comp
                val cup = if (next == null && dev.uem.em.comp.Season.over(w)) CupView.line(w, team) else null
                Muted(if (next != null) "No match scheduled · next event: ${next.name} (${Dates.short(next.startDay)})" else if (cup != null) "${cup.name}: ${cup.text}${cup.other?.name ?: ""}" else "No match scheduled.")
            }
            if (recent.isNotEmpty()) {
                Gap(10)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Form", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(46.dp))
                    FormStrip(recent.reversed().map { it.winner == team.id })
                }
                Gap(4)
                for (f in recent) {
                    val won = f.winner == team.id
                    val opp = if (f.a == team.id) f.b else f.a
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { vm.go(Screen.Match(f.id)) }.padding(vertical = 4.dp)) {
                        Text(if (won) "W" else "L", color = if (won) Ui.win else Ui.loss, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                        Text(if (f.a == team.id) "${f.scoreA}-${f.scoreB}" else "${f.scoreB}-${f.scoreA}", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.width(34.dp))
                        Box(Modifier.weight(1f)) { TeamChip(w, opp, vm, 18.dp) }
                        Muted(Dates.short(f.day), 11)
                    }
                }
            }
            // Current league standings.
            val comp = if (team.leagueId < 0) dev.uem.em.mgmt.AmateurJobs.event(w, team) else w.comps.lastOrNull { it.leagueId == team.leagueId && it.status == 1 } ?: w.comps.lastOrNull { it.leagueId == team.leagueId && it.done && it.season == w.season }
            val stage = comp?.stages?.firstOrNull { it.type == StageType.RR || it.type == StageType.DRR }
            if (comp != null && stage != null && stage.standings.isNotEmpty()) {
                Gap(10)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompLink(w, comp.id, size = 13.sp, weight = FontWeight.SemiBold, maxLines = 2, modifier = Modifier.weight(1f))
                    CardLink("Event") { vm.go(Screen.Comp(comp.id)) }
                }
                val covered = dev.uem.em.mgmt.Spoilers.let { it.open(w, it.inComp(w, comp.id)).size }
                if (covered > 0) Facts("The table waits: it would give ${dev.uem.em.core.counted(covered, "covered result")} away.")
                else StandingsTable(vm, w, Stages.sortStandings(w, stage.standings))
            }
            if (t.isMoba || !t.isMoba) Unit
        }
    }
    @Composable fun boardBlock() {
        val b = w.board ?: return
        Card("Board ${b.season}", right = { CardLink("Board") { vm.go(Screen.Board) } }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Confidence", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(84.dp))
                Bar(b.confidence, color = Rate.color(b.confidence), modifier = Modifier.weight(1f), h = 8.dp)
                Text(" ${b.confidence.roundToInt()}", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Gap(6)
            for (o in b.objectives) Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(when (o.status) { "met" -> "✔"; "failed" -> "✖"; else -> "•" }, color = when (o.status) { "met" -> Ui.win; "failed" -> Ui.loss; else -> Ui.muted }, modifier = Modifier.width(20.dp))
                LinkedText(o.text, Ui.text, 13.sp)
            }
        }
    }
    @Composable fun inboxBlock() {
        val msgs = w.inbox.filter { !it.read }.takeLast(4).reversed().ifEmpty { w.inbox.takeLast(3).reversed() }
        if (msgs.isNotEmpty()) Card("Inbox", right = { CardLink("Open") { vm.go(Screen.Inbox) } }) {
            for (m in msgs) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { vm.go(Screen.Inbox) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(if (m.read) Color.Transparent else Ui.accent, CircleShape))
                HGap(10)
                Column(Modifier.weight(1f)) {
                    Text(m.subject, color = Ui.text, fontSize = 13.sp, fontWeight = if (m.read) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Muted("${m.from} · ${Dates.short(m.day)}", 10)
                }
            }
        }
    }
    @Composable fun newsBlock() {
        Card("News") {
            // Tap a story to read it.
            val news = dev.uem.em.mgmt.Headlines.latest(w, 8)
            news.forEachIndexed { i, item ->
                NewsItem(vm, w, item.index, item.news, more = item.more)
                if (i < news.size - 1) Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(0.5.dp).background(Ui.line))
            }
            if (w.news.isEmpty()) EmptyNote("Nothing yet.")
            if (w.covered.isNotEmpty()) HeldNote(dev.uem.em.mgmt.Spoilers.heldNews(w), "story", "stories")
        }
    }
    if (arena) {
        ClubDesk(vm, w, teams, { tilesBlock() }, { roadBlock() }, { upcomingBlock() },
            { divisionBlock(it) }, { boardBlock() }, { inboxBlock() }, { newsBlock() })
        return
    }
    // One column on phones; on wide screens (unfolded, tablets, sideways) the cards flow into two or more.
    // An item of this grid lays its parts over each other: a block of several needs its own Column.
    LazyVerticalStaggeredGrid(columns = StaggeredGridCells.Adaptive(if (arena) 346.dp else 380.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "header", span = StaggeredGridItemSpan.FullLine) { ClubHeader(vm, w, org, teams) }
        item(key = "resume", span = StaggeredGridItemSpan.FullLine) { ResumeLiveCard(vm, w) }
        item(key = "new", span = StaggeredGridItemSpan.FullLine) { WhatsNewCard(vm) }
        val panel = if (arena) StaggeredGridItemSpan.SingleLane else StaggeredGridItemSpan.FullLine
        if (!arena) if (widget(w,"guide")) item(key = "tips", span = panel) { TipCard(vm, w) }
        item(key = "next", span = panel) { NextMatchHero(vm, w) }
        item(key = "actions", span = panel) { QuickActions(vm, w) }
        if (w.covered.isNotEmpty()) item(key = "covered", span = panel) { CoveredHomeCard(vm, w) }
        item(key = "national", span = panel) { NationalCard(vm, w) }
        item(key = "pickem", span = panel) { PickemCard(vm, w, null) }
        for (team in teams) if (dev.uem.em.mgmt.AmateurJobs.runs(w, team)) item(key = "road-${team.id}", span = panel) { RoadHomeCard(vm, w, team) }
        for (team in teams) if (dev.uem.em.mgmt.FirstPro.open(w, team) != null) item(key = "first-${team.id}", span = panel) { FirstProCard(vm, w, team) }
        for (team in teams) if (dev.uem.em.mgmt.Pioneers.fresh(w, team) != null) item(key = "pioneers-${team.id}", span = panel) { PioneerHomeCard(vm, w, team) }
        item(key = "custom", span = panel) { DashboardPanel(vm,w) }
        if (widget(w,"figures")) item(key = "tiles", span = panel) { Column { tilesBlock() } }
        if (widget(w,"impact")) item(key = "impact") { PatchImpactCard(vm, w, teams) }
        if (arena) item(key = "tips") { TipCard(vm, w) }
        if (widget(w,"road")) item(key = "road") { roadBlock() }
        if (widget(w,"upcoming")) item(key = "upcoming") { upcomingBlock() }
        for (team in teams) {
            item(key = "t${team.id}") { divisionBlock(team) }
        }
        w.board?.let { b ->
            if (widget(w,"board")) item(key = "board") { boardBlock() }
        }
        if (widget(w,"messages")) item(key = "inbox") { inboxBlock() }
        if (widget(w,"followed")) item(key = "followed") { FollowedCard(vm, w) }
        if (widget(w,"headlines")) item(key = "news") { newsBlock() }
    }
}

internal class MoreEntry(val title: String, val sub: String, val icon: ImageVector, val screen: Screen, val tint: Color = Ui.accent, val badge: Int = 0)

@Composable
fun MoreScreen(vm: GameVm, w: World) {
    val unread = w.inbox.count { !it.read }
    val sections = listOf(
        "Your club" to listOf(
            MoreEntry("Inbox", if (unread > 0) "$unread unread" else "Messages, offers, reports", Icons.Rounded.Email, Screen.Inbox, Ui.accent2, unread),
            MoreEntry("Finances", "Balance, income and expenses, sponsors, facilities", Icons.Rounded.Build, Screen.Finances, Ui.win),
            MoreEntry("Business", "Sponsor deals, content creators, your venue, fan events and a cup of your own", Icons.Rounded.ShoppingCart, Screen.Business, Ui.gold),
            MoreEntry("Board", "Objectives and confidence", Icons.Rounded.Warning, Screen.Board, Ui.gold),
            MoreEntry("Transfer planner", "Who is left on 1 January, your lineup then, and what a signing would change", Icons.Rounded.DateRange, Screen.Planner, Ui.accent),
            MoreEntry("Out on loan", "How much your loaned players play, month by month, and where else they could go", Icons.Rounded.Refresh, Screen.Loans(), Ui.win),
            MoreEntry("National team", "Coach a country beside your club: its squad, its style, its matches", Icons.Rounded.Place, Screen.National, Ui.accent2, nationalWaiting(w)),
            MoreEntry("What's new", "What the last updates brought, with a button to each new thing", Icons.Rounded.Star, Screen.New, Ui.gold),
            MoreEntry("Settings", "Difficulty, autosave, pictures, your name", Icons.Rounded.Settings, Screen.Settings, Ui.muted),
        ),
        "Matches & events" to listOf(
            MoreEntry("Match centre", "Watch any match live on the 2D map, the series you watched", Icons.Rounded.PlayArrow, Screen.Watch, Ui.red),
            MoreEntry("Schedule", "Your and followed teams' matches", Icons.Rounded.DateRange, Screen.Schedule, Ui.gold),
            MoreEntry("Pick'em", "Call every world championship before it starts, against the fans, the experts and your staff", Icons.Rounded.Done, Screen.Pickem(), Ui.accent2, pickemWaiting(w)),
            MoreEntry("Practice room", "Mock drafts against any club, the pools of a Fearless series, map vetoes: nothing counts", Icons.Rounded.Edit, Screen.Practice(), Ui.win),
            MoreEntry("Create a competition", "Your own events for any of the seven games: formats, teams, dates, prizes, every season", Icons.Rounded.Add, Screen.CompEditor),
            MoreEntry("Amateur & development circuits", "Community clubs, Community Cups, Amateur Championship, University League; prospects", Icons.Rounded.Favorite, Screen.Circuits, Ui.win),
        ),
        "World" to listOf(
            MoreEntry("Teams", "All leagues and teams, team directory", Icons.Rounded.AccountCircle, Screen.Teams),
            MoreEntry("Players", "Search, filter and compare every player", Icons.Rounded.Face, Screen.Players, Ui.accent2),
            MoreEntry("Staff", "Every coach, analyst, scout and support staff member: clubs, ability, titles", Icons.Rounded.Person, Screen.StaffDir, Ui.win),
            MoreEntry("Transfers", "Players and coaches on the move by game, year and league, and the head coaches under pressure", Icons.AutoMirrored.Rounded.ArrowForward, Screen.Transfers, Ui.accent2),
            MoreEntry("Stats hub", "Leaderboards, records, head-to-head, season preview & review", Icons.AutoMirrored.Rounded.List, Screen.Stats, Ui.gold),
            MoreEntry("World rankings", "Club and organisation rankings, countries and territories, from results", Icons.Rounded.Star, Screen.Rankings, Ui.gold),
            MoreEntry("Career centre", "Academies, qualification, transfers and history", Icons.Rounded.Place, Screen.Centre, Ui.accent),
            MoreEntry("Compare", "Compare two players, staff members, teams, leagues or organisations", Icons.Rounded.Search, Screen.CompareHub),
            MoreEntry("Region standings", "International results, strength and places", Icons.Rounded.Place, Screen.Regions, Ui.win),
            MoreEntry("World", "Games, national scenes, global rankings, organisations", Icons.Rounded.Place, Screen.World, Ui.win),
            MoreEntry("Solo queue ladders", "Every server's ranked ladder: pros, streamers and unsigned talent", Icons.Rounded.Search, Screen.SoloQ),
            MoreEntry("Social media", "Fans, analysts and teams on Agora, Chirp, Lens and Fanbase: reactions, ratings, debates, hot takes", Icons.Rounded.ThumbUp, Screen.Social, Ui.accent2),
            MoreEntry("History & awards", "Champions, GOAT rankings, Hall of Fame, dynasties", Icons.Rounded.Star, Screen.History, Ui.gold),
        ),
        "Game knowledge" to listOf(
            MoreEntry("Tier lists", "S–D tiers per game: champions / heroes / agents by role and map, guns and loadouts", Icons.Rounded.Star, Screen.Tiers, Ui.red),
            MoreEntry("Patch notes", "Every balance patch of every game, new releases and draft rules", Icons.Rounded.Info, Screen.Patches),
            MoreEntry("Items", "Every item of each MOBA by type: physical, magic, defence, support, boots, jungle", Icons.Rounded.ShoppingCart, Screen.Library("items"), Ui.gold),
            MoreEntry("Runes, emblems & arcana", "Runes (LoL, Wild Rift), emblems (MLBB), arcana (HoK), facets and talents (Dota 2)", Icons.Rounded.Lock, Screen.Library("runes"), Ui.accent2),
            MoreEntry("Spells", "Summoner spells, battle spells and common skills", Icons.Rounded.Refresh, Screen.Library("spells"), Ui.win),
            MoreEntry("Neutral objectives", "Drakes, Baron, Turtles, Lords, Tyrants, Roshan... and what they give", Icons.Rounded.LocationOn, Screen.Library("objectives"), Ui.red),
            MoreEntry("Maps", "Every VALORANT and CS2 map, in the pool or not (and fictional ones from patches): layouts, sites, sides, agents and guns", Icons.Rounded.Place, Screen.MapBook(), Ui.accent),
        ),
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val gameActions: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item {
            SectionLabel("Game")
            Card("Save") {
                Note("Saves are written in the background and the game saves itself every simulated week and when you leave the app.")
                Gap(10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Save now", Icons.Rounded.Done, Modifier.weight(1f)) { vm.save() }
                    SecondaryButton("Title screen", Icons.AutoMirrored.Rounded.ExitToApp, Modifier.weight(1f)) { vm.save(silent = true); vm.tab(Screen.Start) }
                }
            }
        }
        item { Card("Career") { Muted("${w.name} · ${w.players.size} players · ${w.teams.count { it.active }} active teams · ${w.comps.size} competitions · ${w.transfers.size} transfers") } }
    }
    if (arena) { DirectoryIndex(vm, sections, gameActions); return@BoxWithConstraints }
    // Two tiles a row on phones, more on wide screens.
    val perRow = if (arena) (maxWidth / 270.dp).toInt().coerceIn(1, 4) else (maxWidth / 210.dp).toInt().coerceIn(2, 5)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        for ((head, entries) in sections) {
            item(key = "h$head") { SectionLabel(head) }
            for (pair in entries.chunked(perRow)) item(key = "e${pair[0].title}") {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 8.dp)) {
                    for (e in pair) if (arena) Row(
                        Modifier.weight(1f).fillMaxHeight().padding(4.dp).clip(Ui.shape).background(Ui.card)
                            .clickable { vm.go(e.screen) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(e.icon, e.tint, 36.dp)
                        HGap(10)
                        Column(Modifier.weight(1f)) {
                            Text(e.title, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(e.sub, color = Ui.muted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                        CountBubble(e.badge)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Ui.muted)
                    } else Column(
                        Modifier.weight(1f).fillMaxHeight().padding(4.dp).clip(RoundedCornerShape(16.dp)).background(Ui.card).border(1.dp, Ui.line.copy(alpha = 0.7f), RoundedCornerShape(16.dp)).clickable { vm.go(e.screen) }.padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(e.icon, e.tint, 34.dp)
                            Spacer(Modifier.weight(1f))
                            CountBubble(e.badge, Ui.accent)
                        }
                        Gap(8)
                        Text(e.title, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Gap(2)
                        Text(e.sub, color = Ui.muted, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                    }
                    repeat(perRow - pair.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        gameActions()
    }
    }
}

@Composable
fun StandingsTable(vm: GameVm, w: World, rows: List<dev.uem.em.model.Standing>) {
    Table(listOf(Col("#", 26.dp), Col("Team", 170.dp, false), Col("W", 30.dp), Col("L", 30.dp), Col("Games", 56.dp)), rows.size, onRow = { vm.go(Screen.Team(rows[it].teamId)) }, highlight = { w.isMine(rows[it].teamId) }) { r, c ->
        val row = rows[r]
        when (c) {
            0 -> Num("${r + 1}", Ui.muted)
            1 -> TeamChip(w, row.teamId, vm, 18.dp)
            2 -> Num("${row.w}", bold = true)
            3 -> Num("${row.l}")
            else -> Num("${row.gw}-${row.gl}", Ui.muted)
        }
    }
}

@Composable
fun rememberInt(v: Int) = remember { mutableIntStateOf(v) }


/** Simulation speed vs heat: how many CPU cores the simulation may use. */
@Composable
fun SpeedSetting(vm: GameVm) {
    var mode by remember { mutableStateOf(vm.speedMode()) }
    Text("Simulation speed", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    Instructions("Auto (recommended) uses half of the CPU cores and slows down by itself when the phone warms up: fewer cores and short rests between days, before the phone has to throttle. Full speed uses every core (fastest; slows down only when the phone is very hot). Cool uses two cores and rests after every day (slowest, coolest, easiest on the battery). The results are the same in every mode. A cooler phone also comes from Simulation detail: Fast.", 11)
    val modes = listOf("auto", "full", "cool")
    Tabs(listOf("Auto", "Full speed", "Cool"), modes.indexOf(mode).coerceAtLeast(0)) { mode = modes[it]; vm.setSpeedMode(mode) }
}

/** Whether a notification drops down when a simulation is over (SimNotice), and the way to the phone's page when Android keeps it back. */
@Composable
fun NoticeSetting() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var on by remember { mutableStateOf(dev.uem.em.SimNotice.wanted(ctx)) }
    val blocked = remember(on) { on && dev.uem.em.SimNotice.blocked(ctx) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Tell me when a simulation is done", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Muted("A notification drops down when a run of more than a few seconds is over, also while you use another app: the date, how long it took, your teams' titles and results.", 11)
        }
        androidx.compose.material3.Switch(checked = on, onCheckedChange = { on = it; dev.uem.em.SimNotice.want(ctx, it) })
    }
    if (blocked) TextButton(onClick = { runCatching { ctx.startActivity(dev.uem.em.SimNotice.settings(ctx)) } }) { Text("Notifications are off for this app: switch them on", color = Ui.accent) }
}
