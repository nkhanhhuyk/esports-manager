package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.LegacyFilter
import dev.uem.em.model.CompTier
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The GOAT rankings' Filter on a phone-width screen: open it, pick a league and a competition from the dropdowns
 *, and the table becomes "Best LCK players at Worlds"; the coaches' tab keeps the filter.
 * Screenshots: build/screens/goat-filter.png, build/screens/goat-filter-coaches.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h1800dp-xhdpi")
class LegacyFilterShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Opens a dropdown of the filter and picks [label]. */
    private fun pick(dropdown: String, label: String) {
        rule.onAllNodesWithText("$dropdown  ", substring = false).onFirst().performClick()
        rule.waitForIdle()
        rule.onNode(hasText(label, substring = false) and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
    }


    @Test fun searchableListSettlesAndAcceptsInput() {
        var picked = -1
        rule.setContent { SearchSelect("Choice", List(100) { "Entry $it" }, 0) { picked = it } }
        rule.onNodeWithText("Choice  ").performClick()
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("87")
        rule.waitForIdle()
        rule.onNodeWithText("Entry 87").performClick()
        rule.runOnIdle { org.junit.Assert.assertEquals(87, picked) }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun goatFilter() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "goatfilter", "G", Dates.day(2026, 11, 21), titles = listOf("lol"))
        // The choices as the screen lists them (for the game tab it opens on: the user's club's game, or all games).
        val tab = w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId
        val lck = LegacyFilter.leagues(w, tab).first { o -> w.leagues[o.key.toInt()].short == "LCK" }
        val worldsKey = LegacyFilter.series(w.comps.first { it.tier == CompTier.WORLDS && !it.defKey.endsWith(":playin") })
        val worlds = LegacyFilter.competitions(w, tab).first { it.key == worldsKey }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        rule.setContent { Column(Modifier.background(Ui.bg)) { HistoryScreen(vm, w) } }
        rule.waitForIdle()
        rule.onNodeWithTag("tab:GOAT rankings").performClick()
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Faker").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Filter").performClick()
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Competition  ").fetchSemanticsNodes().isNotEmpty() }
        pick("League", lck.label)
        pick("Competition", worlds.label)
        val title = "Best LCK players at ${worlds.name}"
        rule.waitUntil(60_000) { rule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() && rule.onAllNodesWithText("Updating…").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Filter · 2 on").assertExistsCompat()
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Faker").fetchSemanticsNodes().isNotEmpty() }
        shot("goat-filter")
        // The coaches' GOAT keeps the filter.
        rule.onNodeWithTag("tab:Coach GOAT").performScrollTo().performClick()
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Best LCK coaches at ${worlds.name}").fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(60_000) { rule.onAllNodesWithText("kkOma", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("goat-filter-coaches")
        // Clear: back to the whole careers.
        rule.onNodeWithText("Clear").performClick()
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Best LCK coaches at ${worlds.name}").fetchSemanticsNodes().isEmpty() }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsCompat() = assertExists()
}
