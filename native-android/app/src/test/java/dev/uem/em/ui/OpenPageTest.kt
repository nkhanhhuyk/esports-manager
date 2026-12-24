package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * A page that stays open while days are played shows the new day. Pages keep their lists between two drawings so that
 * they scroll smoothly, and what they keep must be read again when the days go on (23 Dec 2026: the Schedule and the
 * player statistics of an event stood still until they were opened again; found before that build was given out).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h1400dp-port-xxhdpi")
class OpenPageTest {
    @OptIn(ExperimentalTestApi::class)
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>(effectContext = StandardTestDispatcher())

    private val any = SemanticsMatcher("any") { true }
    private fun texts() = rule.onAllNodes(any, useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text to n.boundsInRoot } }

    /** Draws until the numbers that are worked out beside the page are there. */
    private fun draw() {
        val loading = Regex("[A-Z][a-z]+ing\\b[^.]*…")
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val end = System.currentTimeMillis() + 10_000
        while ((BookPages.working || texts().any { (s, _) -> loading.matches(s) && s != "Everything else…" }) && System.currentTimeMillis() < end) {
            Thread.sleep(10); rule.mainClock.advanceTimeByFrame(); rule.waitForIdle()
        }
        // (A report that was kept is read again without a word: let it finish.)
        repeat(3) { Thread.sleep(15); rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
    }

    /** What the page shows, from top to bottom (the closed side menu lies left of the screen; it is read again when it opens). */
    private fun page() = texts().filter { (s, b) -> s.isNotBlank() && b.width > 0f && b.height > 0f && b.left >= 0f }.sortedWith(compareBy({ it.second.top }, { it.second.left })).map { it.first }

    private fun career(): World {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "open", "Open", Dates.day(2026, 11, 21), titles = listOf("mlbb"))
        w.simDetail = "fast"
        val club = w.teams.first { it.titleId == "mlbb" && it.active && it.parentId < 0 && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }
        w.userOrg = club.orgId; dev.uem.em.mgmt.Career.setupBoard(w)
        w.teams.filter { it.leagueId == club.leagueId && it.id != club.id }.take(3).forEach { w.followed.add(it.id) }
        // Until the league's first series are played (your club's cup matches come before them, in December).
        var days = 0
        while (days < 150 && w.fixtures.count { it.done && w.comps[it.compId].leagueId == club.leagueId && (it.a == club.id || it.b == club.id) } < 3) { Advance.run(w, 1); days++ }
        return w
    }

    /** On, until the club or its league has played again (five days at most). */
    private fun play(w: World) {
        val league = w.teams.first { w.isUserTeam(it.id) }.leagueId
        fun played() = w.fixtures.count { it.done && w.comps[it.compId].leagueId == league }
        val before = played(); var days = 0
        while (days < 5 && played() == before) { Advance.run(w, 1); days++ }
    }

    @Test fun everyOpenPageMovesOn() {
        var w = career()
        val club = w.teams.first { w.isUserTeam(it.id) }
        val national = Extras.nationalTeam(w, "mlbb", club.country).id
        val store = SaveStore(File("build/open-pages").apply { deleteRecursively(); mkdirs() })
        BoxStore.store = store.pages(); store.save("start", w)
        val from = w.day
        val rival = w.teams.first { it.leagueId == club.leagueId && it.id != club.id }
        val star = club.roster.maxBy { w.players[it].ca }
        val event = w.comps.first { it.leagueId == club.leagueId && it.season == w.season && it.status == 1 }
        val coach = w.staff.first { it.teamId == club.id && it.role == "head-coach" }
        val pages = listOf(
            "home" to Screen.Home, "schedule" to Screen.Schedule, "watch" to Screen.Watch, "comps" to Screen.Comps, "comp" to Screen.Comp(event.id),
            "team" to Screen.Team(club.id), "rival" to Screen.Team(rival.id), "org" to Screen.Org(club.orgId), "player" to Screen.Player(star), "staff" to Screen.Staff(coach.id),
            "stats" to Screen.Stats, "rankings" to Screen.Rankings, "teams" to Screen.Teams, "world" to Screen.World, "history" to Screen.History, "squad" to Screen.Squad,
            "finances" to Screen.Finances, "transfers" to Screen.Transfers, "circuits" to Screen.Circuits, "amateur" to Screen.Amateur("mlbb", club.country),
            "road" to Screen.Road(club.id), "inbox" to Screen.Inbox, "centre" to Screen.Centre, "tiers" to Screen.Tiers, "board" to Screen.Board,
            "national" to Screen.Team(national), "soloq" to Screen.SoloQ,
        )
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        fun open(world: World) { BoxStore.store = store.pages(); vm.setWorldForTest(world) }
        open(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        draw()
        val stale = LinkedHashMap<String, String>(); val moved = LinkedHashSet<String>(); val still = LinkedHashSet<String>()
        val tab = SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true }
        fun tabs() = rule.onAllNodes(tab, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }
        fun check(where: String) {
            val before = page()
            rule.runOnIdle { play(w); vm.touch() }
            draw(); val open = page()
            // Another page and back: this one is built anew, with the same tab and at the same place.
            rule.runOnIdle { vm.go(Screen.More) }; draw()
            rule.runOnIdle { vm.back() }; draw()
            val again = page()
            (if (open == before) still else moved).add(where)
            if (open != again) { stale[where] = "open: ${(open - again.toSet()).distinct().take(8)} opened again: ${(again - open.toSet()).distinct().take(8)}"; println("STALE $where — ${stale[where]!!.take(700)}") }
        }
        for ((name, screen) in pages) {
            // A new page starts early in the season again: every page is looked at while its league plays.
            if (w.day > from + 35) { w = store.load("start"); rule.runOnIdle { open(w); vm.tab(Screen.Home) }; draw() }
            rule.runOnIdle { vm.go(screen) }; draw()
            val seen = HashSet<String>(); val queue = ArrayDeque<String>()
            check(name)
            tabs().forEach { if (seen.add(it)) queue.add(it) }
            var n = 0
            while (queue.isNotEmpty() && n++ < 10) {
                val tag = queue.removeFirst()
                val nodes = rule.onAllNodes(SemanticsMatcher("tag") { it.config.getOrNull(SemanticsProperties.TestTag) == tag }, useUnmergedTree = true)
                if (nodes.fetchSemanticsNodes().isEmpty()) continue
                runCatching { nodes[0].performClick() }; draw()
                check("$name/${tag.removePrefix("tab:")}")
                tabs().forEach { if (seen.add(it)) queue.add(it) }
            }
        }
        println("${moved.size} pages and tabs moved on with the days, ${still.size} had nothing new: $still")
        assertTrue("${moved.size} pages moved on", moved.size > 40)
        assertEquals("pages that stand still while they are open:\n" + stale.entries.joinToString("\n") { "${it.key} — ${it.value.take(300)}" }, 0, stale.size)
    }

    /** The Schedule's own count of the series ahead and behind, two weeks later. */
    @Test fun theScheduleCountsOn() {
        val w = career()
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w); vm.tab(Screen.Schedule)
        rule.setContent { AppRoot(vm) {} }
        fun shown(): String { draw(); return texts().map { it.first }.first { " upcoming · " in it } }
        fun counted(): String {
            val mine = w.fixtures.filter { w.isUserTeam(it.a) || w.isUserTeam(it.b) }
            return "${mine.count { !it.done && it.day >= w.day }.coerceAtMost(80)} upcoming · ${mine.count { it.done }.coerceAtMost(40)} recent"
        }
        val before = shown()
        assertEquals(counted(), before)
        rule.runOnIdle { Advance.run(w, 14); vm.touch() }
        assertEquals("on ${Dates.format(w.day)}, the page still open", counted(), shown())
        assertNotEquals(before, shown())
    }
}
