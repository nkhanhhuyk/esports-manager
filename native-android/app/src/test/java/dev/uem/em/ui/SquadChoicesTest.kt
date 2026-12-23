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
import dev.uem.em.mgmt.Social
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h920dp-port-xhdpi")
class SquadChoicesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun simpleChoicesAndRumourLinks() {
        TestData.init()
        val w=World("choices","Team",Dates.day(2028,6,5),2028,listOf("lol"))
        repeat(2) {
            w.teams.add(Team(it,it,"lol","Club$it","C$it","KR"))
            w.orgs.add(Org(it,"Club$it","C$it","KR","KR",teams=mutableListOf(it)))
        }
        w.userOrg=0
        val team = w.teams.first()
        val p=Player(0,"A","B","13",0,"KR","lol",listOf(Catalogue.get("lol").lineup.first()),dev.uem.em.model.Skills(DoubleArray(86){60.0}),DoubleArray(3))
        w.players.add(p)
        p.teamId=0
        team.roster.add(0)
        team.lineup.add(0)
        w.offers.add(Offer(1,w.day,0,1,0,"bid",800.0,0.0,2))
        val post=Social.rumours(w,"lol",emptySet()).first()
        val vm=GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val old=Links.go
        var opened: Screen?=null
        try {
            Links.go={opened=it}
            rule.setContent {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Leaders(vm,w,team)
                    RoleTraining(vm,w,p)
                    TransferRumour(w,post)
                }
            }
            fun tap(label:String) = rule.onNodeWithText(label,ignoreCase=true).performScrollTo().performClick()
            tap("Change position")
            tap("Start training")
            rule.runOnIdle { assertTrue(p.path!!.target.isNotEmpty()) }
            tap("Cancel position change")
            rule.runOnIdle { assertEquals("",p.path!!.target) }
            tap("Captain · 13 · Auto")
            rule.runOnIdle { assertEquals(Screen.Player(0),opened) }
            tap("Linked with · Club1")
            rule.runOnIdle { assertEquals(Screen.Team(1),opened) }
            tap("13")
            rule.runOnIdle { assertEquals(Screen.Player(0),opened) }
        } finally { Links.go=old }
    }
}
