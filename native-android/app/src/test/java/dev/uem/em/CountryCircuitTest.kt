package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Countries no league of a game covers send two community clubs each to their continent's Amateur Circuit: clubs of
 * their own players, every season, played to the end. Prints the cost in players and memory.
 *
 * Since 22 Dec 2026 a new world has a professional league for every region in every game (RegionalLeaguesTest), so the
 * test makes one without the generated regional leagues: what a save from before that day looks like.
 */
class CountryCircuitTest {
    private fun live(): Long { repeat(3) { System.gc(); Thread.sleep(100) }; val rt = Runtime.getRuntime(); return rt.totalMemory() - rt.freeMemory() }

    @Test
    fun everyUncoveredCountrySendsTwoClubs() {
        TestData.init(); BoxStore.clear()
        val titles = (System.getenv("UEM_COUNTRY_TITLES") ?: "lol,valorant,dota2").split(',')
        val w = WorldGen.create(TestData.source, "country-clubs", "K", Dates.day(2026, 11, 21), titles = titles, regional = false)
        w.simDetail = "fast"
        val p0 = w.players.size; val t0 = w.teams.size
        val h0 = live()
        Circuits.ensure(w)
        val p1 = w.players.size
        val h1 = live()
        Circuits.ensureCountries(w)
        val h2 = live()
        val clubs = w.teams.filter { it.kind == Circuits.COUNTRY }
        val out = StringBuilder("players $p0 → $p1 (amateur circuits) → ${w.players.size} (country clubs); teams $t0 → ${w.teams.size}; heap +%.1f MB amateur, +%.1f MB country clubs\n".format((h1 - h0) / 1048576.0, (h2 - h1) / 1048576.0))
        for (id in titles) {
            val unc = Circuits.uncovered(w, id)
            val mine = clubs.filter { it.titleId == id }
            out.appendLine("$id: ${unc.size} countries without a league, ${mine.size} clubs; by continent ${mine.groupBy { GameData.continentOf(Amateur.home(w, it)) }.mapValues { it.value.size }}")
            assertEquals("$id: two clubs a country", unc.size * 2, mine.size)
            for (c in unc) assertEquals("${c.name} ($id)", 2, mine.count { Amateur.home(w, it) == c.code })
        }
        assertTrue("VALORANT's leagues cover every region", clubs.none { it.titleId == "valorant" } || "valorant" !in titles)
        // Their own country's players, a full lineup each.
        for (team in clubs) {
            val size = dev.uem.em.titles.Catalogue.get(team.titleId).teamSize
            assertTrue("${team.name} roster", team.roster.size >= size)
            assertTrue("${team.name} own players", team.roster.all { w.players[it].nat == Amateur.home(w, team) })
        }
        out.appendLine("e.g. " + clubs.take(6).joinToString { "${it.name} (${it.roster.joinToString("/") { pid -> w.players[pid].let { p -> "${p.first} '${p.handle}' ${p.last}" } }})" })
        // Again: nothing more (once only).
        Circuits.ensureCountries(w)
        assertEquals(clubs.size, w.teams.count { it.kind == Circuits.COUNTRY })
        // A season: every continental circuit is played to the end.
        val started = System.nanoTime()
        val s0 = w.season
        while (w.season == s0) Advance.run(w, 7)
        val secs = (System.nanoTime() - started) / 1e9
        val events = w.comps.filter { it.season == s0 && it.entrants.any { r -> r.startsWith("country:") } }
        out.appendLine("season $s0 in %.0f s; continental events ${events.size}:".format(secs))
        for (c in events) out.appendLine("  ${c.name}: ${c.teamIds.size} teams (planned ${c.plannedTeams}), done ${c.done}, champion ${c.placements.firstOrNull()?.let { w.teams[it].name }}")
        println(out)
        assertTrue("continental circuits planned", events.isNotEmpty())
        assertTrue("all played: ${events.filter { !it.done }.map { it.name }}", events.all { it.done && it.placements.isNotEmpty() })
        assertTrue("planned counts hold", events.all { it.teamIds.size == it.plannedTeams })
    }
}
