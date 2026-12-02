package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.SeasonLine
import dev.uem.em.titles.Catalogue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The player's statistics by team, and the Settings cards for 2D matches and AI pictures, at phone width (build/screens). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h1600dp-xhdpi")
class NewCardsShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun cards() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "cards", "C", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val t = Catalogue.get("lol")
        val teams = w.teams.filter { it.titleId == "lol" && it.active && it.parentId < 0 }.take(3)
        fun line(season: Int, team: Int, gp: Int, wins: Int) = SeasonLine(season, "lol", team, gp, wins, gp - wins, gp * 1.1, gp / 12, DoubleArray(t.stats.size) { i -> gp * (3.0 + i * 1.7) * (if (i == 3) 4000 else 1) })
        val lines = listOf(line(2027, teams[0].id, 84, 74), line(2028, teams[1].id, 175, 88), line(2029, teams[2].id, 129, 74), line(2030, teams[2].id, 70, 42))
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.setAi(provider = "openai")
        rule.setContent { Column(Modifier.background(Ui.bg)) { StatsByTeam(vm, w, t, lines); AiPicturesCard(vm, w) } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/new-cards.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        vm.setAi(provider = "off")
    }
}
