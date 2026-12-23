package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Scrims
import dev.uem.em.model.ScrimBlock
import dev.uem.em.model.Team
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner, 23 Dec 2026: "scrims still use the same heroes all the time and barely any experiments". Players work through
 * their pools, nobody plays a character twice in a block, and one or two picks a game are tests of something else.
 */
class ScrimVarietyTest {
    @Test fun scrimsTryManyPicksAndSomeTests() {
        TestData.init()
        val games = listOf("lol", "hok", "dota2", "valorant")
        val w = WorldGen.create(TestData.source, "scrimvariety", "S", Dates.day(2026, 11, 21), titles = games)
        val league = games.associateWith { id -> w.leagues.first { it.titleId == id && it.tier == 1 }.id }
        val teams = w.teams.filter { it.active && it.leagueId == league[it.titleId] && it.parentId < 0 }
        teams.forEach { w.followed.add(it.id); it.scrims = 3 }
        // Six weeks of one patch.
        repeat(6) { w.day += 7; Scrims.weekly(w) }
        val report = StringBuilder()
        for (id in games) {
            val t = Catalogue.get(id)
            val mine = teams.filter { it.titleId == id }
            var tests = 0; var picks = 0; var strays = 0; val shares = ArrayList<Double>(); val kinds = ArrayList<Int>()
            for (team in mine) {
                val log = team.scrimLog.filter { it.picks.isNotEmpty() }
                assertTrue("${team.name}: ${log.size} blocks kept", log.size >= 9)
                for (b in log) check(t, team, b)
                for (i in t.lineupRoles.indices) {
                    val played = log.flatMap { it.picks }.mapNotNull { it.split(',').getOrNull(i) }
                    val n = played.groupingBy { it }.eachCount()
                    kinds.add(n.size); shares.add(n.values.max().toDouble() / played.size)
                }
                for (b in log) b.tests.forEachIndexed { g, s ->
                    tests += s.length; picks += t.teamSize
                    for (ch in s) { val c = b.picks[g].split(',')[ch - '0']; if (!t.charIndex[c]!!.fits(t.lineupRoles[ch - '0'])) strays++ }
                }
            }
            val per = mine.first().scrimLog.sumOf { it.picks.size }
            report.append("SCRIMS $id: %.1f different picks a position in %d games (fewest %d), the most played one %.0f%% on average (most %.0f%%), tests %.0f%%, from another position %.1f%%\n"
                .format(kinds.average(), per, kinds.min(), shares.average() * 100, shares.max() * 100, 100.0 * tests / picks, 100.0 * strays / picks))
            if (t.isMoba) {
                assertTrue("$id: ${kinds.average()} different picks a position", kinds.average() >= 12)
                assertTrue("$id: the most played pick ${shares.average()}", shares.average() <= 0.25)
            }
            assertTrue("$id: tests ${tests.toDouble() / picks}", tests.toDouble() / picks in 0.10..0.35)
        }
        println(report)
    }

    private fun check(t: dev.uem.em.titles.TitleDef, team: Team, b: ScrimBlock) {
        assertEquals("${team.name}: what each game tested", b.picks.size, b.tests.size)
        val all = b.picks.flatMap { it.split(',') }
        if (t.isMoba) assertEquals("${team.name}: a character twice in one block: ${b.picks}", all.size, all.toSet().size)
        b.picks.forEachIndexed { g, s ->
            val a = s.split(','); val o = b.oppPicks[g].split(',')
            assertEquals("${team.name}: a full side", t.teamSize, a.size)
            if (t.draft.mode == "sequential") assertTrue("${team.name}: both sides on the same character", a.none { it in o })
            assertTrue("${team.name}: tests ${b.tests[g]}", b.tests[g].all { it - '0' in a.indices })
        }
    }
}
