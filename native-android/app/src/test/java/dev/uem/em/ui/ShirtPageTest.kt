package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Kit
import dev.uem.em.mgmt.Shirts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import dev.uem.em.model.Sponsor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shirt's pages: designing one, bringing it out, how it sells, and what other clubs wear. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class ShirtPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    // (Card titles are in capitals in one edition and not in the other.)
    private fun has(text: String) = hasText(text, substring = true, ignoreCase = true)
    private fun shown(text: String) = rule.onAllNodes(has(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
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
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun fromTheStudioToTheShops() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("shirt-page"), "Shirts", Dates.day(2026, 12, 28), titles = listOf("lol"))
        w.simDetail = "fast"; w.role = "gm"; w.userOrg = w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId; Career.setupBoard(w)
        // (A new career has no sponsors of its own yet.)
        w.orgs[w.userOrg].sponsors.let { it.add(Sponsor("Nexa Energy", 20_000.0, 2028)); it.add(Sponsor("Volta Bank", 12_000.0, 2028)) }
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        fun open(to: Screen) { rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle(); rule.runOnIdle { vm.go(to) }; rule.waitForIdle() }

        // From the commercial office into the studio.
        rule.runOnIdle { vm.openAt(Screen.Business, "Identity") }; rule.waitForIdle(); find("The shirt of 2027"); shot("shirt-business")
        find("Design the one for 2027"); tap("Design the one for 2027")
        val s = Shirts.draft(w)!!; assertEquals(Screen.Shirt(w.userOrg, 2027), vm.screen)
        find("What supporters will say"); shot("shirt-studio")
        val was = Kit.parse(s.kit)!!.pattern
        find("Chevrons"); tap(if (was == 7) "Sash" else "Chevrons"); assertTrue(Kit.parse(s.kit)!!.pattern != was); shot("shirt-pattern")
        find("Name, number and company"); rule.onAllNodes(hasContentDescription("#FFFFFF"))[2].let { runCatching { it.performScrollTo() }; it.performClick() }; rule.waitForIdle(); assertEquals("#FFFFFF", Kit.parse(s.kit)!!.c3); shot("shirt-colours")
        find("They pay once"); shot("shirt-company")
        find("First batch"); val price = s.price; tap("+5"); assertEquals(price + 5, s.price, 0.0); shot("shirt-shops")
        find("What the staff expect"); shot("shirt-expect")
        tap("Bring it out"); assertEquals(Shirts.ON_SALE, s.status); find("Accounts"); shot("shirt-out")
        // A few weeks later.
        rule.runOnIdle { Advance.run(w, Dates.day(2027, 2, 11) - w.day); vm.edit() }
        open(Screen.Shirt()); find("Sold week by week"); shot("shirt-weeks"); find("Names on the back"); shot("shirt-names")
        find("Best liked this season"); shot("shirt-vote")
        val other = Shirts.voters(w).maxBy { Shirts.votes(w, it) }
        open(Screen.Shirt(other.id, w.season)); shot("shirt-other")
        open(Screen.Org(other.id)); find("The shirt of 2027"); shot("shirt-org")
        rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle(); open(Screen.Inbox); find("The first week of the new shirt"); shot("shirt-inbox")
    }
}
