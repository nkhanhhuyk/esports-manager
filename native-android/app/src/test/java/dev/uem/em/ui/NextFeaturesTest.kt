package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.mgmt.SeasonForm
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exercise actual report production and the transition from loading to populated in both editions. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w860dp-h1300dp-port-xhdpi")
class NextFeaturesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun awaitLabel(text: String) = rule.waitUntil(30_000) {
        rule.onAllNodesWithText(text, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** Waits for [text] and scrolls the page (or, side by side, the half of it that has it) until it is there. */
    private fun scrollToLabel(text: String) = rule.waitUntil(30_000) {
        val node = hasText(text, substring = true, ignoreCase = true)
        val lists = rule.onAllNodes(hasScrollToNodeAction())
        lists.fetchSemanticsNodes().indices.any { i -> runCatching { lists[i].performScrollToNode(node) }.isSuccess }
    }

    @Test fun onlyEntityTextUsesHandleLinks() {
        val w = ScreenshotWideTest.world()
        val oldWorld = Sheets.world
        val oldGo = Links.go
        val label = "Faker"
        try {
            Sheets.world = w
            Links.go = {}
            rule.setContent {
                androidx.compose.foundation.layout.Column {
                    Instructions(label)
                    LinkedText(label)
                }
            }
            val labels = rule.onAllNodesWithText(label).fetchSemanticsNodes().map {
                it.config[androidx.compose.ui.semantics.SemanticsProperties.Text].single()
            }
            org.junit.Assert.assertEquals(listOf(0, 1), labels.map { it.getLinkAnnotations(0, it.length).size })
        } finally {
            Links.go = oldGo
            Sheets.world = oldWorld
        }
    }

    @Test fun reportsAndRetainedGame() {
        val w = ScreenshotWideTest.world()
        val team = w.teams.first { it.name == "T1" && it.titleId == "lol" }
        val fixture = w.fixtures.first { it.done && (it.a == team.id || it.b == team.id) }
        val player = team.roster.map { w.players[it] }.first { SeasonForm.read(w, it).isNotEmpty() }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Regions)
        rule.setContent { AppRoot(vm) {} }
        // (Every professional league has a line in the table before the cards, so the first card can lie below the edge of the screen.)
        scrollToLabel("International results")
        // (The planner opens with the lineup on 1 January; the options for one position are its second tab.)
        rule.runOnIdle { vm.go(Screen.Planner) }
        // The planner opens on 1 January. Open the comparison before continuing to the player's career.
        awaitLabel("1 January")
        rule.onNodeWithTag("tab:One position", useUnmergedTree = true).performScrollTo().performClick()
        awaitLabel("Promote")
        rule.runOnIdle { vm.go(Screen.Prepare(fixture.id)) }
        awaitLabel("average differences and lane wins")
        rule.runOnIdle { vm.go(Screen.Player(player.id)) }
        rule.onNodeWithTag("tab:Career", useUnmergedTree = true).performScrollTo().performClick()
        awaitLabel("next 100")
        rule.onNodeWithTag("tab:Form", useUnmergedTree = true).performScrollTo().performClick()
        awaitLabel("Open match")
        rule.onNodeWithText("Open match", substring = true, ignoreCase = true).performScrollTo().performClick()
        rule.runOnIdle { assertTrue(vm.screen is Screen.Match) }
    }
}
