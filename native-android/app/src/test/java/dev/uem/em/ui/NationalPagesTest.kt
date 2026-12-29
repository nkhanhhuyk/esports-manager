package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.model.SquadArchive
import dev.uem.em.model.SquadPick
import dev.uem.em.model.TeamSeason
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The owner's reports of 17 Dec 2026, on a national team's page: the squad selections' Year list offered only this
 * year and last year, and a past season listed only its last event's squad. Every year's selections are kept now
 * (older years packed), and a season lists everyone called up.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class NationalPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String) = rule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun everyYearAndEveryCallUp() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "natpages", "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val nat = w.players.filter { it.titleId == "lol" && !it.retired }.groupingBy { it.nat }.eachCount().maxBy { it.value }.key
        val team = Extras.nationalTeam(w, "lol", nat)
        val p = w.players.filter { it.titleId == "lol" && !it.retired && nat in it.nats() }.take(12)
        p.forEachIndexed { i, pl -> pl.handle = "Callup$i" }
        val comps = w.comps.filter { it.titleId == "lol" }.take(2)
        // A squad a year from 2027 to 2032 (the first five players and one more each year).
        for (y in 2027..2032) {
            val ids = (p.take(5) + p[5 + (y - 2027)]).map { it.id }
            w.squads.add(SquadPick(Dates.day(y, 3, 1), team.id, comps[0].id, "lol", ids, ids.map { "mid" }, ids.map { "reason $y for $it" }, emptyList(), emptyList(), emptyList(), emptyList()))
        }
        // Season 2031's two events: the second one's roster is the only one the page used to show.
        team.history.add(TeamSeason(2031, -1, 2, 3, 1, team.elo, p.take(5).map { it.id }.toIntArray(), comps[0].id))
        team.history.add(TeamSeason(2031, -1, 1, 4, 0, team.elo, (p.take(3) + p[10] + p[11]).map { it.id }.toIntArray(), comps[1].id))
        w.season = 2032
        SquadArchive.packOld(w)
        assertTrue("older years packed", w.squadArchive.isNotEmpty())
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)

        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        // The team page opens on its Past rosters tab.
        rule.runOnIdle { UiDefaults.tab = 6; vm.go(Screen.Team(team.id)) }
        // (The rosters are read in the background and come a moment after the page.)
        rule.waitUntil(60_000) { rule.waitForIdle(); shown("Callup0") }
        UiDefaults.tab = 0
        // Past rosters, season 2031: the squad named that year (Callup0..4 and Callup9) and both events' rosters
        // (Callup10 and Callup11 came in for the second event).
        for (h in listOf("Callup0", "Callup4", "Callup9", "Callup10", "Callup11")) assertTrue("$h listed in the past rosters", shown(h))
        assertTrue("call-ups counted", rule.onAllNodes(hasText("named", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

        // The Roster tab: the Year list has every year; 2027's squad (packed) opens with its reasons.
        // Both editions tag their tabs "tab:<name>" (in Arena the tab's box takes the click, not its text). The row of tabs has
        // moved along to the open tab, so the first one has to come into view again.
        rule.onAllNodes(hasTestTag("tab:Roster"), useUnmergedTree = true)[0].performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue("the latest year is shown", shown("2032"))
        rule.onAllNodes(hasText("2032"), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        for (y in 2027..2031) assertTrue("$y offered", shown("$y"))
        rule.onAllNodes(hasText("2027"), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertTrue("2027's squad with the selectors' reasons", shown("reason 2027 for ${p[0].id}"))
    }
}
