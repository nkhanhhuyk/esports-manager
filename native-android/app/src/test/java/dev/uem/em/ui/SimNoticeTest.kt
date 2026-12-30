package dev.uem.em.ui

import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ActivityScenario
import dev.uem.em.App
import dev.uem.em.MainActivity
import dev.uem.em.SimNotice
import dev.uem.em.core.Dates
import dev.uem.em.game.SimReport
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** The owner, 30 Dec 2026: "once its done simulating, it sends a pop down notification to inform me that its done". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class SimNoticeTest {
    @Test fun howLongItTook() {
        assertEquals(listOf("0 s", "48 s", "5 min 31 s", "1 h 12 min"), listOf(0L, 48_200L, 331_000L, 4_330_000L).map { SimReport.took(it) })
    }

    @Test fun aFinishedRunDropsDown() {
        val sc = ActivityScenario.launch(MainActivity::class.java)
        lateinit var vm: GameVm; lateinit var nm: NotificationManager
        var guard = 0
        while (guard++ < 600) { ShadowLooper.idleMainLooper(); Thread.sleep(20); var r = false; sc.onActivity { a -> vm = MainActivity.gameVm(a.application); nm = a.getSystemService(NotificationManager::class.java); r = vm.ready }; if (r) break }
        val w = WorldGen.create(vm.src, "notice", "S", Dates.day(2027, 1, 4), titles = listOf("mlbb"))
        w.userOrg = w.teams.first { it.titleId == "mlbb" && it.leagueId >= 0 && it.parentId < 0 && w.leagues[it.leagueId].tier == 1 }.orgId
        sc.onActivity { vm.setWorldForTest(w); vm.tab(Screen.Home) }
        repeat(10) { ShadowLooper.idleMainLooper(); Thread.sleep(20) }
        fun run(during: () -> Unit = {}, start: () -> Unit) {
            sc.onActivity { start() }
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < 240_000) { ShadowLooper.idleMainLooper(); Thread.sleep(10); during(); var idle = false; sc.onActivity { idle = vm.sim == null && vm.busy == null }; if (idle) return }
        }
        fun notice(): Notification? = shadowOf(nm).getNotification(SimNotice.ID)
        fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        fun Notification.words() = extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()

        // On the screen and over in a moment: nothing to tell.
        assertTrue("the game is on the screen", App.inFront)
        val d0 = w.day
        run { vm.advance(GameVm.Span.DAY) }
        assertEquals(d0 + 1, w.day); assertNull("a day in front of you", notice())

        // Two months while another app is in front.
        App.inFront = false
        run { vm.advanceTo(d0 + 61) }
        assertEquals("${vm.toast} ${CrashLog.read()?.take(3000)}", d0 + 61, w.day)
        val n = notice(); assertNotNull("it drops down", n); n!!
        assertEquals("Simulated to ${Dates.format(w.day)}", n.title())
        assertTrue(n.words(), n.words().startsWith("about 2 months in "))
        val club = w.teams.first { it.orgId == w.userOrg && it.titleId == "mlbb" }
        val played = w.fixtures.count { it.done && it.day in d0 + 2..w.day && (it.a == club.id || it.b == club.id) }
        if (played > 0) assertTrue(n.words(), "${club.short} (" in n.words() && " won, " in n.words())
        assertEquals("only this importance lets it drop down", NotificationManager.IMPORTANCE_HIGH, nm.getNotificationChannel(n.channelId).importance)
        assertTrue("a tap opens the game and takes it away", n.contentIntent != null && n.flags and Notification.FLAG_AUTO_CANCEL != 0)

        // The next run takes the old one away; a run stopped by hand needs no word.
        val stopper = Thread { val t = System.currentTimeMillis(); while (w.day < d0 + 64 && System.currentTimeMillis() - t < 120_000) Thread.sleep(3); vm.stop() }
        stopper.start(); run { vm.advance(GameVm.Span.INFINITE) }; stopper.join()
        assertNull("stopped by hand", notice())

        // On the screen, but it took its time.
        App.inFront = true
        val timer = Thread { try { while (true) { ShadowSystemClock.advanceBy(Duration.ofSeconds(1)); Thread.sleep(40) } } catch (e: InterruptedException) { } }
        timer.start(); run { vm.advanceTo(w.day + 20) }; timer.interrupt(); timer.join()
        assertNotNull("a long run in front of you", notice())

        // Switched off in Settings.
        sc.onActivity { a -> SimNotice.want(a, false) }
        assertNull("the old one goes with the switch", notice())
        App.inFront = false
        run { vm.advance(GameVm.Span.WEEK) }
        assertNull("switched off", notice())
        sc.onActivity { a -> SimNotice.want(a, true) }
        // Back in the game: it has been seen.
        run { vm.advance(GameVm.Span.WEEK) }
        assertNotNull(notice())
        sc.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); sc.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        assertNull("seen", notice())
        assertTrue(App.inFront)
        sc.close()
    }
}
