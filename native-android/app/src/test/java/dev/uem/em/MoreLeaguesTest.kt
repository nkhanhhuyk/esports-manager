package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * National and regional leagues that came with a later version join a running career, once, when a season changes
 * ([WorldGen.joinLeagues]). UEM_MORE=<folder of a save "slot1"> plays a copy of an older career on (UEM_MORE_DAYS) and prints
 * what came.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MoreLeaguesTest {
    private fun tables(w: World, season: Int) = w.leagues.filter { it.since == season && it.until == 0 }

    /** Everything a league needs to be played: clubs with full teams, staff and second teams; no fault in the world. */
    private fun checkNew(w: World, season: Int, first: Int) {
        val new = w.leagues.filter { it.id >= first }
        for (l in new) {
            assertTrue("${l.name}: ${l.teamIds.size} clubs", l.teamIds.size >= 6)
            assertEquals("${l.name} starts with $season", season, l.since)
            // (A split takes its clubs on its first day.)
            assertTrue("${l.name} has a calendar", w.comps.any { it.season == season && it.leagueId == l.id && (it.teamIds.isEmpty() || it.teamIds.size == l.teamIds.size) })
            for (tid in l.teamIds) {
                val t = w.teams[tid]
                assertTrue("${t.name} plays in ${l.name}", t.active && t.leagueId == l.id && t.kind.isEmpty())
                if (t.parentId >= 0) continue
                assertTrue("${t.name} (${l.name}): ${t.roster.size} players", t.roster.count { !w.players[it].retired } >= Catalogue.get(t.titleId).teamSize)
                assertTrue("${t.name} has staff", t.staffIds.isNotEmpty())
                // (An amateur club that took a free place on the same day starts without one.)
                assertTrue("${t.name} has a second team", Academies.of(w, t) != null || "Promoted from the amateur circuit" in t.dataNote)
            }
        }
        val faults = Invariants.world(w).violations
        assertTrue("faults: ${faults.take(6)}", faults.isEmpty())
    }

    @Test
    fun leaguesJoinOnce() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "more", "M", Dates.day(2026, 11, 21), titles = listOf("lol", "hok"), regional = false, national = false)
        w.simDetail = "fast"
        assertEquals(0, w.moreLeagues)
        assertTrue("no French league yet", w.leagues.none { it.short == "LFL" })
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        w.userOrg = t1.orgId; Career.setupBoard(w)
        val first = w.leagues.size
        val handles = w.players.filter { it.real }.groupingBy { it.titleId + it.handle.lowercase() }.eachCount()
        while (w.season == 2027) Advance.day(w)
        assertEquals(1, w.moreLeagues)
        val lfl = w.leagues.first { it.short == "LFL" }
        assertEquals("FR", lfl.country); assertEquals("LEC", w.leagues[lfl.upperId].short)
        assertTrue("the LFL's real clubs", lfl.teamIds.count { w.teams[it].real } >= 8)
        val blue = w.teams.first { it.titleId == "lol" && it.name == "Karmine Corp Blue" && it.active }
        assertEquals("Karmine Corp's second team plays there", lfl.id, blue.leagueId)
        assertTrue("the LEC stays closed", Formats.proRel(w, w.leagues[lfl.upperId]) == false)
        assertTrue("a league for Honor of Kings' other regions", w.leagues.any { it.titleId == "hok" && it.id >= first })
        checkNew(w, 2028, first)
        // Nobody twice.
        val twice = w.players.filter { it.real }.groupBy { it.titleId + it.handle.lowercase() }.filter { it.value.size > (handles[it.key] ?: 1) }
        assertTrue("players twice: ${twice.keys.take(5)}", twice.isEmpty())
        assertTrue("the manager is told", w.inbox.any { it.subject == "New professional leagues from 2028" })
        // The new leagues play, and nothing comes a second time.
        val n = w.leagues.size
        repeat(75) { Advance.day(w) }
        assertTrue("the LFL has begun", w.comps.any { it.leagueId == lfl.id && it.status >= 1 && it.stages.any { s -> s.fixtureIds.any { f -> w.fixtures[f].done } } })
        WorldGen.joinLeagues(w).forEach { }
        assertEquals(n, w.leagues.size)
    }

    /** A new career has them all: nothing joins. */
    @Test
    fun aNewCareerNeedsNone() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "more-new", "M", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant", "cs2", "hok"))
        assertEquals(1, w.moreLeagues)
        // As if an earlier build had made it (the leagues are there, the note is not).
        w.moreLeagues = 0
        val before = w.leagues.map { it.name }
        WorldGen.joinLeagues(w).forEach { }
        assertEquals(before, w.leagues.map { it.name })
        assertEquals(1, w.moreLeagues)
    }

    @Test
    fun olderCareer() {
        val from = File(System.getenv("UEM_MORE") ?: return)
        TestData.init()
        val copy = File("build/more-save").apply { deleteRecursively(); mkdirs() }
        from.copyRecursively(copy, overwrite = true)
        val store = SaveStore(copy); BoxStore.store = store.pages()
        val w = store.load("slot1")
        Catalogue.applyCustom(w); dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source); PastPlaces.open(w)
        w.simDetail = "fast"
        println("MORE loaded ${Dates.format(w.day)} season ${w.season} leagues ${w.leagues.size} teams ${w.teams.size} players ${w.players.size} flag ${w.moreLeagues}")
        val first = w.leagues.size; val season = w.season; val players = w.players.size; val teams = w.teams.size
        val end = w.day + (System.getenv("UEM_MORE_DAYS")?.toInt() ?: 120)
        while (w.day < end) {
            Advance.day(w)
            if (w.season == season + 1 && w.moreLeagues == 1 && w.comps.isNotEmpty() && w.leagues.size > first && !told) {
                told = true
                println("MORE season ${w.season} ${Dates.format(w.day)}: leagues ${w.leagues.size} teams ${w.teams.size - teams} new, players ${w.players.size - players} new")
                for (l in w.leagues.drop(first)) println("MORE   ${l.titleId} ${l.short} ${l.name} region ${l.region} country '${l.country}' under ${w.leagues.getOrNull(l.upperId)?.short}: " +
                    l.teamIds.joinToString { id -> w.teams[id].let { t -> t.name + (if (t.real) "" else "*") + "(" + t.roster.count { w.players[it].real } + "/" + t.roster.size + (if (t.parentId >= 0) " 2nd" else "") + ")" } })
                for (m in w.inbox.filter { it.subject.startsWith("New professional leagues") }) println("MORE inbox ${m.body}")
                runCatching { checkNew(w, season + 1, first) }.onFailure { println("MORE FAULT ${it.message}") }.onSuccess { println("MORE checked") }
            }
        }
        val inv = Invariants.world(w).also { r -> Invariants.season(w, w.season, r = r) }
        println("MORE end ${Dates.format(w.day)} faults ${inv.violations.take(8)}")
    }
    private var told = false
}
