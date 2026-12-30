package dev.uem.em.ui

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Business
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import dev.uem.em.sim.MobaEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * A hurried second tap. Playing a game of a live match keeps the app busy for a moment; a tap made meanwhile arrives
 * before the screen has changed, so it meets the button that was already used. It must not play a game that nobody
 * sees, leave out the next one, or use up a second timeout or coach call. And Back in a live match asks before it
 * leaves: the app used to close in the middle of it, and a Counter-Strike series could not be resumed at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class LiveTapsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val autoplay = LiveDefaults.autoplay
    @After fun back() { LiveDefaults.autoplay = autoplay; BoxStore.clear() }

    private fun world(vararg titles: String): World {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
        return WorldGen.create(TestData.source, "taps", "Taps", Dates.day(2026, 11, 21), titles = titles.toList()).also { it.simDetail = "fast" }
    }

    /** The next best of three or five of a game, played by a club of yours. */
    private fun series(w: World, title: String): Fixture {
        repeat(150) {
            w.fixtures.firstOrNull { !it.done && it.titleId == title && it.a >= 0 && it.b >= 0 && it.bestOf >= 3 && it.day <= w.day + 1 && w.teams[it.a].nationalOf.isEmpty() }
                ?.let { f -> w.userOrg = w.teams[f.a].orgId; dev.uem.em.mgmt.Career.setupBoard(w); return f }
            Advance.run(w, 1)
        }
        error("no $title series")
    }

    /**
     * Two taps that waited together while the app was busy: they arrive one straight after the other, before anything is
     * drawn again. (The test library's own taps draw a frame in between, so these go to the window directly.)
     */
    private fun hurry(text: String) {
        rule.waitForIdle()
        val at = rule.onNodeWithText(text).fetchSemanticsNode().boundsInWindow.center
        val window = ShadowDialog.getShownDialogs().lastOrNull { it.isShowing }?.window ?: rule.activity.window
        rule.runOnUiThread {
            val t = SystemClock.uptimeMillis()
            for (down in listOf(t, t + 120)) for ((action, time) in listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40)) {
                val e = MotionEvent.obtain(down, time, action, at.x, at.y, 0)
                e.source = InputDevice.SOURCE_TOUCHSCREEN
                window.decorView.dispatchTouchEvent(e); e.recycle()
            }
        }
        rule.waitForIdle()
    }

    /** The map veto, taking the first map that is left each time, and the last one twice: it starts one map. */
    private fun veto(live: LiveMatch) {
        var last = ""; var guard = 0
        while (live.stage == "veto" && guard++ < 50) { last = live.veto!!.pool.first(); live.vetoAct(last) }
        assertEquals("watch", live.stage); assertEquals(1, live.series.games.size)
        live.vetoAct(last)
        assertEquals("maps after a second tap on the last map of the veto", 1, live.series.games.size)
    }

    @Test fun aSecondTapPlaysNoGameUnseen() {
        val w = world("lol", "cs2")
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        LiveDefaults.autoplay = false
        var shown by mutableStateOf<LiveMatch?>(null); var over by mutableStateOf(false)
        // (The card under a game that has been watched to its end is shown by itself: the way there is a long replay.)
        rule.setContent { shown?.let { if (over) WatchDone(it) else LiveScreen(vm, w, it) } }

        // A MOBA: the draft, one game, the next draft.
        val moba = LiveMatch(w, series(w, "lol").id)
        moba.autoDraft(); shown = moba
        hurry("Start game 1")
        assertEquals("games played by two taps", 1, moba.series.games.size)
        assertEquals("watch", moba.stage)
        val first = moba.game
        over = true
        hurry("Next game")
        assertEquals("games after the way to the next draft", 1, moba.series.games.size)
        assertEquals("draft", moba.stage)
        moba.autoDraft(); moba.startGame()
        assertEquals(2, moba.series.games.size); assertNotSame(first, moba.game)
        // A coach call holds for a while: the same one again at once would only be lost. Another one counts.
        val (call, other) = MobaEngine.CALLS.take(2).map { it.first }
        moba.callMoba(call, 300); moba.callMoba(call, 300); moba.callMoba(call, 303)
        assertEquals(1, moba.myCalls.size); assertEquals(2, moba.series.games.size)
        moba.callMoba(other, 303); assertEquals(2, moba.myCalls.size)

        // Counter-Strike has no draft, so its next map starts at once: the second tap meant the map before, not this one.
        val f = series(w, "cs2")
        val shooter = LiveMatch(w, f.id)
        veto(shooter)
        val map = shooter.game
        shown = shooter
        hurry("Next game")
        assertEquals("maps after one step", 2, shooter.series.games.size)
        assertEquals("watch", shooter.stage); assertNotSame(map, shooter.game)
        // One timeout before a round, whatever is tapped.
        val had = shooter.timeoutsLeft()
        assertTrue("timeouts to call", had >= 1)
        shooter.callTimeout(6, 60); shooter.callTimeout(6, 60)
        assertEquals(listOf(6), shooter.myTimeouts.toList()); assertEquals(had - 1, shooter.timeoutsLeft())

        // The result is entered once.
        shooter.simRest(); shooter.simRest(); shooter.afterGame()
        assertTrue(f.done); assertEquals("result", shooter.stage)
        assertEquals(maxOf(f.scoreA, f.scoreB), f.bestOf / 2 + 1)
        assertEquals(f.scoreA + f.scoreB, BoxStore.get(w, f.id)!!.games.size)
    }

    @Test fun backAsksBeforeItLeavesAndTheSeriesWaits() {
        val w = world("cs2")
        val f = series(w, "cs2")
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        LiveDefaults.autoplay = false
        var closed = 0
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) { closed++ } }
        fun timeout() = rule.onAllNodes(androidx.compose.ui.test.hasText("Tactical timeout", substring = true)).fetchSemanticsNodes().isNotEmpty()
        fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        fun leave(word: String) { rule.onNodeWithText("Leave this match?").assertExists(); rule.onNodeWithText(word).performClick(); rule.waitForIdle() }
        rule.runOnIdle { vm.startLive(f.id) }
        back(); leave("Stay")
        assertEquals("veto", vm.live?.stage); assertEquals("the app was closed", 0, closed)
        // Counter-Strike has no draft: the first map starts after the veto, and the next one when the series is resumed.
        rule.runOnIdle { veto(vm.live!!) }
        rule.waitForIdle(); assertTrue("a timeout can be called", timeout())
        back(); leave("Leave")
        assertEquals("left", null, vm.live); assertEquals(0, closed); assertEquals(1, w.live?.games?.size)
        assertEquals("nothing to call outside the match", false, timeout())
        rule.onNodeWithText("Resume").performScrollTo(); hurry("Resume")
        assertEquals("the second map, and not the third", 2, vm.live?.series?.games?.size); assertTrue(vm.live!!.resumed)
        // On the result there is nothing to lose.
        rule.runOnIdle { vm.live!!.simRest() }
        back(); rule.waitForIdle()
        assertEquals(null, vm.live); assertEquals(0, closed); assertTrue(f.done)
        // On the home page of a career the app asks before it closes.
        back(); rule.onNodeWithText("Exit the game?").assertExists(); assertEquals("closed without asking", 0, closed)
        rule.onNodeWithText("Stay").performClick(); rule.waitForIdle(); assertEquals(0, closed)
        rule.onNodeWithText("Exit the game?").assertDoesNotExist()
        back(); rule.onNodeWithText("Exit").performClick(); rule.waitForIdle()
        assertEquals("Exit closes the app", 1, closed)
    }

    @Test fun aSecondTapOnAContractDoesNotExtendIt() {
        val w = world("lol")
        val team = w.teams.first { it.titleId == "lol" && it.active && it.parentId < 0 && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }
        w.userOrg = team.orgId; dev.uem.em.mgmt.Career.setupBoard(w)
        val org = w.orgs[team.orgId]; org.balance = 50_000_000.0
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        // Players of yours, on the terms the dialog opens with, until one of them agrees.
        var p by mutableStateOf(w.players[team.roster.first()])
        rule.setContent { key(p.id) { PlayerActions(vm, w, p) } }
        val agreed = team.roster.map { w.players[it] }.filter { it.loanFrom < 0 }.any { q ->
            rule.runOnIdle { p = q }
            val before = q.contracts.count { it.type == "renewed" }
            rule.onNodeWithText("Renew").performClick()
            hurry("Offer")
            val now = q.contracts.count { it.type == "renewed" } - before
            assertTrue("${q.handle}: $now contracts at once", now <= 1)
            now == 1
        }
        assertTrue("nobody agreed", agreed)
        // A creator signs once.
        val offer = Business.market(w, org).first()
        Business.sign(w, org, offer, 1); val answer = Business.sign(w, org, offer, 1)
        assertEquals(1, org.creators.count { it.name == offer.name }); assertTrue(answer, "already" in answer)
    }
}
