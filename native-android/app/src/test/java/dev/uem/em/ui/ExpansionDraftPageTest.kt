package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.comp.Formats
import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.ExpansionDraft
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.League
import dev.uem.em.model.PendingChange
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A league's expansion draft on its page: the list of whom your club keeps, an offer for one of the places, your own picks and what came of them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class ExpansionDraftPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun of(text: String) = hasText(text, substring = true, ignoreCase = true)
    private fun shown(text: String) = rule.onAllNodes(of(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun reach(text: String) = rule.waitUntil(60_000) {
        rule.waitForIdle()
        shown(text) || rule.onAllNodes(hasScrollToNodeAction()).let { all -> all.fetchSemanticsNodes().indices.any { runCatching { all[it].performScrollToNode(of(text)) }.isSuccess } }
    }
    private fun tap(text: String) { reach(text); rule.onAllNodes(of(text), useUnmergedTree = true)[0].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    private fun clubs(w: World, l: League) = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }
    /** An organisation at home where the league is, without a team in the game: it can offer for a place. */
    private fun outsider(w: World, l: League) = w.orgs.firstOrNull { o -> o.ownerOrg < 0 && Expansion.free(w, o, "lol") && o.teams.any { Expansion.senior(w.teams[it]) } && Expansion.homes(w, o).any { PastPlaces.fits(l, it) } }
    private fun world(outside: Boolean = false): Pair<World, League> {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "draft page", "X", Dates.day(2026, 11, 21), titles = listOf("lol", "mlbb"))
        PastPlaces.open(w)
        val l = Formats.tier1(w, "lol").first { clubs(w, it).size in 8..11 && (!outside || outsider(w, it) != null) }
        for (t in clubs(w, l)) for (id in t.roster) w.players[id].let { if (it.contractEnd <= w.season) it.contractEnd = w.season + 1 }
        return w to l
    }
    private fun grow(w: World, l: League) = assertTrue(Leagues.apply(w, Formats.of(w, "lol"), PendingChange("expandleague", w.season + 1, w.day, "${l.short} expands", state = "l=${l.id}"), w.season + 1))

    @Test fun yourClubNamesWhomItKeeps() {
        val (w, l) = world()
        val team = clubs(w, l).maxBy { ExpansionDraft.squad(w, it, w.season + 1).size }
        w.userOrg = team.orgId; w.role = "gm"
        ExpansionDraft.announce(w, l, w.season + 1)
        val d = ExpansionDraft.near(w, l)!!
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        vm.setWorldForTest(w); vm.go(Screen.Inbox)
        rule.setContent { AppRoot(vm) {} }
        // From the message to the list.
        tap("name 4 players to keep"); reach("Without one your staff keep"); shot("draft-mail"); tap("Expansion draft"); rule.runOnIdle { if (vm.screen == Screen.Inbox) vm.go(Screen.ExpansionDraft(l.id, d.season)) }
        reach("Whom ${team.name} keep"); shot("draft-lists")
        val spare = ExpansionDraft.squad(w, team, d.season).first { it.id !in ExpansionDraft.kept(w, d, team) }
        tap("can be picked for")
        assertTrue("named", spare.id in d.kept.single { it.team == team.id }.players); reach("stays"); shot("draft-named")
        tap("Leave it to the staff"); assertTrue(d.kept.none { it.team == team.id })
        reach("If the lists closed today")
        // The league's own page leads there as well.
        page(Screen.Comp(w.comps.first { it.leagueId == l.id && it.season == w.season }.id)); rule.waitUntil(20_000) { rule.waitForIdle(); rule.onAllNodesWithTag("tab:Teams").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("tab:Teams").performScrollTo().performClick(); rule.waitForIdle(); reach("Open the draft"); shot("draft-league")
        // New Year: the new clubs have picked, and the page tells who and what came of it.
        rule.runOnIdle { grow(w, l) }
        page(Screen.ExpansionDraft(l.id, d.season)); reach("The picks"); reach("Who was kept"); shot("draft-picks")
        assertEquals(ExpansionDraft.DONE, d.status)
        val first = d.done.first { it.player >= 0 }; reach(w.players[first.player].handle)
    }

    @Test fun yourNewTeamPicks() {
        val (w, l) = world(outside = true)
        val me = outsider(w, l)!!
        w.userOrg = me.id; w.role = "coach-gm"; me.balance = 90_000_000.0
        ExpansionDraft.announce(w, l, w.season + 1)
        val d = ExpansionDraft.near(w, l)!!
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        vm.setWorldForTest(w); vm.go(Screen.ExpansionDraft(l.id, d.season))
        rule.setContent { AppRoot(vm) {} }
        reach("A place for ${me.name}?"); shot("draft-offer")
        tap("Offer $"); reach("Your offer"); assertTrue(d.bid >= Leagues.entryFee(l)); shot("draft-offered")
        rule.runOnIdle { d.bid = 40_000_000.0; grow(w, l) }
        page(Screen.Home); page(Screen.ExpansionDraft(l.id, d.season)); reach("Your turn"); shot("draft-turn")
        val team = w.teams[me.teams.last()]
        val star = ExpansionDraft.pool(w, d).maxBy { it.ca }
        tap(formatMoney(star.salary)); reach("Pick ${star.handle}"); shot("draft-choice"); tap("Pick ${star.handle}")
        rule.waitUntil(20_000) { star.teamId == team.id }; reach("Your turn"); shot("draft-second")
        tap("Let the staff pick"); rule.waitUntil(20_000) { team.roster.size == 2 }
        rule.runOnIdle { ExpansionDraft.close(w); vm.edit() }
        reach("The picks"); assertTrue(d.done.count { it.team == team.id } >= 3); shot("draft-done")
    }
}
