package dev.uem.v3

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class InterfaceTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var vm: Manager
    private val dark = mutableStateOf(true)
    private fun ready() {
        rule.waitUntil(10000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !vm.busy
        }
        rule.waitForIdle()
        assertNull(vm.error)
    }
    private fun awaitReplay() {
        // History loads on IO. Re-entering Espresso's idle loop from inside
        // waitUntil can start a second Robolectric layout on the same frame.
        val owner=requireNotNull(rule.onRoot().fetchSemanticsNode().root).semanticsOwner
        rule.waitUntil(10000) {
            rule.runOnUiThread {
                owner.getAllSemanticsNodes(true).any {
                    it.config.getOrNull(SemanticsProperties.TestTag)=="replay-0"
                }
            }
        }
        rule.onNodeWithTag("replay-0").assertExists()
    }
    private fun tap(tag: String, scroll: Boolean = false) {
        val node = rule.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.assertIsDisplayed().performClick()
        if (tag=="continue") {
            // Treat a frozen progress bar as a failure even if the worker is alive.
            // Cold JVM simulation is timed separately from UI responsiveness.
            val start=System.nanoTime()
            var last=0
            while(vm.busy) {
                rule.waitUntil(10000) {
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                    !vm.busy || vm.completed>last
                }
                if(vm.busy) {
                    assertEquals(1000,vm.scheduled)
                    assertTrue(vm.completed in last+1..1000)
                    last=vm.completed
                }
            }
            assertEquals(1000,vm.completed)
            println("First week ms ${(System.nanoTime()-start)/1000000}")
        }
        ready()
    }
    private fun capture(name: String, v: android.view.View = rule.activity.window.decorView) {
        rule.waitForIdle()
        val image = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(image))
        val folder = File("build/screens").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val colours = mutableSetOf<Int>()
        for (x in 1..35) for (y in 1..35) colours.add(image.getPixel(v.width*x/36, v.height*y/36))
        assertTrue("Empty frame $name", colours.size > 10)
        image.recycle()
    }
    private fun checkShape(name: String, full: Boolean = false) {
        vm = Manager(ApplicationProvider.getApplicationContext())
        rule.setContent { V3(vm, dark.value) }
        ready()
        capture("$name-careers")
        tap("choose", true)
        tap("start", true)
        for (mode in listOf(true, false)) {
            rule.runOnIdle { dark.value = mode }
            rule.onNodeWithTag("continue").assertIsDisplayed()
            rule.onNodeWithTag("nav-SQUAD").assertIsDisplayed()
            capture("$name-desk-$mode")
        }
        if (!full) return
        rule.runOnIdle { dark.value = true }
        tap("nav-SQUAD")
        tap("swap-0", true)
        tap("swap-6", true)
        tap("RUSH", true)
        tap("focus-2",true)
        tap("open-draft",true)
        fun bookPage(page:String) {
            val list=rule.onNodeWithTag("book-list").assertIsDisplayed()
            if (name=="book") capture("draft-$page",(list.fetchSemanticsNode().root as android.view.View).rootView)
        }
        tap("pick-0")
        tap("facts-0")
        bookPage("hero")
        assertEquals(0,vm.session!!.state.orders.first().draft.first())
        tap("book-1")
        rule.onNodeWithText("Bloodwake").assertExists()
        bookPage("sigils")
        tap("book-2",true)
        bookPage("items")
        rule.onNodeWithText("Done").performClick()
        tap("spell-0",true)
        tap("choose-AEGIS",true)
        val saved = vm.session!!.state.orders.first()
        assertEquals(6, saved.slots[0])
        assertEquals(2,saved.focus)
        assertEquals(Spell.AEGIS.ordinal,saved.spells.first())
        assertEquals(Plan.RUSH, saved.plan)
        tap("player-0", true)
        rule.onNodeWithText("Potential").assertExists()
        rule.onNodeWithText("Close").performClick()
        tap("nav-WORLD")
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Prepare squad").assertExists()
        tap("nav-HOME")
        tap("WIRE")
        tap("nav-SQUAD")
        tap("open-draft",true)
        tap("facts-0")
        bookPage("operative")
        tap("book-1")
        rule.onNodeWithText("Flick").assertExists()
        bookPage("firearms")
        tap("book-3",true)
        bookPage("guards")
        rule.onNodeWithText("Done").performClick()
        tap("map-next",true)
        tap("prefer",true)
        tap("map-next",true)
        tap("veto",true)
        val beforePractice=vm.session!!.state
        assertEquals(1,beforePractice.orders[1].preference)
        assertEquals(2,beforePractice.orders[1].veto)
        // Practice autoplays the whole series. Waiting for Espresso idle
        // with a running test clock makes this depend on machine speed.
        val practice=rule.onNodeWithTag("practice").performScrollTo().assertIsDisplayed()
        rule.mainClock.autoAdvance=false
        try {
            practice.performClick()
            ready()
            rule.mainClock.advanceTimeBy(160)
            val play=rule.onNodeWithTag("play").assertIsDisplayed()
            play.assertTextEquals("Pause").performClick()
            rule.mainClock.advanceTimeBy(64)
            play.assertTextEquals("Play")
        } finally {
            rule.mainClock.autoAdvance=true
        }
        tap("close-replay")
        assertEquals(beforePractice,vm.session!!.state)
        tap("nav-HOME")
        tap("TIDE")
        tap("continue")
        val played = vm.session!!
        assertEquals(1, played.state.week)
        assertEquals(2, played.last.filterNotNull().size)
        for (game in Sport.entries) {
            tap(game.name)
            tap("nav-HISTORY")
            awaitReplay()
            tap("replay-0", true)
            rule.onNodeWithTag("playback").assertIsDisplayed()
            rule.onNodeWithTag("play").assertIsDisplayed()
            capture("$name-${game.name}")
            tap("objectives")
            tap("dismiss-objectives",true)
            tap("arena")
            rule.onNodeWithText("Whole map").assertIsDisplayed()
            tap("characters",true)
            capture("$name-close-${game.name}")
            tap("characters",true)
            tap("whole")
            rule.onNodeWithText("Zoom in").assertIsDisplayed()
            tap("vision",name=="land")
            tap("vision")
            tap("vision")
            tap("director", true)
            capture("$name-auto-${game.name}")
            tap("director", true)
            if (game==Sport.WIRE) {
                tap("pov",true)
                capture("$name-pov")
                tap("expand",true)
                if (name=="cover") capture("cover-expanded-pov")
                tap("expand",true)
                tap("arena")
                tap("pov",true)
            }
            tap("unit-1")
            tap("follow", true)
            tap("zoom", true)
            tap("speed", true)
            tap("step", true)
            tap("end", true)
            if(game==Sport.TIDE) capture("$name-builds")
            rule.onNodeWithTag("winner").assertExists()
            tap("show-gear",true)
            val sheet=rule.onNodeWithTag("equipment-board").assertIsDisplayed()
            capture("$name-sheet-${game.name}",(sheet.fetchSemanticsNode().root as android.view.View).rootView)
            tap("gear-11",true)
            if (game==Sport.WIRE) {
                tap("eyes",true)
                rule.onNodeWithText("Next POV").assertExists()
                tap("pov",true)
            } else {
                rule.onNodeWithText("BUILD   ·",substring=true).assertExists()
                rule.onNodeWithText("Close").performScrollTo().performClick()
            }
            tap("show-gear",true)
            tap("dismiss-gear")
            tap("close-replay")
            awaitReplay()
        }
        tap("library")
        tap("slot-${played.id}", true)
        assertEquals(played.state, vm.session!!.state)
    }
    @Test @Config(qualifiers = "w400dp-h920dp-port-mdpi") fun cover() = checkShape("cover", true)
    @Test @Config(qualifiers = "w920dp-h400dp-land-mdpi") fun landscape() = checkShape("land", true)
    @Test @Config(qualifiers = "w860dp-h946dp-port-mdpi") fun book() = checkShape("book", true)
    @Test @Config(qualifiers = "w946dp-h860dp-land-mdpi") fun unfolded() = checkShape("open", true)
}
