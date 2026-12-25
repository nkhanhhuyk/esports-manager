package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The game library speaks about the game: "Magic" and "Flash" are no players there, and an objective says how it really comes back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xhdpi")
class LibraryPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** Every text of the page once [first] is on it. */
    private fun page(vm: GameVm, kind: String, first: String): List<AnnotatedString> {
        fun texts() = rule.onAllNodes(SemanticsMatcher("a text") { SemanticsProperties.Text in it.config }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }
        rule.runOnIdle { vm.go(Screen.Library(kind, "lol")) }
        val until = System.nanoTime() + 30_000_000_000
        while (texts().none { first in it.text }) { assertTrue("$first is not on the page: ${texts().map { it.text }}", System.nanoTime() < until); rule.waitForIdle(); Thread.sleep(50) }
        return texts()
    }

    private fun links(texts: List<AnnotatedString>, part: String) = texts.first { part in it.text }.let { it.getLinkAnnotations(0, it.length).size }

    @Test
    fun wordsOfTheGameNameNobody() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "library", "Library", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val (magic, flash) = w.players.filter { it.teamId >= 0 }.take(2)
        magic.handle = "Magic"; flash.handle = "Flash"; Links.forget()
        assertEquals("elsewhere the players", listOf(magic.id, flash.id), listOf("Magic signs a contract.", "Flash signs a contract.").map { (Links.find(w, it).single().third as Links.P).id })
        assertEquals("a rating, not somebody called Elite", 0, Links.find(w, "Elite head coach").size)
        w.spectator = true
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        assertEquals("the spell", 0, links(page(vm, "spells", "junglers take Smite"), "takes Flash"))
        assertEquals("the kind of item", 0, links(page(vm, "items", "Magic ("), "Magic ("))
        val goals = page(vm, "objectives", "Rift Herald").map { it.text }
        assertTrue("the Rift Herald comes once: ${goals.filter { "Spawns" in it }}", goals.any { it.startsWith("Spawns once, at ") } && goals.none { "99:00" in it })
        assertTrue("the others come back", goals.any { "respawns every " in it })
    }
}
