package dev.uem.em.ui

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.App
import dev.uem.em.MainActivity
import dev.uem.em.StartGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** The app closes while it starts, twice in a row: the third start shows the error on a plain page, and "Try again" opens the game. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StartGuardTest {
    private fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun texts(a: Activity) = all(a.window.decorView).filterIsInstance<TextView>().map { it.text.toString() }

    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun twoFailedStartsLeadToThePlainPage() {
        val app = ApplicationProvider.getApplicationContext<App>()
        StartGuard.stood = false
        CrashLog.write(IllegalStateException("broken on purpose"), "thread main")
        StartGuard.crashed(app)
        assertFalse("one failed start is not enough", StartGuard.stuck(app))
        StartGuard.crashed(app)
        assertTrue(StartGuard.stuck(app))
        val sc = ActivityScenario.launch(MainActivity::class.java)
        ShadowLooper.idleMainLooper()
        sc.onActivity { a ->
            val t = texts(a)
            assertTrue("the page says what happened: $t", t.any { it == "The game closes while it starts" })
            assertTrue("the error is on it: $t", t.any { "broken on purpose" in it })
            all(a.window.decorView).filterIsInstance<Button>().first { it.text == "Copy the error" }.performClick()
            assertTrue(texts(a).any { it == "Copied" })
            all(a.window.decorView).filterIsInstance<Button>().first { it.text == "Try again" }.performClick()
            // One start is left: should it fail as well, the page is back at once.
            assertEquals(StartGuard.LIMIT - 1, app.getSharedPreferences("uem-start", 0).getInt("failedStarts", -1))
        }
        repeat(40) { ShadowLooper.idleMainLooper(); Thread.sleep(25) }
        sc.onActivity { a -> assertEquals("the game is on", emptyList<String>(), texts(a).filter { "closes while" in it }) }
        assertFalse(StartGuard.stuck(app))
        // (Whether this start has stood for its moment by now depends on the machine: the rest begins with one that has.)
        StartGuard.stands(app); StartGuard.stood = false
        StartGuard.crashed(app)
        assertFalse("one failed start after a good one", StartGuard.stuck(app))
        // Another failed start brings the page back; a start that stands ends it.
        StartGuard.crashed(app)
        assertTrue(StartGuard.stuck(app))
        StartGuard.stands(app)
        assertFalse(StartGuard.stuck(app))
        StartGuard.crashed(app)
        assertFalse("a crash later on is no failed start", StartGuard.stuck(app))
        CrashLog.clear()
        StartGuard.stood = false
        sc.close()
    }

    /** Out of memory: the report says what was in it. Any other error stands there with its trace alone. */
    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun aCrashWithoutMemorySaysWhatFilledIt() {
        ApplicationProvider.getApplicationContext<App>()
        dev.uem.em.TestData.init()
        val w = dev.uem.em.gen.WorldGen.create(dev.uem.em.TestData.source, "census", "Census", dev.uem.em.core.Dates.day(2026, 11, 21), titles = listOf("wildrift"))
        val before = dev.uem.em.game.Caches.open
        dev.uem.em.game.Caches.open = java.lang.ref.WeakReference(w)
        CrashLog.write(IllegalStateException("drawing", OutOfMemoryError("Failed to allocate 48 bytes")), "thread main")
        val t = CrashLog.read()!!
        assertTrue(t, Regex("""Memory: \d+ of \d+ MB in use\nCareer: 2027, ${w.players.size} players, .* matches, .*\nIn memory: \d+ box scores not on disk yet, \d+ read from disk, \d+ page reports\n\n""").containsMatchIn(t))
        assertTrue(t, "Failed to allocate" in t)
        assertFalse("there is room, so nothing goes before a report", dev.uem.em.game.Caches.room(w))
        CrashLog.write(IllegalStateException("another"), "thread main")
        assertFalse("Memory:" in CrashLog.read()!!)
        CrashLog.clear()
        dev.uem.em.game.Caches.open = before
    }
}
