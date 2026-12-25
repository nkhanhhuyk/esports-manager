package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.TestData
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The names of the heroes under their pictures (the draft, the bans, the tier lists, a player's picks) are whole: not cut off with "…", and no word is broken ("Nunu & Willump", "Outworld Destroyer"). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class HeroNamesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun everyNameIsWholeUnderItsPicture() {
        TestData.init()
        val names = Catalogue.IDS.flatMap { Catalogue.get(it).characters }.map { it.name }.distinct().filter { it.length > 7 }
        assertTrue("names: ${names.size}", names.size > 100)
        val faults = sortedSetOf<String>()
        // The columns of the pages (their inner width) with the size of their letters.
        val places = listOf(62.dp to 10.sp, 58.dp to 9.sp, 52.dp to 9.sp, 46.dp to 8.sp, 44.dp to 8.sp)
        var shown by mutableStateOf(places[0] to names.take(60))
        // (A page that scrolls: the last names of a column without room for them would be cut off by its end.)
        rule.setContent { Column(Modifier.verticalScroll(rememberScrollState())) { for (n in shown.second) Box(Modifier.width(shown.first.first)) { NameUnder(n, Ui.text, shown.first.second, shown.first.first) } } }
        for (place in places) for (part in names.chunked(60)) {
            rule.runOnIdle { shown = place to part }
            rule.waitForIdle()
            val seen = HashSet<String>()
            for (n in rule.onAllNodes(SemanticsMatcher("text") { it.config.contains(SemanticsActions.GetTextLayoutResult) }, useUnmergedTree = true).fetchSemanticsNodes()) {
                val got = ArrayList<TextLayoutResult>()
                n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(got)
                val r = got.firstOrNull() ?: continue
                val text = r.layoutInput.text.text; seen.add(text)
                if ((0 until r.lineCount).any { r.isLineEllipsized(it) }) faults.add("cut off at ${place.first}: $text")
                if ((0 until r.lineCount - 1).any { l -> r.getLineEnd(l).let { e -> text[e - 1] != ' ' && text[e - 1] != '-' && text.getOrNull(e) != ' ' } }) faults.add("a word broken at ${place.first}: $text")
            }
            assertEquals("names that were looked at", part.toSet(), seen)
        }
        assertEquals("names that are not whole", emptyList<String>(), faults.toList())
    }
}
