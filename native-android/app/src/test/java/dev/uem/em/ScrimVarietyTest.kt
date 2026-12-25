package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Scrims
import dev.uem.em.model.Fixture
import dev.uem.em.model.ScrimBlock
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner, 23 Dec 2026: "scrims still use the same heroes all the time and barely any experiments". Players work through
 * their pools, nobody plays a character twice in a block, and one or two picks a game are tests of something else.
 *
 * 24 Dec 2026: "scrims should test more strategies instead of testing the same one over and over again. also have more scrim
 * partners instead of the same few". About half the games try another strategy, every one of the game's in turn, and a team
 * looks for clubs it has not practised with lately.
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
            var own = 0; var all = 0; val partners = ArrayList<Int>(); val strategies = ArrayList<Int>()
            for (team in mine) {
                val log = team.scrimLog.filter { it.picks.isNotEmpty() }
                assertTrue("${team.name}: ${log.size} blocks kept", log.size >= 16)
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
                partners.add(log.map { it.opp }.toSet().size)
                // Strategies: its own in about half the games, every other one tried, no test twice in a block.
                for (b in log) {
                    all += b.styles.size; own += b.styles.count { it.isEmpty() }
                    b.styles.filter { it.isNotEmpty() }.let { s -> assertEquals("${team.name}: a strategy tested twice in one block $s", s.size, s.toSet().size) }
                }
                val record = t.styles.associateWith { team.scrimStats.games("style:$it") }
                strategies.add(record.count { it.value > 0 })
                assertTrue("${team.name}: one strategy most of the time $record", record.values.max() <= record.values.sum() * 0.75f)
            }
            val per = mine.first().scrimLog.sumOf { it.picks.size }
            report.append("SCRIMS $id: %.1f different picks a position in %d games (fewest %d), the most played one %.0f%% on average (most %.0f%%), tests %.0f%%, from another position %.1f%%; own strategy %.0f%% of games, %.1f of ${t.styles.size} strategies tried; %.1f partners in ${mine.first().scrimLog.size} blocks (fewest ${partners.min()})\n"
                .format(kinds.average(), per, kinds.min(), shares.average() * 100, shares.max() * 100, 100.0 * tests / picks, 100.0 * strays / picks, 100.0 * own / all, strategies.average(), partners.average()))
            if (t.isMoba) {
                assertTrue("$id: ${kinds.average()} different picks a position", kinds.average() >= 12)
                assertTrue("$id: the most played pick ${shares.average()}", shares.average() <= 0.25)
            }
            assertTrue("$id: tests ${tests.toDouble() / picks}", tests.toDouble() / picks in 0.10..0.35)
            assertTrue("$id: its own strategy in ${own.toDouble() / all} of the games", own.toDouble() / all in 0.40..0.62)
            assertTrue("$id: ${strategies.average()} strategies tried", strategies.average() >= t.styles.size - 0.2)
            assertTrue("$id: ${partners.average()} partners", partners.average() >= 13 && partners.min() >= 9)
        }
        println(report)
    }

    /** A second team that wins its own league has the Elo of much better clubs; its practice partners are of its own strength all the same. */
    @Test fun secondTeamsPractiseWithTheirEquals() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "scrimlevel", "L", Dates.day(2026, 11, 21), titles = listOf("lol", "mlbb"))
        dev.uem.em.mgmt.Academies.fillAll(w)
        val second = w.teams.filter { it.active && it.parentId >= 0 && it.nationalOf.isEmpty() && it.lineup.count { p -> p >= 0 } == 5 }
        assertTrue("${second.size} second teams", second.size >= 20)
        second.forEach { it.elo += 250; it.scrims = 3 }
        repeat(8) { w.day += 7; Scrims.weekly(w) }
        val share = second.filter { it.scrimLog.size >= 12 }.map { t -> t.scrimLog.sumOf { it.won }.toDouble() / t.scrimLog.sumOf { it.won + it.lost } }
        assertTrue("${share.size} of ${second.size} second teams practised", share.size >= second.size - 2)
        println("SCRIMS second teams: %d, won %.0f%% on average, %d under a quarter, %d over three quarters".format(share.size, 100 * share.average(), share.count { it < 0.25 }, share.count { it > 0.75 }))
        assertTrue("won ${share.average()} of their practice games", share.average() in 0.40..0.60)
        assertTrue("${share.count { it < 0.25 }} of ${share.size} win less than a quarter", share.count { it < 0.25 } <= share.size / 10)
    }

    @Test fun partnersChangeAndTheNextOpponentIsLeftAlone() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "scrimpartners", "P", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val lck = w.leagues.first { it.titleId == "lol" && it.name.contains("LCK") && it.tier == 1 }
        val clubs = w.teams.filter { it.active && it.leagueId == lck.id && it.parentId < 0 }
        val mine = clubs.maxByOrNull { it.elo }!!
        w.followed.add(mine.id)
        mine.scrims = 6
        // Every week it meets the club of about its strength in a match.
        val rival = clubs.filter { it.id != mine.id }.minByOrNull { kotlin.math.abs(it.elo - mine.elo) }!!
        val met = ArrayList<Int>(); var withRival = 0
        repeat(8) {
            w.day += 7
            val f = Fixture(w.fixtures.size, w.comps.first().id, 0, "lol", w.day + 3, mine.id, rival.id, 3)
            w.fixtures.add(f); w.schedule.getOrPut(f.day) { ArrayList() }.add(f.id)
            Scrims.weekly(w)
            val week = mine.scrimLog.filter { it.day == w.day }.map { it.opp }
            assertEquals("six blocks a week, also when the others planned three", 6, week.size)
            assertEquals("six different partners in the week", 6, week.toSet().size)
            withRival += week.count { it == rival.id }
            met.addAll(week)
        }
        val n = met.groupingBy { it }.eachCount()
        println("PARTNERS of ${mine.name}: ${n.size} in ${met.size} blocks, most often ${n.values.max()}: " + n.entries.sortedByDescending { it.value }.joinToString { "${w.teams[it.key].name} ${it.value}" })
        assertTrue("${n.size} partners in ${met.size} blocks", n.size >= 18)
        assertTrue("one partner ${n.values.max()} times", n.values.max() <= 5)
        assertTrue("the opponent of the week practised with $withRival times", withRival <= 2)
        assertEquals("blocks remembered", 30, mine.scrimLog.size)
        // The others keep fewer, without the picks.
        val other = w.teams.first { it.active && it.titleId == "lol" && it.id !in w.followed && it.scrimLog.size == 12 }
        assertTrue(other.scrimLog.all { b -> b.picks.isEmpty() || b.opp in w.followed })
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
