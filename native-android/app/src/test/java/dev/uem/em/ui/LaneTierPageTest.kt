package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Patches
import dev.uem.em.mgmt.TierList
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.LaneFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The tier lists by position hold every hero of the game (the owner, 23 Dec 2026), those nobody should play there in the
 * tier "Unplayable", and a hero's sheet says which patch or role meta opened a position to it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h3000dp-port-xxhdpi")
class LaneTierPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun texts() = rule.onAllNodes(SemanticsMatcher("a text") { it.config.getOrNull(SemanticsProperties.Text) != null }, useUnmergedTree = true).fetchSemanticsNodes()
        .map { n -> n.config[SemanticsProperties.Text].joinToString("") { it.text } }

    private fun waitFor(what: String, ok: (List<String>) -> Boolean) {
        try { rule.waitUntil(20_000) { ok(texts()) } } catch (e: Throwable) { throw AssertionError("$what: " + texts().joinToString(" | ").take(1500), e) }
    }

    @Test
    fun everyPositionListsEveryHero() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "lane-page", "L", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val t = Catalogue.get("lol")
        val rng = Rng.of("lane-page")
        repeat(4) { w.day++; Patches.make(w, t, "medium", rng) }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        w.spectator = true
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Tiers) }
        rule.waitForIdle()
        var guests = 0
        for (role in t.lineupRoles) {
            waitFor("the page of the tier lists") { role.name in it }
            // (The items below have a tab "Support" too: the position's comes first.)
            rule.onAllNodes(SemanticsMatcher("the tab ${role.name}") { it.config.getOrNull(SemanticsProperties.TestTag) == "tab:${role.name}" }, useUnmergedTree = true)[0].performScrollTo().performClick()
            rule.waitForIdle()
            val rows = TierList.characters(w, t, role)
            val out = rows.first { it.first == TierList.UNPLAYABLE }.second; val away = rows.take(5).flatMap { it.second }.filter { it.away }
            waitFor("the ${out.size} heroes nobody should play as ${role.name}") { l -> TierList.UNPLAYABLE in l && "${out.size}" in l && l.count { it == "off-role" } == away.size }
            val names = texts().toSet()
            assertEquals("${role.name}: every hero is on the page", emptyList<String>(), t.characters.map { it.name }.filter { it !in names })
            guests += away.size
        }
        assertTrue("some heroes are played away from home", guests > 0)
        // The sheet of a hero that a patch opened a position to.
        val lanes = LaneFit.now(w, t)
        val (hero, role) = t.lineupRoles.firstNotNullOf { r -> lanes.guests(r).firstOrNull { lanes.guest(it, r)!!.meta.isEmpty() }?.let { it to r } }
        rule.runOnIdle { Sheets.openChar(hero.id) }
        waitFor("${hero.name}'s tier as ${role.name}") { l -> l.any { it == "Tier as ${role.name}" } && l.any { it.startsWith("Off-role: opened by patch ") } && l.any { it.startsWith("Unplayable on this patch: ") } }
    }
}
