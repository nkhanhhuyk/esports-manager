package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurBooks
import dev.uem.em.mgmt.BookKey
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.HistoryBook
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
 * The national open cups on screen (24 Dec 2026): Events (Pro and Amateur) → National open cups → a country's cup by year, the page
 * of any other competition with its matches and box scores; past winners and their line-ups; the line on a club's page; a trophy opens
 * its cup. Every club and player is a link.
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
    /** (A club's name can stand behind its country's flag.) */
    private fun link(text: String) = assertTrue("$text is a link", nodes(text, true).any { tappable(it) })
    private fun tap(text: String) { rule.onAllNodes(hasText(text), useUnmergedTree = true)[0].performClick(); rule.waitForIdle() }
    private fun tab(name: String) { rule.onNodeWithTag("tab:$name").performScrollTo().performClick(); rule.waitForIdle() }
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
        until(OpenCups.drawDay(2026))
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }

        // On both levels of the events page: the career's first season also shows the cups it began with.
        rule.runOnIdle { vm.go(Screen.Comps) }
        wait("National open cups 2026")
        rule.onAllNodes(hasText("Pro"), useUnmergedTree = true)[0].performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("Amateur"), useUnmergedTree = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        wait("National amateur leagues", sub = true)
        assertTrue("amateur events too", shown("National open cups 2026"))
        tap("National open cups 2026")
        assertEquals(Screen.OpenCups("lol", 2026), vm.screen)

        // The next season's cups, not drawn yet: the page and its season menu say the same year.
        rule.runOnIdle { vm.go(Screen.OpenCups("lol", 2027)) }
        wait("The draw is on ", sub = true); assertTrue("the season chosen", shown("2027") && !shown("2026"))
        rule.runOnIdle { vm.back() }

        // The biggest cups first; Korea's is the KeSPA Cup.
        wait("KeSPA Cup")
        assertTrue("France", shown("France LoL Open Cup")); assertTrue("China", shown("Demacia Cup"))
        assertTrue("the next round", shown("Round of 16 on", sub = true))
        tap("KeSPA Cup")
        assertEquals(Screen.OpenCup("lol", "KR", 2026), vm.screen)
        // The page of any other competition: the draw as a bracket, its days, the clubs and what the cup is.
        wait("National open cup · South Korea", sub = true)
        val s = w.amScenes[Amateur.scene(w, "lol", "KR")]
        val e = s.cups.single()
        fun short(x: Int) = if (x >= 0) w.teams[x].short else s.clubs[-1 - x].short
        wait(short(e.seeds[0]))
        for (x in e.seeds) link(short(x))
        assertTrue("until the final's day", shown(Dates.format(OpenCups.finalDay(2026)), sub = true))
        tab("Matches")
        val first = OpenCups.matches(e).first { !it.bye }
        wait(OpenCups.name(w, s, first.a!!)); assertTrue("the first round", shown("Round of 16"))
        tab("About")
        wait("Nobody has won the cup in this save yet."); link(Amateur.name(w, s)); link("LoL open cups")
        // The real cups before the save, each under the year it was played in (the records count a December's for the next season).
        wait("Before the save (real history)".uppercase()); wait("KeSPA Cup 2025"); link("T1"); link("Faker")
        val real = HistoryBook.forCup("lol", "KeSPA Cup")
        assertEquals(listOf(2025, 2024), real.filter { it.name == "KeSPA Cup 2025" || it.name == "KeSPA Cup 2024" }.map { HistoryBook.playedIn(it) })
        assertTrue("the year of its card", shown("2025")); assertTrue(HistoryBook.forCup("lol", "Demacia Cup").size > 10)

        // Days before the calendar has the match, the schedule knows it from the draw; the cup only starts then.
        val t1Match = OpenCups.matches(e).first { it.a == t1.id || it.b == t1.id }
        assertTrue("the calendar does not have it yet", w.fixtures.none { it.compId == e.comp })
        rule.runOnIdle { vm.go(Screen.Schedule) }
        wait("Round of 16"); link("T1"); link(OpenCups.name(w, s, (if (t1Match.a == t1.id) t1Match.b else t1Match.a)!!))
        assertTrue("a match is scheduled", !shown("Nothing scheduled yet", sub = true) && shown("1 upcoming", sub = true) && shown(Dates.short(t1Match.day)))
        rule.runOnIdle { vm.go(Screen.OpenCup("lol", "KR", 2026)) }
        wait("starts ${Dates.short(t1Match.day)}", sub = true)
        assertTrue("not in progress before its first day", !shown("in progress", sub = true))

        // The line on a club's page.
        rule.runOnIdle { vm.go(Screen.Team(t1.id)) }
        wait("KeSPA Cup 2026: "); link("KeSPA Cup 2026: ")

        // A cup's end: the winners, their line-up and the trophy.
        rule.runOnIdle { until(OpenCups.finalDay(2026)); vm.touch(); vm.go(Screen.OpenCup("lol", "KR")) }
        wait("Championship memories")
        assertTrue("your cup is a real competition", w.comps[e.comp].done)
        tab("Awards"); wait("Play of the event"); assertTrue("an All-Pro team", shown("All-Pro teams"))
        tab("About"); wait("Winner")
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
        assertEquals(Screen.OpenCup("lol", "FR", 2026), trophyScreen(w, trophy))
        // It opens like any competition: every match has a box score, there are statistics, places and awards.
        rule.runOnIdle { vm.go(Screen.OpenCup("lol", "FR", 2026)) }
        wait("National open cup · France", sub = true); wait("Championship memories"); link(OpenCups.name(w, fr, won))
        tab("Player stats"); wait("Player stats"); wait("RATING", sub = true)
        tab("Placements & prizes"); wait("Final placements"); link(OpenCups.name(w, fr, won))
        tab("Awards"); wait("All-Pro teams")
        val book = AmateurBooks.kept(w, BookKey("lol", "FR", 2026, BookKey.CUP))!!
        assertTrue("played through", book.played)
        val final = book.world.fixtures.first { it.done && it.bestOf == 5 }
        rule.runOnIdle { vm.go(Screen.Match(final.id)) }
        rule.waitForIdle()
        assertEquals("a match of the cup", Screen.AmateurMatch("lol", "FR", 2026, BookKey.CUP, final.id), vm.screen)
        wait("Box score", sub = true); wait("Series MVP", sub = true)
        rule.runOnIdle { vm.go(Screen.OpenCups("lol")) }
        wait("Cup upsets", sub = true)
        for (x in cupUpsets(w).take(3)) link(x)
    }

    /** The amateur clubs that beat a professional one this season. */
    private fun cupUpsets(w: World): List<String> = w.amScenes.flatMap { s -> s.cups.flatMap { e -> OpenCups.matches(e).filter { it.upset }.map { OpenCups.name(w, s, it.winner!!) } } }
}
