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
import dev.uem.em.game.BoxRetention
import dev.uem.em.gen.WorldGen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the "Save old box scores" card at phone width (one row on Custom, one on None) to build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h1400dp-xhdpi")
class BoxSettingsShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun card() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "boxset", "B", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.boxKeep["league"] = 3; w.boxKeep["development"] = 0
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        // Screen tests stay offline: no picture downloads from outside sites while drawing.
        check(!Pics.online) { "the view model switched online pictures back on" }
        vm.setWorldForTest(w)
        rule.setContent { Column(Modifier.background(Ui.bg)) { BoxScoreSettings(vm, w) } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/box-settings.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        check(BoxRetention.keep(w, "league") == 3)
    }
}
