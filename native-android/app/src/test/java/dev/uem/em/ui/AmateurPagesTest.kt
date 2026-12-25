package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurBooks
import dev.uem.em.mgmt.Book
import dev.uem.em.mgmt.BookKey
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.World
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
 *
 * 24 Dec 2026: "do like the other leagues and competitions with a proper competition page and i can look through each year and see
 * the results and what happened and all that. and also the box scores of matches also. also all the awards."
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class AmateurPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()

    private fun tap(text: String) { rule.onAllNodes(hasText(text), useUnmergedTree = true)[0].performClick(); rule.waitForIdle() }
    /** A tab of the competition's page: the row scrolls sideways, the last ones are out of sight at first. */
    private fun tab(name: String) {
        rule.onAllNodes(SemanticsMatcher("the tab $name") { it.config.getOrNull(SemanticsProperties.TestTag) == "tab:$name" }, useUnmergedTree = true)[0].performScrollTo().performClick()
        rule.waitForIdle()
    }
    /** The season's box scores are worked out: the page has everything. */
    private fun opened(w: dev.uem.em.model.World, key: BookKey) {
        // (The page is looked at first each time: that is what lets its own work go on in a test.)
        try { rule.waitUntil(60_000) { !shown("being worked out", sub = true) && AmateurBooks.kept(w, key)?.played == true } } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            // (What the page says instead.)
            throw AssertionError("$key did not open: kept ${AmateurBooks.kept(w, key)?.played}, the page: ${texts().take(60)}", e)
        }
        rule.waitForIdle()
    }
    private fun texts() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { t -> t.text } }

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
        opened(w, BookKey("lol", country, season))
        assertTrue("$league: the page's title", shown("$league $season"))
        // The champion, and the table with every club's results.
        val champ = s.clubs[Amateur.champion(w, s, season)]
        assertTrue("champion ${champ.name} is a link", nodes(champ.name).any { tappable(it) })
        for (ci in Amateur.active(s)) assertTrue("${s.clubs[ci].name} is in the table", nodes(s.clubs[ci].name).any { tappable(it) })
        // The champion's line-up, every name a link: on the History tab, and the awards the season gave.
        val five = Amateur.winners(w, s, 0)
        assertEquals("the winning line-up", 5, five.size)
        tab("History")
        for (x in five) assertTrue("${x.handle} of the champions is a link; the page: ${texts().take(60)}", nodes(x.handle).any { tappable(it) })
        tab("Awards")
        assertTrue("the MVP; the page: ${texts().take(80)}", shown("MVP"))
        assertTrue("three All-Pro teams; the page: ${texts().take(120)}", shown("All-Pro teams") && shown("3RD TEAM"))
        assertTrue("the play of the event", shown("Play of the event"))
        // What the season says of the country's scene: its score, how it turns professional.
        tab("Scene")
        assertTrue("the scene score", shown("Scene score"))
        // A match with its box score; its players lead to the career's.
        tab("Matches")
        val book = AmateurBooks.kept(w, BookKey("lol", country, season))!!.world
        val f = book.fixtures.first { it.done }
        rule.runOnIdle { vm.go(Screen.Match(f.id)) }
        assertEquals("the match's page", Screen.AmateurMatch("lol", country, season, 0, f.id), vm.screen)
        rule.waitUntil(60_000) { shown("Box score") }
        rule.waitForIdle()
        assertTrue("the draft", shown("Draft"))
        val star = book.players[f.mvp]
        assertTrue("the series MVP ${star.handle} is a link", nodes(star.handle).any { tappable(it) })
        rule.runOnIdle { vm.go(Screen.Player(star.id)) }
        rule.waitForIdle()
        assertTrue("their page in the career", vm.screen.let { it is Screen.Player && w.players[it.id].handle == star.handle })
        rule.runOnIdle { vm.back(); vm.go(Screen.Team(f.a)) }
        rule.waitForIdle()
        assertTrue("the club's page in the career", vm.screen.let { it is Screen.Team && w.teams[it.id].name == book.teams[f.a].name })
        rule.runOnIdle { vm.back(); vm.back() }
        rule.waitForIdle()

        // The continental finals: groups and bracket.
        val cont = dev.uem.em.data.GameData.continentOf(country)
        rule.runOnIdle { UiDefaults.keepTab = 0; vm.go(Screen.AmateurFinals("lol", cont, season)) }
        opened(w, BookKey("lol", cont, season, -1))
        assertTrue("the finals' title", shown("LoL $cont Amateur Finals $season"))
        assertTrue("the champions of the continent", nodes(champ.name).any { tappable(it) } || nodes(champ.short).any { tappable(it) })
        // (The champions' card, with who played the deciding game: it is read once before the box scores are worked out.)
        rule.waitUntil(30_000) { shown("Deciding game", sub = true) && shown("Finals MVP", sub = true) }

        // The biggest scene of the past plays in divisions; a club's name opens its page.
        val kr = w.amScenes[Amateur.scene(w, "lol", "KR")]
        assertTrue("Korea plays in divisions", Amateur.divisions(kr) > 1)
        rule.runOnIdle { UiDefaults.keepTab = 0; vm.go(Screen.Amateur("lol", "KR")) }
        opened(w, BookKey("lol", "KR", season))
        assertTrue("its divisions", shown("Division 1"))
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
        // No contract, but no free agent without a club either: their page names the club, as a link.
        assertEquals("the club they play for", club.name, Amateur.homes(w, "lol")[p.id]?.name)
        rule.waitUntil(30_000) { shown("amateur, no contract", sub = true) }
        assertTrue("${club.name} is a link", nodes(club.name).any { tappable(it) })

        // The coach's page.
        rule.runOnIdle { vm.back() }
        rule.waitUntil(30_000) { shown(coach) }
        val staff = w.staff.size
        rule.onAllNodes(hasText(coach), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertTrue("one coach more", w.staff.size <= staff + 1)
        assertTrue("the coach's page is open", vm.screen.let { it is Screen.Staff && w.staff[it.id].name() == coach && w.staff[it.id].teamId == club.past })

        // The club's own matches of the season, each with its box score.
        rule.runOnIdle { vm.back() }
        rule.waitUntil(30_000) { shown(coach) }
        tab("Schedule & Results")
        rule.waitUntil(30_000) { shown("Amateur league matches") && !shown("Opening the season…") }
        val own = AmateurBooks.kept(w, BookKey("lol", "KR", season))!!.world
        val me = own.teams.single { it.name == club.name }.id
        val mine = own.fixtures.filter { it.a == me || it.b == me }
        assertEquals("everybody twice", (first.size - 1) * 2, mine.size)
        assertTrue("won and lost", shown("Series ${mine.count { it.winner == me }}-${mine.count { it.winner != me }} · ", sub = true))
        for (x in mine.take(3)) { val opponent = own.teams[if (x.a == me) x.b else x.a]; assertTrue("${opponent.name} is a link", (nodes(opponent.name) + nodes(opponent.short)).any { tappable(it) }) }
        assertTrue("no empty list of other matches", !shown("No fixtures this season."))
        rule.onAllNodes(hasText(Dates.short(mine.minOf { it.day })), useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        assertTrue("the match's page", vm.screen.let { it is Screen.AmateurMatch && it.id in mine.map { x -> x.id } })
        rule.waitUntil(60_000) { shown("Box score") }

        // A team of the past: what it won is on its page, and what it became.
        val skt = w.teams.single { it.titleId == "lol" && it.name == "SK Telecom T1" }
        UiDefaults.tab = 5
        rule.runOnIdle { vm.go(Screen.Team(skt.id)) }
        rule.waitUntil(30_000) { shown("Titles and finals before the save") }
        rule.waitForIdle()
        // (The oldest is the last of the card: below the screen's edge in the Arena layout.)
        for (year in listOf("2016", "2015", "2013")) { if (!shown(year)) list.performScrollToNode(hasText(year)); assertTrue("the title of $year", shown(year)) }
        assertTrue("three world titles", nodes("Worlds", sub = true).size >= 3)
        assertTrue("it became T1", shown("Earlier and later names") && nodes("T1").any { tappable(it) })
        // Who plays for an amateur club now is none of its former players (they are on its roster without a contract).
        val am = w.teams[entrants[0]]
        val stays = am.roster.map { w.players[it] }
        val left = w.players.first { it.titleId == "lol" && it.teamId >= 0 && stays.none { s -> s.handle == it.handle } }
        rule.runOnIdle {
            for (x in stays + left) x.stats.add(dev.uem.em.model.SeasonLine(season, "lol", am.id, gp = 3))
            vm.touch(); vm.go(Screen.Team(am.id))
        }
        rule.waitUntil(30_000) { shown("Former players (in the save)") }
        rule.waitForIdle()
        assertTrue("${left.handle} left", shown(left.handle))
        // (In the Arena layout the five starters stand above every tab, so their names are on the page: the list's own lines are counted.)
        assertEquals("former players of ${am.name}, with ${stays.size} on its roster", 1, nodes("games · now ", sub = true).size)

        // A scene that turns professional: the History tab of its new league leads to the amateur seasons before it, under their own name.
        val sg = w.amScenes[Amateur.scene(w, "lol", "SG")]
        val pro = dev.uem.em.model.League(w.leagues.size, "lol", dev.uem.em.data.GameData.regionOf("SG"), 2, "Singapore LoL League", "SG LoL", since = season + 1, country = "SG")
        val split = dev.uem.em.model.Competition(w.comps.size, "Singapore LoL League ${season + 1} Split 1", "SG LoL S1", "lol", season + 1, dev.uem.em.model.CompTier.CHALLENGER, pro.id, 1,
            entrants = listOf("league:${pro.id}"), stages = ArrayList(), startDay = Dates.day(season + 1, 1, 20))
        UiDefaults.tab = 0
        rule.runOnIdle {
            w.leagues.add(pro); w.comps.add(split)
            sg.status = dev.uem.em.model.AmScene.PRO; sg.leagueId = pro.id; sg.since = season + 1
            vm.touch(); vm.go(Screen.Comp(split.id))
        }
        tab("History")
        rule.waitUntil(30_000) { shown("Before it turned professional") }
        tap("Singapore LoL Amateur League")
        assertEquals("the seasons before it", Screen.Amateur("lol", "SG", season), vm.screen)
        rule.waitUntil(60_000) { shown("Singapore LoL Amateur League $season", sub = true) }
        UiDefaults.tab = 0
    }

    /**
     * An amateur season's page is on a world of its own, and on another with the same numbers once the box scores are worked out. What a
     * card had read of the first stayed its answer when a note kept its place above it (a season under way when the app was updated).
     */
    @Test fun whatACardReadBelongsToItsSeason() {
        TestData.init()
        fun season(name: String) = World(name, name, 100, 2028, listOf("lol")).also { it.book = Book(BookKey("lol", "SG", 2028), name) }
        val draft = season("draft"); val played = season("played")
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(World("career", "Career", 100, 2028, listOf("lol")))
        var page by mutableStateOf(draft)
        var said: String? = null
        rule.setContent { val w = page; said = report(vm, w, "memory-0") { w.seed } }
        // (Looked at each time: that is what lets a page's own work go on in a test.)
        rule.waitUntil(20_000) { rule.waitForIdle(); said == "draft" }
        rule.runOnIdle { page = played }
        rule.waitUntil(20_000) { rule.waitForIdle(); said == "played" }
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
        rule.waitUntil(30_000) { shown("Standings") }
        rule.runOnIdle { vm.touch(); vm.back() }
        rule.waitForIdle()
        assertTrue("$here is still on screen", shown(here))
        assertTrue("the place in the list: $place, then ${at()}", kotlin.math.abs(at() - place) <= 500)
    }
}
