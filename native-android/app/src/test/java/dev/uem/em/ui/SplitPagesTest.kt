package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.FinalDay
import dev.uem.em.mgmt.Headlines
import dev.uem.em.mgmt.Social
import dev.uem.em.mgmt.Spoilers
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A League of Legends club through its first split: results of a followed rival stay covered until they are looked at
 * (mgmt.Spoilers), the last matches before the table is final (mgmt.FinalDay), and the squad on 1 January (mgmt.NewYear).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class SplitPagesTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String) = rule.onAllNodes(hasText(text, substring = true, ignoreCase = true), useUnmergedTree = true)
    private fun shown(text: String) = nodes(text).fetchSemanticsNodes().isNotEmpty()
    /** The label of a series that is over (a cup's "Quarterfinals" is none). */
    private fun over() = rule.onAllNodes(hasText(if (dev.uem.em.BuildConfig.ARENA) "FINAL" else "final"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun texts() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.map { it.text }
    private fun until(what: String, ready: () -> Boolean) = try { rule.waitUntil(60_000) { rule.waitForIdle(); ready() } } catch (e: Throwable) { println("NOT SHOWN $what; the page says: ${texts().joinToString(" | ").take(1500)}"); throw e }
    private fun await(text: String) = until(text) { shown(text) }
    /** A part further down a long page: it is only built when the page gets there. */
    private fun reach(text: String) = until(text) { shown(text) || runCatching { rule.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText(text, substring = true, ignoreCase = true)) }.isSuccess && shown(text) }
    private fun tap(text: String) { nodes(text)[0].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    @Test fun throughTheSplit() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("split"), "W", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        val league = w.leagues.first { it.titleId == "lol" && it.short == "LCK" }
        val clubs = league.teamIds.map { w.teams[it] }.filter { it.active && it.lineup.all { id -> id >= 0 } }.sortedByDescending { it.elo }
        val team = clubs[4]; val rival = clubs[0]
        Career.takeJob(w, team.orgId); w.followed.add(rival.id)
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        vm.setWorldForTest(w); vm.go(Screen.Settings); rule.setContent { AppRoot(vm) {} }

        // ---------------------------------------------------------------- covered results
        reach("Cover them until I have seen them"); tap("Cover them until I have seen them"); rule.runOnIdle { assertEquals(1, w.spoilers) }
        page(Screen.Market); PageShots.quiet(rule)
        while (w.day < Dates.day(2027, 4, 1) && Spoilers.series(w).size < 3) Advance.day(w)
        val covered = Spoilers.series(w)
        println("COVERED " + covered.joinToString { "${Dates.short(it.day)} ${w.teams[it.a].short} ${it.scoreA}-${it.scoreB} ${w.teams[it.b].short} (${w.comps[it.compId].short})" })
        assertTrue(covered.size >= 3 && covered.all { (it.a == rival.id || it.b == rival.id) && it.a != team.id && it.b != team.id })
        // (Nothing stays covered over New Year: what the rival played at a cup in December is open by then.)
        val since = Dates.day(Dates.year(w.day), 1, 1)
        assertEquals("every one of them, but for those against your club", w.fixtures.filter { it.done && it.day >= since && (it.a == rival.id || it.b == rival.id) && it.a != team.id && it.b != team.id }.map { it.id }.toSet(), covered.map { it.id }.toSet())
        // (A round only a win leads to is not even listed before the one before it is seen.)
        val now = Spoilers.open(w, covered); println("COVERED of these can be looked at now: ${now.map { Dates.short(it.day) }}"); assertTrue(now.isNotEmpty() && covered.first() in now)
        val f = now.last(); val other = w.teams[if (f.a == rival.id) f.b else f.a]
        /** Nothing on the page tells how a covered series ended. */
        fun silent(where: String, list: List<Fixture> = Spoilers.series(w)) { val page = texts(); for (x in list) { val a = w.teams[x.a]; val b = w.teams[x.b]
            for (s in page) { val pair = (a.short in s || a.name in s) && (b.short in s || b.name in s)
                assertFalse("$where: \"$s\"", pair && Regex("\\b(${x.scoreA}|${x.scoreB}) ?[-–] ?(${x.scoreA}|${x.scoreB})\\b").containsMatchIn(s)) } } }

        page(Screen.Home); await("Results you have not seen"); shot("covered-home"); silent("home")
        val label = if (now.size == 1) "Show the result" else "Show all ${now.size} results"; assertTrue(shown(label))
        page(Screen.Schedule); await("Schedule"); shot("covered-schedule"); silent("schedule")
        page(Screen.Team(rival.id, 1)); await("covered"); shot("covered-team"); silent("club")
        page(Screen.Comp(f.compId)); await("covered"); await("This part waits"); assertFalse(shown("Game diff")); shot("covered-event"); silent("event")
        tap("Open this page anyway"); until("the table") { !shown("This part waits") }
        // The news and the posts that would tell it wait too.
        val stories = Headlines.latest(w, 40).map { it.news }; assertTrue(stories.none { Spoilers.held(w, it) })
        val waiting = w.news.filter { it.day >= covered[0].day && Spoilers.held(w, it) }; println("COVERED news held ${waiting.size}: ${waiting.take(6).map { it.title }}")
        println("COVERED news shown about them: " + w.news.filter { it.day >= covered[0].day && !Spoilers.held(w, it) && (rival.id in it.teamIds || rival.name in it.title + it.body) }.take(8).map { it.title })
        val feed = Social.feed(w, "lol"); val (held, free) = feed.partition { Spoilers.held(w, it) }
        println("COVERED posts held ${held.size} of ${feed.size}; free ones that name the club: ${free.filter { rival.short in it.text || rival.name in it.text }.take(6).map { "${it.key}: ${it.text}" }}")
        page(Screen.Social); if (held.isNotEmpty()) await("until you have seen them"); shot("covered-social")

        page(Screen.Match(f.id)); await("The result is covered"); silent("match"); assertFalse(over()); assertFalse(shown("Series MVP")); shot("covered-match")
        val games = BoxStore.get(w, f.id)!!.games
        for (i in games.indices) { tap("Show game ${i + 1}"); await(if (i + 1 < games.size) "Show game ${i + 2}" else "It is over") }
        shot("covered-match-games"); rule.runOnIdle { assertTrue(Spoilers.hidden(w, f.id)) }
        tap("It is over"); until("the whole match") { !shown("The result is covered") && over() }; rule.runOnIdle { assertFalse(Spoilers.hidden(w, f.id)); assertEquals(covered.size - 1, Spoilers.series(w).size) }
        // The rest one after another: each result seen brings the round it led to.
        val next = Spoilers.open(w, Spoilers.series(w)).first(); page(Screen.Match(next.id)); await("Straight to the result"); tap("Straight to the result"); rule.runOnIdle { assertFalse(Spoilers.hidden(w, next.id)) }
        var turns = 0
        while (w.covered.isNotEmpty() && turns++ < 9) { val n = Spoilers.open(w, Spoilers.series(w)).size; assertTrue(n > 0)
            page(Screen.Home); await("Results you have not seen"); tap(if (n == 1) "Show the result" else "Show all $n results") }
        rule.runOnIdle { assertTrue(w.covered.isEmpty()) }
        rule.runOnIdle { w.spoilers = 0; vm.edit() }

        // ---------------------------------------------------------------- the last matches before the table is final
        val split = w.comps.last { it.leagueId == league.id && it.season == 2027 && it.split == 1 }
        page(Screen.Market); PageShots.quiet(rule)
        while (w.day < Dates.day(2027, 5, 1) && FinalDay.read(w, split) == null) Advance.day(w)
        val d = FinalDay.read(w, split)!!; println("FINALDAY ${split.name} ${Dates.format(w.day)}: ${d.groups.map { it.left.size }} left")
        page(Screen.Comp(split.id)); reach("Final-day scenarios"); tap("Try the scores"); await("Try"); rule.waitForIdle(); until("numbers") { texts().any { "%" in it } }; shot("final-day")
        assertTrue(w.comps[split.id].stages[d.stage].fixtureIds.any { !w.fixtures[it].done })

        // ---------------------------------------------------------------- the squad on 1 January
        page(Screen.Squad); await("Contracts"); tap("Contracts"); reach("Your lineup on 1 January"); tap("Your lineup on 1 January"); await("Certain today"); shot("january-plan")
        tap("What if we renew"); await("Your guesses are in these numbers"); shot("january-guess")
        assertTrue(other.id != team.id)
    }
}
