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
import dev.uem.em.mgmt.AmateurBooks
import dev.uem.em.mgmt.BookKey
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.CupScout
import dev.uem.em.mgmt.OpenCups
import dev.uem.em.model.NewsArchive
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A cup upset opened: who made it, who they played against, what they would change in your squad, and one tap onto the shortlist. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class CupScoutPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String, part: Boolean = false) = rule.waitUntil(60_000) { shown(text, part) }
    private fun tap(text: String, i: Int = 0) { rule.onAllNodes(hasText(text, ignoreCase = true), useUnmergedTree = true)[i].performScrollTo().performClick(); rule.waitForIdle() }
    /** Which of the texts [what] stands in the line of [text] (an unfolded screen has a "Watch" of its own in the side bar). */
    private fun beside(text: String, what: String): Int {
        fun all(x: String) = rule.onAllNodes(hasText(x, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.center.y }
        val at = all(text)[0]
        return all(what).withIndex().minBy { kotlin.math.abs(it.value - at) }.index
    }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    @Test fun whoMadeTheUpset() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("cup-scout"), "C", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        Career.takeJob(w, w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId)
        while (w.day <= OpenCups.finalDay(2026) + 1) Advance.day(w)
        val t = Catalogue.get("lol")
        val (scene, e) = w.amScenes.flatMap { s -> s.cups.map { s to it } }.filter { it.second.comp < 0 }.maxByOrNull { (_, e) -> OpenCups.matches(e).count { it.upset } }!!
        val all = OpenCups.matches(e); val i = all.indexOfFirst { it.upset }; val m = all[i]

        // The match in the rebuilt cup: five amateurs beside their opponents, the two best first, all of them people of the career.
        val src = AmateurBooks.source(w, BookKey("lol", scene.country, e.season, BookKey.CUP))!!
        val book = AmateurBooks.play(src)
        val f = CupScout.fixture(book, m)!!
        assertEquals("the same result", setOf(m.wonA, m.wonB), setOf(f.scoreA, f.scoreB)); assertEquals(m.day, f.day)
        val side = if (book.sides[f.a]!!.scene >= 0) 0 else 1
        assertEquals("the amateurs won", side, if (f.scoreA > f.scoreB) 0 else 1)
        val rec = book.records[f.id]!!
        val r = CupScout.read(t, rec, side)
        assertEquals(rec.games.size, r.games); assertEquals(t.lineup, r.lines.map { it.role }); assertEquals(2, r.best.size)
        assertTrue(r.lines.all { x -> r.best.all { it.worth >= x.worth || x in r.best } })
        assertEquals("their kills are the box score's", rec.games.sumOf { g -> g.lines.filter { it.team == side }.sumOf { it.s[t.statIndex.getValue("k")].toInt() } }, r.lines.sumOf { it.k })
        for (x in r.lines) {
            assertTrue("a number of the book, not of the career", x.id >= AmateurBooks.PLAYERS && x.vs >= AmateurBooks.PLAYERS)
            CupScout.identity(w, book, x.id)?.let { p -> assertEquals("the same person", book.world.players[x.id].handle, p.handle); assertEquals(x.role, p.mainRole) }
            val pro = CupScout.identity(w, book, x.vs); assertNotNull("a professional is known", pro); assertEquals(book.world.players[x.vs].handle, pro!!.handle)
        }
        // The story in the news leads to the same match.
        val stories = (0 until NewsArchive.count(w)).filter { NewsArchive.at(w, it)!!.title.startsWith("Cup upset: ") }
        assertTrue("stories: ${stories.size}", stories.isNotEmpty())
        val n = NewsArchive.at(w, stories[0])!!; val (s2, y2, i2) = CupScout.story(w, n)!!
        val told = OpenCups.matches(CupScout.edition(w, "lol", s2.country, y2)!!.second)[i2]
        assertTrue(told.upset); assertEquals(n.teamIds[1], told.loser); assertEquals(n.day, told.day)
        // The cup of your own club is a real competition: its matches are found by their teams.
        val (own, cup) = w.amScenes.flatMap { s -> s.cups.map { s to it } }.first { it.second.comp >= 0 }
        val real = OpenCups.matches(cup).filter { it.played && !it.bye }
        assertTrue(real.isNotEmpty()); for (x in real) assertEquals(x.day, CupScout.fixture(w, own, cup, x)!!.day)

        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w)
        vm.go(Screen.CupScout("lol", scene.country, e.season, i))
        rule.setContent { AppRoot(vm) {} }
        await("Stood out most"); await("Position by position"); shot("cup-scout")
        assertTrue(shown(if (r.games == 1) "a hint, not proof" else "still one opponent", part = true)); assertTrue(shown("Team strength"))
        // One tap: the player gets a page of their own, and it is they who are on the shortlist and in the scouts' book.
        val shown = book.world.players[r.best[0].id]
        val before = w.shortlist.toSet()
        tap("☆ Shortlist")
        val new = w.shortlist.toSet() - before
        assertEquals(1, new.size); assertTrue(new.first() < AmateurBooks.PLAYERS)
        // The same person; the handle too, unless somebody of the career had it already ("ridge" then goes by "iRidge").
        val them = w.players[new.first()]
        assertEquals(them.id, CupScout.identity(w, book, shown.id)!!.id); assertEquals("${shown.first} ${shown.last}", "${them.first} ${them.last}"); assertEquals(shown.birth, them.birth)
        assertTrue("${shown.handle} is now ${them.handle}", them.handle == shown.handle || w.players.any { it.id != them.id && it.handle.equals(shown.handle, true) })
        await("★ Shortlisted"); tap("Watch", beside("★ Shortlisted", "Watch")); assertTrue(new.first() in w.scoutQueue)
        assertTrue(them.amSeed != 0L); assertEquals("no second copy of them", 1, w.players.count { it.amSeed == them.amSeed })
        shot("cup-scout-after")
        rule.runOnIdle { vm.go(Screen.OpenCups("lol", e.season)) }
        await("Cup upsets", part = true); shot("cup-upsets"); await("Who made it ›")
        rule.runOnIdle { vm.go(Screen.NewsArticle(stories[0])) }
        await("Who made the difference?", part = true)
        rule.onAllNodes(hasText("Who made the difference?", substring = true), useUnmergedTree = true)[0].performScrollTo().performClick()
        await("Stood out most")
        assertEquals(Screen.CupScout("lol", s2.country, y2, i2), vm.screen)
    }
}
