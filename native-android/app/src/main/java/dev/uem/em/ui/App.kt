package dev.uem.em.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.model.World
import kotlinx.coroutines.delay

/**
 * One page of the app: its scroll position, tabs and dropdowns are kept under [page] while it is on the back stack. The key around the holder
 * gives every page elements of its own. The holder alone hands the last page's elements to the next one, and Compose 1.8 then makes their
 * layers again without their shapes (NodeCoordinator.onAttach): tabs, cards and pictures lost their round corners when one page followed another.
 */
@Composable
internal fun PageSlot(pages: androidx.compose.runtime.saveable.SaveableStateHolder, page: Any, content: @Composable () -> Unit) =
    androidx.compose.runtime.key(page) { pages.SaveableStateProvider(page, content) }

@Composable
fun AppRoot(vm: GameVm, exit: () -> Unit) {
    // English on every phone, so from left to right on every phone: mirrored, the "2" of a "2 – 1" would stand beside the loser.
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) { Root(vm, exit) }
}

@Composable
private fun Root(vm: GameVm, exit: () -> Unit) {
    // Theme: dark, light or the phone's setting; the status / navigation bar icons follow it.
    val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
    val want = if (vm.themeMode == "light" || (vm.themeMode == "system" && !sysDark)) Ui.LIGHT else Ui.DARK
    if (Ui.palette !== want) androidx.compose.runtime.SideEffect { Ui.palette = want }
    val activity = androidx.compose.ui.platform.LocalContext.current as? dev.uem.em.MainActivity
    LaunchedEffect(want.dark) { activity?.edgeToEdge(want.dark) }
    MaterialTheme(colorScheme = Ui.scheme, typography = Ui.typography, shapes = Ui.shapes) {
        // Back in a live match asks first: it used to close the app in the middle of it.
        var leaving by remember(vm.live) { mutableStateOf(false) }
        var confirmExit by remember(vm.world, vm.screen) { mutableStateOf(false) }
        BackHandler {
            val live = vm.live
            when {
                !busy0(vm) -> Unit
                live != null -> listOfNotNull(live, vm.beside).firstOrNull { it.stage == "result" }.let { over -> if (over != null) vm.endLive(over) else leaving = true }
                vm.back() -> Unit
                vm.screen == Screen.Start -> exit()
                else -> confirmExit = true
            }
        }
        if (confirmExit) AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Exit the game?") },
            confirmButton = { TextButton(onClick = { confirmExit = false; exit() }) { Text("Exit") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Stay") } }
        )
        if (leaving) vm.live?.let { LeaveLive(it, vm.beside, { leaving = false }) { vm.leaveLive() } }
        Box(Modifier.fillMaxSize().background(Ui.bg)) {
            val pages = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            // Saved state of pages closed with Back (or replaced from the bottom bar) is let go.
            LaunchedEffect(vm.closedPages.size) { if (vm.closedPages.isNotEmpty()) { vm.closedPages.toList().forEach { pages.removeState(it) }; vm.closedPages.clear() } }
            val w = vm.world
            Sheets.world = w
            // Live play owns navigation. Arena can safely show read-only details above it.
            var inspection by remember(vm.live) { mutableStateOf<Screen?>(null) }
            Links.go = when {
                !busy0(vm) -> null
                // Choosing a club for a new career: there is no page to open yet, so names there are plain text.
                vm.screen == Screen.PickOrg || (w != null && w.userOrg < 0 && !w.spectator) -> null
                vm.live == null -> { s -> vm.go(s) }
                arena -> { s -> inspection = s }
                else -> null
            }
            if (arena && w != null && vm.live != null && busy0(vm)) {
                inspection?.let { LiveProfile(w, vm.beside?.takeIf { b -> it is Screen.Team && b.series.teams.any { t -> t.id == it.id } } ?: vm.live!!, it) { inspection = null } }
            }
            // The screen stays on while a simulation runs in front (it also keeps running with the screen off).
            val view = androidx.compose.ui.platform.LocalView.current
            // Read through derivedStateOf: the simulation's progress changes every day, and reading it here would
            // redraw the whole screen after each simulated day (only starting and stopping matter here).
            val simming by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { vm.sim != null } }
            androidx.compose.runtime.DisposableEffect(simming) { view.keepScreenOn = simming; onDispose { view.keepScreenOn = false } }
            val busy = vm.busy
            // Nothing draws before the game data is loaded (titles, characters, maps): a short loading screen.
            if (!vm.ready) LoadingScreen(vm)
            // While the simulation runs on other threads the world is not read by any screen.
            else if (busy != null) BusyScreen(vm, busy)
            else if (w == null || vm.screen == Screen.Start) StartScreen(vm)
            else if (vm.screen == Screen.PickOrg || (w.userOrg < 0 && !w.spectator)) PickOrgScreen(vm, w)
            else if (w.sacked) Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { JobOffersScreen(vm, w) }
            else if (vm.live != null) Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { LiveStage(vm, w) }
            else SideMenu(vm, w) { openMenu -> Shell(vm, w, openMenu) {
                    @Suppress("UNUSED_EXPRESSION") vm.version
                    // Each page on the back stack keeps its scroll position, tabs and dropdowns (Back returns to them).
                    PageSlot(pages, vm.pageKey) {
                    when (val s = vm.screen) {
                        Screen.Home -> HomeScreen(vm, w)
                        Screen.Comps -> CompsScreen(vm, w)
                        Screen.Teams -> TeamsScreen(vm, w)
                        Screen.Players -> PlayersScreen(vm, w)
                        Screen.StaffDir -> StaffDirectoryScreen(vm, w)
                        Screen.Transfers -> TransfersScreen(vm, w)
                        Screen.More -> MoreScreen(vm, w)
                        Screen.Squad -> SquadScreen(vm, w)
                        Screen.Market -> MarketScreen(vm, w)
                        Screen.Planner -> PlannerScreen(vm, w)
                        Screen.National -> NationalScreen(vm, w)
                        is Screen.Draw -> DrawScreen(vm, w, s.compId)
                        is Screen.Pickem -> PickemScreen(vm, w, s.compId)
                        is Screen.Practice -> PracticeScreen(vm, w, s.teamId, s.opponent)
                        is Screen.CupScout -> CupScoutScreen(vm, w, s)
                        is Screen.FirstPro -> FirstProScreen(vm, w, s.teamId)
                        is Screen.Loans -> LoansScreen(vm, w, s.player)
                        is Screen.FinalDay -> FinalDayScreen(vm, w, s.compId, s.stage)
                        is Screen.OpenTrials -> OpenTrialsScreen(vm, w, s.teamId)
                        is Screen.ExpansionDraft -> ExpansionDraftScreen(vm, w, s.league, s.season)
                        is Screen.OwnCup -> OwnCupScreen(vm, w, s.id)
                        is Screen.Farewell -> FarewellScreen(vm, w, s.id)
                        is Screen.Shirt -> ShirtScreen(vm, w, s.orgId, s.season)
                        Screen.Inbox -> InboxScreen(vm, w)
                        Screen.Finances -> FinancesScreen(vm, w)
                        Screen.Board -> BoardScreen(vm, w)
                        Screen.Found -> FoundClubScreen(vm, w)
                        Screen.History -> HistoryScreen(vm, w)
                        Screen.Patches -> PatchesScreen(vm, w)
                        Screen.Schedule -> ScheduleScreen(vm, w)
                        Screen.Stats -> StatsScreen(vm, w)
                        Screen.Settings -> SettingsScreen(vm, w)
                        Screen.New -> WhatsNewScreen(vm, w)
                        is Screen.Comp -> CompScreen(vm, w, s.id)
                        is Screen.Team -> TeamScreen(vm, w, s.id, s.tab)
                        is Screen.Org -> OrgScreen(vm, w, s.id)
                        is Screen.Player -> PlayerScreen(vm, w, s.id)
                        is Screen.Staff -> StaffScreen(vm, w, s.id)
                        is Screen.Face -> FaceEditorScreen(vm, w, s.key)
                        is Screen.Crest -> CrestEditorScreen(vm, w, s.orgId)
                        is Screen.Match -> MatchScreen(vm, w, s.id)
                        is Screen.Compare -> CompareScreen(vm, w, s.a, s.b)
                        Screen.World -> WorldScreen(vm, w)
                        Screen.Centre -> CareerCentre(vm,w)
                        Screen.Regions -> RegionsScreen(vm, w)
                        Screen.CompareHub -> CompareHub(vm,w)
                        Screen.Watch -> WatchScreen(vm, w)
                        Screen.Tiers -> TierScreen(vm, w)
                        Screen.CompEditor -> CompEditorScreen(vm, w)
                        Screen.SoloQ -> SoloQueueScreen(vm, w)
                        Screen.Rankings -> RankingsScreen(vm, w)
                        is Screen.Library -> LibraryScreen(vm, w, s.kind, s.initialTitle)
                        is Screen.MapBook -> MapBookScreen(vm, w, s.mapId)
                        Screen.Social -> SocialScreen(vm, w)
                        is Screen.Road -> RoadScreen(vm, w, s.teamId)
                        is Screen.NewsArticle -> NewsScreen(vm, w, s.index)
                        is Screen.Prepare -> PrepareScreen(vm, w, s.fixtureId)
                        Screen.Circuits -> CircuitsScreen(vm, w)
                        is Screen.Amateur -> AmateurScreen(vm, w, s)
                        is Screen.AmateurFinals -> AmateurFinalsScreen(vm, w, s)
                        is Screen.AmateurMatch -> AmateurMatchScreen(vm, w, s)
                        is Screen.AmateurPlayer -> AmateurPlayerScreen(vm, w, s)
                        is Screen.OpenCups -> OpenCupsScreen(vm, w, s.titleId, s.year)
                        is Screen.OpenCup -> OpenCupScreen(vm, w, s)
                        is Screen.Replay -> ReplayScreen(vm, w, s.fixtureId, s.game)
                        Screen.Search -> SearchScreen(vm, w)
                        Screen.Business -> BusinessScreen(vm, w)
                        else -> HomeScreen(vm, w)
                    }
                    }
            } }
            if (vm.saveAsOpen && w != null && busy == null) SaveAsDialog(vm, w)
            val sheet = Sheets.open
            if (sheet != null && w != null && busy == null) InfoSheet(w, sheet.first, sheet.second) { Sheets.open = null }
            vm.toast?.let { msg ->
                LaunchedEffect(msg) { delay(3500); if (vm.toast == msg) vm.toast = null }
                Row(
                    Modifier.testTag("toast").align(Alignment.BottomCenter).padding(bottom = 96.dp, start = 20.dp, end = 20.dp).widthIn(max = 520.dp)
                        .background(Ui.card3, RoundedCornerShape(14.dp)).border(1.dp, Ui.line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Info, null, tint = Ui.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(msg, color = Ui.text, fontSize = 13.sp)
                }
            }
        }
    }
}

/**
 * The frame around every screen. Tall screens: top bar, content, bottom bar. Wide screens (tablets,
 * the inner screen of a foldable, any phone held sideways): a navigation rail on the left instead of
 * the bottom bar, so the content keeps its height. Bars are drawn under the system bars and cutouts
 * (their colour reaches the screen edges) and the content is padded by those insets.
 */
@Composable
private fun Shell(vm: GameVm, w: World, openMenu: () -> Unit, content: @Composable () -> Unit) {
    // The followed team's switcher is the first chip of the schedule strip under the top bar (nothing floats over the pages).
    ShellBody(vm, w, openMenu, content)
}

@Composable
private fun ShellBody(vm: GameVm, w: World, openMenu: () -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (arena) {
            StudioShell(vm, w, openMenu, navItems(vm), content)
            return@BoxWithConstraints
        }
        val rail = maxWidth >= 600.dp || maxWidth > maxHeight
        val tall = maxHeight >= 560.dp
        if (rail) Row(Modifier.fillMaxSize()) {
            NavRail(vm, tall)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.zIndex(1f)) { TopBar(vm, w, openMenu, WindowInsetsSides.Top + WindowInsetsSides.End) }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom))) { content() }
            }
        } else Column(Modifier.fillMaxSize()) {
            // The top bar (with the schedule strip) is drawn above the page and the page is clipped to its own area, so a
            // page never draws over the strip (scrolling, overscroll stretch or a page changing size under it).
            Box(Modifier.zIndex(1f)) { TopBar(vm, w, openMenu, WindowInsetsSides.Top + WindowInsetsSides.Horizontal) }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) { content() }
            BottomBar(vm)
        }
    }
}

/** Start-up: the game data is loading (or failed to load: the error, to copy and report). */
@Composable
private fun LoadingScreen(vm: GameVm) {
    Box(Modifier.fillMaxSize().background(Ui.bg).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp), contentAlignment = Alignment.Center) {
        val err = vm.startupError
        Column(Modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (arena) { ArenaMark(64.dp, Ui.accent); Gap(10) }
            Text(if (arena) "ARENA" else "ESPORTS MANAGER", color = Ui.accent, fontWeight = FontWeight.Black, fontSize = 22.sp, letterSpacing = 2.sp)
            Gap(16)
            if (err == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Ui.accent, trackColor = Ui.card2)
                Gap(10)
                Note("Loading the games, teams and maps…", 13)
            } else {
                Text("The game data could not be loaded.", color = Ui.loss, fontWeight = FontWeight.SemiBold)
                Gap(8)
                CopyableError(err)
            }
        }
    }
}

/** An error text with a Copy button (to paste into a message). */
@Composable
fun CopyableError(text: String) {
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().background(Ui.card2, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(text.take(1500), color = Ui.muted, fontSize = 10.sp, maxLines = 18)
        TextButton(onClick = { clip.setText(androidx.compose.ui.text.AnnotatedString(text)) }) { Text("Copy the error", color = Ui.accent) }
    }
}

@Composable
private fun BusyScreen(vm: GameVm, b: Busy) {
    Box(Modifier.fillMaxSize().background(Ui.bg).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 520.dp).background(Ui.card, Ui.shape).border(1.dp, Ui.line, Ui.shape).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(Icons.Rounded.PlayArrow, Ui.accent, 52.dp)
            Gap(14)
            Text(b.label, color = Ui.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Gap(16)
            if (b.total > 0) {
                LinearProgressIndicator(progress = { b.done.toFloat() / b.total }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Ui.accent, trackColor = Ui.card2, drawStopIndicator = {})
                Gap(10)
                Muted(if (b.label.contains("picture", true)) "${b.done} / ${b.total} pictures" else "${b.done} / ${b.total} days", 13)
                Gap(14)
                TextButton(onClick = { vm.stop() }) { Text("Stop here", color = Ui.muted) }
            } else LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Ui.accent, trackColor = Ui.card2)
        }
    }
}

/** The name shown in the top bar for each screen (where you are at a glance). */
fun screenTitle(w: World, s: Screen): String = when (s) {
    Screen.Home -> if (w.userOrg >= 0) "Home" else "Spectator"
    Screen.Comps -> "Events"
    Screen.Teams -> "Teams"
    Screen.Players -> "Players"
    Screen.StaffDir -> "Staff"
    Screen.Transfers -> "Transfers"
    Screen.More -> "More"
    Screen.Squad -> "Squad"
    Screen.Market -> "Market"
    Screen.Planner -> "Transfer planner"
    Screen.National -> "National team"
    is Screen.Draw -> "The draw"
    is Screen.Pickem -> "Pick'em"
    is Screen.Practice -> "Practice room"
    is Screen.CupScout -> "Cup upset"
    is Screen.FirstPro -> "First season up"
    is Screen.Loans -> "Out on loan"
    is Screen.FinalDay -> "Final day"
    is Screen.OpenTrials -> "Open trials"
    is Screen.ExpansionDraft -> "Expansion draft"
    is Screen.OwnCup -> "Your cup"
    is Screen.Farewell -> "Farewell match"
    is Screen.Shirt -> "Shirt"
    Screen.Inbox -> "Inbox"
    Screen.Finances -> "Finances"
    Screen.Board -> "Board"
    Screen.Found -> "Your own club"
    Screen.History -> "History & awards"
    Screen.Patches -> "Patch notes"
    Screen.Schedule -> "Schedule"
    Screen.Stats -> "Stats hub"
    Screen.Settings -> "Settings"
    Screen.New -> "What's new"
    // Short enough for the top bar: the game's short name, and a league's split as "S2".
    is Screen.Comp -> w.comps.getOrNull(s.id)?.let { c ->
        val t = dev.uem.em.titles.Catalogue.get(c.titleId)
        if (c.leagueId >= 0 && c.split > 0) (leagueYearName(c).takeIf { it.length <= 38 } ?: "${w.leagues[c.leagueId].short} ${c.season}") + " S${c.split}" else c.name.replace(" — ${t.name}", " · ${t.short}")
    } ?: "Event"
    is Screen.Team -> w.teams.getOrNull(s.id)?.name ?: "Team"
    is Screen.Nation -> dev.uem.em.data.GameData.countries[s.code]?.name ?: s.code
    is Screen.Org -> w.orgs.getOrNull(dev.uem.em.gen.Brands.now(w, s.id))?.name ?: "Organisation"
    is Screen.Player -> w.players.getOrNull(s.id)?.handle ?: "Player"
    is Screen.Staff -> w.staff.getOrNull(s.id)?.name() ?: "Staff"
    is Screen.Face -> "Face"
    is Screen.Crest -> "Crest"
    is Screen.Match -> w.fixtures.getOrNull(s.id)?.let { f -> "${w.teams.getOrNull(f.a)?.short ?: "TBD"} vs ${w.teams.getOrNull(f.b)?.short ?: "TBD"}" } ?: "Match"
    is Screen.Compare -> "Compare players"
    Screen.World -> "World & nations"
    Screen.Centre -> "Career centre"
    Screen.Regions -> "Region standings"
    Screen.CompareHub -> "Compare"
    Screen.Watch -> "Match centre"
    Screen.Tiers -> "Tier lists"
    Screen.CompEditor -> "Create a competition"
    Screen.SoloQ -> "Solo queue ladders"
    Screen.Rankings -> "World rankings"
    is Screen.MapBook -> if (s.mapId.isBlank()) "Maps" else "Map · " + dev.uem.em.titles.Catalogue.get(s.mapId.substringBefore(':')).mapName(s.mapId)
    is Screen.Library -> when (s.kind) { "items" -> "Items"; "runes" -> "Runes, emblems & arcana"; "spells" -> "Spells"; else -> "Neutral objectives" }
    Screen.Social -> "Social media"
    is Screen.Road -> "Road · ${w.teams.getOrNull(s.teamId)?.short ?: ""}"
    is Screen.NewsArticle -> "News"
    is Screen.Prepare -> "Prepare for match"
    Screen.Circuits -> "Development circuits"
    is Screen.Amateur -> (dev.uem.em.data.GameData.countries[s.country]?.name ?: s.country) + " · " + dev.uem.em.titles.Catalogue.get(s.titleId).short + " amateur league"
    is Screen.AmateurFinals -> dev.uem.em.titles.Catalogue.get(s.titleId).short + " " + s.continent + " Amateur Finals"
    is Screen.AmateurMatch -> BookPages.title(w, s) ?: if (s.division == dev.uem.em.mgmt.BookKey.CUP) "Cup match" else "Amateur match"
    is Screen.AmateurPlayer -> BookPages.title(w, s) ?: "Amateur player"
    is Screen.OpenCups -> dev.uem.em.titles.Catalogue.get(s.titleId).short + " open cups"
    is Screen.OpenCup -> w.amScenes.getOrNull(dev.uem.em.mgmt.Amateur.scene(w, s.titleId, s.country))?.let { dev.uem.em.mgmt.OpenCups.name(w, it) } ?: "Open cup"
    is Screen.Replay -> "Replay"
    Screen.Search -> "Search"
    Screen.Business -> "Business"
    Screen.Start -> "Esports Manager"
    Screen.PickOrg -> "Choose your job"
}

/**
 * [screenTitle] for the top bar, which has two lines of about [letters] letters beside the Continue button: an event
 * whose name does not fit there is shortened step by step, down to its short name and year ("LoL World Championship
 * 2028", "ENC 2027 North America Qualifier", "WR PH/ID RF 2027"), instead of ending in "…"; the page's heading has the
 * whole name. A club with a longer name goes by its tag.
 */
internal fun barTitle(w: World, s: Screen, letters: Int): String {
    val full = screenTitle(w, s)
    if (inTwoLines(full, letters)) return full
    when (s) {
        is Screen.Comp -> {
            val c = w.comps.getOrNull(s.id) ?: return full
            val t = dev.uem.em.titles.Catalogue.get(c.titleId)
            var name = full
            for ((long, short) in listOf("Esports Nations Cup" to "ENC", "Esports World Cup" to "EWC", t.name to t.short, "Counter-Strike" to "CS", "(first half)" to "I", "(second half)" to "II",
                "Regional Finals" to "Finals", "Regional Qualifier" to "Qualifier", "Continental Academy Champions League" to "Academy Champions League", " · ${t.short}" to "", " — " to " ")) {
                name = name.replace(long, short)
                if (inTwoLines(name, letters)) return name
            }
            val year = dev.uem.em.mgmt.Legacy.yearOf(c.name, c.season)
            return if ("$year" in c.short) c.short else "${c.short} $year"
        }
        is Screen.Team -> return w.teams.getOrNull(s.id)?.short ?: full
        is Screen.OpenCup -> return if (inTwoLines(full, letters)) full else "${s.country} " + dev.uem.em.titles.Catalogue.get(s.titleId).short + " Cup"
        is Screen.Amateur -> return full.removeSuffix(" amateur league").let { if (inTwoLines(it, letters)) it else "${s.country} · " + dev.uem.em.titles.Catalogue.get(s.titleId).short }
        else -> return full
    }
}

/** Whether whole words of [text] fill at most two lines of [letters] letters. */
internal fun inTwoLines(text: String, letters: Int): Boolean {
    var lines = 1; var at = 0
    for (word in text.split(' ')) {
        if (word.length > letters) return false
        if (at > 0 && at + 1 + word.length > letters) { lines++; at = word.length } else at += word.length + if (at > 0) 1 else 0
    }
    return lines <= 2
}

/**
 * The date under the title with what the day brings: a match that is due, or progress that is not saved yet. The date is never cut off:
 * where the bar is too narrow for both (a back button, a small phone) the label gets shorter, and at last it is the date's colour.
 */
@Composable
private fun BarDate(vm: GameVm, w: World, compact: Boolean) {
    val due = dev.uem.em.game.Advance.userFixtureDue(w)
    val labels = when {
        due == null -> if (vm.unsaved) listOf("unsaved") else emptyList()
        due.day <= w.day -> listOf("MATCH DAY", "TODAY")
        else -> listOf("MATCH TOMORROW", "TOMORROW")
    }
    val plain = Dates.format(w.day)
    val dates = listOf(Dates.format(w.day, !compact), plain, plain.substringBeforeLast(' '))
    val base = androidx.compose.material3.LocalTextStyle.current
    val dateStyle = base.merge(androidx.compose.ui.text.TextStyle(fontSize = 11.sp))
    val labelStyle = base.merge(androidx.compose.ui.text.TextStyle(fontSize = if (due != null) 9.sp else 10.sp, fontWeight = if (due != null) FontWeight.Bold else null, letterSpacing = if (due != null) 0.5.sp else androidx.compose.ui.unit.TextUnit.Unspecified))
    val measure = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        fun wide(s: String, style: androidx.compose.ui.text.TextStyle) = measure.measure(s, style, maxLines = 1).size.width
        val room = constraints.maxWidth
        val (gap, frame) = with(density) { 6.dp.roundToPx() to (if (due != null) 10.dp else 9.dp).roundToPx() }
        // The whole date with the longest label that has room beside it; the date without its weekday before no label at all.
        val pair = dates.take(2).firstNotNullOfOrNull { d -> labels.firstOrNull { wide(d, dateStyle) + gap + frame + wide(it, labelStyle) <= room }?.let { d to it } }
        val date = pair?.first ?: dates.firstOrNull { wide(it, dateStyle) <= room } ?: dates.last()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(date, color = if (pair == null && labels.isNotEmpty()) Ui.gold else Ui.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            pair?.second?.let { label ->
                Spacer(Modifier.width(6.dp))
                if (due == null) Box(Modifier.padding(end = 3.dp).size(6.dp).background(Ui.gold, CircleShape))
                Text(label, style = labelStyle, color = Ui.gold, maxLines = 1,
                    modifier = if (due != null) Modifier.background(Ui.goldSoft, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp) else Modifier)
            }
        }
    }
}

@Composable
private fun TopBar(vm: GameVm, w: World, openMenu: () -> Unit = {}, sides: WindowInsetsSides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal, compact: Boolean = false) {
    val deep = vm.canGoBack
    @Suppress("UNUSED_EXPRESSION") vm.version // the date and the match that is due
    Column(Modifier.fillMaxWidth().background(Ui.card).windowInsetsPadding(WindowInsets.safeDrawing.only(sides))) {
        Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 6.dp, top = if (arena) 1.dp else 4.dp, bottom = if (arena) 1.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = openMenu) { Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = if (arena) Ui.accent else Ui.text) }
            IconButton(onClick = { vm.go(Screen.Search) }) { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Ui.text) }
            if (deep) IconButton(onClick = { vm.back() }, modifier = Modifier.padding(start = 0.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Ui.text) }
            Column(Modifier.weight(1f).padding(start = 2.dp, end = 6.dp)) {
                // Names in the title (a match's teams, a road's team…) open their pages.
                // A long name (an event, a full club name) takes a second line or a smaller size, never "…".
                // Letters a line holds at the smallest size: the bar without its buttons.
                val letters = ((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - if (compact) 250 else 311) / 5.3f).toInt().coerceAtLeast(16)
                when (val s = vm.screen) {
                    is Screen.Player, is Screen.Team, is Screen.Comp, is Screen.Org, is Screen.Staff ->
                        FitText(barTitle(w, s, letters), Ui.text, 16.sp, Modifier.clickable { vm.go(s) }, min = 10.sp, weight = FontWeight.Bold, lines = 2)
                    is Screen.Match, is Screen.Road -> LinkedTitle(screenTitle(w, s), 16.sp, FontWeight.Bold,
                        clubs = (s as? Screen.Match)?.let { w.fixtures.getOrNull(it.id) }?.let { listOf(it.a, it.b) }.orEmpty())
                    else -> FitText(barTitle(w, s, letters), Ui.text, 16.sp, min = 10.sp, weight = FontWeight.Bold, lines = 2)
                }
                BarDate(vm, w, compact)
            }
            if (vm.sim != null) Button(
                onClick = { vm.stop() }, colors = ButtonDefaults.buttonColors(containerColor = Ui.red, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Box(Modifier.size(12.dp).background(Color.White, RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(6.dp))
                Text("Stop", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            } else Button(
                onClick = { vm.advance(GameVm.Span.NEXT_MATCH) }, colors = ButtonDefaults.buttonColors(containerColor = Ui.accent, contentColor = Ui.onAccent),
                shape = if (arena) Ui.shape else RoundedCornerShape(12.dp),
                modifier = if (compact) Modifier.size(48.dp) else Modifier,
                contentPadding = if (compact) PaddingValues(0.dp) else PaddingValues(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            ) {
                if (compact) Icon(Icons.Rounded.PlayArrow, contentDescription = "Continue to next match", modifier = Modifier.size(26.dp))
                else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Continue", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            SimMenu(vm, w)
        }
        HorizontalDivider(color = Ui.line, thickness = 0.5.dp)
        vm.sim?.let { SimBanner(vm, w, it) }
        FollowTicker(vm, w)
    }
}

@Composable
internal fun SimMenu(vm: GameVm, w: World) {
    var menu by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var years by remember { mutableStateOf<GameVm.Span?>(null) }
    var pickingStops by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var pickDate by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "Simulate further and save", tint = Ui.text) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Ui.card2) {
                    Text("SIMULATE", color = Ui.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    DropdownMenuItem(text = { Text("Sim until…") }, enabled = vm.sim == null, onClick = { menu = false; pickingStops = true })
                    for ((label, span) in listOf("1 day" to GameVm.Span.DAY, "1 week" to GameVm.Span.WEEK, "1 month" to GameVm.Span.MONTH, "To World Championships" to GameVm.Span.WORLDS, vm.seasonEndLabel(w) to GameVm.Span.SEASON_END)) {
                        DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; vm.advance(span) })
                    }
                    DropdownMenuItem(text = { Text("To a date…") }, onClick = { menu = false; pickDate = true })
                    for (span in listOf(GameVm.Span.YEARS_2, GameVm.Span.YEARS_5, GameVm.Span.YEARS_10)) {
                        DropdownMenuItem(text = { Text("${count(span.years, "season")}…") }, onClick = { menu = false; years = span })
                    }
                    DropdownMenuItem(text = { Text("Infinite (until you stop)") }, onClick = { menu = false; vm.advance(GameVm.Span.INFINITE) })
                    HorizontalDivider(color = Ui.line)
                    DropdownMenuItem(text = { Text("Save now") }, onClick = { menu = false; vm.save() })
                    DropdownMenuItem(text = { Text("Save as new file…") }, onClick = { menu = false; vm.saveAsOpen = true })
                }
            }
    years?.let { span -> YearsDialog(vm, w, span) { years = null } }
    if (pickingStops) StopPicker(w.userOrg >= 0, w.userOrg >= 0 || (w.stopForFollowed && w.followed.isNotEmpty()), setOfNotNull(dev.uem.em.game.StopEvent.SQUAD.takeIf { w.nationalTeam >= 0 }, dev.uem.em.game.StopEvent.TRIAL.takeIf { w.openTrials.any { it.day >= w.day && it.guests.isEmpty() } }), { pickingStops = false }) {
        pickingStops = false
        vm.simUntil(it)
    }
    if (pickDate) SimDateDialog(vm, w) { pickDate = false }
}

/** A simulation running: what it does, the date reached, progress and Stop (the screens stay usable meanwhile). */
@Composable
internal fun SimBanner(vm: GameVm, w: World, s: SimState) {
    Column(Modifier.fillMaxWidth().background(Ui.card2).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.label, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text((if (s.eta.isEmpty()) "" else "${s.eta} left · ")+Dates.format(w.day) + if (s.total > 0) " · ${s.done}/${s.total} days" else " · ${count(s.done, "day")}", color = Ui.muted, fontSize = 11.sp, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        // A still bar (an endless animated one redraws the screen every frame): the run's progress, or the season's
        // for a run without an end.
        val end = dev.uem.em.comp.Season.endDay(w.season)
        val frac = if (s.total > 0) s.done.toFloat() / s.total else (1f - (end - w.day) / 365f).coerceIn(0f, 1f)
        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = Ui.accent, trackColor = Ui.card, drawStopIndicator = {})
        if (s.heat >= 2) Text(if (s.heat >= 3) "Phone very hot: simulating slowly so it can cool down" else "Phone warm: simulating more slowly so it can cool down",
            color = Ui.gold, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Pick the date to simulate to (a calendar; days after today). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimDateDialog(vm: GameVm, w: World, close: () -> Unit) {
    val dayMs = 86_400_000L
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (w.day + 7) * dayMs,
        initialDisplayedMonthMillis = (w.day + 7) * dayMs,
        yearRange = Dates.year(w.day)..(Dates.year(w.day) + 30),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / dayMs > w.day
            override fun isSelectableYear(year: Int) = year >= Dates.year(w.day)
        },
    )
    DatePickerDialog(
        onDismissRequest = close,
        confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { vm.advanceTo((it / dayMs).toInt()) }; close() }) { Text("Simulate", color = Ui.accent) } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel", color = Ui.muted) } },
    ) { DatePicker(state = state, title = { Text("Simulate to…", modifier = Modifier.padding(start = 24.dp, top = 16.dp)) }) }
}

/** Confirmation before simulating several seasons (top bar menu and sidebar). */
@Composable
fun YearsDialog(vm: GameVm, w: World, span: GameVm.Span, close: () -> Unit) {
    val last = vm.lastSeason(w, span)
    AlertDialog(onDismissRequest = close, containerColor = Ui.card2,
        confirmButton = { TextButton(onClick = { close(); vm.advance(span) }) { Text("Simulate", color = Ui.accent) } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel", color = Ui.muted) } },
        title = { Text("Simulate ${count(span.years, "season")}?") },
        text = { Text("Plays every match to the end of season $last. " + (if (w.userOrg >= 0) "Your staff pick lineups, train the team, sign and renew players, hire staff and upgrade facilities meanwhile. " else "") + "The game is saved after each season and you can stop at any time.") })
}

internal class NavItem(val label: String, val icon: ImageVector, val screen: Screen, val badge: Int = 0)

private fun navItems(vm: GameVm): List<NavItem> {
    @Suppress("UNUSED_EXPRESSION") vm.version // the unread messages: new ones come while days are played
    val unread = vm.world?.inbox?.count { !it.read } ?: 0
    val spectator = (vm.world?.userOrg ?: 0) < 0
    return if (spectator) listOf(NavItem("Home", Icons.Rounded.Home, Screen.Home), NavItem("Watch", Icons.Rounded.PlayArrow, Screen.Watch), NavItem("Events", Icons.Rounded.Star, Screen.Comps), NavItem("Teams", Icons.Rounded.AccountCircle, Screen.Teams), NavItem("More", Icons.AutoMirrored.Rounded.List, Screen.More))
    else listOf(NavItem("Home", Icons.Rounded.Home, Screen.Home), NavItem("Events", Icons.Rounded.Star, Screen.Comps), NavItem("Squad", Icons.Rounded.Person, Screen.Squad), NavItem("Market", Icons.Rounded.ShoppingCart, Screen.Market), NavItem("More", Icons.AutoMirrored.Rounded.List, Screen.More, unread))
}

/** Side navigation for wide screens: the same tabs as the bottom bar, plus shortcuts when there is room. */
@Composable
private fun NavRail(vm: GameVm, tall: Boolean) {
    val base = navItems(vm)
    val extra = if (!tall) emptyList() else listOf(NavItem("Watch", Icons.Rounded.PlayArrow, Screen.Watch), NavItem("Schedule", Icons.Rounded.DateRange, Screen.Schedule), NavItem("Inbox", Icons.Rounded.Email, Screen.Inbox, vm.world?.inbox?.count { !it.read } ?: 0))
        .filter { e -> base.none { it.screen == e.screen } && (e.screen != Screen.Inbox || (vm.world?.userOrg ?: -1) >= 0) }
    val root = vm.stack.first()
    Row(Modifier.fillMaxHeight().background(Ui.card)) {
        Column(
            Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)).width(80.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (it in base + extra) {
                val on = root == it.screen
                Column(Modifier.width(72.dp).clip(RoundedCornerShape(14.dp)).clickable { vm.visit(it.screen) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.size(width = 52.dp, height = 30.dp).background(if (on) Ui.accentSoft else Color.Transparent, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Icon(it.icon, contentDescription = it.label, tint = if (on) Ui.accent else Ui.muted, modifier = Modifier.size(22.dp))
                        }
                        if (it.badge > 0) Box(Modifier.align(Alignment.TopEnd)) { CountBubble(it.badge) }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(it.label, color = if (on) Ui.text else Ui.muted, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
        Box(Modifier.fillMaxHeight().width(0.5.dp).background(Ui.line))
    }
}

@Composable
private fun BottomBar(vm: GameVm) {
    val items = navItems(vm)
    Column(Modifier.fillMaxWidth().background(Ui.card).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) {
        HorizontalDivider(color = Ui.line, thickness = 0.5.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            val root = vm.stack.first()
            for (it in items) {
                val on = root == it.screen
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { vm.visit(it.screen) }.padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.size(width = 54.dp, height = 28.dp).background(if (on) Ui.accentSoft else Color.Transparent, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Icon(it.icon, contentDescription = it.label, tint = if (on) Ui.accent else Ui.muted, modifier = Modifier.size(22.dp))
                        }
                        // Beside the icon's top corner, not over it (a two-digit count hid half of "More").
                        if (it.badge > 0) Box(Modifier.align(Alignment.TopCenter).offset(x = 17.dp, y = (-4).dp)) { CountBubble(it.badge) }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(it.label, color = if (on) Ui.text else Ui.muted, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun Gap(h: Int = 8) = Spacer(Modifier.height(h.dp))

@Composable
fun HGap(wd: Int = 8) = Spacer(Modifier.width(wd.dp))

private fun busy0(vm: GameVm) = vm.busy == null

/** Save to a new file with a name (the current file stays as it is). */
@Composable
fun SaveAsDialog(vm: GameVm, w: World) {
    var label by remember { mutableStateOf(vm.defaultSaveLabel(w)) }
    AlertDialog(onDismissRequest = { vm.saveAsOpen = false }, containerColor = Ui.card2,
        confirmButton = { TextButton(onClick = { vm.saveAsOpen = false; vm.saveAs(label) }) { Text("Save", color = Ui.accent) } },
        dismissButton = { TextButton(onClick = { vm.saveAsOpen = false }) { Text("Cancel", color = Ui.muted) } },
        title = { Text("Save as a new file") },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(value = label, onValueChange = { label = it.take(40) }, label = { Text("Name") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Text("Your current file is kept. From now on, Save and autosave write to this new file. You can keep as many files as you like.", fontSize = 12.sp)
            }
        })
}
