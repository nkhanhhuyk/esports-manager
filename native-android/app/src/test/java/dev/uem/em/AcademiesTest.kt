package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every club of every game has a second team; MOBA top leagues' second teams play academy leagues, the others are development squads. */
class AcademiesTest {
    @Test
    fun everyClubHasAnAcademy() {
        TestData.init()
        val t0 = System.currentTimeMillis()
        val w = WorldGen.create(TestData.source, "acads", "A", Dates.day(2026, 11, 21))
        val ms = System.currentTimeMillis() - t0
        val clubs = w.teams.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() && it.kind.isEmpty() && it.leagueId >= 0 }
        val without = clubs.filter { Academies.of(w, it) == null }
        println("clubs ${clubs.size}, academies ${w.teams.count { it.parentId >= 0 }}, without ${without.size}; players ${w.players.size}, teams ${w.teams.size}; world built in $ms ms")
        for (id in w.titles) println("  $id: ${clubs.count { it.titleId == id }} clubs, ${w.teams.count { it.titleId == id && it.parentId >= 0 && it.leagueId >= 0 }} academies in a league")
        assertTrue("clubs without an academy: ${without.take(5).map { it.name }}", without.isEmpty())
        // A second-division club's second team plays no league; no academy plays in its parent's league.
        for (a in w.teams.filter { it.parentId >= 0 }) {
            val parent = w.teams[a.parentId]
            assertTrue("${a.name} in its parent's league", a.leagueId < 0 || a.leagueId != parent.leagueId)
            if (w.leagues.getOrNull(parent.leagueId)?.tier != 1) assertTrue("${a.name}: a second-division club's second team plays no league", a.leagueId < 0)
            assertTrue("${a.name} has a roster", a.roster.size >= dev.uem.em.titles.Catalogue.get(a.titleId).teamSize)
        }
        // LoL, MLBB, HoK and Wild Rift: every top-league club's second team plays (an academy league or a Challengers division).
        for (a in w.teams.filter { it.parentId >= 0 && it.titleId in dev.uem.em.mgmt.Academies.LEAGUE_TITLES }) {
            if (w.leagues.getOrNull(w.teams[a.parentId].leagueId)?.tier == 1) assertTrue("${a.name} plays a league", a.leagueId >= 0)
        }
    }

    /** A club relegated into the lower league its academy plays in (as the Challengers division): the academy leaves it. */
    @Test
    fun parentRelegatedIntoItsAcademysDivision() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "acadrel", "A", Dates.day(2026, 11, 21))
        val lower = w.leagues.first { it.titleId == "lol" && it.tier == 2 && !it.academy && it.upperId >= 0 && it.teamIds.isNotEmpty() }
        val upper = w.leagues[lower.upperId]
        val parent = upper.teamIds.map { w.teams[it] }.first { Academies.of(w, it) != null }
        val acad = Academies.of(w, parent)!!
        // The academy plays the lower league as its parent's Challengers division.
        w.leagues.getOrNull(acad.leagueId)?.teamIds?.remove(acad.id)
        acad.leagueId = lower.id; lower.teamIds.add(acad.id)
        Academies.ensureLeagues(w)
        assertTrue("an academy may play its parent's Challengers division", acad.leagueId == lower.id)
        // The parent is relegated into that league.
        dev.uem.em.comp.Season.moveTeam(w, parent, lower)
        Academies.ensureLeagues(w)
        assertTrue("${acad.name} still in ${lower.short} with its parent", acad.leagueId != lower.id && acad.id !in lower.teamIds)
        val bad = dev.uem.em.comp.Invariants.world(w).violations.filter { "parent's league" in it }
        assertTrue(bad.toString(), bad.isEmpty())
    }
}
