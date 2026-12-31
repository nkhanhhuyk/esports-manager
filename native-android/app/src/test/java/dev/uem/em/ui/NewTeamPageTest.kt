package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Your organisation starts a team in another game: chosen on its page, called off again, arranged, and there after New Year (the owner, 30 Dec 2026). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class NewTeamPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String, part: Boolean = false) = rule.waitUntil(30_000) { shown(text, part) }
    private fun tap(text: String) { rule.onAllNodes(hasText(text), useUnmergedTree = true)[0].performClick(); rule.waitForIdle() }
    private fun find(text: String, part: Boolean = false) {
        val lists = rule.onAllNodes(hasScrollToNodeAction())
        val n = lists.fetchSemanticsNodes().size
        for (i in 0 until n) runCatching { lists[i].performScrollToNode(hasText(text, substring = part, ignoreCase = true)); rule.waitForIdle(); return }
        throw AssertionError("not on the page: $text")
    }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    @Test fun aTeamOfYours() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("new-team-page"), "N", Dates.day(2026, 11, 21), titles = listOf("mlbb", "dota2", "cs2"))
        w.simDetail = "fast"; PastPlaces.open(w)
        val o = w.orgs.filter { o -> Expansion.free(w, o, "dota2") && o.teams.any { w.teams[it].let { t -> t.active && t.titleId == "cs2" && t.leagueId >= 0 && t.parentId < 0 } } && o.rep > 50 }
            .first { o -> Expansion.offers(w, o, "dota2").map { it.way }.toSet().size >= 2 }
        Career.takeJob(w, o.id)
        w.role = "owner"; o.balance = 40_000_000.0
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.go(Screen.Org(o.id))
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        find("Start another team"); shot("newteam-games")
        // (The club's shirt stands above it: on a phone the games lie below the edge.)
        find(Catalogue.get("dota2").short); tap(Catalogue.get("dota2").short)
        await("Arrange for 1 January"); find("Arrange for 1 January"); shot("newteam-offer")
        val offers = Expansion.offers(w, o, "dota2")
        // Every way has its own sheet with a price.
        for ((way, label) in listOf(Expansion.Way.CLUB to "Take over a club", Expansion.Way.PLACE to "New place", Expansion.Way.AMATEUR to "From the bottom")) {
            if (offers.none { it.way == way }) continue
            find(label); tap(label); find("Your balance"); shot("newteam-${way.name.lowercase()}")
            assertTrue(way.name, shown("Price"))
        }
        find("Arrange for 1 January"); tap("Arrange for 1 January")
        assertEquals("dota2", o.newTeam?.titleId)
        await("Call it off"); shot("newteam-arranged")
        tap("Call it off"); assertNull(o.newTeam)
        await("Arrange for 1 January"); find("Arrange for 1 January"); tap("Arrange for 1 January")
        val cost = o.newTeam!!.cost
        // New Year: the team is there, on the page and in the news.
        w.season++; w.day = Dates.day(2028, 1, 1)
        Expansion.winterParts(w, w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }).runAll()
        assertEquals(40_000_000.0 - cost, o.balance, 1.0)
        val team = o.teams.map { w.teams[it] }.single { it.titleId == "dota2" && it.active && it.parentId < 0 }
        rule.runOnUiThread { vm.edit(); vm.go(Screen.Team(team.id)) }; rule.waitForIdle()
        await("started in 2028", part = true); shot("newteam-page")
        rule.runOnUiThread { vm.go(Screen.Inbox) }; rule.waitForIdle()
        shot("newteam-news")
    }

    /** A second team in a game the organisation plays, at home in another country, and a player who moves to it (the owner, 30 Dec 2026: "onic is Indonesian but their Philippines team is onic ph"). */
    @Test fun aTeamInAnotherCountry() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("abroad-page"), "N", Dates.day(2026, 11, 21), titles = listOf("dota2", "cs2"))
        w.simDetail = "fast"; PastPlaces.open(w)
        val main = w.teams.first { it.titleId == "dota2" && it.name == "Team Spirit" && it.leagueId >= 0 }; val o = w.orgs[main.orgId]
        Career.takeJob(w, o.id)
        w.role = "owner"; o.balance = 40_000_000.0
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); vm.go(Screen.Org(o.id))
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        find("In another country")
        val game = Catalogue.get("dota2").short
        // (The game's name stands elsewhere on the page too: the first one below the heading is the button.)
        val from = rule.onAllNodes(hasText("In another country", ignoreCase = true), useUnmergedTree = true)[0].fetchSemanticsNode().positionInRoot.y
        rule.onAllNodes(hasText(game), useUnmergedTree = true).let { all ->
            all[all.fetchSemanticsNodes().withIndex().filter { it.value.positionInRoot.y > from }.minBy { it.value.positionInRoot.y }.index].performScrollTo().performClick()
        }; rule.waitForIdle()
        shot("abroad-game")
        await("$game in another country"); find("$game in another country"); shot("abroad-offer")
        assertTrue("why it may", shown("Strong enough", true) || shown("Popular enough", true))
        find("Arrange for 1 January"); shot("abroad-price"); tap("Arrange for 1 January")
        val plan = o.newTeam!!
        assertTrue(plan.country, plan.titleId == "dota2" && plan.country != o.country)
        val name = "Team Spirit ${dev.uem.em.mgmt.Abroad.letters(plan.country)}"
        await("Call it off"); assertTrue(shown(name)); shot("abroad-arranged")
        w.season++; w.day = Dates.day(w.season, 1, 1)
        Expansion.winterParts(w, w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }).runAll()
        val team = o.teams.map { w.teams[it] }.single { it.titleId == "dota2" && it.active && it.parentId < 0 && it.id != main.id }
        assertEquals(name, team.name)
        rule.runOnUiThread { vm.edit(); vm.go(Screen.Team(team.id)) }; rule.waitForIdle()
        await(name); shot("abroad-team")
        rule.runOnUiThread { vm.go(Screen.Org(o.id)) }; rule.waitForIdle()
        find(team.name); shot("abroad-org")
        // Two first teams in one game: you say which one signs a free agent, and your own players have the way to a sister team when both are professional.
        // (An owner leaves the signings to the general manager.)
        w.role = "gm"
        val free = w.players.filter { it.titleId == "dota2" && it.teamId < 0 && !it.retired }.maxBy { it.ca }
        rule.runOnUiThread { vm.go(Screen.Player(free.id)) }; rule.waitForIdle()
        await("Actions"); shot("abroad-free"); find("Your team", part = true); shot("abroad-sign")
        if (team.leagueId >= 0) {
            rule.runOnUiThread { vm.go(Screen.Player(main.roster.first())) }; rule.waitForIdle(); await("Actions")
            find("Move to $name"); shot("abroad-move")
        }
    }
}
