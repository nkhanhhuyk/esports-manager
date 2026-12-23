package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
 * Opt-in (UEM_REDRAW=<folder of a save "slot1">): how long the main pages take to open and to redraw in a played career, and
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
        ).let { all -> System.getenv("UEM_REDRAW_PAGES")?.split(',')?.let { f -> all.filter { it.first in f } } ?: all }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w); vm.tab(Screen.Home)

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
        // Warm up: every page once, so that the first ones do not carry the cost of a cold start.
        for ((_, s) in pages) { rule.runOnIdle { vm.tab(s) }; rule.waitForIdle() }
        for ((name, s) in pages) {
            rule.runOnIdle { vm.tab(if (name == "home") Screen.Inbox else Screen.Home) }; rule.waitForIdle()
            hits.clear(); watching = true
            val open = ms { rule.runOnIdle { vm.tab(s) }; rule.waitForIdle() }
            watching = false
            repeat(3) { Thread.sleep(60); rule.waitForIdle() }
            watching = true
            val again = (0 until 7).map { ms { rule.runOnIdle { vm.touch() }; rule.waitForIdle() } }.sorted()
            watching = false
            out.append("%-9s open %5.0f ms · redraw %5.0f ms (most %.0f)\n".format(name, open, again[3], again.last()))
            val all = hits.values.sum().coerceAtLeast(1)
            for ((k, v) in hits.entries.sortedByDescending { it.value }.take(7)) if (v * 100 / all >= 3) out.append("      %3d %%  %s\n".format(v * 100 / all, k))
        }
        over = true
        File("build/redraw.txt").writeText(out.toString()); println(out)
        BoxStore.store = null; BoxStore.clear()
    }
}
