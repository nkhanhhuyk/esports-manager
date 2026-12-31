package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Social
import dev.uem.em.model.Transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The social feed after a day on which somebody moved twice: signed for a second team and called up at once (186 times in a career
 * of two years). Both moves had a post of the same name, and a page with two rows of one name stops with an error (31 Dec 2026).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class SocialPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun twoMovesOnOneDay() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("social-page"), "M", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val club = w.teams.first { it.titleId == "lol" && it.name == "T1" }; val second = Academies.of(w, club)!!
        w.userOrg = club.orgId; Career.setupBoard(w)
        val other = w.teams.first { it.titleId == "lol" && it.leagueId == club.leagueId && it.id != club.id }
        val (free, bought, back) = w.players.filter { it.teamId == club.id }.sortedByDescending { it.ca }.take(3)
        w.transfers.add(Transfer(w.day, w.season, free.id, -1, second.id, 0.0, "signed"))
        w.transfers.add(Transfer(w.day, w.season, bought.id, other.id, second.id, 1_000_000.0, "transfer"))
        w.transfers.add(Transfer(w.day, w.season, back.id, second.id, club.id, 0.0, "promoted"))
        w.transfers.add(Transfer(w.day, w.season, free.id, second.id, club.id, 0.0, "promoted"))
        w.transfers.add(Transfer(w.day, w.season, bought.id, second.id, club.id, 0.0, "promoted"))
        w.transfers.add(Transfer(w.day, w.season, back.id, club.id, second.id, 0.0, "demoted"))

        val feed = Social.feed(w, null)
        assertEquals("every post has a name of its own", emptyList<String>(), feed.groupBy { it.key + it.platform }.filter { it.value.size > 1 }.keys.toList())
        fun told(id: Int) = feed.filter { it.key.startsWith("tw") && id in it.players }.map { it.text.removePrefix("BREAKING: ") }
        assertEquals(listOf("${free.handle} joins ${club.name} as a free agent."), told(free.id))
        assertEquals(listOf("${bought.handle} joins ${club.name} from ${other.name} for ${dev.uem.em.core.formatMoney(1_000_000.0)}."), told(bought.id))
        assertEquals("up and down again on one day is no news", emptyList<String>(), told(back.id))

        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Social) }; rule.waitForIdle(); PageShots.quiet(rule)
        fun reach(what: SemanticsMatcher): Boolean = rule.onAllNodes(hasScrollToNodeAction()).let { lists -> (0 until lists.fetchSemanticsNodes().size).any { i -> runCatching { lists[i].performScrollToNode(what) }.isSuccess } }.also { rule.waitForIdle() }
        for (pf in Social.PLATFORMS) {
            val tab = "tab:${Social.PLATFORM_NAME[pf]}"
            reach(hasTestTag(tab)); rule.onNodeWithTag(tab).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle(); PageShots.quiet(rule)
            // (Supporters' groups write about matches, not about moves.)
            if (pf != Social.FANBASE) assertTrue("$pf shows the move of ${free.handle}", reach(hasText(free.handle, substring = true)))
        }
        rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "social-moves${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    }
}
