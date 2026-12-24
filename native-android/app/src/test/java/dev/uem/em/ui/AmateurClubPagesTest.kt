package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A career at the bottom (24 Dec 2026): choosing SK Telecom T1 in Korea's amateur league as the first job, then its pages:
 * Home, its league as a competition, the squad, and an unsigned player who can be asked to join on any day.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class AmateurClubPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()
    private fun tappable(n: SemanticsNode): Boolean {
        if (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.getLinkAnnotations(0, it.length).isNotEmpty() }) return true
        var x: SemanticsNode? = n
        while (x != null) { if (x.config.contains(SemanticsActions.OnClick)) return true; x = x.parent }
        return false
    }
    private fun tap(text: String) { rule.onAllNodes(hasText(text), useUnmergedTree = true)[0].performClick(); rule.waitForIdle() }
    private fun wait(text: String, sub: Boolean = false) { rule.waitUntil(60_000) { shown(text, sub) }; rule.waitForIdle() }

    @Test fun startingWithSkTelecomT1() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear()
        val w = WorldGen.create(TestData.source, "bottom", "B", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        w.userOrg = -1; w.spectator = false
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        wait("Choose your job")
        tap("Amateur clubs")
        wait("Choose the club you run")
        // The best known team of the past stands first; searching by country or name narrows the list.
        rule.onAllNodes(hasSetTextAction(), useUnmergedTree = true)[0].performTextInput("sk telecom t1")
        wait("SK Telecom T1")
        tap("Run")
        wait("Run SK Telecom T1?")
        assertTrue("the way up", shown("Amateur Championship in November", sub = true))
        tap("Run the club")
        // (The condition looks at the screen first: only that lets the work it waits for finish.)
        rule.waitUntil(60_000) { shown("SK Telecom T1", sub = true) && w.userOrg >= 0 && vm.busy == null && vm.screen == Screen.Home }
        rule.waitForIdle()
        val team = w.teams.single { it.titleId == "lol" && it.name == "SK Telecom T1" }
        assertTrue(w.isUserTeam(team.id)); assertTrue(AmateurJobs.runs(w, team))
        assertTrue("home of the club", shown("SK Telecom T1", sub = true))

        // Its league is a competition with a page like any other's.
        val c = Amateur.live(w, w.amScenes[Amateur.scene(w, "lol", "KR")])!!
        rule.runOnIdle { while (w.day < c.startDay + 10) Advance.day(w); vm.touch(); vm.go(Screen.Comp(c.id)) }
        wait(c.name)
        for (tid in c.teamIds) assertTrue("${w.teams[tid].name} is a link", (nodes(w.teams[tid].name) + nodes(w.teams[tid].short)).any { tappable(it) })
        rule.runOnIdle { vm.go(Screen.Team(team.id)) }
        wait("SK Telecom T1")

        // The transfer pages speak of agreements, not of a window.
        val free = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && AmateurJobs.clubOf(w, it) == null }.maxBy { it.ca }
        UiDefaults.tab = 0
        rule.runOnIdle { vm.go(Screen.Player(free.id)) }
        wait(free.handle, sub = true)
        assertTrue("an offer can be made in February", shown("Offer", sub = true))
        assertEquals(2, Dates.month(w.day))
    }
}
