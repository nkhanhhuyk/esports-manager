package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.mgmt.CareerBook
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-xhdpi")
class CareerCentreTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun realSeasonAndNavigation() {
        val w=ScreenshotWideTest.world()
        val team=w.teams.first { it.titleId=="lol" && it.name=="T1" }
        val book=CareerBook(w,"lol",w.season,team.id)
        for(topic in topics.keys) {
            val rows=book.entries(topic)
            if(topic=="Succession" || topic=="Game analysis") assertTrue(topic,rows.isNotEmpty())
            for(row in rows) {
                assertTrue(topic,row.players.all { it in w.players.indices })
                assertTrue(topic,row.teams.all { it<0 || it in w.teams.indices })
            }
        }
        val vm=GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Centre)
        rule.setContent { AppRoot(vm) {} }
        rule.waitUntil(30000) { rule.onAllNodesWithText("Academy classes",substring=true,ignoreCase=true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Academy classes",substring=true,ignoreCase=true).performScrollTo().performClick()
        rule.onNodeWithText("Qualification",ignoreCase=true).performScrollTo().performClick()
        rule.waitUntil(30000) { rule.onAllNodesWithText("240 Elo",substring=true,ignoreCase=true).fetchSemanticsNodes().isNotEmpty() }
    }
}
