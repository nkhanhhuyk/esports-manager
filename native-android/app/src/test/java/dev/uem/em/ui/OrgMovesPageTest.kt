package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Exits
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.TeamSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** World → Transfers → Organisations, the page of a team that is given up, and giving up one of your own teams (the owner, 30 Dec 2026). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class OrgMovesPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    // (Card titles are in capitals in one edition and not in the other.)
    private fun shown(text: String) = rule.onAllNodes(hasText(text, substring = true, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun find(text: String) {
        val end = System.currentTimeMillis() + 20_000
        do {
            val lists = rule.onAllNodes(hasScrollToNodeAction())
            for (i in 0 until lists.fetchSemanticsNodes().size) if (runCatching { lists[i].performScrollToNode(hasText(text, substring = true, ignoreCase = true)) }.isSuccess) { rule.waitForIdle(); return }
            Thread.sleep(50); rule.waitForIdle()
        } while (System.currentTimeMillis() < end)
        throw AssertionError("not on the page: $text")
    }
    private fun tap(text: String) { val x = rule.onAllNodes(hasText(text))[0]; runCatching { x.performScrollTo() }; x.performClick(); rule.waitForIdle() }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun whoCameAndWhoLeft() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("org-moves"), "M", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant", "cs2"))
        w.simDetail = "fast"; PastPlaces.open(w)
        for (l in w.leagues) for ((i, t) in l.teamIds.map { w.teams[it] }.sortedByDescending { it.elo }.withIndex()) if (Expansion.senior(t))
            t.history.add(TeamSeason(w.season, l.id, i + 1, 24 - 2 * minOf(i, 11), 2 + 2 * minOf(i, 11), t.elo, IntArray(0)))
        val c9 = w.orgs.first { o -> o.name.startsWith("Cloud9") && o.teams.count { Expansion.senior(w.teams[it]) } >= 2 }
        w.userOrg = c9.id; w.role = "owner"; Career.setupBoard(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        fun open(to: Screen) { rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle(); rule.runOnIdle { vm.go(to) }; rule.waitForIdle() }
        fun moves() { rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle(); rule.runOnIdle { vm.openAt(Screen.Transfers, "Organisations") }; rule.waitForIdle() }

        moves(); assertTrue(shown("Nothing yet.")); shot("moves-none")
        w.day = Dates.day(w.season, 11, 22); Exits.reviewParts(w).runAll()
        val said = Exits.open(w); val m = said.maxBy { w.orgs[it.orgId].rep }
        moves(); assertTrue(shown("given up")); find(m.text.take(40)); shot("moves-said")
        // The page of a team that is given up.
        open(Screen.Team(m.teamId)); find("Last season of the team"); assertTrue(shown("give the team up on 31 December")); shot("moves-team")

        // Your own: decide, look at it, take it back, decide again.
        val mine = c9.teams.map { w.teams[it] }.first { it.titleId == "valorant" && Expansion.senior(it) }
        open(Screen.Org(c9.id)); find("Give it up on 31 December"); shot("moves-desk")
        tap("Give it up on 31 December"); assertTrue(shown("Give up ")); shot("moves-ask")
        tap("Give up")
        val gone = w.orgMoves.last { it.orgId == c9.id }
        assertTrue(Exits.leaving(w, gone.teamId)); find("Plays until 31 December."); shot("moves-yours")
        tap("Keep the team"); assertFalse(Exits.leaving(w, gone.teamId))
        rule.runOnIdle { Exits.give(w, mine) }

        // New Year: who took over what, who closed, and who started a team.
        w.season++; w.day = Dates.day(w.season, 1, 1)
        val seats = w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }
        Expansion.winterParts(w, seats).runAll(); Exits.settle(w)
        val start = w.orgMoves.first { !it.out }
        moves(); assertTrue(shown("new team")); assertTrue(shown("In")); shot("moves-newyear")
        rule.onNodeWithTag("tab:${dev.uem.em.titles.Catalogue.get(start.titleId).short}").performScrollTo().performClick(); rule.waitForIdle()
        find(w.orgs[start.orgId].name); shot("moves-game")
        open(Screen.Org(start.orgId)); find("Teams started and given up"); assertTrue(shown("Before ${w.season}")); shot("moves-org")
        open(Screen.Team(mine.id)); assertFalse(shown("Last season of the team"))
        assertEquals(1, w.orgMoves.count { it.orgId == c9.id && it.out })
    }
}
