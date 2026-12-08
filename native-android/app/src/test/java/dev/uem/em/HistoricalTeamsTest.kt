package dev.uem.em

import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.HistoricalTeams
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.PastRosters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The history database's teams: clubs' earlier names (renamed or sold teams) and the career records' teams join as
 * separate dormant teams, each name once, with their real rosters of those years; older saves get them once.
 */
class HistoricalTeamsTest {
    @Test
    fun earlierNamesAndCareerTeams() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "hist-teams", "H", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant", "cs2"))
        val added = w.teams.filter { it.dataNote.startsWith("Historical team: the club's name") || it.dataNote.startsWith("Real team from the players' career records") }
        val out = StringBuilder("added ${added.size}: " + added.groupBy { it.titleId }.mapValues { it.value.size } + "\n")
        for (t in added.filter { it.titleId == "lol" }.take(400)) out.appendLine("  ${t.name} [${t.region}] — ${t.dataNote} — past roster years ${PastRosters.of(t.titleId, t.name).map { it.year }}")
        // Dormant teams a league could bring back, by tier-1 league.
        for (l in w.leagues.filter { it.tier == 1 && it.until == 0 && it.titleId == "lol" }) out.appendLine("${l.short}: dormant ${Leagues.dormant(w, l).size}")
        println(out)
        val lol = added.filter { it.titleId == "lol" }
        assertTrue("many LoL historical teams added (${lol.size})", lol.size >= 60)
        for (name in listOf("Samsung Galaxy", "Longzhu Gaming", "DAMWON Gaming")) assertTrue("$name is a team", lol.any { it.name == name })
        // A sponsor's name dropped is the club itself, not a team of its own.
        for (name in listOf("Cloud9", "DRX", "Gen.G")) assertTrue("$name is not a separate team", lol.none { it.name == name })
        // Second sides stay out.
        assertTrue("no second teams", added.none { Regex("(?i)\\b(academy|rookies|prime|potential)\\b").containsMatchIn(it.name) })
        // Each name once per game.
        for ((title, ts) in w.teams.groupBy { it.titleId }) {
            val dup = ts.groupBy { Careers.norm(Leagues.baseName(it.name)) }.filter { it.value.size > 1 && it.value.count { t -> t in added } > 0 }
            assertTrue("$title duplicates: ${dup.keys}", dup.isEmpty())
        }
        // Real rosters of the years under the earlier name.
        val sg = PastRosters.of("lol", "Samsung Galaxy")
        assertTrue("Samsung Galaxy rosters: ${sg.map { it.year }}", sg.isNotEmpty() && sg.all { it.year in 2013..2018 })
        assertTrue("all added teams dormant without players", added.all { !it.active && it.roster.isEmpty() && it.leagueId < 0 })
        assertTrue("career teams have rosters", added.filter { it.dataNote.startsWith("Real team") }.all { PastRosters.of(it.titleId, it.name).isNotEmpty() })

        // An older save: the same teams join once when it is opened.
        val before = w.teams.size
        val ids = added.map { it.id }.toSet()
        // As if they had never been added: the save's lists end before them.
        val oldTeams = w.teams.filter { it.id !in ids }
        assertEquals("added teams come last", before - added.size, oldTeams.size)
        while (w.teams.size > oldTeams.size) { val t = w.teams.removeAt(w.teams.size - 1); w.orgs.getOrNull(t.orgId)?.let { o -> if (o.teams == listOf(t.id)) w.orgs.removeAt(o.id) } }
        w.histTeams = 0
        dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source)
        assertEquals("migration adds them again", before, w.teams.size)
        assertEquals(1, w.histTeams)
        dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source)
        assertEquals("only once", before, w.teams.size)
        assertEquals("nothing left to add", 0, HistoricalTeams.add(w, TestData.source))
    }
}
