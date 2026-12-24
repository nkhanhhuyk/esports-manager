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
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.OpenCups
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The national open cups on screen (24 Dec 2026): Events (Pro and Amateur) → National open cups → a country's cup with its
 * bracket, past winners and their line-ups; the line on a club's page; a trophy opens its cup. Every club and player is a link.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class OpenCupPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()
    private fun tappable(n: SemanticsNode): Boolean {
        if (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.getLinkAnnotations(0, it.length).isNotEmpty() }) return true
        var x: SemanticsNode? = n
        while (x != null) { if (x.config.contains(SemanticsActions.OnClick)) return true; x = x.parent }
        return false
    }
    private fun link(text: String) = assertTrue("$text is a link", nodes(text).any { tappable(it) })
    private fun tap(text: String) { rule.onAllNodes(hasText(text), useUnmergedTree = true)[0].performClick(); rule.waitForIdle() }
    private fun wait(text: String, sub: Boolean = false) { rule.waitUntil(30_000) { shown(text, sub) }; rule.waitForIdle() }

    @Test fun aCupFromTheDrawToItsWinners() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear()
        val w = WorldGen.create(TestData.source, "cuppages", "C", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        w.userOrg = t1.orgId; w.spectator = false
        Career.setupBoard(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        fun until(day: Int) { while (w.day <= day) Advance.day(w) }
        until(OpenCups.drawDay(2027))
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }

        // On both levels of the events page.
        rule.runOnIdle { vm.go(Screen.Comps) }
        wait("National open cups 2027")
        rule.onAllNodes(hasText("Pro"), useUnmergedTree = true)[0].performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("Amateur"), useUnmergedTree = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        wait("National amateur leagues", sub = true)
        assertTrue("amateur events too", shown("National open cups 2027"))
        tap("National open cups 2027")
        assertEquals(Screen.OpenCups("lol"), vm.screen)

        // The biggest cups first; Korea's is the KeSPA Cup.
        wait("KeSPA Cup")
        assertTrue("France", shown("France LoL Open Cup")); assertTrue("China", shown("Demacia Cup"))
        assertTrue("the next round", shown("Round of 16 on", sub = true))
        tap("KeSPA Cup")
        assertEquals(Screen.OpenCup("lol", "KR"), vm.screen)
        wait("Bracket 2027")
        val s = w.amScenes[Amateur.scene(w, "lol", "KR")]
        val e = s.cups.single()
        for (x in e.seeds) link(OpenCups.name(w, s, x))
        assertTrue("later rounds are open", shown("to be decided"))
        link(Amateur.name(w, s))
        assertTrue("your cup is a competition", nodes(w.comps[e.comp].name).any { tappable(it) })
        assertTrue(shown("Nobody has won the cup yet."))

        // The line on a club's page.
        rule.runOnIdle { vm.go(Screen.Team(t1.id)) }
        wait("KeSPA Cup 2027"); link("KeSPA Cup 2027")

        // A cup's end: the winners, their line-up and the trophy.
        rule.runOnIdle { until(OpenCups.finalDay(2027)); vm.touch(); vm.go(Screen.OpenCup("lol", "KR")) }
        rule.waitUntil(30_000) { !shown("Nobody has won the cup yet.") && shown("Winner") }
        rule.waitForIdle()
        val champ = OpenCups.winner(e)!!
        link(OpenCups.name(w, s, champ))
        val five = Amateur.five(w, s, e.five)
        assertEquals(5, five.size)
        for (x in five) assertTrue("${x.handle} of the winners is a link", nodes(x.handle).any { tappable(it) })

        // Another country's cup is a bracket only: its winner's trophy opens it.
        val fr = w.amScenes[Amateur.scene(w, "lol", "FR")]
        val won = OpenCups.winner(fr.cups.single())!!
        val team = OpenCups.team(w, fr, won) ?: w.teams.first { t -> t.trophies.any { OpenCups.sceneOf(w, it) == fr } }
        val trophy = team.trophies.single { OpenCups.sceneOf(w, it) == fr }
        assertEquals(Screen.OpenCup("lol", "FR"), trophyScreen(w, trophy))
        rule.runOnIdle { vm.go(Screen.OpenCup("lol", "FR")) }
        wait("Bracket 2027"); link(OpenCups.name(w, fr, won))
        rule.runOnIdle { vm.go(Screen.OpenCups("lol")) }
        wait("Cup upsets", sub = true)
        for (x in cupUpsets(w).take(3)) link(x)
    }

    /** The amateur clubs that beat a professional one this season. */
    private fun cupUpsets(w: World): List<String> = w.amScenes.flatMap { s -> s.cups.flatMap { e -> OpenCups.matches(e).filter { it.upset }.map { OpenCups.name(w, s, it.winner!!) } } }
}
