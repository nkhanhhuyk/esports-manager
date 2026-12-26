package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.comp.Fearless
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.model.World
import dev.uem.em.sim.Rehearsal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The practice room: a mock draft from the first ban to the summary, the pools of a Fearless series, a map veto. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class PracticePageTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String, part: Boolean = false) = rule.waitUntil(60_000) { shown(text, part) }
    private fun tap(text: String, i: Int = 0) { rule.onAllNodes(hasText(text, ignoreCase = true), useUnmergedTree = true)[i].performScrollTo().performClick(); rule.waitForIdle() }
    /** Waits while the page thinks: its main thread runs only when the test lets it. */
    private fun until(ms: Long = 60_000, ready: () -> Boolean) = rule.waitUntil(ms) { rule.waitForIdle(); ready() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    private fun open(titleId: String): Pair<World, GameVm> {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("practice-$titleId"), "P", Dates.day(2026, 11, 21), titles = listOf(titleId))
        w.simDetail = "fast"
        Career.takeJob(w, w.orgs.filter { o -> o.teams.any { w.teams[it].let { t -> t.active && t.leagueId >= 0 && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() } } }.maxByOrNull { it.rep }!!.id)
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        vm.setWorldForTest(w)
        return w to vm
    }

    @Test fun aMockDraftAndTheFearlessPools() {
        val (w, vm) = open("lol")
        vm.go(Screen.Practice())
        rule.setContent { AppRoot(vm) {} }
        await("Start the draft"); shot("practice-start")
        tap("Start the draft")
        until(60_000) { shown("Your turn: ban") && vm.practice?.busy == false }
        val room = vm.practice!!
        assertTrue("a chance: ${room.chance}", room.chance in 0.0..1.0)
        tap("Ask my analyst"); shot("practice-ban")
        // The advice taken once, then something of our own, taken back again.
        rule.onNode(hasTestTag("advice:0"), useUnmergedTree = true).performScrollTo().performClick()
        until(60_000) { room.steps.any { it.side == room.room.me } && !room.busy }
        assertEquals("the advice itself", "", room.steps.first { it.side == room.room.me }.other)
        until(60_000) { room.yours && !room.busy }
        val n = room.steps.size
        val pick = room.view!!.suggest(room.room.me, room.view!!.current()!!.second, 3).last().first.id
        rule.onNode(hasTestTag("practice:$pick"), useUnmergedTree = true).performScrollTo().performClick()
        until(60_000) { room.steps.size > n && room.yours && !room.busy }
        assertEquals(pick, room.steps[n].id)
        tap("Take back"); until(60_000) { room.steps.size == n && !room.busy }; assertTrue("your turn again", room.yours)
        tap("Staff finish it")
        until(120_000) { room.over && !room.busy }
        await("The draft is over"); shot("practice-end")
        assertTrue(shown("Your analyst would have made", part = true)); assertTrue("what the staff did for you is not yours", shown("Your staff's choice."))
        assertEquals(20, room.steps.size)

        // A Fearless event: a second game with what was played locked, and who runs out of picks.
        val fearless = w.comps.first { it.titleId == "lol" && Fearless.locksPicks(Fearless.played(dev.uem.em.titles.Catalogue.get("lol"), it)) }
        val team = w.orgs[w.userOrg].teams.map { w.teams[it] }.first { it.parentId < 0 }
        val rival = w.teams.first { it.titleId == "lol" && it.active && it.leagueId == team.leagueId && it.id != team.id }
        rule.runOnIdle {
            val f = dev.uem.em.model.Fixture(w.fixtures.size, fearless.id, 0, "lol", w.day + 5, team.id, rival.id, 5)
            w.fixtures.add(f); w.schedule.getOrPut(f.day) { ArrayList() }.add(f.id)
            vm.edit(); vm.go(Screen.Practice(team.id, rival.id))
        }
        await("Fearless pools"); tap("Start the draft")
        until(60_000) { vm.practice !== room && vm.practice?.yours == true && !vm.practice!!.busy }
        tap("Staff finish it")
        until(120_000) { vm.practice!!.over && !vm.practice!!.busy }
        val one = vm.practice!!
        tap("Go on to game 2")
        until(60_000) { vm.practice !== one && vm.practice?.yours == true && !vm.practice!!.busy }
        assertTrue(one.room.finished(one.steps.map { it.code }).picks[0].all { it in vm.practice!!.room.locked[0] })
        tap("Fearless pools")
        await("Another opener?"); shot("practice-pools")
        assertTrue(shown("in game one", part = true))
        rule.runOnIdle { vm.go(Screen.Prepare(w.fixtures.size - 1)) }
        await("Practise the draft", part = true); shot("practice-prepare")
    }

    @Test fun aMapVeto() {
        val (w, vm) = open("cs2")
        vm.go(Screen.Practice())
        rule.setContent { AppRoot(vm) {} }
        await("Your first ban"); shot("practice-veto")
        assertTrue(shown("Their reply")); assertTrue(shown("The decider")); assertTrue(shown("to win the series"))
        assertTrue("little to go by before the season", shown("the replies are a guess", part = true))
        assertNotNull(Rehearsal.opponents(w, 0))
    }
}
