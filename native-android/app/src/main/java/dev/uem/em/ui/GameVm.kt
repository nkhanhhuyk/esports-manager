package dev.uem.em.ui

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.game.Advance
import dev.uem.em.game.SimStops
import dev.uem.em.game.StopEvent
import dev.uem.em.SimService
import kotlinx.coroutines.yield
import kotlinx.coroutines.delay
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Navigation targets. */
sealed class Screen {
    data object Start : Screen()
    data object PickOrg : Screen()
    /** Found your own club, leaving the one you run (see ui.OwnClubUi; a new career shows the same page in its club chooser). */
    data object Found : Screen()
    data object Home : Screen()
    data object Comps : Screen()
    data object Teams : Screen()
    data object Players : Screen()
    data object More : Screen()
    data object Squad : Screen()
    data object Market : Screen()
    data object Planner : Screen()
    /** Your job with a national team, or the federations looking for a coach (see mgmt.NationalJobs). */
    data object National : Screen()
    /** The draw of an international event's opening stage, ball by ball (see comp.Draw). */
    data class Draw(val compId: Int) : Screen()
    /** The open trials of an amateur club you run (see mgmt.OpenTrials). */
    data class OpenTrials(val teamId: Int) : Screen()
    /** A cup your organisation holds itself (see mgmt.OwnCups); without a number: the ones you have. */
    data class OwnCup(val id: Int = -1) : Screen()
    /** A farewell match your club holds for a player who has stopped (see mgmt.Farewells). */
    data class Farewell(val id: Int) : Screen()
    /** A club's shirt of a season (yours: -1): the studio, how it sells, and what others wear (see mgmt.Shirts). */
    data class Shirt(val orgId: Int = -1, val season: Int = 0) : Screen()
    /** A league's expansion draft (see mgmt.ExpansionDraft). */
    data class ExpansionDraft(val league: Int, val season: Int) : Screen()
    /** Pick'em: the call of a world championship (-1: the one that is open) and your years (see mgmt.Pickem). */
    data class Pickem(val compId: Int = -1) : Screen()
    /** The practice room (-1: your first team, against its next opponent): mock drafts, Fearless pools, map vetoes (see sim.Rehearsal). */
    data class Practice(val teamId: Int = -1, val opponent: Int = -1) : Screen()
    /** The last matches of a table with made-up scores (see mgmt.FinalDay). */
    data class FinalDay(val compId: Int, val stage: Int) : Screen()
    /** A club of yours that went up: the squad that did it beside a rebuild it can pay for (see mgmt.FirstPro). */
    data class FirstPro(val teamId: Int) : Screen()
    /** Players out on loan (see mgmt.LoanCheck); [player]: one of yours to send out. */
    data class Loans(val player: Int = -1) : Screen()
    /** Who made a cup upset: [match] in the cup's list (see mgmt.CupScout). */
    data class CupScout(val titleId: String, val country: String, val season: Int, val match: Int) : Screen()
    data object Inbox : Screen()
    data object Finances : Screen()
    data object Board : Screen()
    data object History : Screen()
    data object Patches : Screen()
    data object Schedule : Screen()
    data object Stats : Screen()
    data object Settings : Screen()
    /** What an update brought. */
    data object New : Screen()
    data class Comp(val id: Int) : Screen()
    /** A news story (index in World.news). */
    data class NewsArticle(val index: Int) : Screen()
    /** [tab]: the part of the page to open (see TEAM_TABS; -1: the first). */
    data class Team(val id: Int, val tab: Int = -1) : Screen()
    /** A country's national team in a game, whether or not it has played yet: opens as its team's page (see [GameVm.go]). */
    data class Nation(val titleId: String, val code: String) : Screen()
    data class Org(val id: Int) : Screen()
    data class Player(val id: Int) : Screen()
    data class Staff(val id: Int) : Screen()
    /** The face editor for a player ("p:<id>") or a staff member ("s:<id>"). */
    data class Face(val key: String) : Screen()
    /** The crest editor for an organisation (its teams without a real logo). */
    data class Crest(val orgId: Int) : Screen()
    data class Match(val id: Int) : Screen()
    data class Compare(val a: Int, val b: Int) : Screen()
    data object World : Screen()
    data object Centre : Screen()
    data object Regions : Screen()
    data object CompareHub : Screen()
    data object Watch : Screen()
    data object Tiers : Screen()
    data object CompEditor : Screen()
    data object SoloQ : Screen()
    data object Rankings : Screen()
    data class Replay(val fixtureId: Int, val game: Int) : Screen()
    /** Game reference: "items", "runes", "spells" or "objectives". */
    data class Library(val kind: String, val initialTitle: String? = null) : Screen()
    /** Shooter map library: blank = the list, else a map id ("valorant:bind"). */
    data class MapBook(val mapId: String = "") : Screen()
    data object Social : Screen()
    /** A team's road through its game's competitions (qualification routes and status). */
    data class Road(val teamId: Int) : Screen()
    data object Circuits : Screen()
    /** A country's national amateur league in one game (see mgmt.Amateur): a season (-1: the latest) and a division of it. */
    data class Amateur(val titleId: String, val country: String, val season: Int = -1, val division: Int = 0) : Screen()
    /** A continent's Amateur Finals of a season (-1: the latest). */
    data class AmateurFinals(val titleId: String, val continent: String, val season: Int = -1) : Screen()
    /** A match of an amateur season, and a player of one who has no page of their own any more ([division] -1: the finals of the continent [place]; see mgmt.AmateurBooks). */
    data class AmateurMatch(val titleId: String, val place: String, val season: Int, val division: Int, val id: Int) : Screen()
    data class AmateurPlayer(val titleId: String, val place: String, val season: Int, val division: Int, val id: Int) : Screen()
    /** Every country's open cup in a game ([year]: the December they were played in; -1: the last ones), and one country's (see mgmt.OpenCups). */
    data class OpenCups(val titleId: String, val year: Int = -1) : Screen()
    /** A country's open cup in the December of [season] (-1: its last one). */
    data class OpenCup(val titleId: String, val country: String, val season: Int = -1) : Screen()
    /** Prepare for Match (one of your fixtures). */
    data class Prepare(val fixtureId: Int) : Screen()
    /** Find any player, team, organisation, competition, character or screen. */
    data object Search : Screen()
    /** Sponsors, content creators, venue and fan events. */
    data object Business : Screen()
    /** Every coach and staff member of every game (World → Staff). */
    data object StaffDir : Screen()
    /** The transfer history of every game by year, split and league (World → Transfers). */
    data object Transfers : Screen()
}

class Busy(val label: String, val done: Int, val total: Int)

/** A simulation running while the screens stay usable: what it is doing, days done and planned (0: until stopped). */
class SimState(val label: String, val done: Int, val total: Int, val until: Int = 0, val heat: Int = 0, val eta:String = "")

/**
 * App state: the world (mutated only by the simulation thread while busy), a version counter the
 * screens observe, busy/progress state and the navigation stack. Saves run on the IO dispatcher.
 */
class GameVm(app: Application) : AndroidViewModel(app) {
    val src = DataSource { name -> app.assets.open(name).bufferedReader().use { it.readText() } }
    val store = SaveStore(File(app.filesDir, "saves"))
    var world by mutableStateOf<World?>(null)
        private set
    var version by mutableIntStateOf(0)
        private set
    private val busyState = mutableStateOf<Busy?>(null)
    /** A long task running (simulation, loading, saving); when it ends, a save asked for while it ran is made. */
    var busy: Busy?
        get() = busyState.value
        set(v) {
            busyState.value = v
            if (v == null && saveWhenIdle && world != null && sim == null) { saveWhenIdle = false; save(silent = true) }
            else if (v == null && unsavedState) scheduleAutosave()
        }
    /** The team whose schedule the strip under the top bar shows (one of yours or a followed one). */
    var tickerTeam by mutableStateOf(-1)

    /** A simulation in progress (screens stay usable; see [runSim]). */
    var sim by mutableStateOf<SimState?>(null)
        private set
    /** Days are being played: changes only when a simulation starts and ends, [sim] with every step of it. */
    val playing by derivedStateOf { sim != null }

    /**
     * The key for something a page works out from all players: only at every [every]th refresh while days are played,
     * at each refresh otherwise, so the page is up to date as soon as they stop.
     */
    fun step(every: Int): Int = if (playing) version / every else -1 - version
    /** "Save now" pressed during a simulation: saved at the next day's end. */
    @Volatile private var saveRequested = false
    /** The app went to the background while a simulation ran: save as soon as it ends. */
    @Volatile var saveWhenIdle = false
    /** True once the game data (titles, characters, maps, pictures, history) is loaded: no screen draws before. */
    var ready by mutableStateOf(false)
    /** What went wrong at start-up, if loading the game data failed (shown instead of crashing). */
    var startupError by mutableStateOf<String?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
    var slot by mutableStateOf("career")
        private set
    private var unsavedState by mutableStateOf(false)
    /**
     * Changes not yet saved. Every change (a signing, a lineup, a setting…) is saved on its own a few seconds later
     * (Settings → Autosave), not only after simulating: see [scheduleAutosave].
     */
    var unsaved: Boolean
        get() = unsavedState
        private set(v) { unsavedState = v; if (v) { changes++; scheduleAutosave() } }
    /** Changes made so far (a save made while changes keep coming leaves the newer ones unsaved and saves again). */
    private var changes = 0L
    private var autosaveJob: Job? = null
    private var lastAutosaveAt = 0L

    /**
     * Save a few seconds after the last change (the changes of a busy minute go in one save), at most once every
     * [AUTOSAVE_GAP_MS]; not during a simulation (it saves itself) or a live series (each game saves). A save that a
     * change interrupts is tried again quietly.
     */
    private fun scheduleAutosave() {
        val w = world ?: return
        if (w.autosave == "off" || sim != null) return
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(AUTOSAVE_QUIET_MS)
            val wait = lastAutosaveAt + AUTOSAVE_GAP_MS - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            if (!unsaved || sim != null || busy != null || live != null || world !== w) return@launch
            lastAutosaveAt = System.currentTimeMillis()
            save(silent = true, auto = true)
        }
    }
    val stack = mutableStateListOf<Screen>(Screen.Start)
    private val cancel = AtomicBoolean(false)
    private val saveLock = Mutex()
    // A day changes the world in stages. If it throws, a later onStop must not save a partial day.
    private var interruptedDay = false
    private var runFailed = false
    private fun needsReload(): Boolean {
        if (interruptedDay) toast = "Simulation interrupted. Reload the last save before continuing."
        return interruptedDay
    }

    /**
     * Held while a page's report reads the world. A save only reads it too, so the two run side by side: reports used to
     * wait for the save after every run of days, and pages stayed on "refreshes when the simulation pauses" for seconds.
     */
    private val reportLock = Mutex()

    /** Alone with the world: nothing is being saved and no page is reading a report. */
    private suspend fun <T> alone(block: suspend () -> T): T = saveLock.withLock { reportLock.withLock { block() } }

    // Whatever changes the world waits for a running report first ([alone]). Do not start a scan in a running sim.
    internal suspend fun <T : Any> readReport(w: World, read: () -> T): T? = reportLock.withLock {
        // (An amateur season on file is a world of its own beside the career's, and it does not change once it is played.)
        if ((world !== w && w.book == null) || sim != null || busy != null) return@withLock null
        val asOf = version
        try { withContext(Dispatchers.Default) { dev.uem.em.game.Caches.room(w); read() } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        // Something was changed on the page in the middle of the reading (somebody signed, a lineup moved), and the reader tripped over it:
        // the page asks again for the world as it is now. Without such a change it is a fault of the report.
        catch (e: RuntimeException) { if (version == asOf) throw e; null }
    }

    /** What pages read lately (see [report] and [steadyReport]): a card that scrolls back into view has its content at once. */
    internal class KeptReport(val version: Int, val steady: Boolean, val value: Any, from: World) {
        private val from = java.lang.ref.WeakReference(from)
        /** Read from this very world: an amateur season's page has one of its own, and another once its box scores are worked out. */
        fun of(w: World) = from.get() === w
    }
    private val keptReports = object : LinkedHashMap<Any, KeptReport>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, KeptReport>?) = size > 24
    }
    // (On a phone all of this happens on the main thread; under Compose's test clock a report comes in on the thread that read it.)
    internal fun keptReport(id: Any, w: World): KeptReport? = synchronized(keptReports) { keptReports[id] }?.takeIf { it.of(w) }
    private fun dropReports() = synchronized(keptReports) { keptReports.clear() }
    internal fun keepReport(id: Any, version: Int, steady: Boolean, value: Any, w: World) = synchronized(keptReports) {
        // Only steady reports outlive the version of the world they were read from.
        keptReports.values.removeAll { !it.steady && it.version != version }
        keptReports[id] = KeptReport(version, steady, value, w)
        dev.uem.em.game.Caches.reports = keptReports.size
    }
    private var simJob: Job? = null
    private var lastAutosaveDay = 0

    private val prefs = app.getSharedPreferences("uem", android.content.Context.MODE_PRIVATE)
    fun setPicturesOnline(on: Boolean) { prefs.edit().putBoolean("pictures", on).apply() }
    /** People's pictures (FaceArt.MODES): photos then cartoon faces, cartoon faces for everyone, or the painted portraits. */
    fun setFaceMode(mode: String) { FaceArt.mode = mode; prefs.edit().putString("faces", mode).apply(); version++ }
    /** Interface colours: "dark", "light" or "system" (follow the phone). */
    var themeMode by mutableStateOf(prefs.getString("theme", "dark") ?: "dark")
    fun setTheme(mode: String) { themeMode = mode; prefs.edit().putString("theme", mode).apply() }
    /** Tips shown once on a new career (dismissed ones are remembered). */
    var tipsSeen by mutableStateOf(prefs.getStringSet("tips", emptySet())?.toSet() ?: emptySet())
    fun dismissTip(id: String) { tipsSeen = tipsSeen + id; prefs.edit().putStringSet("tips", tipsSeen).apply() }
    fun resetTips() { tipsSeen = emptySet(); prefs.edit().putStringSet("tips", emptySet()).apply() }
    /** Simulation speed: "auto" (default: half the cores, slowing down as the phone warms up), "full" (every core), "cool" (two cores and rests). */
    fun setSpeedMode(mode: String) { dev.uem.em.game.Advance.speedMode = mode; prefs.edit().putString("speed", mode).apply() }
    fun speedMode(): String = dev.uem.em.game.Advance.speedMode

    init {
        PictureStore.dir = File(app.filesDir, "pictures")
        AiArt.dir = File(app.filesDir, "pictures/ai")
        // The saved choice; without one, whatever is set already (on by default; tests switch it off first).
        Pics.online = prefs.getBoolean("pictures", Pics.online)
        FaceArt.mode = prefs.getString("faces", FaceArt.mode)?.takeIf { it in FaceArt.MODES } ?: FaceArt.mode
        dev.uem.em.game.Advance.speedMode = prefs.getString("speed", "auto") ?: "auto"
        runCatching { dev.uem.em.PerfLog.init(app) }
        BoxStore.store = store.pages()
        dev.uem.em.widget.CareerWidget.open = { if (sim == null && busy == null) refreshWidget() }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                while (holdInit) kotlinx.coroutines.delay(20)
                val from = android.os.SystemClock.elapsedRealtime()
                dev.uem.em.StartUp.load(src)
                val now = android.os.SystemClock.elapsedRealtime()
                runCatching { dev.uem.em.PerfLog.opened(app, "start", now - android.os.Process.getStartElapsedRealtime(), "of it the game's files ${now - from}") }
            } catch (e: Throwable) {
                startupError = e.stackTraceToString().take(4000)
                CrashLog.write(e, "start-up")
            }
            withContext(Dispatchers.Main) { ready = startupError == null; if (ready) { if (asked == null) resumeIfInterrupted(); answerWidget() } }
            // The first page has stood for a moment: this start did not fail (see StartGuard).
            kotlinx.coroutines.delay(4000)
            dev.uem.em.StartGuard.stands(getApplication())
        }
    }

    // ------------------------------------------------------------------ the open save across app restarts
    /** The save file in play, remembered while the app is in the background (cleared at the title screen). */
    fun rememberSession() { if (world != null) prefs.edit().putString("resume", slot).putString("lastSlot", slot).apply() }
    /** The save open last (also after a crash), offered at the top of the title screen. */
    fun lastSlot(): String? = prefs.getString("lastSlot", null)?.takeIf { n -> world == null && store.list().any { it.slot == n } }

    /** What still points at a career that is closed: caches kept between days, the picture lookups, the match records. */
    private fun releaseWorld() {
        Sheets.world = null; practice = null
        dropReports()
        Links.forget()
        BoxStore.clear()
        dev.uem.em.mgmt.Nations.forgetForm()
        dev.uem.em.mgmt.Legacy.forget()
        System.gc()
    }

    override fun onCleared() {
        Links.go = null
        releaseWorld()
        super.onCleared()
    }
    fun forgetSession() { prefs.edit().remove("resume").apply() }

    /**
     * Android may end the app's process while it is in the background (screen off, another app in front, a phone's
     * power saving): the next start reopens the save that was open, at the page it was on. Power managers often
     * report ending an app as if the user had closed it, so that is no reason to start at the title screen; only a
     * crash is (reopening could crash again), and the title screen then offers the save at the top.
     */
    private fun resumeIfInterrupted() {
        val name = prefs.getString("resume", null) ?: return
        if (world != null || busy != null || store.list().none { it.slot == name }) return
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val app = getApplication<Application>()
            val am = app.getSystemService(android.app.ActivityManager::class.java)
            val last = am?.let { runCatching { it.getHistoricalProcessExitReasons(app.packageName, 0, 1).firstOrNull() }.getOrNull() }
            val r = last?.reason
            val crashed = r == android.app.ApplicationExitInfo.REASON_CRASH || r == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE || r == android.app.ApplicationExitInfo.REASON_ANR
            if (crashed) { forgetSession(); return }
        }
        load(name)
    }

    /** What a tap on the home screen's widget asked for: its career and a page of it (widget.CareerWidget.PAGE), until that career is open. */
    private var asked: Pair<String, String>? = null
    fun fromWidget(slotName: String, page: String) { asked = slotName to page; answerWidget() }
    private fun answerWidget() {
        val (name, page) = asked ?: return
        val w = world
        if (w == null) { if (ready && busy == null) { if (store.list().any { it.slot == name }) load(name) else asked = null }; return }
        asked = null
        // (Another career is open: it stays open, and the widget shows it from its next save on.)
        if (slot != name) return
        val match = page.removePrefix("match:").toIntOrNull()
        if (page == "inbox") go(Screen.Inbox) else if (match != null && w.fixtures.getOrNull(match) != null) go(Screen.Match(match))
    }

    /**
     * The widget says what the career says now: after every save, and when a career was opened. Nothing is read while no widget is placed, but for [always]
     * (the game is left: a widget placed later has something to say at once).
     */
    fun refreshWidget(always: Boolean = false) {
        val w = world ?: return; val app = getApplication<Application>()
        if (!always && !dev.uem.em.widget.CareerWidget.placed(app)) return
        val team = Follow.current(this, w)?.let { w.teams.getOrNull(it) }
        val state = runCatching { dev.uem.em.widget.WidgetFacts.of(w, slot, team) }.getOrNull() ?: return
        val url = team?.let { Pics.team(it) }
        viewModelScope.launch(Dispatchers.IO) { dev.uem.em.widget.WidgetFacts.store(app, state, url) }
    }

    val screen get() = stack.last()
    /**
     * One id per page on the back stack: each page keeps its own saved state under it (scroll position, tabs,
     * dropdowns), so Back returns to where you were on the previous page. Ids of pages left are dropped.
     */
    private var pageSeq = 0L
    private val stackIds = ArrayList<Long>().apply { add(0L) }
    val pageKey: Long get() = stackIds.lastOrNull() ?: 0L
    /** Pages closed (their saved state can go). */
    val closedPages = mutableStateListOf<Long>()

    /** Opens a page. The page already on screen is not opened again (its own name in the header or a card). A name on a rebuilt amateur season's page opens the career's club or player (see [BookPages]). */
    fun go(to: Screen) { UiDefaults.open = null; val s = resolve(to) ?: return; if (stack.lastOrNull() == s) return; stack.add(s); stackIds.add(++pageSeq) }
    /** A page with one of its tabs open: where a button elsewhere leads ([UiDefaults.start]). */
    fun openAt(to: Screen, part: String) { go(to); UiDefaults.open = part }
    // Switching sections used to throw away the previous page. Keep navigation and saved UI keys only,
    // never a World or a composed page. Bound section history on phones used for very long sessions.
    private class Section(val screens: List<Screen>, val keys: List<Long>)
    private val previous = mutableStateListOf<Section>()
    val canGoBack get() = stack.size > 1 || previous.isNotEmpty()

    fun visit(section: Screen) {
        if (screen == section) return
        if (screen == Screen.Start || section == Screen.Start) { tab(section); return }
        previous.add(Section(stack.toList(), stackIds.toList()))
        if (previous.size > 8) closedPages.addAll(previous.removeAt(0).keys)
        stack.clear(); stack.add(section)
        stackIds.clear(); stackIds.add(++pageSeq)
    }

    fun back(): Boolean {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            closedPages.add(stackIds.removeAt(stackIds.lastIndex))
            return true
        }
        if (previous.isEmpty()) return false
        val last = previous.removeAt(previous.lastIndex)
        closedPages.addAll(stackIds)
        stack.clear(); stack.addAll(last.screens)
        stackIds.clear(); stackIds.addAll(last.keys)
        return true
    }
    /** Switch the page in place (a league's year or split): Back still returns to the page before it. */
    fun replace(to: Screen) { val s = resolve(to) ?: return; if (stack.isEmpty()) { go(s); return }; stack[stack.size - 1] = s; stackIds.removeLastOrNull()?.let { closedPages.add(it) }; stackIds.add(++pageSeq) }
    /** The page a link stands for: a nation's is its national team's, a name on an amateur season's page the career's own (see [BookPages]). */
    private fun resolve(to: Screen): Screen? = if (to is Screen.Nation) nation(to) else BookPages.resolve(this, to)

    /** A national team exists from its first event on; who asks for its page earlier gets it then. */
    private fun nation(s: Screen.Nation): Screen? {
        val w = world ?: return null
        w.nationalTeams.of(w.teams, s.titleId, s.code)?.let { return Screen.Team(it.id) }
        if (s.code !in dev.uem.em.data.GameData.countries || s.code in dev.uem.em.mgmt.Extras.UNINHABITED) return null
        if (sim != null || busy != null) { toast = "National teams open when the simulation pauses"; return null }
        val team = dev.uem.em.mgmt.Extras.nationalTeam(w, s.titleId, s.code)
        edit()
        return Screen.Team(team.id)
    }

    /** A fresh career, title screen or job. Back must never return to an earlier world. */
    fun tab(s: Screen) {
        previous.forEach { closedPages.addAll(it.keys) }
        previous.clear()
        closedPages.addAll(stackIds)
        stackIds.clear(); stack.clear(); stack.add(s); stackIds.add(++pageSeq)
        if (s == Screen.Start) forgetSession()
    }
    fun touch() { version++ }

    /** A change made from a screen (tactics, signings…): marks the game unsaved. */
    fun edit() {
        // Your coaches look at a lineup again right after you changed its roster (the other clubs' do at the end of the day).
        val w = world
        if (w != null && sim == null && busy == null) for (id in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) dev.uem.em.mgmt.Extras.lineupToday(w, w.teams[id])
        unsaved = true; version++
    }
    fun saves() = store.list()

    /**
     * A simulation still running on the open career is stopped first (it saves that career to its own file as it
     * ends), then [then] runs: loading or starting another career while one simulated let the old run's next save
     * land in the new career's file.
     */
    private fun afterSimStops(then: () -> Unit): Boolean {
        val job = simJob
        if (sim == null || job == null) return false
        cancel.set(true)
        toast = "Stopping the simulation and saving first…"
        viewModelScope.launch { job.join(); if (!runFailed) then() }
        return true
    }

    fun newGame(name: String, fictional: Boolean = false) {
        if (busy != null) return
        if (afterSimStops { newGame(name, fictional) }) return
        live = null
        busy = Busy("Building the world…", 0, 0)
        viewModelScope.launch {
            val w = withContext(Dispatchers.Default) {
                WorldGen.create(src, "${System.currentTimeMillis()}", name.ifBlank { "Career" }, Dates.today(), fictional = fictional).also { nw ->
                    // Your database edits apply to every new real-world game (matched by name).
                    if (!fictional && dbFile.exists()) runCatching { dev.uem.em.mgmt.Database.import(nw, dev.uem.em.data.Xlsx.read(dbFile.inputStream()), byKey = true) }.onSuccess { dbReport = it }
                    Links.prepare(nw)
                    // What the leagues' lineups usually have: the market shows a lineup's synergy from the first day (a day's work renews it).
                    dev.uem.em.sim.Composites.refresh(nw)
                }
            }
            // A new file: never overwrite an existing save with the same name. Its box scores (and archived seasons)
            // get a folder of their own, whatever the career is called.
            val newSlot = try {
                withContext(Dispatchers.IO) {
                    store.freeSlot(name.ifBlank { "Career" }).also { w.pagesKey = store.newPagesKey(it, w) }
                }
            } catch (e: java.io.IOException) {
                busy = null
                toast = "Could not start career: ${e.message}"
                return@launch
            }
            alone {
                dropReports()
                BoxStore.clear()
                slot = newSlot
                world = w
                interruptedDay = false
                unsavedState = false
            }
            dev.uem.em.game.Caches.open = java.lang.ref.WeakReference(w)
            lastAutosaveDay = w.day
            busy = null
            touch()
            tab(Screen.PickOrg)
        }
    }

    /** The role chosen for a new career. */
    var pickRole by mutableStateOf("coach-gm")
    /** Choosing an amateur club (a new career's club chooser, or the job offers after a dismissal). */
    var pickingAmateur by mutableStateOf(false)

    /** Opens the list of amateur clubs. A career that has not been played yet gets its national amateur leagues now, not on its first day. */
    fun chooseAmateur() {
        val w = world ?: return
        if (busy != null) return
        if (sim != null) { toast = "Stop the simulation first"; return }
        if (w.amateurNat >= 2) { pickingAmateur = true; return }
        busy = Busy("Setting up the amateur leagues…", 0, 0)
        viewModelScope.launch {
            try { withContext(Dispatchers.Default) { dev.uem.em.mgmt.PastPlaces.open(w) } }
            finally { busy = null; pickingAmateur = true; edit() }
        }
    }

    /** The club you are founding (null: none), and whether its page is open in the club chooser of a new career or among the job offers. */
    var plan by mutableStateOf<dev.uem.em.mgmt.OwnClub.Plan?>(null)
    var founding by mutableStateOf(false)
    /** You changed one of its first five: they stay when you change the game or the country. */
    var planTouched = false

    /** Opens the page that founds a club of your own. A career that has not been played yet gets its amateur leagues now, not on its first day. */
    fun openFounding() {
        val w = world ?: return
        if (busy != null) return
        if (sim != null) { toast = "Stop the simulation first"; return }
        fun open() { draftClub(); if ((w.userOrg < 0 && !w.spectator) || w.sacked) founding = true else go(Screen.Found) }
        if (w.amateurNat >= 2) { open(); return }
        busy = Busy("Setting up the amateur leagues…", 0, 0)
        viewModelScope.launch {
            try { withContext(Dispatchers.Default) { dev.uem.em.mgmt.PastPlaces.open(w) } }
            finally { busy = null; edit() }
            open()
        }
    }

    /** A plan to start from, unless one is there: your main game, and the country the phone is set to. */
    fun draftClub() {
        val w = world ?: return
        if (plan?.let { p -> p.titleId in w.titles && w.amScenes.any { it.titleId == p.titleId && it.country == p.country } } == true) return
        val title = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it] }?.firstOrNull { it.active }?.titleId ?: w.titles.firstOrNull() ?: "lol"
        val list = dev.uem.em.mgmt.OwnClub.countries(w, title)
        val home = java.util.Locale.getDefault().country
        planTouched = false
        plan = dev.uem.em.mgmt.OwnClub.suggest(w, title, if (home in list) home else if ("US" in list) "US" else list.firstOrNull() ?: "US", System.nanoTime()).withCrest(System.nanoTime())
    }

    /** Founds the club as planned: you run it from today. */
    fun foundClub() {
        val w = world ?: return
        val p = plan ?: return
        if (busy != null) return
        if (sim != null) { toast = "Stop the simulation first"; return }
        val why = dev.uem.em.mgmt.OwnClub.problem(w, p)
        if (why != null) { toast = why; return }
        val new = w.userOrg < 0 && !w.spectator
        busy = Busy("Founding ${p.name.trim()}…", 0, 0)
        viewModelScope.launch {
            var done = false
            try {
                withContext(Dispatchers.Default) {
                    if (new) w.role = pickRole
                    dev.uem.em.mgmt.OwnClub.found(w, p)
                }
                done = true
            } finally {
                busy = null
                dropReports()
                edit()
            }
            if (!done) return@launch
            founding = false; pickingAmateur = false; plan = null
            tab(Screen.Home)
            save(silent = true)
        }
    }

    /** You run an amateur club from today (see mgmt.AmateurJobs): in a new career, after a dismissal, or leaving your club for it. */
    fun runAmateur(scene: Int, club: Int) {
        val w = world ?: return
        if (busy != null) return
        if (sim != null) { toast = "Stop the simulation first"; return }
        val new = w.userOrg < 0 && !w.spectator
        busy = Busy("Meeting the players…", 0, 0)
        viewModelScope.launch {
            var done = false
            try {
                done = withContext(Dispatchers.Default) {
                    val team = dev.uem.em.mgmt.AmateurJobs.prepare(w, scene, club) ?: return@withContext false
                    if (new) w.role = pickRole
                    w.spectator = false
                    dev.uem.em.mgmt.Career.takeJob(w, team.orgId)
                    true
                }
            } finally {
                busy = null
                dropReports()
                edit()
            }
            if (!done) { toast = "This club cannot be taken over"; return@launch }
            pickingAmateur = false
            tab(Screen.Home)
            save(silent = true)
        }
    }

    fun chooseOrg(orgId: Int, role: String = "coach-gm") {
        val w = world ?: return
        w.userOrg = orgId
        w.role = role
        w.spectator = false
        dev.uem.em.mgmt.Career.setupBoard(w)
        touch()
        tab(Screen.Home)
        save(silent = true)
    }

    /** Save, then write this career to a file the user picked (zip with checksums). */
    /** Settings → Performance log → Save as file: the whole log, as CSV. */
    fun exportPerfLog(uri: android.net.Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { dev.uem.em.PerfLog.exportTo(getApplication(), uri) }
            toast = if (ok) "Performance log saved" else "The performance log could not be saved"
        }
    }

    fun exportSave(uri: android.net.Uri) {
        val w = world ?: return
        if (needsReload() || busy != null) return
        if (sim != null) { toast = "Stop the simulation first, then export"; return }
        viewModelScope.launch {
            saveLock.withLock {
                if (world !== w) return@withLock
                val seq = changes
                try {
                    withContext(Dispatchers.IO) {
                        store.save(slot, w)
                        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { store.export(slot, it) } ?: error("Cannot write the file")
                    }
                    saved(seq)
                    toast = "Exported ${w.name}"
                } catch (e: Exception) {
                    toast = "Export failed: ${e.message}"
                }
            }
        }
    }

    /** Import an exported career into a new save slot (checked before anything is written). */
    fun importSave(uri: android.net.Uri, done: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                val r = saveLock.withLock {
                    withContext(Dispatchers.IO) { getApplication<Application>().contentResolver.openInputStream(uri)?.use { store.import(it) } ?: error("Cannot read the file") }
                }
                toast = "Imported as \"${r.name}\"" + if (r.renamed) " (renamed: a save with that name exists)" else ""
            } catch (e: Exception) {
                toast = "Import failed: ${e.message}"
            }
            done()
        }
    }

    // ------------------------------------------------------------------ database editor

    /** The edited spreadsheet applied to every new real-world game (kept on the phone). */
    private val dbFile = File(app.filesDir, "database-edits.xlsx")
    fun hasDatabaseEdits() = dbFile.exists()
    fun clearDatabaseEdits() { dbFile.delete(); toast = "New games use the original database again" }

    /** Write the world's database to a spreadsheet the user picked (.xlsx for Google Sheets / Excel). */
    fun exportDatabase(uri: android.net.Uri) {
        val w = world ?: return
        if (busy != null) return
        busy = Busy("Writing the spreadsheet…", 0, 0)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { getApplication<Application>().contentResolver.openOutputStream(uri)?.use { dev.uem.em.mgmt.Database.export(w, it) } ?: error("Cannot write the file") }
                toast = "Database exported: open it in Google Sheets or Excel, edit, and import it back"
            } catch (e: Exception) { toast = "Export failed: ${e.message}" }
            busy = null
        }
    }

    /** Last import's report (shown in Settings). */
    var dbReport by mutableStateOf<dev.uem.em.mgmt.Database.Report?>(null)

    /** Read an edited spreadsheet (.xlsx or a .csv sheet) into this save, and optionally keep it for new games. */
    fun importDatabase(uri: android.net.Uri, forNewGames: Boolean) {
        val w = world ?: return
        if (busy != null) return
        busy = Busy("Reading the spreadsheet…", 0, 0)
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val bytes = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Cannot read the file") }
                val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
                val book = withContext(Dispatchers.Default) { if (isZip) dev.uem.em.data.Xlsx.read(bytes.inputStream()) else linkedMapOf("Sheet" to dev.uem.em.data.Xlsx.readCsv(String(bytes))) }
                val rep = withContext(Dispatchers.Default) { dev.uem.em.mgmt.Database.import(w, book, byKey = false) }
                if (forNewGames && isZip) withContext(Dispatchers.IO) { dbFile.writeBytes(bytes) }
                dbReport = rep
                Links.forget()
                unsaved = true
                touch()
                toast = "Imported: " + rep.text() + if (forNewGames && isZip) " Kept for new games." else ""
            } catch (e: Exception) { toast = "Import failed: ${e.message}" }
            busy = null
        }
    }

    /**
     * Download every picture the game knows (all games, flags, your picture links) into the app's own
     * storage, permanently: they show without internet. Works from the start menu (no career needed).
     */
    fun downloadAllPictures() {
        if (busy != null) return
        cancel.set(false)
        viewModelScope.launch {
            busy = Busy("Preparing the picture list…", 0, 0)
            val urls = withContext(Dispatchers.Default) { GameData.init(src); Pics.init(src); Pics.everything(world) }
            busy = Busy("Downloading pictures…", 0, urls.size)
            val (ok, fail) = withContext(Dispatchers.IO) { PictureStore.download(urls, { d, n -> busy = Busy("Downloading pictures… (stored for good)", d, n) }, cancel) }
            busy = null
            toast = "Pictures stored on the phone: ${PictureStore.count()} (${PictureStore.bytes() / (1024 * 1024)} MB). New now: $ok" + if (fail == 0) "" else if (PictureStore.paused) "; $fail are left: the picture service asks for a break, try again in an hour" else ". $fail are missing: ${missing()}"
        }
    }

    /** Which sites did not hand over their pictures, and why (Settings on the title screen keeps the whole list). */
    private fun missing(): String = PictureStore.missedLines().let { l -> l.take(2).joinToString("; ") + (if (l.size > 2) "; and more" else "") } + ". The game shows drawings instead."

    /** Download pictures into the phone's picture cache so they show offline. */
    /** Apply the box score settings now (otherwise at the next season's end), then save. */
    fun applyBoxRetention() {
        val w = world ?: return
        if (busy != null || sim != null) return
        busy = Busy("Removing old box scores…", 0, 0)
        viewModelScope.launch {
            val r = try {
                alone { withContext(Dispatchers.IO) { dev.uem.em.game.BoxRetention.apply(w) { d, n -> busy = Busy("Removing old box scores…", d, n) } } }
            } catch (e: Exception) { toast = "Could not remove old box scores: ${e.message}"; null }
            busy = null
            if (r != null) {
                toast = if (r.deleted + r.replaysCleared == 0) "Nothing to remove: every box score is within your settings"
                    else "Removed ${r.deleted} old box scores" + (if (r.replaysCleared > 0) " and ${r.replaysCleared} 2D replays" else "") + " (${dev.uem.em.core.counted(r.pagesRemoved, "weekly file")} deleted)"
                unsaved = true; touch(); save(silent = true)
            }
        }
    }

    /** Remove every stored 2D replay of this career now (box scores stay). */
    fun deleteAllReplays() {
        val w = world ?: return
        if (busy != null || sim != null) return
        busy = Busy("Removing 2D replays…", 0, 0)
        viewModelScope.launch {
            val n = try {
                alone { withContext(Dispatchers.IO) { BoxStore.stripAllReplays(w) { d, t -> busy = Busy("Removing 2D replays…", d, t) } } }
            } catch (e: Exception) { toast = "Could not remove the replays: ${e.message}"; null }
            busy = null
            if (n != null) {
                toast = if (n == 0) "No 2D replays stored" else "Removed the 2D replays of ${count(n, "game")} (box scores kept)"
                unsaved = true; touch(); save(silent = true)
            }
        }
    }

    // ------------------------------------------------------------------ AI pictures (optional, the player's own key)

    /** Provider ("off", "openai", "gemini"), key, model and quality for AI pictures; kept on this phone only. */
    var aiProvider by mutableStateOf(prefs.getString("aiProvider", "off") ?: "off")
        private set
    var aiKey by mutableStateOf(prefs.getString("aiKey", "") ?: "")
        private set
    var aiModel by mutableStateOf(prefs.getString("aiModel", "") ?: "")
        private set
    var aiQuality by mutableStateOf(prefs.getString("aiQuality", "low") ?: "low")
        private set
    var aiKinds by mutableStateOf(prefs.getStringSet("aiKinds", AiArt.KINDS.map { it.first }.toSet())?.toSet() ?: AiArt.KINDS.map { it.first }.toSet())
        private set
    fun setAi(provider: String = aiProvider, key: String = aiKey, model: String = aiModel, quality: String = aiQuality, kinds: Set<String> = aiKinds) {
        aiProvider = provider; aiKey = key.trim(); aiModel = model.trim(); aiQuality = quality; aiKinds = kinds
        prefs.edit().putString("aiProvider", provider).putString("aiKey", aiKey).putString("aiModel", aiModel).putString("aiQuality", quality).putStringSet("aiKinds", kinds).apply()
    }

    /**
     * Draw the missing AI pictures (up to `limit`), one at a time, behind a progress screen with Stop. A failure
     * stops the run and says why (a wrong key, no credit, a refused description…); pictures drawn so far stay.
     */
    fun generateAiArt(limit: Int) {
        if (busy != null || sim != null || aiProvider == "off" || aiKey.isBlank()) return
        val w = world
        cancel.set(false)
        busy = Busy("Drawing pictures…", 0, 0)
        viewModelScope.launch {
            var done = 0; var error: String? = null
            try {
                val jobs = withContext(Dispatchers.Default) { AiArt.missing(w, aiKinds) }.take(limit)
                for ((i, job) in jobs.withIndex()) {
                    if (cancel.get()) break
                    busy = Busy("Drawing ${job.name}…", i, jobs.size)
                    try { withContext(Dispatchers.IO) { AiArt.generate(job, aiProvider, aiKey, aiModel, aiQuality) }; done++; AiArt.revision++ }
                    catch (e: Exception) { error = "${job.name}: ${e.message}"; break }
                }
            } finally { busy = null }
            toast = when {
                error != null -> "Stopped after $done pictures — $error"
                cancel.get() -> "Stopped: $done pictures drawn"
                done == 0 -> "Nothing to draw: every fictional entity of those kinds has a picture"
                else -> "Drew $done pictures"
            }
            touch()
        }
    }

    fun clearAiArt() { AiArt.clear(); AiArt.revision++; toast = "AI pictures removed: the game's own art is back"; touch() }

    /** Bytes of this career's stored box score pages. */
    fun boxBytes(): Long = world?.let { runCatching { store.pages().bytes(it.pagesName()) }.getOrDefault(0L) } ?: 0L

    fun downloadPictures(titles: Set<String>) {
        val w = world ?: return
        if (busy != null) return
        val urls = Pics.allFor(w, titles) + w.images.values
        if (urls.isEmpty()) { toast = "No pictures to download"; return }
        busy = Busy("Downloading pictures…", 0, urls.size)
        cancel.set(false)
        viewModelScope.launch {
            val (ok, fail) = withContext(Dispatchers.IO) { PictureStore.download(urls, { d, n -> busy = Busy("Downloading pictures… (stored for good)", d, n) }, cancel) }
            busy = null
            toast = "Pictures saved for offline use: $ok new" + if (fail == 0) "" else if (PictureStore.paused) " ($fail are left: the picture service asks for a break, try again in an hour)" else ". $fail are missing: ${missing()}"
        }
    }

    /** The spectator team picker is open (before the spectator career starts). */
    var pickingSpectator by mutableStateOf(false)

    /** Spectator career: no club; follow the teams picked (by game) and watch any match. */
    fun chooseSpectator(follow: Collection<Int> = emptyList()) {
        val w = world ?: return
        pickingSpectator = false
        w.userOrg = -1
        w.spectator = true
        w.board = null
        for (id in follow) if (id !in w.followed) w.followed.add(id)
        // Nobody picked: start by following the strongest team of each game.
        if (w.followed.isEmpty()) for (id in w.titles) w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 }.maxByOrNull { it.elo }?.let { w.followed.add(it.id) }
        touch()
        tab(Screen.Home)
        save(silent = true)
    }

    fun load(slotName: String, generation:Int=0) {
        if (busy != null) return
        if (afterSimStops { load(slotName,generation) }) return
        live = null
        busy = Busy("Loading…", 0, 0)
        val clock = dev.uem.em.persist.LoadClock
        clock.start()
        viewModelScope.launch {
            // Finish queued writes and a page's report before clearing the shared pages or changing the active slot.
            alone {
                // The career open now is let go first: a long career is hundreds of megabytes, and holding it while the other
                // file is read needed twice that.
                if (world != null) {
                    tab(Screen.Start); forgetSession()
                    world = null
                    releaseWorld()
                }
                clock.mark("waiting")
                try {
                    var destination=slotName
                    val w = withContext(Dispatchers.IO) {
                        val loaded=if (generation==0) store.loadUnchecked(slotName) else
                            store.recoverCopy(slotName,generation).also { destination=it.first }.second
                        loaded.also { lw ->
                            // The maps the patches of this career made are drawn side by side (most of this step), then found ready.
                            kotlinx.coroutines.coroutineScope { for (m in lw.customMaps) launch(Dispatchers.Default) { runCatching { dev.uem.em.sim.MapForge.compile(m) } } }
                            Catalogue.applyCustom(lw)
                            clock.mark("custom")
                            // Saves from the first native version: add staff, sponsors, salaries and a board.
                            dev.uem.em.mgmt.Economy.ensureSetup(lw, src)
                            // Between two seasons the real teams of the past take their places now, not on the next day played.
                            dev.uem.em.mgmt.PastPlaces.open(lw)
                            if (lw.userOrg >= 0 && lw.board == null) dev.uem.em.mgmt.Career.setupBoard(lw)
                            // (A career from before the coaches looked every day: once.)
                            dev.uem.em.mgmt.Extras.lineupParts(lw).runAll()
                            clock.mark("setup")
                            // The names the first page links and the integrity check both only read the career: side by side.
                            kotlinx.coroutines.coroutineScope {
                                if (generation == 0) launch(Dispatchers.Default) { store.check(lw) }
                                Links.prepare(lw)
                                clock.mark("names")
                            }
                        }
                    }
                    slot = destination
                    world = w
                    interruptedDay = false
                    dev.uem.em.game.Caches.open = java.lang.ref.WeakReference(w)
                    lastAutosaveDay = w.day
                    unsaved = false
                    touch()
                    tab(if (w.userOrg >= 0 || w.spectator) Screen.Home else Screen.PickOrg)
                    rememberSession()
                    answerWidget(); refreshWidget()
                    // The latest file was damaged or missing: say which copy opened (the inbox has the details).
                    if (generation>0) toast="Opened backup $generation in a separate career. The original is unchanged."
                    else store.lastLoad?.takeIf { it.slot == slotName && it.recovered }?.let { r -> unsaved = true; toast = "The latest save could not be read: opened the ${r.source}. Save to replace the damaged file." }
                } catch (e: Exception) {
                    toast = "Could not load: ${e.message}"
                    asked = null
                } finally {
                    busy = null
                }
            }
            // The second frame from here comes when the first page is drawn.
            repeat(2) { kotlinx.coroutines.android.awaitFrame() }
            clock.mark("first page")
            if (clock.stop() && world != null) runCatching { dev.uem.em.PerfLog.opened(getApplication(), "open", clock.total, clock.text) }
        }
    }

    /** "Save as new file" dialog open (from the top bar, the sidebar or Settings). */
    var saveAsOpen by mutableStateOf(false)

    /** Default label for a new save file: club, season and in-game date. */
    fun defaultSaveLabel(w: World) = "${w.orgs.getOrNull(w.userOrg)?.short ?: w.name} S${w.season} ${Dates.short(w.day)}"

    /** Save to a new file (the current file is kept as it is); later saves go to the new file. */
    fun saveAs(label: String) {
        val w = world ?: return
        if (busy != null || needsReload()) return
        // The simulation changes the world while it runs; a copy is made between runs.
        if (sim != null) { toast = "Stop the simulation first, then save as a new file"; return }
        viewModelScope.launch {
            saveLock.withLock {
                try {
                    if (world !== w) return@withLock
                    val seq = changes
                    val s = withContext(Dispatchers.IO) { store.saveAs(label.ifBlank { defaultSaveLabel(w) }, w) }
                    slot = s
                    saved(seq)
                    rememberSession()
                    lastAutosaveDay = w.day
                    toast = "Saved as a new file: ${label.ifBlank { defaultSaveLabel(w) }}"
                } catch (e: Exception) {
                    toast = "Save failed: ${e.message}"
                }
            }
        }
    }

    fun renameSave(slotName: String, label: String) { runCatching { store.rename(slotName, label) } }

    /** Save on a background thread; never two at once. During a simulation it is made at the end of the current day. */
    fun save(silent: Boolean = false, auto: Boolean = false) {
        val w = world ?: return
        if (needsReload()) return
        if (sim != null) { saveRequested = true; if (!silent) toast = "Saving at the end of this day…"; return }
        viewModelScope.launch {
            saveLock.withLock {
                if (world !== w || interruptedDay) return@withLock
                val seq = changes
                try {
                    val t0 = System.currentTimeMillis()
                    withContext(Dispatchers.IO) { store.save(slot, w) }
                    savedForTest?.invoke(slot, w.season, w.day)
                    saved(seq)
                    lastAutosaveDay = w.day
                    if (!silent) toast = "Saved (${System.currentTimeMillis() - t0} ms)"
                } catch (e: Exception) {
                    // An automatic save that a change interrupted (the world changed while it was written) is simply
                    // made again a little later; the previous save file is untouched either way.
                    if (auto && autoRetries++ < 3) scheduleAutosave() else toast = "Save failed: ${e.message}"
                }
            }
        }
    }
    private var autoRetries = 0

    /** A save written: unsaved again if changes came while it was being written (they are saved next). */
    private fun saved(seq: Long) {
        autoRetries = 0
        if (changes == seq) unsavedState = false else scheduleAutosave()
        refreshWidget()
    }

    enum class Span(val years: Int = 0) { DAY, NEXT_MATCH, WEEK, MONTH, SEASON_END, YEARS_2(2), YEARS_5(5), YEARS_10(10), WORLDS, INFINITE }

    /** Days until the day before this season's (next) World Championship: your game's first, else the earliest. */
    fun daysToWorlds(w: World): Int? {
        val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.toSet() ?: w.followed.mapNotNull { w.teams.getOrNull(it)?.titleId }.toSet()
        val next = w.comps.filter { it.season == w.season && it.tier == dev.uem.em.model.CompTier.WORLDS && it.status == 0 && it.startDay > w.day + 1 }
        val pick = next.filter { it.titleId in mine }.minByOrNull { it.startDay } ?: next.minByOrNull { it.startDay } ?: return null
        return pick.startDay - w.day - 1
    }

    /**
     * Save now (on the IO thread, waiting for it); used by simulations between days. [into] is the file the run
     * belongs to (taken when it started), never whichever file is selected by then.
     */
    private suspend fun saveNow(w: World, silent: Boolean = true, into: String = slot): Boolean = saveLock.withLock {
        val seq = changes
        try {
            val t0 = System.currentTimeMillis()
            withContext(Dispatchers.IO) { store.save(into, w) }
            savedForTest?.invoke(into, w.season, w.day)
            if (sim == null) saved(seq) else { unsavedState = changes != seq; refreshWidget() }
            lastAutosaveDay = w.day
            if (!silent) toast = "Saved (${System.currentTimeMillis() - t0} ms)"
            true
        } catch (e: Exception) { toast = "Save failed: ${e.message}"; false }
    }

    /**
     * Simulate while every screen stays usable (like Basketball GM): the world changes on the main thread a day at a
     * time, between screens, while the day's series run on the simulation threads; results, tables and news appear as
     * the days pass. The longer days (the season's end, national squads named) run the same way, in more steps, with
     * what is happening shown on the simulation bar. A
     * foreground service keeps it going with the screen off or the app in the background, and the screen stays on
     * while it runs in front. Saved at the end of each season it runs through and when it ends (each save writes the
     * whole career, so none in between), and at once when asked: Save, or the app going to the background.
     */
    /** Set by the activity: asks once for the notification permission (the run's progress with the screen off). */
    var beforeSim: (() -> Unit)? = null

    private fun runSim(label: String, days: Int?, stopForUser: Boolean = false, autopilot: Boolean = false, endDay: Int? = null, stops: SimStops? = null, after: (Int, Boolean) -> Unit = { _, _ -> }) {
        val w = world ?: return
        if (sim != null || busy != null || live != null || needsReload()) return
        runCatching { beforeSim?.invoke() }
        runFailed = false
        cancel.set(false)
        saveRequested = false
        // The file this run saves into, whatever is opened later.
        val runSlot = slot
        // A notification drops down when it is over (SimNotice); the last one's is history.
        val report = dev.uem.em.game.SimReport(w); val began = android.os.SystemClock.elapsedRealtime()
        dev.uem.em.SimNotice.clear(getApplication())
        sim = SimState(label, 0, days ?: 0, endDay ?: 0)
        val app = getApplication<Application>()
        simJob = viewModelScope.launch {
            // An autosave may still be writing this world, a page may be reading it: the simulation changes it, so it waits for both.
            alone { }
            if (autopilot) w.autopilot = true
            dev.uem.em.PerfLog.simulating = true; dev.uem.em.PerfLog.detail = w.simDetail
            var reason: String? = null
            var done = 0; var forUser = false
            val startSeason = w.season
            // Screens redraw about once a second while it runs (not after every day): drawing a full screen of
            // tables after each simulated day kept the main thread and the graphics busy, and the phone warm.
            var refreshed = System.nanoTime()
            try {
                SimService.update(app, label, 0, days ?: 0)
                if (stops!=null) withContext(Dispatchers.Default) { stops.prepare() }
                val startedAt=System.nanoTime()
                while ((days == null || done < days) && (endDay == null || w.day < endDay) && !cancel.get()) {
                    stops?.beforeDay()
                    if (stopForUser && done > 0 && Advance.userPlaysOn(w, w.day + 1)) { forUser = true; break }
                    // The phone's temperature sets the pace (threads, rests between days); never the results.
                    Advance.heat = dev.uem.em.Thermal.level(app)
                    val dayStart = System.nanoTime()
                    val season = w.season
                    // The season's end and the days national squads are named take longer: they run like every other
                    // day (every screen stays usable), with what is going on shown on the simulation bar.
                    val heavy = Advance.heavyDay(w)
                    if (heavy != null) sim = SimState(heavy, done, days ?: 0, endDay ?: 0, Advance.heat)
                    // The day in small steps with a pause between each (taps and frames are handled in between);
                    // what only reads the world (the series, the scrims' games, the national pools) runs on the
                    // simulation threads.
                    val r = Advance.DayRun(w)
                    val steps = if (dev.uem.em.PerfLog.on) dev.uem.em.PerfLog.MainSteps() else null
                    suspend fun run(st: Advance.DayRun.Step) {
                        st.parts?.let { p -> inParts(st.name, p(), steps); return }
                        st.compute?.let { c -> withContext(Dispatchers.Default) { c() } }
                        val start = System.nanoTime()
                        st.work()
                        steps?.record(st.name, System.nanoTime() - start)
                        yield()
                    }
                    for (st in r.startSteps()) run(st)
                    // The lineups and the results of a day with hundreds of series come in parts of a few milliseconds.
                    while (true) {
                        val b = inParts("lineups", r.batchParts(), steps) ?: break
                        val out = withContext(Dispatchers.Default) { Advance.sims(b) }
                        inParts("match results", r.applyParts(b, out), steps)
                    }
                    for (st in r.finishSteps()) run(st)
                    // Close to the memory limit (late in a long career's season), the speed caches make room first.
                    withContext(Dispatchers.Default) { dev.uem.em.game.Caches.relieve(w) }
                    done++
                    unsaved = true
                    val now = System.nanoTime()
                    val eta=if (stops==null && !stopForUser) dev.uem.em.game.remainingTime(now-startedAt,done,days ?: 0) else ""
                    sim = SimState(label, done, days ?: 0, endDay ?: 0, Advance.heat,eta)
                    if (now - refreshed >= REFRESH_NS || w.season != season || heavy != null) { refreshed = now; touch() }
                    SimService.update(app, "$label · ${Dates.format(w.day)}"+(if (eta.isEmpty()) "" else " · $eta left"), done, days ?: 0)
                    // A rest after the day (Auto once the phone warms up, Cool always): the processor idles and the
                    // screens stay responsive.
                    val workMs = (System.nanoTime() - dayStart) / 1_000_000
                    val rest = Advance.restAfter(workMs)
                    var left = rest
                    while (left > 0 && !cancel.get() && !saveRequested) { val d = minOf(left, 100L); delay(d); left -= d }
                    // Settings → Performance log (when recording): the day's time, the rest and the phone's state.
                    if (dev.uem.em.PerfLog.on) dev.uem.em.PerfLog.day(app, w.day, workMs, rest, steps)
                    // Saved at the end of each season it runs through (and when it ends, below), not every few weeks:
                    // a save writes the whole career. Also when asked ("Save now", or the app going to the background).
                    if (saveRequested || w.season != season) {
                        val asked = saveRequested
                        saveRequested = false
                        sim = SimState("Saving…", done, days ?: 0, endDay ?: 0)
                        if (!saveNow(w, silent = !asked, into = runSlot)) {
                            runFailed = true
                            break
                        }
                        sim = SimState(label, done, days ?: 0, endDay ?: 0)
                    }
                    if (stops != null) {
                        reason = stops.reason()
                        if (reason != null) break
                    }
                    // Your club picks in an expansion draft: nothing goes on without you, whatever the run was to stop at.
                    if (dev.uem.em.mgmt.ExpansionDraft.waits(w) != null) { reason = "Expansion draft: your turn to pick"; break }
                    yield()
                }
            } catch (e: Exception) {
                interruptedDay = true
                runFailed = true
                toast = "Simulation stopped: ${e.message}. Reload the last save."
                CrashLog.write(e, "simulation")
            } finally {
                if (autopilot) w.autopilot = false
                dev.uem.em.PerfLog.simulating = false
                SimService.stop(app)
            }
            // Autosave after every Continue, whatever its length (unless switched off in Settings); nothing else
            // starts until it is written.
            val shouldSave = w.autosave != "off" || saveWhenIdle || saveRequested
            saveWhenIdle = false
            saveRequested = false
            if (!runFailed && shouldSave) {
                sim = SimState("Saving…", done, days ?: 0, endDay ?: 0)
                if (!saveNow(w, into = runSlot)) runFailed = true
            }
            val took = android.os.SystemClock.elapsedRealtime() - began
            if (!cancel.get() && dev.uem.em.SimNotice.due(app, took)) {
                val title = if (runFailed) "The simulation stopped" else reason ?: if (forUser) "Match day: your team plays tomorrow" else dev.uem.em.game.SimReport.title(w)
                val time = "${report.span(w)} in ${dev.uem.em.game.SimReport.took(took)}"
                val lines = if (runFailed) listOf(toast ?: "Open the game to see why.") else
                    listOf(if (reason == null && !forUser) time else "${Dates.format(w.day)} · $time") + withContext(Dispatchers.Default) { runCatching { report.lines(w) }.getOrDefault(emptyList()) }
                dev.uem.em.SimNotice.show(app, title, lines)
            }
            sim = null
            touch()
            if (runFailed) return@launch
            if (autopilot && w.season != startSeason) toast = if (cancel.get()) "Stopped in season ${w.season}" else "Simulated to ${Dates.format(w.day)}"
            if (reason != null) toast = reason
            else if (stops != null && done == days) toast = "One year passed without a selected event"
            after(done, forUser)
        }
    }

    /** Goes through [parts] on this (the main) thread with a pause after each, so frames and taps get in; the last one's value. */
    private suspend fun <T> inParts(name: String, parts: Sequence<T>, steps: dev.uem.em.PerfLog.MainSteps?): T? {
        val all = parts.iterator()
        var last: T? = null
        while (true) {
            val start = System.nanoTime()
            val more = all.hasNext()
            if (more) last = all.next()
            steps?.record(name, System.nanoTime() - start)
            if (!more) return last
            yield()
        }
    }

    internal fun simUntil(events: Set<StopEvent>) {
        val w = world ?: return
        if (events.isEmpty() || sim != null || busy != null || live != null) return
        val stops = SimStops(w,events)
        val due = stops.reason()
        if (due != null) { toast = due; return }
        runSim("Waiting for selected events", 366, stops = stops)
    }

    fun advance(span: Span) {
        val w = world ?: return
        if (busy != null || sim != null) return
        when {
            span == Span.INFINITE -> { runSim("Simulating until you stop", null, autopilot = true); return }
            span.years > 0 -> {
                val endDay = Season.endDay(lastSeason(w, span))
                runSim("Simulating ${count(span.years, "season")}", maxOf(1, endDay - w.day), autopilot = true, endDay = endDay) { _, _ ->
                    toast = if (cancel.get()) "Stopped in season ${w.season}" else "The ${w.season} season is over. ${w.season + 1} begins on 1 January."
                }
                return
            }
        }
        val days = when (span) {
            Span.DAY -> 1
            Span.WEEK -> 7
            Span.MONTH -> 30
            Span.NEXT_MATCH -> 60
            // To the last day of the competitions, with every roster as it played; from there to New Year, when the next season begins.
            Span.SEASON_END -> maxOf(1, (if (Season.over(w)) Season.newYear(w.season) else Season.endDay(w.season)) - w.day)
            Span.WORLDS -> daysToWorlds(w) ?: run { toast = "This season's World Championships are under way or finished"; return }
            else -> 1
        }
        runSim(if (span == Span.NEXT_MATCH) "Simulating to the next match" else "Simulating", days, stopForUser = span == Span.NEXT_MATCH) { _, forUser ->
            if (forUser) toast = "Match day: your team plays tomorrow"
        }
    }

    /** The last season of a run over several: this one is the first, unless it is over already. */
    fun lastSeason(w: World, span: Span): Int = w.season + span.years - (if (Season.over(w)) 0 else 1)

    /** What [Span.SEASON_END] is called today. */
    fun seasonEndLabel(w: World): String = if (Season.over(w)) "To 1 January (season ${w.season + 1})" else "To the end of the season"

    /** Simulate to a date picked on the calendar (the day before it starts, so you see that day's matches). */
    fun advanceTo(day: Int) {
        val w = world ?: return
        if (busy != null || sim != null) return
        if (day <= w.day) { toast = "Pick a date after ${Dates.format(w.day)}"; return }
        val n = day - w.day
        runSim("Simulating to ${Dates.format(day)}", n, autopilot = n > 200) { done, _ -> if (done == n) toast = "Simulated to ${Dates.format(w.day)}" }
    }

    /** Simulate up to the day before a fixture, then watch (or play) it live. */
    fun advanceAndWatch(fixtureId: Int) {
        val w = world ?: return
        if (busy != null || sim != null) return
        val f = w.fixtures[fixtureId]
        val days = f.day - 1 - w.day
        if (days <= 0) { startLive(fixtureId, spectate = !w.isMine(f.a) && !w.isMine(f.b)); return }
        runSim("Simulating to match day", days, stopForUser = true) { _, forUser ->
            if (!f.done && f.day <= w.day + 1) startLive(fixtureId, spectate = !w.isMine(f.a) && !w.isMine(f.b))
            else if (forUser) toast = "Stopped: your team plays tomorrow"
        }
    }

    fun stop() = cancel.set(true)

    /** Strategy laboratory results (sandbox; never saved): fixture id to trials. */
    var labResult by mutableStateOf<Pair<Int, List<dev.uem.em.mgmt.Prep.Trial>>?>(null)
    /** The mock draft on the practice page. */
    internal var practice by mutableStateOf<PracticeDraft?>(null)

    /** Run the sandbox laboratory in the background (cancellable with Stop); the world is not changed. */
    fun runLab(fixtureId: Int, teamId: Int, options: List<Pair<String, dev.uem.em.model.PrepPlan>>, n: Int) {
        val w = world ?: return
        if (busy != null) return
        cancel.set(false)
        val label = "Strategy laboratory (sandbox)…"
        busy = Busy(label, 0, options.size * n)
        simJob = viewModelScope.launch {
            val res = try {
                withContext(Dispatchers.Default) {
                    dev.uem.em.mgmt.Prep.laboratory(w, w.fixtures[fixtureId], teamId, options, n, progress = { d, total -> busy = Busy(label, d, total) }, cancelled = { cancel.get() })
                }
            } catch (e: Exception) { toast = "Laboratory stopped: ${e.message}"; null }
            busy = null
            if (res != null) { labResult = fixtureId to res; if (cancel.get()) toast = "Laboratory stopped: partial results" }
        }
    }

    /** A series being played live (draft / veto and the 2D view). */
    var live by mutableStateOf<LiveMatch?>(null)
        private set
    /** A second one beside it, on a wide screen ([LiveStage]). */
    var beside by mutableStateOf<LiveMatch?>(null)
        private set

    /** The coaches play a series left unfinished to its end. */
    private fun byCoaches(w: World, state: dev.uem.em.model.LiveState) {
        val old = w.fixtures[state.fixtureId]; val second = state === w.beside
        if (!old.done) {
            LiveMatch(w, old.id, second = second).simRest()
            toast = "${w.teams[old.a].short} vs ${w.teams[old.b].short} was finished by the coaches"
        }
        if (second) w.beside = null else w.live = null
    }

    private fun open(w: World, fixtureId: Int, spectate: Boolean, second: Boolean = false, taken: Set<Int> = emptySet()): LiveMatch {
        if (fixtureId !in w.watched) { w.watched.add(fixtureId); while (w.watched.size > 200) w.watched.removeAt(0) }
        // Without control of tactics the head coach drafts and plays; you watch.
        // (A save of the last game that is still being written when the result is entered is simply made again: no "Save failed".)
        return LiveMatch(w, fixtureId, spectate || !dev.uem.em.mgmt.NationalJobs.mayPlay(w, w.fixtures[fixtureId]), second, taken) { unsaved = true; save(silent = true, auto = true) }
    }

    /**
     * Play (your match) or watch (any match) a series live. Other unfinished series are completed by the coaches first, so no
     * watched game is ever lost; of two that were side by side, the one you do not open waits.
     */
    fun startLive(fixtureId: Int, spectate: Boolean = false) {
        val w = world ?: return
        // (One already open: the second of two hurried taps. Opening it again would go on to the next map at once.)
        if (busy != null || live != null || needsReload()) return
        if (sim != null) { toast = "Stop the simulation first"; return }
        if (w.beside?.fixtureId == fixtureId) { val x = w.live; w.live = w.beside; w.beside = x }
        else if (w.live?.fixtureId != fixtureId) for (st in listOfNotNull(w.beside, w.live)) byCoaches(w, st)
        live = open(w, fixtureId, spectate)
    }

    /** A second series beside the one on the screen: yours are played, others watched. */
    fun startBeside(fixtureId: Int) {
        val w = world ?: return
        val first = live ?: return
        val f = w.fixtures.getOrNull(fixtureId) ?: return
        if (busy != null || sim != null || beside != null || f.done || f.a < 0 || f.b < 0 || first.f.id == fixtureId || needsReload()) return
        w.beside?.takeIf { it.fixtureId != fixtureId }?.let { byCoaches(w, it) }
        beside = open(w, fixtureId, spectate = false, second = true, taken = first.people)
    }

    /**
     * Leaving a live series (its result screen): its 2D replays are not kept either — the box score, draft and
     * statistics stay; only the frames for the 2D map go (storage and memory). Simulated series never keep one.
     * A second series on the screen goes on alone.
     */
    fun endLive(which: LiveMatch? = live) {
        val w = world
        val other = if (which === beside) live else beside
        live = other
        beside = null
        if (w != null && which != null) {
            BoxStore.stripReplays(w, which.f.id)
            w.unfinished(which.f.id)?.games?.forEach { it.replay = null }
            if (other?.second == true) { val x = w.live; w.live = w.beside; w.beside = x; other.second = false }
        }
        unsaved = true
        touch()
    }

    /** Leaving the live view with everything in it: what is not over waits on Home. */
    fun leaveLive() {
        while (live != null) endLive()
    }

    companion object {
        /** Autosave after changes: this long after the last change, and at most once in [AUTOSAVE_GAP_MS]. */
        const val AUTOSAVE_QUIET_MS = 3_000L
        const val AUTOSAVE_GAP_MS = 15_000L
        /** How often screens redraw while a simulation runs (the banner with the date updates every day). */
        const val REFRESH_NS = 1_000_000_000L
        /** Tests only: the game data is not read while this is set (the first frames of a start on a slow phone). */
        @Volatile var holdInit = false
    }

    /** Tests only: show an already built world (the game data is loaded by the test). */
    fun setWorldForTest(w: World) { Catalogue.applyCustom(w); dropReports(); world = w; ready = true; touch() }

    /** Tests only: told of every save written (the file, the world's season and day). */
    @Volatile var savedForTest: ((String, Int, Int) -> Unit)? = null
}
