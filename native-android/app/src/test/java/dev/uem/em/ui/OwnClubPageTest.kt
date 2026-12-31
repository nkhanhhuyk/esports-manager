package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.OwnClub
import dev.uem.em.mgmt.PastPlaces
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

/** Founding a club of your own on its page: from a new career, and from a job (30 Dec 2026, see mgmt.OwnClub). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class OwnClubPageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true)
    private fun shown(text: String, part: Boolean = false) = nodes(text, part).fetchSemanticsNodes().isNotEmpty()
    private fun tap(text: String) { nodes(text)[0].performClick(); rule.waitForIdle() }
    private fun press(text: String) { nodes(text)[0].performScrollTo().performClick(); rule.waitForIdle() }
    private fun type(tag: String, text: String) { rule.onNode(hasTestTag(tag)).performScrollTo().performTextClearance(); rule.onNode(hasTestTag(tag)).performTextInput(text); rule.waitForIdle() }
    private fun find(text: String, part: Boolean = false) {
        val lists = rule.onAllNodes(hasScrollToNodeAction())
        for (i in 0 until lists.fetchSemanticsNodes().size) runCatching { lists[i].performScrollToNode(hasText(text, substring = part, ignoreCase = true)); rule.waitForIdle(); return }
        throw AssertionError("not on the page: $text")
    }
    /** The club is made beside the page (GameVm.foundClub): the test waits for it, on a busy computer too. */
    private fun founded(vm: GameVm) { rule.waitForIdle(); rule.waitUntil(120_000) { vm.busy == null }; rule.waitForIdle() }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    @org.junit.After fun tidy() = PageShots.tidy()

    private fun world(seed: String) = run {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        WorldGen.create(TestData.source, TestData.seed(seed), "N", Dates.day(2026, 12, 30), titles = listOf("lol", "mlbb")).also { it.simDetail = "fast"; Economy.ensureSetup(it, TestData.source); PastPlaces.open(it) }
    }

    /** A new career: the card above the clubs, the three steps, a mistake that is named, and the club is there. */
    @Test fun aNewCareer() {
        val w = world("own-page")
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w); w.userOrg = -1; w.spectator = false; vm.tab(Screen.PickOrg)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        shot("own-chooser"); assertTrue("the club chooser offers it", shown("Found your own club"))
        find("Found your own club"); tap("Found your own club") // (below the edge of the screen in the Arena edition)
        assertTrue(vm.founding); val first = vm.plan!!
        assertTrue(shown("Home town")); shot("own-club")
        // The game's own countries; the five follow the game until one of them is changed.
        tap("MLBB"); assertEquals("mlbb", vm.plan!!.titleId)
        assertFalse("five for this game", vm.plan!!.friends == first.friends)
        type("own:name", "SK Telecom T1"); tap("LoL")
        assertTrue("the mistake is named", shown("already", true)); shot("own-taken")
        type("own:name", "Merlion Five"); assertEquals("MEFI", vm.plan!!.short)
        type("own:town", "Tampines")
        press("Pocket money"); assertEquals(OwnClub.Purse.POCKET, vm.plan!!.purse)
        tap("Next")
        val crest = vm.plan!!.crest
        press("Random crest"); assertFalse(crest == vm.plan!!.crest); shot("own-crest")
        tap("Next")
        assertTrue(shown("Another five")); shot("own-five")
        type("friend:0:handle", "Kopi")
        assertEquals("Kopi", vm.plan!!.friends[0].handle)
        press("The captain"); assertEquals(OwnClub.Gift.HEART, vm.plan!!.friends[0].gift)
        // Once somebody was changed, the five stay with another game.
        assertTrue(vm.planTouched); shot("own-friend")
        assertNull(OwnClub.problem(w, vm.plan!!))
        tap("Found the club"); assertTrue(shown("Found Merlion Five?")); shot("own-ask")
        nodes("Found the club").let { all -> all[all.fetchSemanticsNodes().size - 1].performClick() }; founded(vm)
        val club = w.ownClubs.single()
        assertEquals(club.orgId, w.userOrg); assertEquals("Merlion Five", w.orgs[club.orgId].name); assertEquals("Kopi", w.players[club.first[0]].handle)
        assertTrue(OwnClub.mine(w)); assertTrue(AmateurJobs.runs(w, w.teams[w.orgs[club.orgId].teams.single()]))
        assertTrue("its home page", shown("Merlion Five")); shot("own-home")
        vm.go(Screen.Org(club.orgId)); rule.waitForIdle()
        find("The first five"); shot("own-org")
        assertTrue("an amateur club", shown("Amateur organisation"))
        // Without a board: its page says why.
        vm.go(Screen.Board); rule.waitForIdle(); shot("own-board")
        assertTrue(shown("is your own club", true))
    }

    /** From a job: the page says which club is left. */
    @Test fun leavingAJob() {
        val w = world("own-page-job")
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        w.userOrg = w.teams.first { it.name == "T1" && it.titleId == "lol" }.orgId; dev.uem.em.mgmt.Career.setupBoard(w)
        vm.setWorldForTest(w); vm.go(Screen.Board)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        find("Found your own club"); shot("own-from-board"); tap("Found your own club")
        assertEquals(Screen.Found, vm.screen); assertEquals("lol", vm.plan!!.titleId)
        val name = vm.plan!!.name
        tap("First five"); tap("Found the club")
        assertTrue(shown("You leave T1 today.")); shot("own-leave")
        nodes("Cancel").let { it[it.fetchSemanticsNodes().size - 1].performClick() }; rule.waitForIdle()
        assertEquals("nothing happened", "T1", w.orgs[w.userOrg].name)
        tap("Found the club"); nodes("Found the club").let { all -> all[all.fetchSemanticsNodes().size - 1].performClick() }; founded(vm)
        assertEquals(name, w.orgs[w.userOrg].name); assertNull(w.board); assertFalse(vm.founding)
        assertTrue(shown(name, true)); shot("own-after")
    }
}
