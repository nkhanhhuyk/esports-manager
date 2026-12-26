package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.comp.Draw
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Pickem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A world championship on its three new pages: the draw ball by ball, the call, and how the four calls went. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class PickemPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String, part: Boolean = false) = rule.waitUntil(30_000) { shown(text, part) }
    private fun tap(text: String, i: Int = 0) { rule.onAllNodes(hasText(text, ignoreCase = true), useUnmergedTree = true)[i].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    @Test fun theDrawAndTheCall() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("pickem-page"), "P", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        Career.takeJob(w, w.orgs.filter { o -> o.teams.any { w.teams[it].let { t -> t.active && t.leagueId >= 0 && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() } } }.maxByOrNull { it.rep }!!.id)
        val c = w.comps.first { Pickem.championship(it) && it.season == 2027 }
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w)
        vm.go(Screen.Draw(c.id))
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        assertTrue("before the event: when the draw is", shown("The draw is made three days before", part = true))
        PageShots.quiet(rule); rule.runOnIdle { var g = 0; while (c.status == 0 && g++ < 400) Advance.run(w, 1); vm.edit() }
        assertEquals(1, c.status)

        // The draw: rules first, then ball by ball; the followed team's likely opponents beside it.
        val st = c.stages.first(); val balls = Draw.of(w, st)
        assertEquals(st.teamIds.size, balls.size)
        rule.runOnIdle { vm.tab(Screen.Home); vm.go(Screen.Comp(c.id)) }
        await("Watch"); shot("comp-draw-card")
        rule.runOnIdle { vm.go(Screen.Draw(c.id)) }
        await("Draw the first ball"); await("%", part = true)
        shot("draw-0")
        tap("Draw the first ball")
        assertTrue(shown("Pot ${balls[0].pot + 1} → ", part = true))
        repeat(5) { tap("Next ball") }
        await("%", part = true)
        shot("draw-6")
        tap("The rest of pot ${balls[6].pot + 1}")
        tap("All of it")
        assertTrue(shown("Watch it again"))
        await("drawn")
        shot("draw-all")

        // The call: filled in by rating, one team put a round further back and forth, saved.
        rule.runOnIdle { vm.go(Screen.Pickem(c.id)) }
        await("Fill in by rating"); tap("Fill in by rating")
        val champ = Pickem.byRating(w, c).rounds.last().teams.first(); val last = Pickem.sizes(c).size - 1
        fun cell(team: Int, i: Int) { rule.onNode(hasTestTag("pick:$team:$i"), useUnmergedTree = true).performScrollTo().performClick(); rule.waitForIdle() }
        cell(champ, last)
        assertTrue("one place is open again", shown("Champion: 0 of 1 chosen"))
        cell(champ, last)
        shot("pickem-call")
        tap("Save my call")
        assertNotNull(Pickem.entry(w, c))
        await("The four calls")
        shot("pickem-four")

        // After the final: the points of the four, and the year in the table.
        PageShots.quiet(rule); rule.runOnIdle { var g = 0; while (!c.done && g++ < 90) Advance.run(w, 1); vm.edit() }
        await("How it went")
        assertTrue(shown("Your years")); assertTrue(shown("${Pickem.entry(w, c)!!.yours.points}"))
        shot("pickem-after")
        rule.runOnIdle { vm.go(Screen.Comp(c.id)) }
        await("Your call:", part = true)
    }
}
