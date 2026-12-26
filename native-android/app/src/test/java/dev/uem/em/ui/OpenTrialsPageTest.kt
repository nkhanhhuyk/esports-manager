package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.OpenTrialsTest
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.mgmt.OpenTrials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The open trials of an amateur club (mgmt.OpenTrials): announced from the squad's page, everybody who came with their marks, and one signed on the spot. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class OpenTrialsPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun of(text: String) = hasText(text, substring = true, ignoreCase = true)
    private fun shown(text: String) = rule.onAllNodes(of(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String) = rule.waitUntil(60_000) { rule.waitForIdle(); shown(text) }
    /** Waits for a part of the page further down than the screen. */
    private fun reach(text: String) = rule.waitUntil(60_000) {
        rule.waitForIdle()
        shown(text) || rule.onAllNodes(hasScrollToNodeAction()).let { all -> all.fetchSemanticsNodes().indices.any { runCatching { all[it].performScrollToNode(of(text)) }.isSuccess } }
    }
    private fun tap(text: String) { rule.onAllNodes(of(text), useUnmergedTree = true)[0].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    @Test fun aSaturdayOfScrims() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val (w, team) = OpenTrialsTest.career(TestData.seed("trial-page"), "lol")
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        vm.setWorldForTest(w); vm.go(Screen.Squad)
        rule.setContent { AppRoot(vm) {} }

        // From the squad's page to the trials: nothing held yet; a Saturday is announced and paid for.
        reach("Open trials"); shot("trial-squad")
        page(Screen.OpenTrials(team.id)); await("Announce it"); assertTrue(shown("No trial has been held yet.")); shot("trial-before")
        val had = w.orgs[team.orgId].balance; val day = OpenTrials.days(w)[0]
        tap("Announce it"); await("Announced")
        val trial = OpenTrials.current(w, team)!!
        assertEquals(day, trial.day); assertEquals(had - trial.cost, w.orgs[team.orgId].balance, 0.01)
        assertTrue(shown("Nobody is on the list before the day.")); assertFalse("one at a time", shown("Announce it"))

        // The day itself: everybody who came is on the page, with the marks, and can be signed.
        page(Screen.Market); PageShots.quiet(rule)
        while (w.day <= day) Advance.day(w)
        page(Screen.Inbox); await("Open trial: "); shot("trial-mail")
        page(Screen.OpenTrials(team.id)); await("How to read the marks"); shot("trial-guests")
        assertTrue(shown(w.players[trial.guests[0].playerId].handle)); assertTrue(shown(OpenTrials.text(trial.guests[0])))
        val first = trial.guests.first { g -> w.players[g.playerId].teamId < 0 }
        val size = team.roster.size
        tap("Sign for"); await("Signed at the trial")
        assertEquals(size + 1, team.roster.size); assertTrue(first.signed); assertEquals(team.id, w.players[first.playerId].teamId)
        reach("Signed at your trials"); shot("trial-signed")

        // A week later whoever has not signed has gone; the page says when the next trial can be.
        page(Screen.Market); PageShots.quiet(rule)
        while (w.day <= trial.day + OpenTrials.STAY) Advance.day(w)
        page(Screen.OpenTrials(team.id)); await("The next trial"); assertFalse(shown("Sign for")); assertNotNull(OpenTrials.blocked(w, team)); assertTrue(shown(OpenTrials.blocked(w, team)!!)); shot("trial-after")
        println("TRIALPAGE ${team.name}: ${trial.guests.size} came on ${Dates.format(trial.day)}, ${w.players[first.playerId].handle} signed; ${OpenTrials.blocked(w, team)}")
    }
}
