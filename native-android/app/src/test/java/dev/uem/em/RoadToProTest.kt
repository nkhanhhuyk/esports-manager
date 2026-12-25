package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.RoadToPro
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The road to pro (see mgmt.RoadToPro): what it says is what happens, for a club of a region with a league and for one of a country without. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoadToProTest {
    private fun world(seed: String, titleId: String): World {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        return WorldGen.create(TestData.source, TestData.seed(seed), "R", Dates.day(2026, 11, 21), titles = listOf(titleId)).also { it.simDetail = "fast"; dev.uem.em.mgmt.PastPlaces.open(it) }
    }

    /** Runs a club, with players far better than their league: they win what they play. */
    private fun run(w: World, si: Int, ci: Int): Team {
        val team = AmateurJobs.prepare(w, si, ci)!!
        Career.takeJob(w, team.orgId)
        strong(w, team)
        return team
    }
    private fun strong(w: World, team: Team) { for (id in team.roster) w.players[id].let { p -> p.attrs.fill(99.0); p.attrVersion++; p.ca = 97.0; p.pa = 98.0; p.injuryUntil = 0; p.contractEnd = w.season + 3 }; team.elo = 2400.0 }

    @Test fun upThroughTheRegionsChampionship() {
        val w = world("road-circuit", "lol")
        val (si, ci) = Amateur.scenes(w, "lol").flatMap { si -> Amateur.active(w.amScenes[si]).map { si to it } }.first { (si, ci) ->
            AmateurJobs.open(w, si, ci) && w.amScenes[si].country == "KR" }
        val team = run(w, si, ci)
        val start = RoadToPro.read(w, si, ci)!!
        assertEquals(2027, start.season); assertNotNull(start.upper); assertFalse(start.closed); assertFalse(start.gone)
        assertEquals("four cups and the championship", 5 + (if (start.series) 1 else 0), start.steps.size)
        assertTrue(start.steps.all { it.state == RoadToPro.State.NEXT }); assertTrue("the first cup is next", start.next!!.name.contains("Winter"))
        assertEquals("in order", start.steps.map { it.day }.sorted(), start.steps.map { it.day })
        assertTrue("Korea has its league", start.national.own != null && !start.national.possible)
        var now = 0; var said: RoadToPro.Road? = null
        while (w.season == 2027) {
            Advance.day(w); if (w.day % 9 == 0) strong(w, team)
            val r = RoadToPro.read(w, team) ?: break
            if (r.season != 2027) break
            said = r
            r.steps.filter { it.state == RoadToPro.State.NOW }.forEach { s -> now++; assertTrue("${s.name}: ${s.left}", s.left >= 0 && s.comp >= 0 && team.id in w.comps[s.comp].teamIds) }
            for (s in r.steps) if (s.comp >= 0 && w.comps[s.comp].done && team.id in w.comps[s.comp].teamIds) assertTrue("${s.name} is behind the club: ${s.state}", s.state == RoadToPro.State.DONE || s.must)
        }
        val r = said!!
        println("ROAD circuit ${team.name}: " + r.steps.joinToString(" | ") { "${it.name} ${it.state} ${it.stands}" } + " → ${r.to?.name} series ${r.series}")
        assertTrue("events were under way", now > 0)
        assertTrue("points count", r.points.first().team == team.id && r.points.first().points > 0)
        val won = r.steps.last().state == RoadToPro.State.DONE
        assertEquals("all done or gone", won, r.steps.filter { it.must }.all { it.state == RoadToPro.State.DONE }); assertEquals(!won, r.gone)
        while (w.season == 2027) Advance.day(w)
        if (won) { assertEquals("where the road led", (r.to ?: r.upper)!!.id, team.leagueId); assertNull("a professional club has no road to pro", RoadToPro.read(w, team)) }
        else assertTrue("still amateur", AmateurJobs.amateur(team))
        assertTrue("${team.name} won its way", won)
    }

    @Test fun upThroughTheWorldFinals() {
        val w = world("road-world", "lol")
        val (si, ci) = Amateur.scenes(w, "lol").flatMap { si -> Amateur.active(w.amScenes[si]).filter { w.amScenes[si].clubs[it].div == 0 }.map { si to it } }
            .first { (si, ci) -> AmateurJobs.open(w, si, ci) && RoadToPro.read(w, si, ci)!!.upper == null }
        val team = run(w, si, ci)
        val start = RoadToPro.read(w, si, ci)!!
        assertNull(start.upper); assertNotNull("a league to join", start.to); assertEquals(3, start.steps.size); assertTrue(start.points.isEmpty())
        assertTrue(start.steps[0].name.contains("Amateur League")); assertTrue(start.steps[2].name.contains("World Amateur Finals"))
        var league = false; var said: RoadToPro.Road? = null
        while (w.season == 2027) {
            Advance.day(w); if (w.day % 9 == 0) strong(w, team)
            val r = RoadToPro.read(w, team) ?: break
            if (r.season != 2027) break
            said = r
            if (r.steps[0].state == RoadToPro.State.NOW) { league = true; assertTrue(r.steps[0].left in 0..18 && r.steps[0].stands.contains(" of ")) }
        }
        val r = said!!
        println("ROAD world ${team.name}: " + r.steps.joinToString(" | ") { "${it.name} ${it.state} ${it.stands}" } + " → ${r.to?.name}")
        assertTrue(league)
        val won = r.steps.all { it.state == RoadToPro.State.DONE }
        while (w.season == 2027) Advance.day(w)
        assertTrue("${team.name} won its way: ${r.steps.map { it.state }}", won)
        assertEquals("where the road led", r.to!!.id, team.leagueId)
    }

    /** The sentence of the takeover dialog fits every scene of every game, and closed leagues are not sold as open. */
    @Test fun everySceneHasAWay() {
        for (id in listOf("lol", "valorant", "mlbb", "dota2")) {
            val w = world("road-all", id)
            for (si in Amateur.scenes(w, id)) {
                val s = w.amScenes[si]; val text = RoadToPro.sentence(w, si)
                val ci = Amateur.active(s).firstOrNull() ?: continue
                val r = RoadToPro.read(w, si, ci) ?: continue
                assertTrue(text.endsWith("."))
                assertEquals("$id ${s.country}", r.to == null && r.upper != null && !r.series, text.contains("takes nobody up"))
                if (r.upper == null) assertTrue(text.contains("World Amateur Finals")) else assertTrue(r.closed || text.contains("Amateur Championship"))
                if (r.series) assertTrue(Formats.proRel(w, r.upper!!) != false)
                assertTrue(r.steps.isNotEmpty() && r.steps.zipWithNext().all { (a, b) -> a.day <= b.day })
            }
            assertTrue(Amateur.scenes(w, id).isNotEmpty())
            println("ROAD $id: ${Amateur.scenes(w, id).size} scenes, ways: " + Amateur.scenes(w, id).mapNotNull { si -> Amateur.active(w.amScenes[si]).firstOrNull()?.let { RoadToPro.read(w, si, it) } }.groupingBy { if (it.upper == null) "world" else if (it.series) "series" else if (it.closed) "closed" else "league" }.eachCount())
        }
        assertTrue(Season.endDay(2027) > 0)
    }
}
