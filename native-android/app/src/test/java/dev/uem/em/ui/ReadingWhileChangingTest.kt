package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicInteger

/**
 * Long tables and reports read the world on another thread while the page stays usable. Until 31 Dec 2026 the app closed when something was changed in
 * the middle of such a reading: a player signed on the page itself, or the class statistics opened while a simulation was running.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class ReadingWhileChangingTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun aChangeOnThePageInterruptsItsReport() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear()
        val w = WorldGen.create(TestData.source, "reading", "Reading", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        rule.runOnUiThread { vm.setWorldForTest(w) }
        val team = w.teams.first { it.active && it.roster.size > 2 }
        assertEquals("an undisturbed report", team.roster.size, runBlocking { vm.readReport(w) { team.roster.count { true } } })
        // Somebody joins while the report counts the roster.
        fun disturbed(): Int { var n = 0; for (id in team.roster) { if (n++ == 0) { team.roster.add(w.players.first { it.teamId < 0 }.id); vm.touch() } }; return n }
        assertNull("the report is given up and read again", runBlocking { vm.readReport(w) { disturbed() } })
        assertEquals("the next one", team.roster.size, runBlocking { vm.readReport(w) { team.roster.count { true } } })
        // A fault of the report itself is not hidden.
        val fault = runCatching { runBlocking { vm.readReport(w) { listOf(1, 2).first { it > 2 } } } }.exceptionOrNull()
        assertTrue("$fault", fault is NoSuchElementException)
    }

    @Test fun aTableTriesAgainWhileASimulationRuns() {
        val asked = AtomicInteger()
        rule.setContent { Text(rememberOffMain(1) { if (asked.incrementAndGet() < 5) throw ConcurrentModificationException(); "the table" } ?: "Reading…") }
        rule.waitUntil(30_000) { rule.waitForIdle(); asked.get() >= 5 && runCatching { rule.onNodeWithText("the table").assertExists() }.isSuccess }
    }
}
