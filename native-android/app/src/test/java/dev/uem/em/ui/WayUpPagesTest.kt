package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.FirstPro
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.mgmt.RoadToPro
import dev.uem.em.model.World
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An amateur club played all the way up: its road on the club page and at home, then its first professional season planned (mgmt.RoadToPro, mgmt.FirstPro). */
@OptIn(ExperimentalSerializationApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class WayUpPagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shown(text: String) = rule.onAllNodes(hasText(text, substring = true, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String) = rule.waitUntil(60_000) { rule.waitForIdle(); shown(text) }
    private fun tap(text: String) { rule.onAllNodes(hasText(text, substring = true, ignoreCase = true), useUnmergedTree = true)[0].performScrollTo().performClick(); rule.waitForIdle() }
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }

    @Test fun anAmateurClubGoesPro() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("way-up"), "W", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"; PastPlaces.open(w)
        val (si, ci) = Amateur.scenes(w, "lol").flatMap { si -> Amateur.active(w.amScenes[si]).map { si to it } }.first { (si, ci) -> AmateurJobs.open(w, si, ci) && w.amScenes[si].country == "KR" }
        val team = AmateurJobs.prepare(w, si, ci)!!
        Career.takeJob(w, team.orgId)
        val was = HashMap<Int, Triple<DoubleArray, Double, Double>>()
        fun strong() { for (id in team.roster) w.players[id].let { p ->
            was.getOrPut(id) { Triple(DoubleArray(p.attrs.size) { p.attrs[it].toDouble() }, p.ca, p.pa) }
            p.attrs.fill(99.0); p.attrVersion++; p.ca = 97.0; p.pa = 98.0; p.injuryUntil = 0 }; team.elo = 2400.0 }
        strong()

        val vm = GameVm(ApplicationProvider.getApplicationContext())
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        vm.setWorldForTest(w); vm.go(Screen.Team(team.id, TEAM_ROAD))
        rule.setContent { AppRoot(vm) {} }
        await("Road to pro"); await("Community Cup"); shot("road-club")
        page(Screen.Home); await("Road to pro"); shot("road-home")

        page(Screen.Market); rule.waitForIdle()
        while (w.day < Dates.day(2027, 9, 1)) { Advance.day(w); if (w.day % 9 == 0) strong() }
        page(Screen.Team(team.id, TEAM_ROAD)); await("points"); shot("road-club-autumn")
        page(Screen.Market); rule.waitForIdle()
        while (w.season == 2027) { Advance.day(w); if (w.day % 9 == 0) strong() }

        // Up: who won the place is known from the box scores, and the first season can be planned.
        assertTrue("${team.name} went up", !AmateurJobs.amateur(team) && team.leagueId >= 0); assertNull(RoadToPro.read(w, team))
        val up = FirstPro.open(w, team); assertNotNull("open in January: ${w.wentUp.map { it.season }}", up); up!!
        assertEquals(1, w.wentUp.size); assertTrue(up.amateur && up.counted && up.grant > 0); assertEquals(2028, up.season); assertEquals(team.leagueId, up.leagueId)
        assertTrue("the championship: ${w.comps[up.compId].name}", w.comps[up.compId].defKey.endsWith("amchamp") || w.comps[up.compId].name.contains("Promotion"))
        assertTrue(up.players.size >= 5); assertTrue(w.inbox.any { AmateurJobs.wroteUp(it) && it.day == up.day })
        // (They are ordinary amateurs again: nobody plays like that.)
        for ((id, x) in was) w.players[id].let { p -> for (i in p.attrs.indices) p.attrs[i] = x.first[i]; p.attrVersion++; p.ca = x.second; p.pa = x.third }
        team.elo = 1500.0
        for (p in w.players) Ambitions.of(w, p)
        val before = ProtoBuf.encodeToByteArray(World.serializer(), w)
        val v = FirstPro.read(w, team, up)
        assertArrayEquals("nothing changes", before, ProtoBuf.encodeToByteArray(World.serializer(), w))
        val keep = v.keep; val r = v.rebuild!!
        fun show(p: FirstPro.Plan) = "strength %.1f, place ${p.place}/${v.clubs}, wages %.0f, once %.0f, left %.0f: ".format(p.level, p.wages, p.once, p.left) + p.picks.joinToString { x -> "${w.players[x.player].handle} %.0f %s".format(x.level, if (x.from == -1) "own" else if (x.from == -2) "free %.0f+%.0f".format(x.wage, x.bonus) else "bought %.0f+%.0f".format(x.wage, x.fee)) }
        println("FIRSTPRO ${team.name}: grant ${up.grant}, bank ${v.balance}, income ${v.income}, running ${v.running}, free ${v.free}, bar ${v.bar.map { it.toInt() }}\n  keep ${show(keep)}\n  rebuild ${show(r)}")
        assertEquals(keep.picks.map { it.player }.toSet(), team.lineup.toSet())
        val new = r.picks.filter { it.from != -1 }
        assertTrue(new.isNotEmpty() && r.picks.map { it.player }.toSet().size == 5 && r.level > keep.level && r.place <= keep.place)
        val cost = new.sumOf { it.wage * v.months / 12 + it.fee + it.bonus }
        assertTrue("paid for: $cost of ${v.free}", cost <= v.free + 1 && r.left >= -1)
        for (x in new) { assertTrue(x.level > keep.picks[x.slot].level); assertEquals(x.from == -2, w.players[x.player].teamId < 0); assertTrue(w.players[x.player].roles.contains(dev.uem.em.titles.Catalogue.get("lol").lineup[x.slot])) }
        assertTrue(team.roster.size + new.size <= Deals.maxRoster("lol"))
        // Somebody held on to stays, somebody ruled out does not come back.
        val one = new[0]; val hold = keep.picks[one.slot].player
        FirstPro.read(w, team, up, held = setOf(hold)).rebuild?.let { assertEquals(hold, it.picks[one.slot].player) }
        FirstPro.read(w, team, up, no = setOf(one.player)).rebuild?.let { assertTrue(it.picks.none { x -> x.player == one.player }) }

        page(Screen.Home); await("First pro season"); shot("first-home")
        page(Screen.FirstPro(team.id)); await("Place by strength"); shot("first-pro")
        rule.onNode(hasTestTag("hold:$hold"), useUnmergedTree = true).performScrollTo().performClick(); rule.waitUntil(60_000) { rule.waitForIdle(); shown("Start again") }
        shot("first-pro-held")
        tap("Start again"); rule.waitUntil(60_000) { rule.waitForIdle(); !shown("Start again") && shown("Shortlist the new ones") }
        tap("Shortlist the new ones"); rule.runOnIdle { assertTrue(new.all { it.player in w.shortlist }) }

        // The offers it is made of: free agents sign for what it says, clubs sell at its price.
        val money = w.orgs[team.orgId].balance; var ok = 0
        for (x in new) {
            if (x.from == -2) { if (Market.offerContract(w, x.player, team.id, x.wage, 2).ok) ok++ }
            else { assertTrue(Market.bid(w, x.player, team.id, x.fee).ok) }
        }
        Advance.day(w)
        for (x in new) if (x.from >= 0) { val o = w.offers.last { it.playerId == x.player && it.fromTeam == team.id }; if (o.status == "accepted" && Market.completeTransfer(w, o, x.wage, 2).ok) ok++ }
        println("FIRSTPRO signed $ok of ${new.size}, money ${money} → ${w.orgs[team.orgId].balance}")
        assertTrue("$ok of ${new.size} came", ok >= new.size - 1)
        while (Dates.month(w.day) == 1) Advance.day(w)
        assertNull("the window is over", FirstPro.open(w, team))
    }
}
