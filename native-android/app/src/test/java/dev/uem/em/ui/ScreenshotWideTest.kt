package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The screens at the shapes of a book-style foldable (Oppo Find N5): the cover screen held sideways
 * (about 20.7:9) and the nearly square inner screen (about 9.9:9) both ways up, plus the light theme.
 * Writes PNGs to build/screens-wide and checks that the app's frame covers the whole window.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenshotWideTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    companion object {
        private var world: World? = null
        private var sample: dev.uem.em.model.MatchRecord? = null
        // (Made again when another test class of the same process has emptied the box scores since, or filled in those of its own career: the
        // numbers of the matches are the same, the players are not.)
        fun world(): World = world?.takeIf { w -> sample?.let { BoxStore.get(w, it.fixtureId) === it } == true } ?: run {
            TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
            val w = WorldGen.create(TestData.source, "wide", "Wide", Dates.day(2026, 11, 21))
            w.userOrg = w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId
            dev.uem.em.mgmt.Career.setupBoard(w)
            Advance.run(w, 75)
            sample = w.fixtures.first { it.done && (w.isUserTeam(it.a) || w.isUserTeam(it.b)) }.let { BoxStore.get(w, it.id) }
            world = w; w
        }
    }

    @Test @Config(qualifiers = "w860dp-h946dp-port-xhdpi")
    fun scoutComparisonUsesTheTwoPinnedPlayers() {
        val w = world()
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val players = w.players.take(3)
        rule.setContent { ScoutBench(vm, w, players) }
        rule.onAllNodesWithText("Pin")[0].performClick()
        rule.onAllNodesWithText("Pin")[1].performClick()
        rule.onNodeWithText("Full report ›").performClick()
        rule.runOnIdle { assertTrue(vm.screen == Screen.Compare(players.first().id, players.last().id)) }
    }

    private fun shoot(prefix: String, light: Boolean = false) {
        val w = world()
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.setTheme(if (light) "light" else "dark")
        val out = File("build/screens-wide").apply { mkdirs() }
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        val faker = w.players.first { it.handle == "Faker" }
        val comp = w.comps.first { it.leagueId == t1.leagueId && it.season == w.season }
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        fun shot(name: String) {
            rule.waitForIdle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            File(out, "$prefix-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // A uniform background is opaque too. Sample the interior for content.
            val sample = bmp.getPixel(1, 1)
            var different = 0
            for (x in 1..24) for (y in 1..24) {
                if (bmp.getPixel(v.width * x / 25, v.height * y / 25) != sample) different++
            }
            assertTrue("$prefix-$name: empty frame", different > 10)
            // The frame paints the whole window: no corner is left unpainted (transparent).
            for ((x, y) in listOf(1 to 1, v.width - 2 to 1, 1 to v.height - 2, v.width - 2 to v.height - 2, v.width / 2 to v.height / 2))
                assertTrue("$prefix-$name: unpainted pixel at $x,$y", (bmp.getPixel(x, y) ushr 24) == 0xFF)
        }
        val screens = listOf("home" to Screen.Home, "more" to Screen.More, "team" to Screen.Team(t1.id), "player" to Screen.Player(faker.id), "comp" to Screen.Comp(comp.id), "market" to Screen.Market, "search" to Screen.Search, "business" to Screen.Business)
        if (arena) {
            rule.runOnIdle { vm.go(Screen.Start) }
            shot("start")
            rule.runOnIdle { vm.back() }
        }
        for ((name, s) in screens) {
            rule.runOnIdle { vm.tab(s) }
            shot(name)
            if (arena && name == "player") {
                for (tag in listOf("arena:summary", "arena:details")) {
                    val pane = rule.onNodeWithTag(tag)
                    if (prefix.startsWith("cover-port")) pane.assertDoesNotExist() else pane.assertIsDisplayed()
                }
            }
        }
        if (arena) {
            rule.runOnIdle { vm.tab(Screen.Squad) }
            shot("squad")
            rule.runOnIdle { vm.tab(Screen.Settings) }
            shot("settings")
        }
        run {
            LiveDefaults.autoplay = false
            LiveDefaults.startFraction = 0.45f
            // The world is shared by the tests and each one plays a match: move to the next match day when today's are used up.
            fun next() = w.fixtures.firstOrNull { !it.done && it.titleId == "lol" && it.a >= 0 && it.b >= 0 && !w.isUserTeam(it.a) && !w.isUserTeam(it.b) && it.day <= w.day + 1 }
            var tries = 0
            while (next() == null && tries++ < 10) rule.runOnIdle { Advance.run(w, 1) }
            val fx = next()!!
            rule.runOnIdle { vm.startLive(fx.id, spectate = true); vm.live!!.aiFinish(); vm.live!!.startGame() }
            shot("live-moba")
            if (arena) {
                val match = vm.live
                rule.onNodeWithTag("arena:live-team").performClick()
                rule.onNodeWithTag("arena:inspection").assertIsDisplayed()
                rule.onNodeWithText("Close").performClick()
                rule.onNodeWithTag("arena:inspection").assertDoesNotExist()
                rule.runOnIdle { assertTrue("inspection lost live session", match === vm.live) }
            }
            rule.runOnIdle { vm.live!!.simRest(); vm.endLive() }
        }
        rule.runOnIdle { vm.setTheme("dark"); Ui.palette = Ui.DARK }
    }

    @Test @Config(qualifiers = "w400dp-h920dp-port-xhdpi") fun coverPortrait() = shoot("cover-port")
    @Test @Config(qualifiers = "w920dp-h400dp-land-xhdpi") fun coverLandscape() = shoot("cover-land")
    @Test @Config(qualifiers = "w860dp-h946dp-port-xhdpi") fun innerPortrait() = shoot("inner-port")
    @Test @Config(qualifiers = "w946dp-h860dp-land-xhdpi") fun innerLandscape() = shoot("inner-land")
    @Test @Config(qualifiers = "w400dp-h920dp-port-xhdpi") fun coverPortraitLight() = shoot("cover-port-light", light = true)
    @Test @Config(qualifiers = "w920dp-h400dp-land-xhdpi") fun coverLandscapeLight() = shoot("cover-land-light", light = true)
    @Test @Config(qualifiers = "w946dp-h860dp-land-xhdpi") fun innerLandscapeLight() = shoot("inner-land-light", light = true)
    @Test @Config(qualifiers = "w860dp-h946dp-port-xhdpi") fun innerLight() = shoot("inner-light", light = true)
}
