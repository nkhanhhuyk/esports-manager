package dev.uem.em.ui

import androidx.test.core.app.ActivityScenario
import dev.uem.em.MainActivity
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * The real app simulating while its screens stay up: a week (the day advances seven times, the screens are
 * composed throughout, the game autosaves at the end), a date picked on the calendar, and Infinite stopped
 * with Stop (it saves when stopped).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SimLoopTest {
    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun simulateWhileBrowsing() {
        val sc = ActivityScenario.launch(MainActivity::class.java)
        lateinit var vm: GameVm
        var guard = 0
        while (guard++ < 600) { ShadowLooper.idleMainLooper(); Thread.sleep(20); var r = false; sc.onActivity { a -> vm = androidx.lifecycle.ViewModelProvider(a)[GameVm::class.java]; r = vm.ready }; if (r) break }
        val w = WorldGen.create(vm.src, "simloop", "S", Dates.day(2026, 11, 21))
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 && it.parentId < 0 }.orgId
        sc.onActivity { vm.setWorldForTest(w); vm.tab(Screen.Home) }
        repeat(10) { ShadowLooper.idleMainLooper(); Thread.sleep(20) }
        fun runUntilIdle(limitMs: Long, during: () -> Unit = {}) {
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < limitMs) {
                ShadowLooper.idleMainLooper(); Thread.sleep(15); during()
                var idle = false; sc.onActivity { idle = vm.sim == null && vm.busy == null }
                if (idle) return
            }
        }
        // A week: screens drawn while it runs; it ends a week later and autosaves.
        val d0 = w.day
        var frames = 0
        // advance() returns at once with the run in progress (it does not block the screen).
        var sawSim = false
        sc.onActivity { vm.advance(GameVm.Span.WEEK); sawSim = vm.sim != null }
        runUntilIdle(240_000) { sc.onActivity { a -> if (a.window.decorView.width > 0) frames++ } }
        assertTrue("the simulation ran as a non-blocking run", sawSim)
        assertEquals("a week later", d0 + 7, w.day)
        assertTrue("screens drawn during the run", frames >= 1)
        var saved = false; sc.onActivity { saved = !vm.unsaved }
        assertTrue("autosaved after Continue", saved)
        // To a date (a calendar pick, ten days ahead).
        // Screens redraw about once a second while it runs, not after every day.
        var v0 = 0; sc.onActivity { v0 = vm.version }
        val t0 = System.currentTimeMillis()
        sc.onActivity { vm.advanceTo(w.day + 10) }
        runUntilIdle(300_000)
        assertEquals(d0 + 17, w.day)
        var v1 = 0; sc.onActivity { v1 = vm.version }
        val secs = (System.currentTimeMillis() - t0) / 1000
        println("simloop: 10 days in $secs s, ${v1 - v0} screen refreshes")
        assertTrue("refreshes ${v1 - v0} in $secs s", v1 - v0 <= secs + 4)
        // Infinite, then Stop.
        // (Robolectric runs the whole endless loop inside one idle of the main looper, so Stop is pressed from
        // another thread, as a tap would arrive between two days.)
        val stopper = Thread { val t0 = System.currentTimeMillis(); while (w.day < d0 + 20 && System.currentTimeMillis() - t0 < 180_000) Thread.sleep(5); vm.stop() }
        stopper.start()
        sc.onActivity { vm.advance(GameVm.Span.INFINITE) }
        runUntilIdle(240_000)
        stopper.join()
        var stoppedSaved = false; sc.onActivity { stoppedSaved = vm.sim == null && !vm.unsaved }
        assertTrue("Infinite stopped and saved (day ${Dates.format(w.day)})", stoppedSaved && w.day >= d0 + 20)
        // A change made on a screen is saved on its own a few seconds later (no Continue needed).
        sc.onActivity { w.followed.add(w.teams.first { it.titleId == "valorant" && it.active }.id); vm.edit() }
        var pending = false; sc.onActivity { pending = vm.unsaved }
        assertTrue("the change is unsaved at first", pending)
        val t1 = System.currentTimeMillis()
        var autosaved = false
        while (!autosaved && System.currentTimeMillis() - t1 < 60_000) {
            ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS); Thread.sleep(30)
            sc.onActivity { autosaved = !vm.unsaved }
        }
        assertTrue("autosaved after a change", autosaved)
        sc.close()
    }
}
