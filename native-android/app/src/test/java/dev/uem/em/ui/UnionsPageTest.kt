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
import dev.uem.em.comp.Season
import dev.uem.em.comp.Unions
import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.League
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A league's page says where its clubs come from, what a country still needs for a league of its own, and which leagues become one (the owner, 30 Dec 2026). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class UnionsPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = true) = rule.onAllNodes(hasText(text, substring = part), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun find(text: String) {
        // (The card is worked out beside the page: it comes a moment later, and what it said before stays until then.)
        val end = System.currentTimeMillis() + 20_000
        do {
            val lists = rule.onAllNodes(hasScrollToNodeAction())
            for (i in 0 until lists.fetchSemanticsNodes().size) if (runCatching { lists[i].performScrollToNode(hasText(text, substring = true)) }.isSuccess) { rule.waitForIdle(); return }
            Thread.sleep(50); rule.waitForIdle()
        } while (System.currentTimeMillis() < end)
        throw AssertionError("not on the page: $text")
    }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun whereClubsComeFromAndWhatComesNext() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("unions"), "U", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"; PastPlaces.open(w)
        w.userOrg = w.teams.first { it.name == "T1" && it.titleId == "lol" }.orgId; Career.setupBoard(w)
        fun league(short: String) = w.leagues.last { it.titleId == "lol" && it.short == short }
        fun clubs(l: League) = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        /** The page of a league's first split, at its teams. */
        fun teams(l: League) {
            val c = w.comps.first { it.season == w.season && it.leagueId == l.id && it.split == 1 }
            // (By way of Home: a page that is open already would stay where it was scrolled to.)
            rule.runOnIdle { vm.edit(); vm.tab(Screen.Home) }; rule.waitForIdle()
            rule.runOnIdle { vm.go(Screen.Comp(c.id)) }; rule.waitForIdle()
            rule.onNodeWithTag("tab:Teams").performScrollTo().performClick(); rule.waitForIdle()
        }
        fun review() { w.day = Dates.day(w.season, 11, 22); Unions.review(w, "lol") }

        // The Philippine clubs are many and strong, but the game is not big enough there yet.
        val sea = league("LoL SEA"); val lcs = league("LCS"); val cblol = league("CBLOL")
        for (l in w.leagues) if (l.titleId == "lol" && l !== sea) for (t in clubs(l)) t.elo = if (l.tier == 1) 1700.0 else 1450.0
        val ph = clubs(sea).take(5); for (t in ph) { t.country = "PH"; t.elo = 1480.0 }
        for (t in clubs(sea) - ph.toSet()) { if (t.country == "PH") t.country = "TH"; t.elo = 1390.0 }
        w.gamePop["lol:PH"] = 0.7
        teams(sea); find("Where its clubs come from"); find("A league for the Philippines?"); shot("ties-notyet")
        assertTrue(shown("Enough clubs: 5 of 8 here")); assertTrue(shown("Elo above the three best others")); assertTrue(shown("it takes "))
        // It catches on: all three hold, a season later they talk about it, and one more later it is announced.
        w.gamePop["lol:PH"] = 1.3
        for (t in clubs(lcs)) t.elo = 1640.0; for (t in clubs(cblol)) t.elo = 1590.0
        for (cc in listOf("US", "CA", "MX", "BR", "AR")) w.gamePop["lol:$cc"] = 0.9
        review(); teams(sea); find("All three hold since this season"); shot("ties-talk"); assertFalse(shown("it takes "))
        teams(lcs); find("Talks with CBLOL"); shot("ties-talks-with")
        val done = HashSet<String>()
        for (n in 0 until 14) {
            w.season++; w.day = Dates.day(w.season, 1, 1); Unions.carryOut(w, "lol"); Season.planParts(w, w.season).runAll()
            // (After the join: twice as many viewers, and the two go their own ways again.)
            val joint = w.leagues.lastOrNull { it.titleId == "lol" && it.short == "LTA" && it.until == 0 }
            if (joint != null && done.add("joint")) { teams(joint); find("One league since ${w.season}"); shot("ties-joint") }
            val own = w.leagues.lastOrNull { it.titleId == "lol" && it.country == "PH" && it.until == 0 }
            if (own != null && done.add("own")) {
                assertEquals("Philippines LoL League", own.name)
                teams(sea); assertFalse("they left", shown("A league for the Philippines?")); shot("ties-left")
                teams(own); shot("ties-own"); assertFalse("one country only", shown("Where its clubs come from"))
            }
            if ("joint" in done && "own" in done) break
            review()
            val p = w.formats["lol"]!!.pending.lastOrNull { it.status == "announced" } ?: continue
            if (!done.add(p.kind)) continue
            teams(if (p.kind == Unions.OUT) sea else lcs); find("From ${w.season + 1}: "); shot("ties-announced-${p.kind}")
        }
        assertTrue("$done", "own" in done && "joint" in done)
    }
}
