package dev.uem.v3

import android.os.Looper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-mdpi")
class LaunchTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun launchesTheStandalonePackageAndSystemBackClosesSetup() {
        assertEquals("dev.uem.v3", rule.activity.packageName)
        rule.waitUntil(10000) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.onAllNodesWithTag("saving").fetchSemanticsNodes().isEmpty()
        }
        rule.onNodeWithTag("choose").performScrollTo().performClick()
        rule.waitUntil(10000) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty()
        }
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithTag("choose").assertExists()
    }
}
