package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The cartoon faces on the real screens (no device): a fictional player's page, the face editor (random face, save,
 * reset), a team's roster, a staff member's page and the Settings card. PNGs go to build/screens (faces-*.png).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h1300dp-xhdpi")
class FaceShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun save(v: View, name: String) {
        val bmp = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        save(rule.activity.window.decorView, name)
    }

    @Test fun faces() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source)
        dev.uem.em.faces.FaceParts.init(TestData.source)
        FaceArt.inline = true
        FaceArt.mode = "auto"
        val w = WorldGen.create(TestData.source, "faces", "F", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val team = w.teams.filter { t -> t.active && w.players.count { it.teamId == t.id && !it.real && !it.retired } >= 5 }
            .maxByOrNull { t -> w.players.count { it.teamId == t.id && !it.real } }!!
        w.userOrg = team.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        val fict = w.players.first { it.teamId == team.id && !it.real && !it.retired }
        val staff = w.staff.firstOrNull { it.teamId >= 0 && !it.retired && it.playerId < 0 } ?: w.staff.first { !it.retired }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()

        rule.runOnIdle { vm.go(Screen.Player(fict.id)) }
        shot("faces-player")
        // The face editor page, from the player's page. waitForIdle fails if the page keeps measuring itself (the
        // dialog version did: its window was measured at two widths every frame).
        val key = FaceArt.playerKey(fict)
        rule.onNodeWithText("Face").performClick()
        rule.waitForIdle()
        assertEquals(Screen.Face(key), vm.screen)
        shot("faces-editor")
        val before = FaceArt.player(w, fict).toJsonString()
        rule.onNodeWithText("Random face").performClick()
        rule.waitForIdle()
        shot("faces-editor-random")
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()
        assertTrue("saved in the save", key in w.faces)
        assertEquals("back on the player's page", Screen.Player(fict.id), vm.screen)
        assertTrue("the saved face is a new one", FaceArt.player(w, fict).toJsonString() != before)
        shot("faces-player-edited")
        // Reset brings back the face the game made.
        rule.runOnIdle { vm.go(Screen.Face(key)) }
        rule.onNodeWithText("Reset").performClick()
        rule.waitForIdle()
        assertFalse("reset", key in w.faces)
        assertEquals(before, FaceArt.player(w, fict).toJsonString())
        // A real player with a photo keeps it: no face editor on their page (photos mode).
        w.players.firstOrNull { it.real && !it.retired && Pics.player(it) != null }?.let { real ->
            rule.runOnIdle { vm.tab(Screen.Home) }; rule.waitForIdle()
            rule.runOnIdle { vm.go(Screen.Player(real.id)) }
            rule.waitForIdle()
            assertTrue("no Face button for ${real.handle}", rule.onAllNodesWithText("Face").fetchSemanticsNodes().isEmpty())
            shot("faces-player-photo")
        }

        rule.runOnIdle { vm.tab(Screen.Home) }; rule.waitForIdle()
        rule.runOnIdle { vm.go(Screen.Team(team.id)) }
        shot("faces-team")
        rule.runOnIdle { vm.tab(Screen.Home) }; rule.waitForIdle()
        rule.runOnIdle { vm.go(Screen.Staff(staff.id)) }
        shot("faces-staff")
        rule.runOnIdle { vm.tab(Screen.Settings); vm.openAt(Screen.Settings, "Look") }; rule.waitForIdle()
        // The page's list (the tab rows scroll sideways too).
        rule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("Faces"))
        shot("faces-settings")
        // Faces for all: a real player with a photo gets a face too.
        rule.runOnIdle { vm.setFaceMode("cartoon") }
        rule.runOnIdle { vm.tab(Screen.Home) }; rule.waitForIdle()
        rule.runOnIdle { vm.go(Screen.Team(team.id)) }
        shot("faces-team-cartoon")
        rule.runOnIdle { vm.setFaceMode("auto") }
    }
}
