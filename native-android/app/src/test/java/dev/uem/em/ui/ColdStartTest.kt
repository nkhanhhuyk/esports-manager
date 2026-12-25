package dev.uem.em.ui

import androidx.test.core.app.ActivityScenario
import dev.uem.em.MainActivity
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * The app's very first start in a process, as on a phone: none of its classes has been used yet, and the first frames are drawn
 * while the game data is still being read. The other tests share one set of loaded classes, so a value that reads the game data when
 * its class is first touched already has it there: on 25 Dec 2026 a list of the games in [Links] crashed every start on a phone while
 * [LaunchTest] passed. The extra entry in the configuration gives this class a set of its own (one test: a second one would find
 * the data loaded again).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ColdStartTest {
    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi", instrumentedPackages = ["dev.uem.coldstart"])
    fun firstFramesComeBeforeTheGameData() {
        assertTrue("this test has to be the first to load the game data", runCatching { Catalogue.get("lol") }.isFailure)
        val seen = dataAfterTheFirstFrames()
        try {
            val sc = ActivityScenario.launch(MainActivity::class.java)
            var ready = false; var guard = 0
            while (!ready && guard++ < 1200) {
                ShadowLooper.idleMainLooper(); Thread.sleep(25)
                sc.onActivity { a -> val vm = MainActivity.gameVm(a.application); assertTrue(vm.startupError ?: "", vm.startupError == null); ready = vm.ready }
            }
            assertTrue("data loaded, title screen shown", ready)
            assertTrue("the first frames were drawn without the data", seen.get())
            repeat(20) { ShadowLooper.idleMainLooper(); Thread.sleep(25) }
            sc.onActivity { a -> assertFalse(a.isFinishing); assertTrue("content laid out", a.window.decorView.width > 0) }
            sc.close()
        } finally { GameVm.holdInit = false }
    }
}

/**
 * Holds the game data back until the loading screen is on (its bar moves: the first frames are composed); true once it was seen without
 * the data. The data is let in from another thread because the launch itself waits until nothing moves any more.
 */
internal fun dataAfterTheFirstFrames(): AtomicBoolean {
    GameVm.holdInit = true
    val seen = AtomicBoolean()
    val main = Thread.currentThread()
    thread(isDaemon = true) {
        while (GameVm.holdInit) {
            if (main.stackTrace.any { "InfiniteTransition" in it.className }) { seen.set(true); GameVm.holdInit = false }
            Thread.sleep(20)
        }
    }
    return seen
}
