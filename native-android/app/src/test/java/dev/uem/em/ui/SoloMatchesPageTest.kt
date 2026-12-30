package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.SoloMatches
import dev.uem.em.mgmt.SoloQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** A tap on the ladder opens the player's ranked games in a pop-up; a match its box score; another player's name their games; back the same way (the owner, 30 Dec 2026). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class SoloMatchesPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String, part: Boolean = false) = rule.waitUntil(30_000) { shown(text, part) }
    private fun tagged(tag: String) = rule.onAllNodes(hasTestTag(tag), useUnmergedTree = true)
    private fun open() = tagged("solo-matches").fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(ShadowDialog.getShownDialogs().last { it.isShowing }.window!!.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun league() = look("lol")
    @Test fun counterStrike() = look("cs2")
    @Test fun valorant() = look("valorant")

    private fun look(id: String) {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("solo-page"), "P", Dates.day(2027, 1, 4), titles = listOf(id))
        w.simDetail = "fast"
        Career.takeJob(w, w.orgs.first { o -> o.teams.any { w.teams[it].let { t -> t.active && t.leagueId >= 0 && t.parentId < 0 } } }.id)
        repeat(3) { w.day += 7; SoloQueue.weekly(w) }
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w)
        vm.go(Screen.SoloQ)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        val best = SoloQueue.ladder(w, id, null).first()
        rule.onAllNodes(hasText(best.handle), useUnmergedTree = true)[0].performClick(); rule.waitForIdle()
        assertTrue("the pop-up, not the page", open() && vm.screen == Screen.SoloQ)
        await("Box score ›"); shot("solo-$id")
        val games = SoloMatches.recent(w, best)
        val list = rule.onNode(hasTestTag("solo-list"), useUnmergedTree = true)
        // Both teams' heroes, who won, their own numbers.
        val m = games.first(); val x = SoloMatches.play(w, m); val me = x.line(best.id)!!
        assertTrue(shown(if (me.team == 0) "Win" else "Loss")); assertTrue(shown("${x.score[me.team]} – ${x.score[1 - me.team]}"))
        list.performScrollToIndex(1 + games.size); await("Most played", part = true); await(" won", part = true); shot("solo-$id-heroes")
        list.performScrollToIndex(2 + games.size); await("Positions"); shot("solo-$id-positions")

        // A match: its box score with all ten; another player in it, and the way back.
        val with = games.indexOfFirst { g -> g.seats.count { it != null } > 1 }
        list.performScrollToIndex(1 + with); rule.waitForIdle()
        val key = games[with].key; val box = SoloMatches.play(w, games[with])
        rule.onAllNodes(hasTestTag("solo-match:$key"), useUnmergedTree = true)[0].performClick(); rule.waitForIdle()
        rule.waitUntil(10_000) { tagged("solo-box").fetchSemanticsNodes().isNotEmpty() }
        shot("solo-$id-box")
        for (l in box.lines.filter { it.team == (if (box.blue == 0) 0 else 1) || id == "cs2" }.take(4)) assertTrue(box.player(w, l.playerId).handle, shown(box.player(w, l.playerId).handle, part = true))
        val seat = games[with].seats.indexOfFirst { it != null && it.pid != best.id }; val mate = games[with].seats[seat]!!.pid
        val card = if (box.blue == 1 && id == "lol") 1 - seat / 5 else seat / 5
        rule.onNode(hasTestTag("solo-box"), useUnmergedTree = true).performScrollToIndex(1 + card); rule.waitForIdle()
        rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("their name") { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.any { it.text.removeSuffix(" ★") == w.players[mate].handle } == true } and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("solo-box")), useUnmergedTree = true)[0].performScrollTo().performClick(); rule.waitForIdle()
        await("Box score ›"); assertTrue("their games", shown(w.players[mate].handle))
        fun back() { rule.runOnUiThread { @Suppress("DEPRECATION") ShadowDialog.getShownDialogs().last { it.isShowing }.onBackPressed() }; rule.waitForIdle() }
        back(); assertTrue("back in the match", tagged("solo-box").fetchSemanticsNodes().isNotEmpty())
        back(); assertTrue("back in the list", tagged("solo-list").fetchSemanticsNodes().isNotEmpty())
        rule.onAllNodes(hasText("Player page ›"), useUnmergedTree = true)[0].performClick(); rule.waitForIdle()
        assertEquals("the page is one tap further", Screen.Player(best.id), vm.screen); assertTrue(!open())
    }
}
