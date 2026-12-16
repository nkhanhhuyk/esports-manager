package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Fixture
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.ReplayCodec
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.Items
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The live scoreboard must show only purchases so far. Economy must show the entire build in order. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h1900dp-xhdpi")
class ShoppingUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun replayAndFinalInventories() {
        val ids = listOf("mlbb", "hok")
        TestData.init()
        Pics.init(TestData.source)
        Maps.init(TestData.source)
        val w = WorldGen.create(TestData.source, "shop", "Shop", Dates.day(2026, 11, 21), titles = ids)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val games = ids.map { id ->
            val teams = w.teams.filter { it.titleId == id && it.active && it.parentId < 0 && it.leagueId >= 0 && it.kind.isEmpty() }.take(2)
            val f = Fixture(800000, w.comps.first { it.titleId == id }.id, 0, id, w.day, teams[0].id, teams[1].id, 1)
            f to SeriesSim.run(w, f, Array(2) { Lineups.auto(w, teams[it]) }, record = true).record.games.first()
        }
        val screen = mutableIntStateOf(0)
        val autoplay = LiveDefaults.autoplay
        val online = Pics.online
        val jump = ReplayJump.seconds
        try {
            LiveDefaults.autoplay = false
            Pics.online = false
            ReplayJump.seconds = games.first().second.duration / 2
            rule.setContent {
                key(screen.intValue) {
                    val (f, g) = games[screen.intValue / 2]
                    Column(Modifier.fillMaxSize().background(Ui.bg)) {
                        if (screen.intValue % 2 == 0) MobaReplayViewer(w, f, g)
                        else GameSection(vm, w, f, Catalogue.get(f.titleId), g, 0, "Economy")
                    }
                }
            }
            for ((i, pair) in games.withIndex()) {
                val (f, g) = pair
                val t = Catalogue.get(f.titleId)
                val buys = ReplayCodec.events(g.replay!!, t, w).filter { it.kind == "item" && it.t <= g.duration / 2 }
                assertTrue(buys.isNotEmpty() && buys.size < g.lines.sumOf { it.items.size })
                val rows = listOf(g.blue, 1 - g.blue).flatMap { team ->
                    g.lines.filter { it.team == team }.sortedBy { t.lineup.indexOf(it.roleId) }
                }
                val labels = Items.of(w, t.id).map { it.name }.toSet()
                for (j in 0..1) {
                    rule.runOnIdle {
                        if (i > 0 && j == 0) ReplayJump.seconds = g.duration / 2
                        screen.intValue = i * 2 + j
                    }
                    rule.waitForIdle()
                    val expected = rows.flatMap { line ->
                        if (j == 0) buys.filter { it.a == line.playerId }.map { it.text } else line.items
                    }.map { Items.get(w, it)!!.name }
                    val descriptions = SemanticsProperties.ContentDescription
                    val shown = rule.onAllNodes(SemanticsMatcher.keyIsDefined(descriptions), useUnmergedTree = true)
                        .fetchSemanticsNodes().flatMap { it.config[descriptions] }.filter { it in labels }
                    val name = "shop-${t.id}-" + if (j == 0) "live" else "economy"
                    val view = rule.activity.window.decorView
                    val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bmp))
                    val out = File("build/screens").apply { mkdirs() }
                    File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    assertEquals(name, expected, shown)
                }
            }
        } finally {
            LiveDefaults.autoplay = autoplay
            Pics.online = online
            ReplayJump.seconds = jump
        }
    }
}
