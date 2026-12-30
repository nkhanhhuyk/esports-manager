package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.OwnCups
import dev.uem.em.mgmt.PastPlaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A cup of your own on its page: planned on the business page, clubs asked, a sponsor signed, played, and its accounts afterwards. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class OwnCupPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun of(text: String) = hasText(text, substring = true, ignoreCase = true)
    private fun shown(text: String) = rule.onAllNodes(of(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun reach(text: String) = rule.waitUntil(60_000) {
        rule.waitForIdle()
        shown(text) || rule.onAllNodes(hasScrollToNodeAction()).let { all -> all.fetchSemanticsNodes().indices.any { runCatching { all[it].performScrollToNode(of(text)) }.isSuccess } }
    }
    private fun tap(text: String) { reach(text); rule.onAllNodes(of(text), useUnmergedTree = true)[0].performScrollTo().performClick(); rule.waitForIdle() }
    private fun exactly(text: String) { reach(text); rule.onAllNodes(hasText(text), useUnmergedTree = true)[0].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    @Test fun fromThePlanToTheAccounts() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "cup page", "X", Dates.day(2026, 12, 1), titles = listOf("lol", "mlbb"))
        PastPlaces.open(w)
        val team = w.teams.first { it.titleId == "lol" && it.name == "FURIA" }
        w.userOrg = team.orgId; w.role = "gm"; w.simDetail = "fast"; w.orgs[team.orgId].balance = 3_000_000.0
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        fun until(day: Int) = rule.runOnIdle { Advance.run(w, day - w.day); vm.edit() }
        vm.setWorldForTest(w); vm.openAt(Screen.Business, "Venue and events")
        rule.setContent { AppRoot(vm) {} }

        // From the business page to the plan: a name of your own, the weekend, how many clubs.
        reach("A cup of your own"); shot("cup-business"); tap("Plan a cup")
        val c = OwnCups.mine(w).single(); assertEquals(Screen.OwnCup(c.id), vm.screen)
        reach("What to expect"); reach("Whom to ask"); shot("cup-plan")
        rule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Sunshine Trophy"); rule.waitForIdle(); assertEquals("Sunshine Trophy", c.name)
        tap("4 clubs, 2 days"); assertEquals(4, c.size)
        rule.runOnIdle { c.date = 0; vm.edit() }

        // The first club of the list is asked; the staff ask the others. Companies make offers.
        reach("Likely to come"); exactly("Ask"); assertEquals(1, c.guests.size); assertEquals(OwnCups.ASKING, c.status)
        reach("answer by"); tap("Let the staff ask"); reach("Your staff ask clubs"); assertEquals(3, c.guests.size); reach("no place left"); shot("cup-asking")
        exactly("Sign"); assertNotNull(c.sponsor)
        tap("All"); reach("hardly")

        // A week later the answers are in the inbox, with the way to the page.
        until(w.day + 6); page(Screen.Inbox); reach("Sunshine Trophy: "); shot("cup-inbox"); tap("Cup office"); shot("cup-mail"); exactly("Your cup"); assertEquals(Screen.OwnCup(c.id), vm.screen)
        until(OwnCups.closes(w, c)); assertEquals(OwnCups.SET, c.status)
        reach("The money so far"); reach("Bracket, matches and statistics"); shot("cup-set")
        // The competition's own page leads back to it.
        val comp = c.compId; val start = c.start
        page(Screen.Comp(comp)); reach("Your cup: tickets"); shot("cup-comp")

        // Played: the edition with its winner, the visitors and the accounts.
        until(start + 2); page(Screen.OwnCup(c.id)); reach("Editions so far"); tap("Accounts"); reach("New supporters"); shot("cup-done")
        val y = c.years.single(); assertEquals(comp, y.compId); reach(w.teams[y.clubs.first()].name); reach("They played: ")

        // It can be given up.
        tap("Give this cup up"); rule.onNode(hasText("Give it up")).performClick(); rule.waitForIdle(); assertTrue(OwnCups.mine(w).isEmpty())
    }
}
