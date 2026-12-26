package dev.uem.em

import dev.uem.em.comp.*
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class OpenCoefficientTest {
    @Test fun independentLeagueCanBreakInThenKeepItsOwnResults() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "independent", "Cup", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val top = Formats.tier1(w, "lol")
        val lower = w.leagues.first { it.tier == 2 && !it.academy && it.teamIds.size >= 5 && it.upperId >= 0 }
        val field = Coefficients.field(w, "lol")
        assertTrue(lower in field)
        assertTrue(field.none { it.academy || it.until != 0 })
        val tf = Formats.of(w, "lol")
        val first = RegionReport.read(w, "lol")
        assertEquals(0, first.rows.first { it.league == lower.id }.places.sum())
        val budget = Formats.KEYS.indices.map { i -> first.rows.sumOf { it.places[i] } }
        lower.teamIds.forEach { w.teams[it].elo = 2900.0 }
        for (l in top) tf.coef["${w.season}:${l.id}"] = 10.0
        val preview = RegionReport.read(w, "lol")
        assertTrue(preview.rows.first { it.league == lower.id }.next.last() > 0)
        assertEquals(0.0, preview.rows.first { it.league == lower.id }.nextCoef, 0.0)
        assertTrue(preview.rows.any { it.next.sum() == 0 })
        fun plan() {
            w.season++
            w.day = Dates.day(w.season, 1, 1)
            Season.plan(w, w.season)
        }
        plan()
        val r = RegionReport.read(w, "lol")
        assertEquals(budget, Formats.KEYS.indices.map { i -> r.rows.sumOf { it.places[i] } })
        for (row in r.rows) assertEquals(preview.rows.single { it.league == row.league }.next, row.places)
        assertTrue(r.rows.first { it.league == lower.id }.link >= 0)
        val worlds = w.comps[r.events.last()]
        val pi = w.comps.firstOrNull { it.season == w.season && it.defKey == "lol:worlds:playin" }
        assertTrue(worlds.entrants.any { it.startsWith("circuit:${lower.id}:") } ||
            pi?.entrants?.any { it.startsWith("pseed:${worlds.id}:${lower.id}:") && it.split(':')[4].toInt() > 0 } == true)
        // Score a real entry route from a promoted league. The club can later move to another division.
        val tid = lower.teamIds.first()
        worlds.teamIds.add(tid)
        worlds.placements.add(tid)
        worlds.entries.add(QualEntry(tid, "circuit:${lower.id}:1"))
        worlds.status = 2
        val old = w.teams[tid].leagueId
        w.teams[tid].leagueId = lower.upperId
        assertEquals(lower.id, Season.winnerLeague(w, worlds))
        assertEquals(mapOf(lower.id to 4.5), Coefficients.season(w, "lol", w.season))
        w.teams[tid].leagueId = old
        tf.coef["${w.season}:${lower.id}"] = 50.0
        plan()
        val next = RegionReport.read(w, "lol")
        assertEquals(budget, Formats.KEYS.indices.map { i -> next.rows.sumOf { it.places[i] } })
        val best = next.rows.first()
        assertEquals(lower.id, best.league)
        assertTrue(best.places.all { it > 0 })
        val fs = w.comps[next.events[0]]
        for (c in w.comps.filter { it.season == w.season && it.split == 1 }) {
            c.placements.addAll(w.leagues[c.leagueId].teamIds)
            c.status = 2
        }
        val entrants = Progress.entrants(w, fs)!!.filter { it.status == "in" }
        assertEquals(best.places.first(), entrants.count { w.teams[it.teamId].leagueId == lower.id })
        assertEquals(budget.first(), entrants.map { it.teamId }.distinct().size)
        lower.until = w.season
        assertFalse(lower in Coefficients.field(w, "lol"))
    }
}
