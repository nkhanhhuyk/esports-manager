package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.SeasonLine
import dev.uem.em.recordedClub
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h1200dp-port-xhdpi")
class AmateurAlumniPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun aLightTeamHasPastRostersAndALinkedGraduate() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "graduate", "Graduate", Dates.day(2026, 11, 21), titles = listOf("lol"))
        Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w)
        val senior = w.teams.first { it.name == "T1" && it.active && it.parentId < 0 }
        w.userOrg = senior.orgId; Career.setupBoard(w)
        val p = w.players[senior.roster.first()]
        val si = Amateur.scene(w, "lol", "KR")
        val ci = w.amScenes[si].clubs.indices.first { w.amScenes[si].clubs[it].teamId < 0 }
        val team = Amateur.clubRecord(w, si, ci)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        BoxStore.store = null
        val year = w.season - 1
        recordedClub(w, team, ci, si, year, p)
        p.stats.add(SeasonLine(w.season, "lol", senior.id, gp = 13))
        vm.tab(Screen.Team(team.id, 6))
        rule.setContent { AppRoot(vm) {} }
        fun await(label: String) = rule.waitUntil(45_000) {
            rule.onAllNodes(hasText(label, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        await("Season $year")
        await(p.handle)
        rule.onNodeWithTag("tab:Notable players", useUnmergedTree = true).performScrollTo().performClick()
        await("13 pro games")
        rule.onAllNodes(hasText(p.handle), useUnmergedTree = true)[0].performScrollTo().performClick()
        rule.runOnIdle { assertEquals(Screen.Player(p.id), vm.screen) }
    }
}
