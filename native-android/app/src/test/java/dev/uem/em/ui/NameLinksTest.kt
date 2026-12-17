package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.comp.AllStars
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.TeamSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The owner's report of 17 Dec 2026: on all-star and select teams' pages, "Squads that played" showed some handles
 * ("13", "Viper", "Hope", "ON") grey and not tappable, because that list was plain text and the text scanner skips
 * short, all-digit and common handles. The list is now drawn by player id: every name in it opens its player.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class NameLinksTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun tappable(n: SemanticsNode): Boolean {
        var x: SemanticsNode? = n
        while (x != null) { if (x.config.contains(SemanticsActions.OnClick)) return true; x = x.parent }
        return false
    }

    @Test fun squadsThatPlayedLinkEveryHandle() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "names", "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val league = w.leagues.firstOrNull { it.titleId == "lol" && it.short == "LEC" } ?: w.leagues.first { it.titleId == "lol" && it.tier == 1 }
        val team = AllStars.team(w, league)
        val comp = w.comps.first { it.titleId == "lol" }
        val players = league.teamIds.flatMap { w.teams[it].roster }.distinct().take(5).map { w.players[it] }
        val handles = listOf("13", "Viper", "Hope", "ON", "Ga")
        assertEquals("five players to rename", handles.size, players.size)
        players.zip(handles).forEach { (p, h) -> p.handle = h }
        team.history.add(TeamSeason(comp.season, -1, 1, 4, 1, team.elo, players.map { it.id }.toIntArray(), comp.id))
        // A career in progress (without a club of the user's the app opens on the new-game menu).
        w.userOrg = w.teams[league.teamIds.first()].orgId
        dev.uem.em.mgmt.Career.setupBoard(w)

        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Team(team.id)) }
        rule.waitForIdle()
        // The page's texts, written to build/namelinks-dump.txt to diagnose a failure.
        val texts = rule.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { a -> a.text } }
        java.io.File("build/namelinks-dump.txt").writeText("screen ${vm.screen}\nteam ${team.id} ${team.name} nationalOf=${team.nationalOf} history=${team.history.size}\n" + texts.joinToString("\n"))
        for (h in handles) {
            val nodes = rule.onAllNodes(hasText(h), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue("\"$h\" is shown on ${team.name}'s page", nodes.isNotEmpty())
            // Before, the whole line was one text: no text was the handle alone, and the handle in it could not be tapped.
            assertTrue("\"$h\" can be tapped on ${team.name}'s page", nodes.any { tappable(it) })
        }
        // Tapping a handle opens that player.
        rule.onAllNodes(hasText("ON") and hasClickAction(), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertEquals(Screen.Player(players[3].id), vm.screen)
    }
}
