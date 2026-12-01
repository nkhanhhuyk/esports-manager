package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Cut-off numbers in tables (the player's Clubs table showed "2028-203" and a cut "RATING" heading): a table whose
 * planned columns are too narrow widens them to fit, so neither the value nor the heading is clipped; with fitting
 * switched off the same table clips both (the check really detects clipping).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xxhdpi")
class FitColumnsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @After fun reset() { FitWidths.enabled = true }

    /** The seasons value's layout, and the heading's drawn width against its natural width (px). */
    private fun render(fit: Boolean): Triple<TextLayoutResult, Int, Int> {
        FitWidths.enabled = fit
        var seasons: TextLayoutResult? = null
        rule.setContent {
            Column {
                Table(listOf(Col("Team", 60.dp, false), Col("Seasons", 34.dp), Col("Rating", 26.dp)), 2) { r, c ->
                    when (c) {
                        0 -> Text("T$r")
                        1 -> Text("2028–2030", maxLines = 1, softWrap = false, onTextLayout = { if (r == 0) seasons = it })
                        else -> Num("1.23")
                    }
                }
                // The same heading, unconstrained: its natural width.
                Row(Modifier.horizontalScroll(rememberScrollState())) { Text("RATING", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, maxLines = 1, softWrap = false, modifier = Modifier.testTag("ref")) }
            }
        }
        rule.waitForIdle()
        val ref = rule.onNodeWithTag("ref", useUnmergedTree = true).fetchSemanticsNode().size.width
        val drawn = rule.onAllNodesWithText("RATING", useUnmergedTree = true).fetchSemanticsNodes().first { !it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.TestTag) }.size.width
        return Triple(seasons!!, drawn, ref)
    }

    @Test fun columnsWidenToFit() {
        val (seasons, drawn, natural) = render(true)
        assertFalse("seasons value cut off", seasons.didOverflowWidth)
        assertTrue("RATING heading cut off ($drawn < $natural px)", drawn >= natural - 1)
    }

    @Test fun withoutFittingTheSameTableClips() {
        val (seasons, drawn, natural) = render(false)
        assertTrue("the check sees a clipped value", seasons.didOverflowWidth)
        assertTrue("the check sees a clipped heading ($drawn vs $natural px)", drawn < natural - 1)
    }
}
