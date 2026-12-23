package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.ChampionshipSkins
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-xhdpi")
class ClubReportsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun populatedReportsAndNumericHandle() {
        TestData.init()
        Pics.init(TestData.source)
        val w = World("clubs", "Clubs", Dates.day(2027,1,2), 2027, listOf("lol"))
        val t = Catalogue.get("lol")
        val team = Team(0, 0, t.id, "Team Zero", "TZ", "KR")
        w.teams.add(team)
        w.teams.add(Team(1, 1, t.id, "Team One", "TO", "KR"))
        w.orgs.add(Org(0, team.name, team.short, "KR", "KR", teams = mutableListOf(0)))
        val lines = t.lineupRoles.mapIndexed { i, role ->
            val p = Player(i, "A", "B", if (i == 0) "13" else "P$i", 0, "KR", t.id,
                listOf(role.id), dev.uem.em.model.Skills(86), DoubleArray(3))
            val pick = t.characters.first { it.fits(role) }
            p.profChar[pick.id] = 90.0
            w.players.add(p)
            team.lineup.add(i)
            team.roster.add(i)
            Line(i, 0, role.id, pick.id, s = DoubleArray(t.stats.size))
        }
        val c = Competition(0, "Final", "F", t.id, 2027, CompTier.WORLDS, entrants = emptyList(),
            stages = ArrayList(), status = 2, placements = mutableListOf(0), defKey = "lol:worlds")
        c.pstats[0] = CompStats(0, gp = 1)
        w.comps.add(c)
        ChampionshipSkins.launch(w, c)
        w.comps.add(Competition(1, "League", "L", t.id, 2027, CompTier.LEAGUE, entrants = emptyList(),
            stages = ArrayList(), fearlessMode = "hard"))
        w.patches.add(PatchRec(t.id, "Patch 2", w.day, "major", emptyList(), mapOf(lines.first().charId to 3.0)))
        w.fixtures.add(Fixture(0, 0, 0, t.id, w.day, 0, 1, 1, done = true, scoreA = 1))
        val next = Fixture(1, 1, 0, t.id, w.day + 1, 0, 1, 5)
        w.fixtures.add(next)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val oldGo = Links.go
        val online = Pics.online
        val recent = BoxStore.unpaged()
        var opened: Screen? = null
        try {
            Pics.online = false
            Links.go = { opened = it }
            BoxStore.put(w, MatchRecord(0, w.day, listOf(GameRecord(0, 900, "", lines = lines))))
            rule.setContent {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PatchImpactCard(vm, w, listOf(team))
                    PrepDepth(w, next, 0, 1)
                    PartnershipCard(vm, w, team, 2027)
                    ChampionshipCard(vm, w, team = 0)
                }
            }
            for (label in listOf("+3.0", "Short by 4", "Retained games · 1", "Mid + jungle", "Bundles sold")) {
                rule.waitUntil(30_000) {
                    rule.onAllNodesWithText(label, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
                }
            }
            val skin = c.skinLine!!.designs.single()
            rule.onNodeWithText("13 · ${skin.name}").performScrollTo().performClick()
            rule.runOnIdle { assertEquals(Screen.Player(0), opened) }
        } finally {
            Links.go = oldGo
            Pics.online = online
            BoxStore.clear()
            BoxStore.restore(recent)
        }
    }
}
