package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MatchStory
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The owner, 30 Dec 2026: "add the play by play commentary in the match result page in a new tab". Every game of a series has it, told from the
 * recording of a match that was watched and from the box score of every other one; the series tells its big moments.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class CommentaryPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @After fun clean() { BoxStore.clear() }

    private fun shown(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tab(name: String) {
        val it = SemanticsMatcher("the tab $name") { it.config.getOrNull(SemanticsProperties.TestTag) == "tab:$name" }
        // (The rows of tabs stand at the top of the page's list.)
        if (rule.onAllNodes(it, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) rule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(it)
        rule.onAllNodes(it, useUnmergedTree = true)[0].performScrollTo().performClick()
        rule.waitForIdle()
    }
    /** The page's own list (the tabs are rows that scroll sideways). */
    private fun find(text: String) { rule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(text, substring = true)); rule.waitForIdle() }
    private fun texts() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    /** With UEM_SHOTS=1: a picture of the page as it is (build/owner-shots/commentary-NAME.png). */
    private fun shot(name: String) {
        if (System.getenv("UEM_SHOTS") != "1") return
        repeat(4) { rule.waitForIdle(); Thread.sleep(100) }
        val v = rule.activity.window.decorView
        val bmp = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("commentary-$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A league match of the game, played now; [record] keeps the recording, as after a match you watched. */
    private fun played(w: World, title: String, record: Boolean): Pair<Fixture, List<GameRecord>> {
        val f = w.fixtures.first { !it.done && it.titleId == title && it.a >= 0 && it.b >= 0 && it.bestOf >= 3 && listOf(it.a, it.b).all { x -> w.teams[x].leagueId >= 0 && w.leagues[w.teams[x].leagueId].tier == 1 } }
        val o = SeriesSim.run(w, f, arrayOf(Lineups.auto(w, w.teams[f.a]), Lineups.auto(w, w.teams[f.b])), record = record, quick = !record)
        f.done = true; f.scoreA = o.wins[0]; f.scoreB = o.wins[1]; f.mvp = o.mvp
        BoxStore.put(w, o.record)
        return f to o.record.games
    }

    @Test
    fun everyGameOfASeriesIsTold() {
        TestData.init(); BoxStore.clear(); UiDefaults.tab = 0
        val w = WorldGen.create(TestData.source, "told", "Told", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant"))
        w.spectator = true
        // The calendar has no match days for the first weeks: the season's first matches are far enough.
        fun next(title: String) = w.fixtures.count { !it.done && it.titleId == title && it.bestOf >= 3 && it.a >= 0 && it.b >= 0 && w.teams[it.a].leagueId.let { l -> l >= 0 && w.leagues[l].tier == 1 } }
        while (next("lol") < 2 || next("valorant") < 2) dev.uem.em.game.Advance.run(w, 7)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        for (title in listOf("lol", "valorant")) for (record in listOf(false, true)) {
            val t = Catalogue.get(title); val (f, games) = played(w, title, record)
            val at = "$title ${if (record) "watched" else "simulated"}"
            assertEquals("$at: the recording", record, games.all { it.replay != null })
            rule.runOnIdle { vm.go(Screen.Match(f.id)) }
            rule.waitUntil(60_000) { shown("Commentary") }
            tab("Commentary")
            val before = "Before the ${if (t.isMoba) "game" else "map"}"
            rule.waitUntil(60_000) { shown(before) }
            shot("$title-${if (record) "watched" else "simulated"}")
            // The page says what the story says: its first line, one from the middle, and the end.
            val story = CommentaryPage.game(w, t, f, 0, games)
            assertTrue("$at: ${story.size} chapters", story.size >= 4)
            val all = story.flatMap { it.lines }
            for (l in listOf(all.first(), all[all.size / 2], all.last())) { find(l.text.take(60)); assertTrue("$at: ${l.text}", shown(l.text.take(60), sub = true)) }
            if (!record) { find("Written from the box score"); assertTrue(shown("Written from the box score", sub = true)) }
            // The big moments of the whole series.
            tab("Series"); tab("Commentary")
            find("The big moments of every game")
            val series = CommentaryPage.series(w, t, f, games)
            assertEquals("$at: a chapter for every game", games.size, series.size)
            assertTrue("$at: shorter than the games told whole", series.sumOf { it.lines.size } < games.indices.sumOf { g -> CommentaryPage.game(w, t, f, g, games).sumOf { it.lines.size } })
            assertFalse("$at: no empty words", texts().any { it.contains("null") || it == "?" })
        }
        assertEquals("12:41", MatchStory.clock(761))
    }
}
