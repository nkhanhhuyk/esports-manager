package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The followed team's schedule strip under the top bar, with the team switcher as its first chip (nothing floats over the
 * pages), on a competition page, phone sized: the page starts below the strip and, scrolled, goes under it (never over it).
 * PNGs in build/screens (ticker-*.png).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class TickerShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shot(out: File, name: String) {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun pageStartsBelowTheStrip() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "ticker", "Ticker", Dates.day(2026, 11, 21))
        val t1 = w.teams.first { it.name == "T1" }
        w.userOrg = t1.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        Advance.run(w, 75)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val out = File("build/screens").apply { mkdirs() }
        val comp = w.comps.first { it.leagueId == t1.leagueId && it.season == w.season }
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        rule.runOnIdle { vm.go(Screen.Comp(comp.id)) }
        shot(out, "ticker-comp")
        // The strip's first chip and the page's first line: the page is below the strip.
        val chip = rule.onAllNodesWithText("vs ", substring = true).fetchSemanticsNodes().filter { it.boundsInRoot.height > 0f }.minOfOrNull { it.boundsInRoot.bottom }
        val title = rule.onAllNodesWithText(leagueYearName(comp)).fetchSemanticsNodes()
        println("ticker bottom $chip; titles " + title.map { it.boundsInRoot })
        val below = chip == null || (title.isNotEmpty() && title.all { it.boundsInRoot.top >= chip - 1f })
        // Scrolled a little: the page's first lines go under the strip, not over it.
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction())[0].performTouchInput { swipeUp(centerY, centerY - 150f, 400) }
        shot(out, "ticker-comp-scrolled")
        assertTrue("page title below the strip", below)
    }
}
