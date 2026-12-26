package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.NationalJobs
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The page of the job with a national team: an offer accepted, the squad named by hand, the trust and the events. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class NationalJobPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String, part: Boolean = false) = rule.waitUntil(30_000) { shown(text, part) }
    private fun tap(text: String, i: Int = 0) { rule.onAllNodes(hasText(text, ignoreCase = true), useUnmergedTree = true)[i].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "national-$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    private fun until(w: World, day: Int, stop: () -> Boolean) { var g = 0; while (w.day < day && !stop() && g++ < 300) Advance.run(w, 1) }

    @Test fun offerSquadAndEvent() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("national-page"), "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        Career.takeJob(w, w.orgs.filter { o -> o.teams.any { w.teams[it].let { t -> t.active && t.leagueId >= 0 && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() } } }.maxByOrNull { it.rep }!!.id)
        until(w, Dates.day(2027, 2, 3)) { w.nationalOffers.isNotEmpty() }
        assertTrue(w.nationalOffers.isNotEmpty())
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        assertTrue("the home page points to the offer", shown("National team"))
        rule.runOnIdle { vm.go(Screen.National) }
        await("Jobs by game"); shot("offers"); await("Strength"); shot("offers")
        val offer = w.nationalOffers.first()
        tap("Accept")
        assertEquals(offer.teamId, w.nationalTeam)
        await("Your next squad"); await("Leave out")
        shot("desk")
        tap("Leave out")
        val job = NationalJobs.now(w)!!
        assertEquals("the player at the top of the list is left out", 1, job.leave.size)

        // Ten days before the qualifier: the squad is named here.
        PageShots.quiet(rule); rule.runOnIdle { until(w, Dates.day(2027, 6, 1)) { job.naming >= 0 }; vm.edit() }
        await("Name your squad")
        assertTrue(shown("Announce the squad"))
        assertEquals("one thing waits for you", 1, nationalWaiting(w))
        val team = w.teams[job.teamId]; val before = team.roster.toList()
        tap("Change")
        await("Call up")
        shot("naming")
        tap("Call up")
        assertTrue("somebody else is in the squad", team.roster.toList() != before && team.roster.size == before.size)
        tap("Announce the squad")
        assertEquals(-1, job.naming)
        assertFalse(shown("Announce the squad"))
        assertTrue(shown("Squad"))
        shot("announced")

        // After the event: the place, the trust; stepping down leads back to the open jobs.
        val event = w.comps[job.runs.last().compId]
        PageShots.quiet(rule); rule.runOnIdle { until(w, event.startDay + 40) { event.done }; vm.edit() }
        await("Events")
        assertTrue(shown(if (job.runs[0].goal == 1) "win" else "top ${job.runs[0].goal}"))
        shot("after")
        tap("Step down")
        rule.onAllNodes(hasText("Step down", ignoreCase = true), useUnmergedTree = true)[1].performClick(); rule.waitForIdle()
        assertNull(NationalJobs.now(w))
        await("Jobs by game")
        assertTrue(shown("Your national teams"))
        shot("open")
    }
}
