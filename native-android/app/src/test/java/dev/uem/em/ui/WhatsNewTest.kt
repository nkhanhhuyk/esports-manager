package dev.uem.em.ui

import android.content.pm.PackageInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The page that says what an update brought (30 Dec 2026): mentioned on Home once, and every button opens the page and the tab it talks about. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class WhatsNewTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val app: android.app.Application get() = ApplicationProvider.getApplicationContext()
    private fun pack(change: PackageInfo.() -> Unit) = shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).change()
    private fun tagged(tag: String) = SemanticsMatcher("tag $tag") { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
    private fun shown(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun shown(text: String) = shown(hasText(text, substring = true))
    private fun reach(m: SemanticsMatcher) { if (!shown(m)) rule.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(m); rule.waitForIdle() }
    private fun tap(m: SemanticsMatcher) { reach(m); rule.onNode(m).performScrollTo().performClick(); rule.waitForIdle() }

    private fun world(): World {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear(); BoxStore.store = null
        return WorldGen.create(TestData.source, "whats-new", "W", Dates.day(2027, 1, 4), titles = listOf("mlbb")).also { w ->
            w.simDetail = "fast"
            w.userOrg = w.teams.first { it.titleId == "mlbb" && it.leagueId >= 0 && it.parentId < 0 && w.leagues[it.leagueId].tier == 1 }.orgId; w.spectator = false
        }
    }

    @Test fun onceOnHomeAndEveryButtonLeadsThere() {
        val w = world(); val vm = GameVm(app); vm.setWorldForTest(w); vm.tab(Screen.Home)
        // After a first installation everything is new: Home says nothing.
        pack { firstInstallTime = 5; lastUpdateTime = 5 }
        assertFalse(WhatsNew.waits(app))
        rule.setContent { AppRoot(vm) {} }; rule.waitForIdle()
        assertFalse("no card after a first installation", shown(tagged("whats-new")))

        // After an update it does, until somebody has had a look.
        pack { lastUpdateTime = 9 }; assertTrue(WhatsNew.waits(app))
        rule.runOnIdle { vm.tab(Screen.Squad) }; rule.waitForIdle(); rule.runOnIdle { vm.tab(Screen.Home) }; rule.waitForIdle()
        tap(tagged("whats-new")); assertEquals(Screen.New, vm.screen)
        rule.runOnIdle { vm.back() }; rule.waitForIdle()
        assertEquals(Screen.Home, vm.screen); assertFalse("the card has done its work", shown(tagged("whats-new"))); assertFalse(WhatsNew.waits(app))

        // A career in which nothing has been played: the button says when there will be something.
        val things = WhatsNew.RELEASES.flatMap { it.things }
        assertEquals("no two of the same name", things.size, things.map { it.title }.distinct().size)
        rule.runOnIdle { vm.go(Screen.New) }; rule.waitForIdle()
        val first = things.first { it.later == "After your first match." }
        if (w.fixtures.none { it.done }) { tap(tagged("new:${first.title}")); assertEquals(Screen.New, vm.screen); assertTrue(shown(first.later)) }

        // Every button of a career that has played: its page, at its tab (a page that does not know the tab would leave the name lying).
        val club = w.teams.first { it.orgId == w.userOrg && it.titleId == "mlbb" }
        while (w.day < Dates.day(2027, 4, 1) && w.fixtures.none { it.done && (it.a == club.id || it.b == club.id) }) Advance.day(w)
        for (x in things) {
            assertTrue(x.title, x.text.length in 20..260 && x.text.endsWith("."))
            if (x.where == null) continue
            rule.runOnIdle { vm.edit(); vm.tab(Screen.Home); vm.go(Screen.New) }; rule.waitForIdle()
            tap(tagged("new:${x.title}"))
            // (No league takes in clubs in this career's first winter, and nobody of the club has stopped: the button says when there will be something.)
            if (x.title == "Expansion drafts" && w.drafts.isEmpty() || x.title == "Farewell matches" && w.farewells.isEmpty()) { assertEquals(Screen.New, vm.screen); assertTrue(shown(x.later)); continue }
            assertNotEquals("${x.title} opens a page", Screen.New, vm.screen)
            rule.waitForIdle(); assertNull("${x.title}: ${vm.screen} has no tab ${UiDefaults.open}", UiDefaults.open)
        }
        println("WHATSNEW ${things.size} things, every button works")
    }
}
