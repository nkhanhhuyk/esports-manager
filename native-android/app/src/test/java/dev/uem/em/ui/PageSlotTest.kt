package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A page that takes another page's place keeps its round corners, and a page comes back as it was left. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class PageSlotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var page by mutableLongStateOf(0L)
    private var first = 0

    private fun start() = rule.setContent {
        val pages = rememberSaveableStateHolder()
        PageSlot(pages, page) {
            val list = rememberLazyListState()
            first = list.firstVisibleItemIndex
            LazyColumn(Modifier.fillMaxSize().testTag("list"), list) {
                items(60) { i -> Text("Tab $i", Modifier.testTag("chip$i").clip(RoundedCornerShape(50)).background(Color.Blue).padding(14.dp), color = Color.White) }
            }
        }
    }

    private fun to(p: Long) { rule.runOnIdle { page = p }; rule.waitForIdle() }

    @Test
    fun theNextPageKeepsItsRoundCorners() {
        start()
        for (p in listOf(0L, 1L, 2L, 1L)) {
            to(p)
            val chip = rule.onNodeWithTag("chip0").fetchSemanticsNode().boundsInRoot
            val view = rule.activity.window.decorView
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            rule.runOnIdle { view.draw(Canvas(picture)) }
            val blue = Color.Blue.toArgb()
            assertEquals("page $p: the chip is drawn", blue, picture.getPixel(chip.center.x.toInt(), chip.top.toInt() + 6))
            assertNotEquals("page $p: its corner is round", blue, picture.getPixel(chip.left.toInt() + 2, chip.top.toInt() + 2))
        }
    }

    @Test
    fun aPageComesBackAsItWasLeft() {
        start()
        rule.onNodeWithTag("list").performScrollToIndex(30)
        assertEquals(30, rule.runOnIdle { first })
        to(1L); assertEquals("a new page starts at its top", 0, rule.runOnIdle { first })
        to(0L); assertEquals("and the old one comes back where it was", 30, rule.runOnIdle { first })
    }
}
