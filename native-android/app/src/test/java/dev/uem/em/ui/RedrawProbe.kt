package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.game.BoxStore
import dev.uem.em.model.CompTier
import dev.uem.em.persist.SaveStore
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Opt-in (UEM_REDRAW=<folder of a save "slot1">, UEM_REDRAW_TABS=1 for every tab too): how long the main pages take to open, to redraw and to scroll in a played career, and
 * the game's own functions the time goes to (the page's thread is looked at every two milliseconds). While the game
 * simulates, the open page redraws every second, so a slow one makes the phone stutter. A computer without a screen draws
 * differently from a phone: compare pages and versions with each other, not with a phone. Writes build/redraw.txt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class RedrawProbe {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pages() {
        val src = System.getenv("UEM_REDRAW"); assumeTrue(src != null)
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source)
        dev.uem.em.faces.FaceParts.init(TestData.source); FaceArt.inline = true
        BoxStore.clear()
        val copy = File("build/redraw-save").apply { deleteRecursively(); mkdirs() }
        File(src!!).copyRecursively(copy, overwrite = true)
        val store = SaveStore(copy); BoxStore.store = store.pages()
        val w = store.load("slot1")
        dev.uem.em.titles.Catalogue.applyCustom(w); dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source)
        w.sacked = false // (a dismissed manager sees only the job offers)
        val mine = w.orgs[w.userOrg].teams.map { w.teams[it] }.first { it.active && it.titleId == "lol" && it.parentId < 0 }
        val comp = w.comps.last { it.leagueId == mine.leagueId && it.titleId == "lol" }
        val event = w.comps.last { it.titleId == "lol" && it.done && it.tier == CompTier.INTERNATIONAL }
        val pages = listOf(
            "home" to Screen.Home, "squad" to Screen.Squad, "team" to Screen.Team(mine.id), "player" to Screen.Player(mine.roster.maxBy { w.players[it].ca }),
            "schedule" to Screen.Schedule, "events" to Screen.Comps, "league" to Screen.Comp(comp.id), "event" to Screen.Comp(event.id), "regions" to Screen.Regions,
            "teams" to Screen.Teams, "players" to Screen.Players, "stats" to Screen.Stats, "rankings" to Screen.Rankings, "history" to Screen.History,
            "world" to Screen.World, "market" to Screen.Market, "transfers" to Screen.Transfers, "inbox" to Screen.Inbox, "social" to Screen.Social,
            "soloq" to Screen.SoloQ, "tiers" to Screen.Tiers, "board" to Screen.Board, "finances" to Screen.Finances, "business" to Screen.Business,
            "circuits" to Screen.Circuits, "staff" to Screen.StaffDir, "amateur" to Screen.Amateur("lol", "KR"), "planner" to Screen.Planner,
            "staff member" to Screen.Staff(w.staff.filter { !it.retired && it.titleId == "lol" && it.teamId >= 0 }.maxBy { it.quality }.id),
            "centre" to Screen.Centre, "org" to Screen.Org(mine.orgId), "match" to Screen.Match(w.fixtures.last { it.done && (it.a == mine.id || it.b == mine.id) }.id),
            "road" to Screen.Road(mine.id), "watch" to Screen.Watch, "compare" to Screen.Compare(mine.roster[0], mine.roster[1]), "compare hub" to Screen.CompareHub,
            "patches" to Screen.Patches, "items" to Screen.Library("items"), "objectives" to Screen.Library("objectives"), "maps" to Screen.MapBook(), "editor" to Screen.CompEditor,
            "search" to Screen.Search, "settings" to Screen.Settings, "more" to Screen.More,
            "national team" to Screen.Team(w.teams.firstOrNull { it.titleId == "lol" && it.nationalOf == "KR" }?.id ?: mine.id),
            "prepare" to Screen.Prepare((w.fixtures.firstOrNull { !it.done && (it.a == mine.id || it.b == mine.id) } ?: w.fixtures.last()).id),
            "national job" to Screen.National, "pickem" to Screen.Pickem(), "practice" to Screen.Practice(), "loans" to Screen.Loans(), "loan clubs" to Screen.Loans(mine.roster.minBy { w.players[it].ca }),
            "open trials" to Screen.OpenTrials(mine.id), "first season" to Screen.FirstPro(mine.id), "final day" to Screen.FinalDay(comp.id, 0), "cup scout" to Screen.CupScout("lol", "KR", w.season, 0),
        ).let { all -> System.getenv("UEM_REDRAW_PAGES")?.split(',')?.let { f -> all.filter { it.first in f } } ?: all }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w); BoxStore.store = store.pages(); vm.tab(Screen.Home)

        val me = Thread.currentThread()
        val hits = ConcurrentHashMap<String, Int>(); var watching = false; var over = false
        val eye = Thread {
            while (!over) {
                if (watching) {
                    val own = me.stackTrace.filter { it.className.startsWith("dev.uem.em.") && "RedrawProbe" !in it.className }
                    val top = own.firstOrNull()
                    // The function at work, and the page's part that called it.
                    val part = own.firstOrNull { it.className.startsWith("dev.uem.em.ui.") }
                    fun n(e: StackTraceElement) = "${e.className.removePrefix("dev.uem.em.").substringBefore('$')}.${e.methodName.substringBefore('$')}:${e.lineNumber}"
                    hits.merge(if (top == null) "(Compose, layout, drawing)" else n(top) + (if (part != null && part != top) " ← " + n(part) else ""), 1, Int::plus)
                }
                Thread.sleep(2)
            }
        }.apply { isDaemon = true; start() }

        val out = StringBuilder("players ${w.players.size}, teams ${w.teams.size}, events ${w.comps.size}, day ${dev.uem.em.core.Dates.format(w.day)}\n")
        fun ms(f: () -> Unit): Double { val a = System.nanoTime(); f(); return (System.nanoTime() - a) / 1e6 }
        rule.setContent { AppRoot(vm) {} }
        // A page is drawn only when the test clock moves: frame by frame, each one timed.
        fun frame() = ms { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        fun reading() = rule.onAllNodes(androidx.compose.ui.test.hasText("Reading ", substring = true)).fetchSemanticsNodes().isNotEmpty()
        fun open(s: Screen): Double = ms { rule.runOnIdle { vm.tab(s) }; repeat(3) { frame() } }
        fun ready(): Double = ms { var n = 0; while (reading() && n++ < 600) { Thread.sleep(5); frame() } }
        // Warm up: every page once, so that the first ones do not carry the cost of a cold start.
        for ((_, s) in pages) { open(s); ready() }
        val any = SemanticsMatcher("any") { true }
        val isTab = SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true }
        fun words() = rule.onAllNodes(any, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text } }
        class View(val name: String, val open: Double, val wait: Double, val again: Double, val middle: Double, val longest: Double, val top: String)
        val views = ArrayList<View>()
        fun view(name: String, go: () -> Double) {
            hits.clear(); watching = true
            val open = go(); val wait = ready()
            watching = false
            repeat(3) { Thread.sleep(60); frame() }
            val again = (0 until 5).map { ms { rule.runOnIdle { vm.touch() }; frame() } }.sorted()
            // Down the page in steps of more than a screen: the frames the finger would see.
            val list = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxByOrNull { it.size.width * it.size.height }
            val frames = ArrayList<Double>()
            watching = true
            if (list != null) repeat(5) {
                rule.runOnIdle { list.config[SemanticsActions.ScrollBy].action?.invoke(0f, 1800f); Unit }
                repeat(24) { frames.add(frame()) }
            }
            watching = false
            val all = hits.values.sum().coerceAtLeast(1)
            views.add(View(name, open, wait, again[2], frames.filter { it > 0.5 }.sorted().let { it.getOrElse(it.size / 2) { 0.0 } }, frames.maxOrNull() ?: 0.0,
                hits.entries.sortedByDescending { it.value }.take(4).filter { it.value * 100 / all >= 5 }.joinToString("; ") { "${it.value * 100 / all} % ${it.key}" }))
        }
        val home = words()
        for ((name, s) in pages) {
            open(if (name == "home") Screen.Inbox else Screen.Home); ready()
            view(name) { open(s) }
            val seen = words()
            if (name != "home" && seen == home) out.append("$name shows nothing of its own: ${seen.take(4)}\n")
            // The tabs of these pages start below the first screen: opened by their number.
            val below = mapOf("team" to 11, "player" to 12, "league" to 9, "event" to 8, "staff member" to 6)[name]
            if (System.getenv("UEM_REDRAW_TABS") != null && below != null) {
                for (n in 1 until below) {
                    open(Screen.Home); ready()
                    UiDefaults.tab = n
                    try { view("$name, tab ${n + 1}") { open(s) } } finally { UiDefaults.tab = 0 }
                }
                continue
            }
            if (System.getenv("UEM_REDRAW_TABS") != null) for (tag in rule.onAllNodes(isTab, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }.distinct().take(12)) {
                open(Screen.Home); open(s); ready()
                val node = rule.onAllNodes(hasTestTag(tag), useUnmergedTree = true)
                if (node.fetchSemanticsNodes().isEmpty()) continue
                view("$name/${tag.removePrefix("tab:")}") { ms { runCatching { node[0].performClick() }; repeat(3) { frame() } } }
            }
        }
        fun line(v: View) = "%-34s open %5.0f ms · ready %+5.0f ms · redraw %4.0f ms · scrolling: a frame %4.1f ms, the longest %4.0f ms   %s\n".format(v.name.take(34), v.open, v.wait, v.again, v.middle, v.longest, v.top)
        out.append("\nSlowest to open\n"); for (v in views.sortedByDescending { it.open + it.wait }.take(25)) out.append(line(v))
        out.append("\nLongest frame while scrolling\n"); for (v in views.sortedByDescending { it.longest }.take(25)) out.append(line(v))
        out.append("\nAll ${views.size}\n"); for (v in views) out.append(line(v))
        over = true
        File("build/redraw.txt").writeText(out.toString()); println(out)
        BoxStore.store = null; BoxStore.clear()
    }
}
