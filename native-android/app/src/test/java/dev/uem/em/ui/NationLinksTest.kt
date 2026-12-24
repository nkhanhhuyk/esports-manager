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
import dev.uem.em.data.GameData
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Nations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The owner, 24 Dec 2026: "make the nation area thr clickable into the team page pls" (a player's Nationality tab) and "sometimes player
 * pictures dont show up until i tap into the player page and go back then it shows up" (the amateurs of the lists).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class NationLinksTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()

    @Test fun aNationOpensItsNationalTeam() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "natlinks", "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        // Somebody with two nationalities, whose first nation has no team yet: it gets one when it is asked for.
        val p = w.players.first { it.titleId == "lol" && !it.retired && it.teamId >= 0 && w.nationalTeams.of(w.teams, "lol", it.nat) == null }
        val second = GameData.countries.values.first { it.code != p.nat && it.code !in Extras.UNINHABITED && w.players.count { x -> x.titleId == "lol" && !x.retired && x.nat == it.code } >= 5 }.code
        p.nat2 = second
        val known = Extras.nationalTeam(w, "lol", second)
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()

        rule.runOnIdle {
            val teams = w.teams.size
            vm.go(Screen.Nation("lol", second))
            assertEquals("the team there is", Screen.Team(known.id), vm.screen); assertEquals(teams, w.teams.size)
            vm.back()
            // A place without people has none, nor has a code that means nothing.
            val here = vm.screen
            vm.go(Screen.Nation("lol", "AQ")); assertEquals(here, vm.screen)
            vm.go(Screen.Nation("lol", "??")); assertEquals(here, vm.screen)
            // Not while days are being played: nothing is added to the career then.
            vm.busy = Busy("test", 0, 1)
            vm.go(Screen.Nation("lol", p.nat)); assertEquals(here, vm.screen)
            assertNotNull("the page says why", vm.toast); assertNull(w.nationalTeams.of(w.teams, "lol", p.nat))
            vm.busy = null; vm.toast = null
            vm.go(Screen.Nation("lol", p.nat))
            val made = w.nationalTeams.of(w.teams, "lol", p.nat)
            assertNotNull("the team is there now", made)
            assertEquals(Screen.Team(made!!.id), vm.screen)
            vm.back(); vm.go(Screen.Nation("lol", p.nat)); assertEquals("and only once", Screen.Team(made.id), vm.screen)
            vm.back(); vm.go(Screen.Player(p.id))
        }
        rule.waitForIdle()

        // On the player's page: the Nationality tab's rows and its table open the teams.
        val tab = listOf("tab:Nationality", "tab:Eligibility", "tab:Nationalities").first { rule.onAllNodes(hasTestTag(it), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasTestTag(tab), useUnmergedTree = true)[0].performScrollTo().performClick()
        rule.waitForIdle()
        val name = GameData.countries.getValue(second).name
        val row = rule.onAllNodes(hasText(name, substring = true), useUnmergedTree = true)
        assertTrue("the nation is on the page", row.fetchSemanticsNodes().isNotEmpty())
        // (The last one: the page's head names the country too.)
        row[row.fetchSemanticsNodes().size - 1].performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("a tap on the nation opens its team", Screen.Team(known.id), vm.screen)

        // Its page names the squad of today: the best of each position first, each player once.
        rule.waitUntil(20_000) { shown("If the squad were named today") }
        val squad = Nations.today(w, "lol", second)
        assertEquals("a place for each position", dev.uem.em.titles.Catalogue.get("lol").lineup.toList(), squad.map { it.role })
        val named = squad.map { it.starter }.filter { it >= 0 }
        assertTrue("players are named", named.size >= 3); assertEquals("each once", named.size, named.toSet().size)
        for (id in named) { assertTrue("eligible", second in w.players[id].nats()); assertTrue("${w.players[id].handle} is on the page", shown(w.players[id].handle)) }
    }

    /** An amateur's picture in a list is the one of the page they get when it is opened, for people of every sort of country. */
    @Test fun aProspectKeepsTheirFace() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "prospects", "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w)
        val pool = Amateur.pool(w, "lol")
        var n = 0
        for (i in pool.pid.indices step pool.pid.size / 60) {
            if (pool.pid[i] != -1) continue
            val nat = w.amScenes[pool.scene[i]].country
            val (first, last, handle) = Amateur.person(w, pool, i)
            val before = FaceArt.player(w, prospectStandIn(w, "lol", pool.seed[i], first, last, handle, nat, pool.birth[i])).toJsonString()
            val p = Amateur.materialize(w, pool, i)!!
            assertEquals("$first $last of $nat", before, FaceArt.player(w, p).toJsonString())
            n++
        }
        assertTrue("$n prospects looked at", n >= 40)
    }
}
