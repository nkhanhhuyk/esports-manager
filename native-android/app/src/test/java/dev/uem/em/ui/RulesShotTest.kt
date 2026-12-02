package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.SalaryCap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** A league's Rule changes tab at phone width (build/screens/rule-changes.png): the year's rules and what changed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h1800dp-xhdpi")
class RulesShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun ruleChanges() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "rulesshot", "R", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val lck = w.leagues.first { it.short == "LCK" }
        // Next season's rules (a hard cap, as if the league had changed) and that season's editions.
        dev.uem.em.comp.Season.plan(w, w.season + 1)
        SalaryCap.plan(w, w.season + 1)
        SalaryCap.rules(w, lck.id, w.season + 1)!!.apply { cap = SalaryCap.HARD; capAmount *= 1.2; taxLine = capAmount * 0.88; taxRate = 0.75; note = "Soft cap → Hard cap: the luxury tax did not slow wages down." }
        val c = w.comps.last { it.leagueId == lck.id && it.season == w.season + 1 && it.split == 1 }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        rule.setContent { Column(Modifier.background(Ui.bg)) { RuleChanges(vm, w, c) } }
        rule.waitForIdle()
        rule.onNodeWithText("Changes from ${w.season}").assertExists()
        rule.onAllNodesWithText("Salary cap").onFirst().assertExists()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/rule-changes.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
