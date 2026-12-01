package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xxhdpi")
class StaffLoopProbeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun probe() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "clip", "Clip", Dates.day(2026, 11, 21))
        val t1 = w.teams.first { it.name == "T1" }
        w.userOrg = t1.orgId
        Advance.run(w, 20)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        for (fit in listOf(true, false)) {
            FitWidths.enabled = fit
            rule.runOnIdle { vm.go(Screen.Team(t1.id)) }
            rule.waitForIdle()
            for (tab in listOf("Statistics", "Staff", "Roster", "Staff")) {
                val before = FitWidths.writes
                val r = runCatching { rule.onAllNodesWithText(tab, useUnmergedTree = true)[0].performClick(); rule.waitForIdle() }
                System.err.println("PART fit=$fit tab=$tab -> ${if (r.isSuccess) "idle" else "NOT IDLE " + r.exceptionOrNull()?.javaClass?.simpleName} widenings ${FitWidths.writes - before}")
                if (r.isFailure) break
            }
            rule.runOnIdle { vm.go(Screen.Home) }
            runCatching { rule.waitForIdle() }
        }
    }
}
