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
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.AmScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What a club is and where it is from, at a glance (the owner, 30 Dec 2026): professional or amateur under the names of teams and organisations and beside
 * their divisions, and the flag of its country before a club's name on the pages of competitions and leagues.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class ClubOriginTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part), useUnmergedTree = true)
    private fun shown(text: String, part: Boolean = false) = nodes(text, part).fetchSemanticsNodes().isNotEmpty()
    private fun wait(text: String, part: Boolean = false) { rule.waitUntil(60_000) { shown(text, part) }; rule.waitForIdle() }
    private fun tab(name: String) { rule.onNodeWithTag("tab:$name").performScrollTo().performClick(); rule.waitForIdle() }
    private fun find(text: String) {
        val lists = rule.onAllNodes(hasScrollToNodeAction())
        for (i in 0 until lists.fetchSemanticsNodes().size) if (runCatching { lists[i].performScrollToNode(hasText(text)) }.isSuccess) { rule.waitForIdle(); return }
    }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun levelsAndFlags() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("origin"), "N", Dates.day(2026, 12, 30), titles = listOf("lol"))
        w.simDetail = "fast"; dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source); PastPlaces.open(w)
        val t1 = w.teams.first { it.name == "T1" && it.titleId == "lol" }; val org = w.orgs[t1.orgId]
        w.userOrg = org.id; Career.setupBoard(w)
        // Into the first weeks, so that tables have rows and matches have results.
        while (w.day < Dates.day(2027, 2, 14)) Advance.day(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        fun open(s: Screen) { rule.runOnIdle { vm.go(s) }; rule.waitForIdle() }

        // Teams: a first team, a second team, a team of the past in its country's amateur league.
        open(Screen.Team(t1.id)); assertTrue(shown("Professional team")); shot("origin-team")
        val second = w.teams.first { it.active && it.parentId == t1.id }
        open(Screen.Team(second.id)); assertTrue(shown("Professional academy team")); shot("origin-second")
        val old = w.teams.first { it.titleId == "lol" && Amateur.leagueOf(w, it) != null && !w.isUserTeam(it.id) && it.real }
        open(Screen.Team(old.id)); assertTrue("${old.name}: ${standing(w, old)}", shown("Amateur team")); shot("origin-amateur")

        // Organisations: what they are, how many of each, and every division with its own.
        open(Screen.Org(org.id)); assertTrue(shown("Professional organisation")); assertTrue(shown("2 pro teams", true)); shot("origin-org")
        find("Pro"); assertTrue("beside the number of players", shown("Pro")); shot("origin-divisions")
        w.orgs[old.orgId].takeIf { o -> o.teams.all { standing(w, w.teams[it]) != "Professional" } }?.let { open(Screen.Org(it.id)); assertTrue(it.name, shown("Amateur organisation")); shot("origin-org-amateur") }

        // A league of several countries: a flag before every name in its table and its matches, and the country by name in its list of clubs.
        for ((n, short) in listOf("LEC", "LCP").withIndex()) {
            val c = w.comps.filter { it.season == 2027 && it.leagueId >= 0 && w.leagues[it.leagueId].short == short && it.status > 0 && it.teamIds.size > 5 }.maxByOrNull { it.startDay } ?: continue
            open(Screen.Comp(c.id)); shot("origin-comp-$n")
            val flags = c.teamIds.map { homeFlag(w, it) }.toSet()
            assertTrue("$short: more than one country: $flags", flags.size > 1)
            assertTrue("$short: none without a flag", c.teamIds.all { homeFlag(w, it).isNotEmpty() })
            if (shown("Regular Season")) { nodes("Regular Season")[0].performScrollTo().performClick(); rule.waitForIdle() }
            tab("Standings"); assertTrue("$short shows ${flags.count { shown(it) }} of ${flags.size} flags", flags.all { shown(it) }); shot("origin-table-$n")
            // (Column titles are written in capitals.)
            tab("Teams"); find("COUNTRY"); wait("COUNTRY"); shot("origin-teams-$n")
        }
        // The country's own amateur league, whose clubs live in a small world of their own.
        val s = w.amScenes.first { it.titleId == "lol" && it.country == "KR" }; assertEquals(AmScene.AMATEUR, s.status)
    }
}
