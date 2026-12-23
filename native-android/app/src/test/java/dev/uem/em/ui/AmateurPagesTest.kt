package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The owner's request of 22 Dec 2026: Events → a game → Pro / Amateur. Amateur lists every nation's amateur league,
 * the season's Continental Amateur Finals and the World Amateur Finals; a league's page has its table, a club's roster
 * and its champions, and tapping a prospect scouts them (a full player with a page). Teams and competitions are links.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class AmateurPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()

    /** The node or a parent takes a tap, or the text carries a link. */
    private fun tappable(n: SemanticsNode): Boolean {
        if (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.getLinkAnnotations(0, it.length).isNotEmpty() }) return true
        var x: SemanticsNode? = n
        while (x != null) { if (x.config.contains(SemanticsActions.OnClick)) return true; x = x.parent }
        return false
    }

    @Test fun eventsAmateurBoardLeaguePageAndScouting() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear()
        val w = WorldGen.create(TestData.source, "ampages", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        Circuits.ensure(w); Circuits.ensureCountries(w)
        Amateur.ensure(w)
        val season = w.season
        // The league season and the continental finals: the World Amateur Finals entrants become full teams.
        var d = Dates.day(season, 2, 1)
        while (d <= Amateur.finalsDay(season)) { w.day = d; Amateur.daily(w); d++ }
        val entrants = Amateur.worldEntrants(w, "lol", season)
        assertNotNull("World Amateur Finals entrants", entrants)
        val waf = w.comps.first { it.season == season && it.defKey == "lol:amworld" }
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)

        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Comps) }
        rule.waitForIdle()
        // Level: Pro → Amateur.
        rule.onAllNodes(hasText("Pro"), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        rule.onAllNodes(hasText("Amateur"), useUnmergedTree = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        rule.waitUntil(30_000) { shown("Continental Amateur Finals $season") }
        rule.waitForIdle()
        assertTrue("the national amateur leagues", shown("National amateur leagues", sub = true))
        // The World Amateur Finals (an amateur event) is listed under Amateur, and its name is a link.
        assertTrue("the world final is a link", nodes(waf.name).any { tappable(it) })
        // Every continental winner and runner-up (the world final's entrants) is a link to its team.
        for (tid in entrants!!) {
            val team = w.teams[tid]
            val found = nodes(team.name) + nodes(team.short)
            assertTrue("${team.name} shown on the board", found.isNotEmpty())
            assertTrue("${team.name} is a link", found.any { tappable(it) })
        }

        // A league's page: the country of the first entrant (its champion played the world final).
        val country = w.orgs[w.teams[entrants[0]].orgId].country
        val si = Amateur.scene(w, "lol", country)
        val s = w.amScenes[si]
        val league = Amateur.name(w, s)
        assertTrue("$league listed on the board", shown(league))
        rule.runOnIdle { vm.go(Screen.Amateur("lol", country)) }
        rule.waitUntil(30_000) { shown("Table $season", sub = true) }
        rule.waitForIdle()
        assertTrue("$league: the page's title", shown(league))
        assertTrue("$league: champions", shown("Past champions"))
        val champ = Amateur.champion(w, s, season)
        val champTeam = s.clubs[champ].teamId
        if (champTeam >= 0) assertTrue("champion ${s.clubs[champ].name} is a link", nodes(s.clubs[champ].name).any { tappable(it) })

        // A club without a full team: tap it for its roster of prospects; tap a prospect to scout them.
        val ci = Amateur.active(s).first { s.clubs[it].teamId < 0 && s.clubs[it].roster.isNotEmpty() }
        val club = s.clubs[ci]
        rule.onAllNodes(hasText(club.name), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertTrue("${club.name}: roster opened", shown("${club.name} · roster"))
        val pool = Amateur.pool(w, "lol")
        val i = club.roster.first()
        val handle = Amateur.person(w, pool, i).third
        assertTrue("prospect $handle listed", shown(handle))
        assertTrue("prospect $handle can be tapped", nodes(handle).any { tappable(it) })
        val players = w.players.size
        rule.onAllNodes(hasText(handle), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertEquals("scouting made one full player", players + 1, w.players.size)
        val p = w.players.last()
        assertEquals("the prospect's handle kept", handle, p.handle)
        assertEquals("the pool points at the player", p.id, pool.pid[i])
        assertTrue("the player's page is open", vm.screen.let { it is Screen.Player && it.id == p.id })
    }
}
