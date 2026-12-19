package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.model.World
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-xhdpi")
class SimMenuTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    @Test fun chooseStopsFromContinueMenu() {
        TestData.init()
        val w=World("menu","Team",Dates.day(2028,5,1),2028,listOf("lol"))
        w.userOrg=0
        val vm=GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        rule.setContent { SimMenu(vm,w) }
        rule.onNodeWithContentDescription("Simulate further and save").performClick()
        rule.onNodeWithText("Sim until…").performClick()
        for (name in listOf("New bids and transfer replies","Starter contract ending in 30 days","Starter injured"))
            rule.onNodeWithText(name).performScrollTo().performClick()
        rule.onNodeWithText("Simulate").assertIsNotEnabled()
        rule.onNodeWithText("Transfer deadline day").performScrollTo().performClick()
        rule.onNodeWithText("Simulate").assertIsEnabled()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Transfer deadline day").assertDoesNotExist()
    }
}
