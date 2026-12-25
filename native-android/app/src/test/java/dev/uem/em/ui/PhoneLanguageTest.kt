package dev.uem.em.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.App
import dev.uem.em.MainActivity
import dev.uem.em.core.formatMoney
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The game is English on every phone: its numbers do not follow the phone's language ("7,8", "1.250"), and nothing is mirrored. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhoneLanguageTest {
    private val english = listOf("7.8", "1,250", "$1.23M", "2027-03-07")
    private fun numbers() = listOf("%.1f".format(7.8), "%,d".format(1_250), formatMoney(1_230_000.0), "%04d-%02d-%02d".format(2027, 3, 7))
    private lateinit var before: Locale

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Before fun keep() { before = Locale.getDefault() }
    @After fun restore() { Locale.setDefault(before) }

    @Test @Config(sdk = [35], qualifiers = "de-rDE")
    fun aGermanPhone() = assertEquals(english, numbers())

    @Test @Config(sdk = [35], qualifiers = "ar-rEG-ldrtl")
    fun theLanguageChangesWhileTheGameRuns() {
        assertEquals(english, numbers())
        val app = ApplicationProvider.getApplicationContext<App>()
        // What Android does: the phone's language becomes the process's own again, then the app hears of the change.
        Locale.setDefault(Locale.GERMANY)
        assertEquals("7,8", "%.1f".format(7.8))
        app.onConfigurationChanged(app.resources.configuration)
        assertEquals(english, numbers())
        // Or a new screen opens.
        Locale.setDefault(Locale.GERMANY)
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        assertEquals(english, numbers())
        val label = hasText("New career", substring = true, ignoreCase = true)
        rule.waitUntil(60_000) { rule.onAllNodes(label).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("English text is laid out from left to right", LayoutDirection.Ltr, rule.onAllNodes(label).fetchSemanticsNodes().first().layoutInfo.layoutDirection)
    }
}
