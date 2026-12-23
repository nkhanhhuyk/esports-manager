package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The owner's request of 22 Dec 2026: Events → a game → Pro / Amateur. Amateur lists every nation's amateur league,
 * the season's Continental Amateur Finals and the World Amateur Finals; a league's page has its divisions and its champions
 * with the line-ups that won, a club's page its prospects and coach, and tapping a prospect scouts them (a full player with
 * a page). Teams and competitions are links. Since 23 Dec 2026 the real teams of the past play here, with their real titles.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class AmateurPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()

    /** The page's list (its rows come and go while it scrolls). */
    private val list get() = rule.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

    /** The node or a parent takes a tap, or the text carries a link. */
    private fun tappable(n: SemanticsNode): Boolean {
        if (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.getLinkAnnotations(0, it.length).isNotEmpty() }) return true
        var x: SemanticsNode? = n
        while (x != null) { if (x.config.contains(SemanticsActions.OnClick)) return true; x = x.parent }
        return false
    }

    @Test fun eventsAmateurBoardLeaguePageAndScouting() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear()
        val w = WorldGen.create(TestData.source, "ampages", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        Circuits.ensure(w); Circuits.ensureCountries(w)
        Amateur.ensure(w)
        val season = w.season
        // The league season and the continental finals: the World Amateur Finals entrants become full teams.
        var d = Dates.day(season, 2, 1)
        while (d <= Amateur.finalsDay(season)) { w.day = d; Amateur.daily(w); d++ }
        val entrants = Amateur.worldEntrants(w, "lol", season)
        assertNotNull("World Amateur Finals entrants", entrants)
        val waf = w.comps.first { it.season == season && it.defKey == "lol:amworld" }
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)

        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Comps) }
        rule.waitForIdle()
        // Level: Pro → Amateur.
        rule.onAllNodes(hasText("Pro"), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        rule.onAllNodes(hasText("Amateur"), useUnmergedTree = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        rule.waitUntil(30_000) { shown("Continental Amateur Finals $season") }
        rule.waitForIdle()
        assertTrue("the national amateur leagues", shown("National amateur leagues", sub = true))
        // The World Amateur Finals (an amateur event) is listed under Amateur, and its name is a link.
        assertTrue("the world final is a link", nodes(waf.name).any { tappable(it) })
        // Every continental winner and runner-up (the world final's entrants) is a link to its team.
        for (tid in entrants!!) {
            val team = w.teams[tid]
            val found = nodes(team.name) + nodes(team.short)
            assertTrue("${team.name} shown on the board", found.isNotEmpty())
            assertTrue("${team.name} is a link", found.any { tappable(it) })
        }

        // A league's page: the country of the first entrant (its champion played the world final).
        val country = dev.uem.em.mgmt.Amateur.home(w, w.teams[entrants[0]])
        val si = Amateur.scene(w, "lol", country)
        val s = w.amScenes[si]
        val league = Amateur.name(w, s)
        // (Only the rows on screen exist: scroll to it.)
        list.performScrollToNode(hasText(league))
        assertTrue("$league listed on the board", shown(league))
        rule.runOnIdle { vm.go(Screen.Amateur("lol", country)) }
        rule.waitUntil(30_000) { shown("Table $season", sub = true) }
        rule.waitForIdle()
        assertTrue("$league: the page's title", shown(league))
        assertTrue("$league: champions", shown("CHAMPIONS"))
        // The champion with the line-up that won, every name a link.
        val champ = s.clubs[Amateur.champion(w, s, season)]
        assertTrue("champion ${champ.name} is a link", nodes(champ.name).any { tappable(it) })
        val five = Amateur.winners(w, s, 0)
        assertEquals("the winning line-up", 5, five.size)
        for (x in five) assertTrue("${x.handle} of the champions is a link", nodes(x.handle).any { tappable(it) })

        // The biggest scene of the past plays in divisions; a club's name opens its page.
        val kr = w.amScenes[Amateur.scene(w, "lol", "KR")]
        assertTrue("Korea plays in divisions", Amateur.divisions(kr) > 1)
        rule.runOnIdle { vm.go(Screen.Amateur("lol", "KR")) }
        rule.waitUntil(30_000) { shown(Amateur.name(w, kr)) && shown("Division 1") }
        rule.waitForIdle()
        val order = Amateur.standings(w, kr)
        val first = order.filter { kr.clubs[it].div == 0 }
        for (ci in first) assertTrue("${kr.clubs[ci].name} is in the first division's table and a link", nodes(kr.clubs[ci].name).any { tappable(it) })
        val second = order.first { kr.clubs[it].div == 1 && kr.clubs[it].name !in five.map { x -> x.handle } }
        assertTrue("the second division is one choice away", !shown(kr.clubs[second].name))

        // A club without a full team has a page of its own: its players, its coach, its division.
        val ci = first.first { kr.clubs[it].teamId < 0 && kr.clubs[it].past >= 0 }
        val club = kr.clubs[ci]
        rule.onAllNodes(hasText(club.name), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertTrue("${club.name}: the page is open", vm.screen.let { it is Screen.Team && it.id == club.past })
        rule.waitUntil(30_000) { shown("Roster (${club.roster.size})") }
        assertTrue("its league is a link", nodes(Amateur.name(w, kr), sub = true).any { tappable(it) })
        assertTrue("no professional tabs", !shown("Training & scrims"))
        val coach = Amateur.coach(w, si = Amateur.scene(w, "lol", "KR"), ci = ci)
        assertTrue("its head coach $coach is a link", nodes(coach).any { tappable(it) })
        // Its players are prospects: tap one to scout them.
        val pool = Amateur.pool(w, "lol")
        val i = club.roster.first { pool.pid[it] < 0 }
        val handle = Amateur.person(w, pool, i).third
        assertTrue("prospect $handle listed", shown(handle))
        assertTrue("prospect $handle can be tapped", nodes(handle).any { tappable(it) })
        val players = w.players.size
        rule.onAllNodes(hasText(handle), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertEquals("scouting made one full player", players + 1, w.players.size)
        val p = w.players.last()
        assertEquals("the prospect's handle kept", handle, p.handle)
        assertEquals("the pool points at the player", p.id, pool.pid[i])
        assertTrue("the player's page is open", vm.screen.let { it is Screen.Player && it.id == p.id })

        // The coach's page.
        rule.runOnIdle { vm.back() }
        rule.waitUntil(30_000) { shown(coach) }
        val staff = w.staff.size
        rule.onAllNodes(hasText(coach), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertTrue("one coach more", w.staff.size <= staff + 1)
        assertTrue("the coach's page is open", vm.screen.let { it is Screen.Staff && w.staff[it.id].name() == coach && w.staff[it.id].teamId == club.past })

        // A team of the past: what it won is on its page, and what it became.
        val skt = w.teams.single { it.titleId == "lol" && it.name == "SK Telecom T1" }
        UiDefaults.tab = 5
        rule.runOnIdle { vm.go(Screen.Team(skt.id)) }
        rule.waitUntil(30_000) { shown("Titles and finals before the save") }
        rule.waitForIdle()
        for (year in listOf("2013", "2015", "2016")) assertTrue("the title of $year", shown(year))
        assertTrue("three world titles", nodes("Worlds", sub = true).size >= 3)
        assertTrue("it became T1", shown("Earlier and later names") && nodes("T1").any { tappable(it) })
        UiDefaults.tab = 0
    }

    /**
     * The owner, 23 Dec 2026: "the amateur leagues take a while to show up and when i scroll it lags sometimes and goes
     * straight to the bottom or the top of the page". The 243 leagues were one item of the page's list, built in full before
     * anything showed, and read again (empty meanwhile) each time it came back into view.
     */
    @Test fun theBoardOpensAtOnceAndScrollsEvenly() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; BoxStore.clear()
        val w = WorldGen.create(TestData.source, "amscroll", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w)
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)

        // A page reads its report while the career is being saved.
        val lock = GameVm::class.java.getDeclaredField("saveLock").apply { isAccessible = true }.get(vm) as kotlinx.coroutines.sync.Mutex
        kotlinx.coroutines.runBlocking {
            lock.lock()
            try { assertEquals("read during a save", 5, kotlinx.coroutines.withTimeout(10_000) { vm.readReport(w) { 5 } }) } finally { lock.unlock() }
        }

        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Comps) }
        rule.waitForIdle()
        rule.onAllNodes(hasText("Pro"), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        rule.onAllNodes(hasText("Amateur"), useUnmergedTree = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        rule.waitUntil(30_000) { shown("National amateur leagues", sub = true) }
        rule.waitForIdle()
        val leagues = AmateurView.board(w, "lol", w.season).scenes.map { it.name }
        assertTrue("every nation has a league: ${leagues.size}", leagues.size > 200)
        fun rows() = nodes("LoL Amateur League", sub = true).size
        assertTrue("only the rows on screen exist: ${rows()} of ${leagues.size}", rows() in 5..70)

        fun at() = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        val far = leagues[150]
        list.performScrollToNode(hasText(far))
        assertTrue("the 151st league", shown(far))
        // Up again a little at a time: never further than the step (the scale counts 500 for each row).
        var before = at()
        repeat(30) {
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -300f) }
            rule.waitForIdle()
            val now = at()
            assertTrue("step $it went from $before to $now", now <= before && before - now <= 5 * 500)
            before = now
        }
        // To another page and back, the world changed meanwhile: the list is where it was.
        val here = leagues.first { shown(it) }
        val place = at()
        rule.runOnIdle { vm.go(Screen.Amateur("lol", "FR")) }
        rule.waitUntil(30_000) { shown("CHAMPIONS") }
        rule.runOnIdle { vm.touch(); vm.back() }
        rule.waitForIdle()
        assertTrue("$here is still on screen", shown(here))
        assertTrue("the place in the list: $place, then ${at()}", kotlin.math.abs(at() - place) <= 500)
    }
}
