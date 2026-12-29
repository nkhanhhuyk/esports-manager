package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-xhdpi")
class SectionNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun dispatcherRestoresDetailAcrossSectionsAndNeverSilentlyFinishesACareer() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "back", "Back", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val team = w.teams.first { it.active && it.parentId < 0 && it.leagueId >= 0 }
        w.userOrg = team.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        vm.go(Screen.Team(team.id))
        val key = vm.pageKey
        var exits = 0
        rule.setContent { AppRoot(vm) { exits++ } }
        rule.runOnIdle { vm.visit(Screen.More) }
        rule.runOnIdle { vm.go(Screen.Settings) }
        fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        back()
        rule.runOnIdle { assertEquals(Screen.More, vm.screen) }
        back()
        rule.runOnIdle { assertEquals(Screen.Team(team.id), vm.screen); assertEquals(key, vm.pageKey) }
        back()
        rule.runOnIdle { assertEquals(Screen.Home, vm.screen) }
        back()
        rule.onNodeWithText("Stay").performClick()
        rule.runOnIdle {
            assertEquals(0, exits)
            repeat(12) { vm.visit(if (it % 2 == 0) Screen.Teams else Screen.More) }
            var steps = 0
            while (vm.back()) steps++
            assertEquals(8, steps)
            vm.visit(Screen.More)
            vm.tab(Screen.Start)
            assertFalse(vm.canGoBack)
        }
    }
}
