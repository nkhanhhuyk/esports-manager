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
        assertEquals(listOf(0, 0, 0), first.rows.first { it.league == lower.id }.places.take(3))
        val budget = Formats.KEYS.indices.map { i -> first.rows.sumOf { it.places[i] } }
        lower.teamIds.forEach { w.teams[it].elo = 2900.0 }
        for (l in top) tf.coef["${w.season}:${l.id}"] = 10.0
        val preview = RegionReport.read(w, "lol")
        assertTrue(preview.rows.first { it.league == lower.id }.next[2] > 0)
        assertEquals(0.0, preview.rows.first { it.league == lower.id }.nextCoef, 0.0)
        assertTrue(preview.rows.any { it.next.take(3).sum() == 0 && it.next[3] > 0 })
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
        val worlds = w.comps[r.events[2]]
        val pi = w.comps.firstOrNull { it.season == w.season && it.defKey == "lol:worlds:playin" }
        assertTrue(worlds.entrants.any { it.startsWith("circuit:${lower.id}:") } ||
            pi?.entrants?.any { it.startsWith("pseed:${worlds.id}:${lower.id}:") && it.split(':')[4].toInt() > 0 } == true)
        // Its clubs can follow their race to Worlds, and a league left without a place is told how it could still get one.
        assertTrue(lower in Race.below(w, "lol", w.season))
        assertTrue(Race.league(w, lower, w.season).let { it.isNotEmpty() && it.none { row -> row.status == "No Worlds route" || row.status == "No place yet" } })
        val out = top.last()
        val main = worlds.entrants; val playIn = pi?.entrants
        worlds.entrants = main.filterNot { it.startsWith("circuit:${out.id}:") }
        pi?.let { it.entrants = it.entrants.filterNot { r -> r.startsWith("pseed:${worlds.id}:${out.id}:") } }
        assertTrue(Race.league(w, out, w.season).all { it.status == "No Worlds route" && it.good == false })
        worlds.entrants = worlds.entrants + "circuit:${out.id}:0"
        val rows = Race.league(w, out, w.season)
        assertTrue(rows.isNotEmpty() && rows.all { it.status == "No place yet" && "has no place of its own" in it.detail && "would earn it one" in it.detail && it.good == null })
        worlds.entrants = main; pi?.let { it.entrants = playIn!! }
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
        assertTrue(best.places.take(3).all { it > 0 })
        val fs = w.comps[next.events[0]]
        for (c in w.comps.filter { it.season == w.season && it.split == 1 }) {
            c.placements.addAll(w.leagues[c.leagueId].teamIds)
            c.status = 2
        }
        // The top finisher is an academy side in a mixed league. The place passes down.
        w.teams[lower.teamIds.first()].parentId = top.first().teamIds.first()
        val entrants = Progress.entrants(w, fs)!!.filter { it.status == "in" }
        assertFalse(entrants.any { it.teamId == lower.teamIds.first() })
        assertEquals(best.places.first(), entrants.count { w.teams[it.teamId].leagueId == lower.id })
        assertEquals(budget.first(), entrants.map { it.teamId }.distinct().size)
        lower.until = w.season
        assertFalse(lower in Coefficients.field(w, "lol"))
    }

    @Test fun aNewProfessionalLeagueCanTakeRealSlotsInEveryCalendar() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "all-paths", "Clubs", Dates.day(2026, 11, 21))
        val newcomers = w.titles.associateWith { title ->
            val top = Formats.tier1(w, title)
            val host = top.first()
            val l = League(w.leagues.size, title, host.region, 2, "New $title", "N-$title", upperId = host.id, since = w.season + 1)
            w.leagues.add(l)
            repeat(8) { k ->
                val club = Team(w.teams.size, w.teams[host.teamIds.first()].orgId, title, "New $title $k", "N$k", host.region, l.id, elo = 2200.0)
                w.teams.add(club)
                l.teamIds.add(club.id)
            }
            val format = Formats.of(w, title)
            for (league in top) format.coef["${w.season}:${league.id}"] = 6.0
            l
        }
        w.season++
        w.day = Dates.day(w.season, 1, 1)
        Season.plan(w, w.season)
        for (title in w.titles) {
            val l = newcomers.getValue(title)
            val row = RegionReport.read(w, title).rows.single { it.league == l.id }
            assertEquals("$title no fabricated history", 0.0, row.coef, 0.0)
            assertTrue("$title has a domestic link", row.link >= 0)
            assertTrue("$title zero-point entry route ${row.places}", row.places.take(3).sum() > 0)
            val events = w.comps.filter { it.season == w.season && it.titleId == title && Coefficients.weight(it) != null }
            val earned = events.flatMap { it.entrants }.any { rule ->
                val parts = rule.split(':')
                when (parts[0]) {
                    "top", "qual" -> w.comps[parts[1].toInt()].let { it.leagueId == l.id || it.defKey == "$title:worlds:rq:L${l.id}" }
                    "points", "circuit" -> parts[1].removePrefix("L") == l.id.toString()
                    "invite" -> parts[2] == "L${l.id}"
                    "pseed" -> parts[2] == l.id.toString() && parts[4].toInt() > 0
                    else -> false
                }
            }
            assertTrue("$title places have actual routes", earned)
        }
    }
}
