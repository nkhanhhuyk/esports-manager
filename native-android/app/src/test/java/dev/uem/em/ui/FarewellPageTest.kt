package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Farewells
import dev.uem.em.mgmt.Market
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A legend has stopped: from their page to the plan, the teams, the evening and its accounts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class FarewellPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    // (Card titles are in capitals in one edition and not in the other.)
    private fun has(text: String) = hasText(text, substring = true, ignoreCase = true)
    private fun shown(text: String) = rule.onAllNodes(has(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    /** Scroll until it is on the page: what is read beside the page may take a moment. */
    private fun find(text: String) {
        val end = System.currentTimeMillis() + 30_000
        do {
            if (shown(text)) { runCatching { rule.onAllNodes(has(text))[0].performScrollTo() }; rule.waitForIdle(); return }
            val lists = rule.onAllNodes(hasScrollToNodeAction())
            for (i in 0 until lists.fetchSemanticsNodes().size) if (runCatching { lists[i].performScrollToNode(has(text)) }.isSuccess) { rule.waitForIdle(); return }
            Thread.sleep(50); rule.waitForIdle()
        } while (System.currentTimeMillis() < end)
        throw AssertionError("not on the page: $text")
    }
    private fun tap(text: String, n: Int = 0) { val x = rule.onAllNodes(hasText(text))[n]; runCatching { x.performScrollTo() }; x.performClick(); rule.waitForIdle() }
    /** One of the two tabs in the plan: its row scrolls sideways, so scrolling to it would not move the page. */
    private fun side(name: String) { rule.onNodeWithTag("tab:$name").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); rule.waitForIdle() }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun fromThePlayersPageToTheAccounts() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("farewell-page"), "Goodbye", Dates.day(2027, 1, 2), titles = listOf("lol"))
        w.simDetail = "fast"; w.role = "gm"; w.userOrg = w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId; Career.setupBoard(w)
        val p = w.players.first { it.titleId == "lol" && it.handle == "Faker" && it.real }
        Market.leave(w, p, "retired"); p.retiredSeason = w.season
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        fun open(to: Screen) { rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle(); rule.runOnIdle { vm.go(to) }; rule.waitForIdle() }

        open(Screen.Player(p.id)); find("Plan a farewell match"); shot("farewell-player")
        tap("Plan a farewell match")
        val f = Farewells.of(w, p)!!; assertEquals(Screen.Farewell(f.id), vm.screen)
        find("Beside Faker"); find("What to expect"); find("About "); shot("farewell-plan")
        // Somebody else for one position.
        find("The number is how well they would play that evening."); shot("farewell-side")
        tap("Change"); find("Leave it to the staff"); shot("farewell-change"); tap("Close")
        // Old rivals instead of today's team.
        find("Against old rivals"); side("Against old rivals"); assertTrue(f.rivals); find("a guest"); shot("farewell-rivals")
        find("Against today's team"); side("Against today's team"); assertTrue(!f.rivals)
        find("Announce it"); tap("Announce it"); assertEquals(Farewells.SET, f.status); find("Call it off"); shot("farewell-announced")
        // The match, and what it leaves.
        rule.runOnIdle { f.start = w.day + Farewells.NAMED + 1; Advance.run(w, 1); vm.edit() }
        assertEquals(Farewells.READY, f.status); open(Screen.Farewell(f.id)); find("The match"); shot("farewell-named")
        open(Screen.Comp(f.compId)); find("Farewell to Faker"); shot("farewell-event")
        open(Screen.Team(f.sideTeam)); find("a team for one evening"); shot("farewell-team")
        rule.runOnIdle { var days = 0; while (f.status != Farewells.PLAYED && days++ < Farewells.NAMED + 4) Advance.run(w, 1); vm.edit() }
        assertEquals(Farewells.PLAYED, f.status)
        open(Screen.Farewell(f.id)); find("New supporters"); shot("farewell-played"); find("Accounts"); find("Result"); shot("farewell-accounts")
        open(Screen.Match(Farewells.match(w, f)!!.id)); shot("farewell-match")
        open(Screen.Player(p.id)); find("Farewell match"); assertTrue(shown("visitors")); shot("farewell-after")
        rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle(); open(Screen.Inbox); find("Faker's farewell match: "); shot("farewell-inbox")
    }
}
