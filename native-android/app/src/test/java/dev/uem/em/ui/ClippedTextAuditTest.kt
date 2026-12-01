package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Audit for cut-off text on a phone-width screen: every screen and every player and team tab is drawn and each
 * text is checked — a text that does not fit and is clipped (not ended with "…" on purpose) is a cut-off
 * number or word like the "2028-203" season column. Lists them all in build/clipped.txt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xxhdpi")
class ClippedTextAuditTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun clipped(): List<String> {
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(200); rule.waitForIdle()
        val nodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false)
        val out = ArrayList<String>()
        for (n in nodes) {
            val results = ArrayList<TextLayoutResult>()
            runCatching { n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) }
            for (r in results) if (r.hasVisualOverflow && r.layoutInput.overflow == TextOverflow.Clip && r.layoutInput.text.text.isNotBlank()) out.add(r.layoutInput.text.text.take(60))
        }
        return out
    }

    @Test
    fun noClippedText() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "clip", "Clip", Dates.day(2026, 11, 21))
        val t1 = w.teams.first { it.name == "T1" }
        w.userOrg = t1.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        Advance.run(w, 60)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        FitWidths.enabled = System.getenv("UEM_NOFIT") == null
        val found = LinkedHashMap<String, MutableSet<String>>()
        val unsettled = ArrayList<String>()
        fun idleOk(): Boolean = runCatching { rule.waitForIdle() }.isSuccess
        fun audit(name: String) {
            val w0 = FitWidths.writes
            try { val c = clipped(); if (c.isNotEmpty()) found.getOrPut(name) { LinkedHashSet() }.addAll(c); System.err.println("AUDIT $name ok, widenings ${FitWidths.writes - w0}") }
            catch (e: Throwable) { if (e.javaClass.simpleName.contains("NotIdle") || e.message?.contains("idle") == true) { unsettled.add(name); System.err.println("AUDIT $name NOT IDLE, widenings ${FitWidths.writes - w0}") } else throw e }
        }
        fun go(s: Screen) { rule.runOnUiThread { vm.go(s) }; idleOk() }
        fun tabs(prefix: String, names: List<String>) {
            for (t in names) {
                // Only the tab chip itself (tagged "tab:<name>"), never a button with the same words.
                val n = runCatching { rule.onAllNodesWithTag("tab:$t", useUnmergedTree = true).fetchSemanticsNodes().size }.getOrDefault(-1)
                if (n == 0) continue
                if (n < 0) { unsettled.add("$prefix (before $t)"); System.err.println("AUDIT $prefix before $t NOT IDLE"); return }
                runCatching { rule.onAllNodesWithTag("tab:$t", useUnmergedTree = true)[0].performClick() }
                audit("$prefix / $t")
            }
        }
        val comp = w.comps.first { it.leagueId == t1.leagueId && it.season == w.season }
        val faker = w.players.first { it.handle == "Faker" }
        val screens = listOf("Home" to Screen.Home, "Competition" to Screen.Comp(comp.id), "Squad" to Screen.Squad, "Market" to Screen.Market, "Finances" to Screen.Finances,
            "Stats" to Screen.Stats, "Schedule" to Screen.Schedule, "History" to Screen.History, "World" to Screen.World, "Teams" to Screen.Teams, "Players" to Screen.Players, "Comps" to Screen.Comps)
        for ((n, s) in screens) { go(s); audit(n) }
        go(Screen.Player(faker.id)); tabs("Player", listOf("Overview", "Attributes", "Proficiencies", "Career", "Statistics", "Contract", "Development", "History", "Awards", "Ratings by year"))
        go(Screen.Team(t1.id)); tabs("Team", listOf("Roster", "Schedule & Results", "Statistics", "Staff", "Training & scrims", "History", "Past rosters", "Transfer history", "Organisation", "Registration", "Development"))
        go(Screen.Comp(comp.id)); tabs("Competition", listOf("Standings", "Matches", "Player stats", "Placements & prizes", "Teams", "History"))
        go(Screen.Market); tabs("Market", listOf("Free agents", "Transfer list", "Shortlist", "Player search", "Offers", "Transfer history"))
        go(Screen.Squad); tabs("Squad", listOf("Lineup", "Tactics", "Training", "Staff", "Contracts"))
        go(Screen.Stats); tabs("Stats", listOf("Leaderboards", "Records", "Head-to-head", "Season"))
        val text = found.entries.joinToString("\n") { (k, v) -> "$k: " + v.joinToString(" | ") } + (if (unsettled.isNotEmpty()) "\nNEVER SETTLED: " + unsettled.joinToString() else "")
        File("build/clipped.txt").writeText(text.ifBlank { "none" })
        println("CLIPPED TEXT:\n" + text.ifBlank { "none" })
        val total = found.values.sumOf { it.size }
        assertTrue("cut-off text found ($total):\n$text", total == 0 && unsettled.isEmpty())
    }
}
