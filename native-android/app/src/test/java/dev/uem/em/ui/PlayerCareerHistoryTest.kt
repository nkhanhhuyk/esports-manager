package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.BuildConfig
import dev.uem.em.TestData
import dev.uem.em.returnedCareer
import dev.uem.em.switchedCareer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-xhdpi")
class PlayerCareerHistoryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private fun labels(label: String) = rule.onAllNodes(hasText(label, ignoreCase = true), useUnmergedTree = true)
    private fun shot(name: String) = rule.runOnIdle {
        PageShots.of(rule.activity.window.decorView, "career-$name" + if (BuildConfig.ARENA) "-arena" else "")
    }

    @Test fun bothIndiaRowsHaveTheirOwnGamePositionAndDestination() {
        TestData.init()
        Pics.init(TestData.source)
        Pics.online = false
        val w = switchedCareer()
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val previous = Links.go
        val opened = mutableListOf<Screen>()
        Links.go = { opened.add(it) }
        try {
            rule.setContent {
                Column(Modifier.fillMaxSize().background(Ui.bg).verticalScroll(rememberScrollState())) {
                    PlayerCareerHistory(vm, w, w.players[0], false)
                }
            }
            rule.waitUntil(30_000) { labels("India").fetchSemanticsNodes().size == 2 }
            assertEquals(1, labels("Mid → Top").fetchSemanticsNodes().size)
            assertEquals(1, labels("Top → Mid").fetchSemanticsNodes().size)
            shot("moves")
            labels("Team history")[0].performClick()
            rule.waitForIdle()
            assertEquals(3, labels("Kinetic Titans").fetchSemanticsNodes().size)
            assertEquals(1, labels("– Present").fetchSemanticsNodes().size)
            shot("stints")
            val names = labels("India").fetchSemanticsNodes()
            for ((i, pair) in listOf("LoL" to "Jungle", "Dota 2" to "Mid (Pos 2)").withIndex()) {
                val y = names[i].boundsInRoot.top
                val next = names.getOrNull(i + 1)?.boundsInRoot?.top ?: Float.MAX_VALUE
                for (label in pair.toList()) assertTrue("Missing $label under India $i",
                    labels(label).fetchSemanticsNodes().any { it.boundsInRoot.top > y && it.boundsInRoot.top < next })
            }
            for (i in 0..1) labels("India")[i].performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals(listOf(Screen.Team(0), Screen.Team(1)), opened)
        } finally {
            Links.go = previous
        }
    }

    /** The clubs by game: two spells at one club with others between them are not one long one. */
    @Test fun aBreakShowsInTheClubsTable() {
        TestData.init()
        Pics.init(TestData.source)
        Pics.online = false
        val w = returnedCareer()
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Ui.bg).verticalScroll(rememberScrollState())) { PlayerCareerHistory(vm, w, w.players[0], false) }
        }
        rule.waitUntil(30_000) { labels("Bilibili Gaming").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasTestTag("tab:Clubs")).let { if (it.fetchSemanticsNodes().isNotEmpty()) { it[0].performClick(); rule.waitForIdle() } }
        shot("break")
        assertTrue("the break shows", labels("2027, 2030").fetchSemanticsNodes().isNotEmpty())
        assertTrue(labels("2028–2029").fetchSemanticsNodes().isNotEmpty()); assertTrue(labels("2027–2030").fetchSemanticsNodes().isEmpty())
    }
}
