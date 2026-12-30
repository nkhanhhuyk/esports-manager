package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Two live matches on the unfolded screen ([LiveStage]): each has its own draft, map and place, both wait when they are left, and a day finishes both. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w840dp-h900dp-xhdpi")
class TwoMatchesTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()
    @get:Rule(order = 2) val folder = TemporaryFolder()

    private val autoplay = LiveDefaults.autoplay
    @After fun back() { LiveDefaults.autoplay = autoplay; BoxStore.clear(); PageShots.tidy() }

    /** A career on a day with at least two series of three or five games; yours is the first. */
    private fun day(): Triple<World, Fixture, Fixture> {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, "two matches", "Two", Dates.day(2026, 11, 21), titles = listOf("lol")).also { it.simDetail = "fast"; it.role = "coach-gm" }
        repeat(150) {
            val l = w.fixtures.filter { !it.done && it.a >= 0 && it.b >= 0 && it.bestOf >= 3 && it.day <= w.day + 1 && w.teams[it.a].let { t -> t.nationalOf.isEmpty() && t.kind.isEmpty() } }
            val a = l.firstOrNull(); val b = a?.let { x -> l.firstOrNull { it.a !in listOf(x.a, x.b) && it.b !in listOf(x.a, x.b) && w.teams[it.a].orgId != w.teams[x.a].orgId && w.teams[it.b].orgId != w.teams[x.a].orgId } }
            if (a != null && b != null) { w.userOrg = w.teams[a.a].orgId; dev.uem.em.mgmt.Career.setupBoard(w); return Triple(w, a, b) }
            Advance.run(w, 1)
        }
        error("no day with two series")
    }
    private fun play(m: LiveMatch) { if (m.spectator) m.aiFinish() else m.autoDraft(); m.startGame(); assertEquals("watch", m.stage) }

    @Test fun twoMatchesSideBySide() {
        val (w, mine, other) = day()
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        LiveDefaults.autoplay = false
        var closed = 0
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) { closed++ } }
        fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.runOnIdle { vm.startLive(mine.id) }; rule.waitForIdle()
        rule.onNodeWithText(ANOTHER).performClick(); rule.waitForIdle()
        rule.onNodeWithTag("beside:${other.id}").let { runCatching { it.performScrollTo() }; it.performClick() }; rule.waitForIdle()
        val first = vm.live!!; val second = vm.beside!!
        assertEquals(other.id, second.f.id); assertTrue("yours is played, the other watched", first.me >= 0 && second.spectator)
        assertTrue("nobody plays in both", first.people.none { it in second.people })
        rule.onNodeWithTag("live:left").assertExists(); rule.onNodeWithTag("live:right").assertExists(); rule.onNodeWithText(ANOTHER).assertDoesNotExist()
        assertEquals(mine.id, w.live!!.fixtureId); assertEquals(other.id, w.beside!!.fixtureId)
        rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "two-draft", map = true) }

        // Each side has its own game; a coach call is yours alone.
        rule.runOnIdle { play(first); play(second) }; rule.waitForIdle()
        rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "two-maps", map = true) }
        rule.onNode(hasText("Coach calls", ignoreCase = true) and hasAnyAncestor(hasTestTag("live:left")), useUnmergedTree = true).assertExists()
        rule.onNode(hasText("Coach calls", ignoreCase = true) and hasAnyAncestor(hasTestTag("live:right")), useUnmergedTree = true).assertDoesNotExist()
        val theirs = second.game
        rule.runOnIdle { first.callMoba(dev.uem.em.sim.MobaEngine.CALLS[0].first, 300) }; rule.waitForIdle()
        assertTrue("the other game is the same", second.game === theirs); assertEquals(1, first.myCalls.size)

        // Back asks once for both, and both wait: on Home, and in the save.
        back(); rule.onNodeWithText("Leave both matches?").assertExists(); rule.onNodeWithText("Leave").performClick(); rule.waitForIdle()
        assertNull(vm.live); assertNull(vm.beside); assertEquals(0, closed)
        assertEquals(setOf(mine.id, other.id), setOf(w.live!!.fixtureId, w.beside!!.fixtureId)); assertEquals(1, w.unfinished(mine.id)!!.games.size); assertEquals(1, w.unfinished(other.id)!!.games.size)
        SaveStore(folder.newFolder()).let { x -> x.save("two", w, "two"); x.load("two") }.let { x -> assertEquals(1, x.unfinished(mine.id)!!.games.size); assertEquals(1, x.unfinished(other.id)!!.games.size) }
        rule.onNodeWithText("Two unfinished live series", ignoreCase = true).performScrollTo(); rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "two-home") }
        rule.onNodeWithText("Resume both", substring = true).let { runCatching { it.performScrollTo() }; it.performClick() }; rule.waitForIdle()
        assertTrue(vm.live!!.resumed && vm.beside!!.resumed); assertEquals(setOf(mine.id, other.id), setOf(vm.live!!.f.id, vm.beside!!.f.id))

        // One ends: the other goes on alone, in the first place.
        val over = vm.live!!; val rest = vm.beside!!
        rule.runOnIdle { over.simRest() }; rule.waitForIdle()
        assertTrue(over.f.done); assertEquals(rest.f.id, w.beside!!.fixtureId); assertNull(w.live)
        rule.onNodeWithText("Close this match").performClick(); rule.waitForIdle()
        assertTrue(vm.live === rest); assertNull(vm.beside); assertEquals(rest.f.id, w.live!!.fixtureId); assertNull(w.beside); assertEquals(false, rest.second)
        rule.runOnIdle { rest.simRest() }; rule.waitForIdle(); assertTrue(rest.f.done); assertNull(w.live)
        rule.onNodeWithText("Match report").performClick(); rule.waitForIdle(); assertNull(vm.live); assertEquals(Screen.Match(rest.f.id), vm.screen)
        // Each has its own box scores.
        for (f in listOf(mine, other)) assertEquals(f.scoreA + f.scoreB, BoxStore.get(w, f.id)!!.games.size)
    }

    @Test fun foldedOneAtATimeAndTheirPlacesAreKept() {
        val (w, mine, other) = day()
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        LiveDefaults.autoplay = false
        vm.setWorldForTest(w)
        var folded by mutableStateOf(false)
        rule.runOnUiThread { vm.startLive(mine.id); vm.startBeside(other.id); play(vm.live!!); play(vm.beside!!) }
        val left = "win game 1"
        rule.setContent { androidx.compose.material3.MaterialTheme(colorScheme = Ui.scheme, typography = Ui.typography, shapes = Ui.shapes) { Box(Modifier.requiredSize(if (folded) 400.dp else 820.dp, 860.dp).background(Ui.bg)) { LiveStage(vm, w) } } }
        rule.waitForIdle()
        // The left game is watched to its end, the right one stays at its beginning.
        rule.onNode(hasText("Skip to end") and hasAnyAncestor(hasTestTag("live:left"))).let { runCatching { it.performScrollTo() }; it.performClick() }; rule.waitForIdle()
        fun ends() = rule.onAllNodes(hasText(left, substring = true)).fetchSemanticsNodes().size
        assertEquals(1, ends())
        rule.runOnIdle { folded = true }; rule.waitForIdle()
        rule.onNodeWithTag("live:left").assertDoesNotExist(); assertEquals("the first match, where it was", 1, ends())
        rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "two-folded", map = true) }
        val names = second(vm)
        rule.onNodeWithText(names).performClick(); rule.waitForIdle(); assertEquals("the second, at its beginning", 0, ends())
        rule.onNodeWithText(first(vm)).performClick(); rule.waitForIdle(); assertEquals("and back", 1, ends())
        rule.runOnIdle { folded = false }; rule.waitForIdle(); rule.onNodeWithTag("live:right").assertExists(); assertEquals(1, ends())
    }
    private fun first(vm: GameVm) = vm.live!!.series.teams.joinToString(" – ") { it.short }
    private fun second(vm: GameVm) = vm.beside!!.series.teams.joinToString(" – ") { it.short }

    @Test fun aDayFinishesBoth() {
        val (w, mine, other) = day()
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        rule.runOnUiThread { vm.startLive(mine.id); vm.startBeside(other.id); play(vm.live!!); play(vm.beside!!); vm.leaveLive() }
        val won = listOf(mine, other).associate { f -> f.id to w.unfinished(f.id)!!.games.single() }
        assertNotNull(w.beside)
        // Opening one of the two leaves the other where it is; opening a third match has both finished by the coaches.
        rule.runOnUiThread { vm.startLive(other.id) }; assertEquals(other.id, w.live!!.fixtureId); assertEquals(mine.id, w.beside!!.fixtureId); assertEquals(1, w.unfinished(mine.id)!!.games.size)
        rule.runOnUiThread { vm.leaveLive() }
        while (!mine.done || !other.done) Advance.run(w, 1)
        assertNull(w.live); assertNull(w.beside)
        for (f in listOf(mine, other)) BoxStore.get(w, f.id)!!.games.first().let { g -> assertEquals("goes on from the game that was played", won[f.id]!!.winner, g.winner); assertEquals(won[f.id]!!.duration, g.duration) }
    }
}
