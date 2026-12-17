package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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

    @Test fun reportsAndRetainedGame() {
        val w = ScreenshotWideTest.world()
        val team = w.teams.first { it.name == "T1" && it.titleId == "lol" }
        val fixture = w.fixtures.first { it.done && (it.a == team.id || it.b == team.id) }
        val player = team.roster.map { w.players[it] }.first { SeasonForm.read(w, it).isNotEmpty() }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Regions)
        rule.setContent {
            when (val page = vm.screen) {
                Screen.Regions -> RegionsScreen(vm, w)
                Screen.Planner -> PlannerScreen(vm, w)
                is Screen.Prepare -> PrepareScreen(vm, w, page.fixtureId)
                is Screen.Player -> androidx.compose.foundation.layout.Column {
                    MilestoneCard(vm, w, player)
                    SeasonFormCard(vm, w, player)
                }
                else -> Unit
            }
        }
        awaitLabel("International results")
        rule.runOnIdle { vm.tab(Screen.Planner) }
        awaitLabel("Promote")
        rule.runOnIdle { vm.tab(Screen.Prepare(fixture.id)) }
        awaitLabel("average differences and lane wins")
        rule.runOnIdle { vm.tab(Screen.Player(player.id)) }
        awaitLabel("next 100")
        awaitLabel("Open match")
        rule.onNodeWithText("Open match", substring = true, ignoreCase = true).performClick()
        rule.runOnIdle { assertTrue(vm.screen is Screen.Match) }
    }
}
