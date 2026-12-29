package dev.uem.em

import dev.uem.em.comp.AllStars
import dev.uem.em.comp.Formats
import dev.uem.em.comp.Progress
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * All-star events for every game with two or more top leagues: every top league's all-stars (two per position)
 * in a single-elimination bracket where every series is best of seven, and the squads rotate between games so every
 * all-star plays.
 */
class AllStarTest {
    @Test fun selectOnlyEligiblePlayersForShowmatches() {
        TestData.init()
        val day = Dates.day(2027, 11, 17)
        val w = dev.uem.em.model.World("eligibility", "Cup", day, 2027, listOf("cs2"))
        val league = dev.uem.em.model.League(0, "cs2", "KR", 1, "League", "L", mutableListOf(0))
        w.leagues.add(league)
        w.orgs.add(dev.uem.em.model.Org(0, "Team", "T", "KR", "KR"))
        val team = dev.uem.em.model.Team(0, 0, "cs2", "Team", "T", "KR", leagueId = 0)
        w.teams.add(team)
        val title = Catalogue.get("cs2")
        fun candidate(role: String, age: Int, wait: Int, ability: Double) {
            val id = w.players.size
            w.players.add(dev.uem.em.model.Player(id, "A", "B", "P$id", Dates.day(2027 - age, 11, 17),
                "KR", "cs2", listOf(role), dev.uem.em.model.Skills(DoubleArray(86) { ability }), DoubleArray(3) { ability },
                teamId = 0, ca = ability, visaUntil = day + wait))
            team.roster.add(id)
        }
        candidate("awper", title.minAge - 1, 0, 99.0)
        candidate("awper", 22, 1, 98.0)
        for (role in title.lineup) repeat(2) { candidate(role, title.minAge, 0, 65.0) }
        val stars = AllStars.select(w, league, -1)
        assertEquals((2..11).toSet(), stars.roster.toSet())
        val rivalry = AllStars.rivalLeague(w, league, -1)
        assertEquals(6, rivalry.roster.size)
        assertTrue(rivalry.roster.none { it < 2 })
    }

    /** An event of nations that is short of teams takes the strongest countries left: a league's all-stars (rated above every country) are none. */
    @Test fun allStarsAreNoNation() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "starnation", "A", Dates.day(2026, 11, 21), titles = listOf("mlbb"))
        for (l in w.leagues.filter { it.titleId == "mlbb" && it.tier == 1 }) AllStars.select(w, l, -1).elo = 2500.0
        // (A nation gets its team with its first event.)
        for (nat in listOf("PH", "ID", "MY", "SG", "KH", "MM", "TH", "VN", "BR", "US", "TR", "EG", "KR", "JP")) dev.uem.em.mgmt.Extras.nationalTeam(w, "mlbb", nat)
        val cup = w.comps.first { it.defKey == "mlbb:enc" }
        val rule = cup.entrants.first { it.startsWith("fill:") }
        cup.entrants = listOf(rule)
        val filled = Progress.entrants(w, cup)!!.filter { it.status == "in" }.map { w.teams[it.teamId] }
        assertEquals(rule.substringAfterLast(':').toInt(), filled.size)
        assertTrue(filled.joinToString { it.name }, filled.none { it.nationalOf.isEmpty() || it.nationalOf.startsWith("*") })
    }

    @Test
    fun everyLeagueEveryAllStarPlays() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "allstar", "A", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        val season = w.season
        while (w.season == season) Advance.run(w, 30)
        val out = StringBuilder()
        var events = 0
        val bad = ArrayList<String>()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val c = w.comps.firstOrNull { it.season == season && it.defKey == "$id:allstar" }
            val leagues = Formats.tier1(w, id)
            if (leagues.size < 2) { assertTrue("$id: no all-star event without two top leagues", c == null); continue }
            assertTrue("$id: an all-star event", c != null)
            c!!
            events++
            assertEquals("$id: every top league", leagues.size, c.entrants.size)
            assertEquals("$id: finished", 2, c.status)
            val fixtures = w.fixtures.filter { it.compId == c.id }
            assertTrue(fixtures.isNotEmpty())
            var played = 0; var squads = 0; var rotations = 0
            for (f in fixtures) {
                assertEquals("$id: best of seven", 7, f.bestOf)
                val rec = BoxStore.get(w, f.id) ?: continue
                assertTrue("$id: a Bo7 is decided at four wins", maxOf(f.scoreA, f.scoreB) == 4)
                rotations += rec.games.sumOf { g -> g.subs.count { it.endsWith("|allstar") } }
                for ((side, tid) in listOf(f.a, f.b).withIndex()) {
                    val reg = c.registrations[tid]?.players.orEmpty()
                    assertEquals("$id: ${w.teams[tid].short} registers every all-star", t.lineup.size * AllStars.PER_ROLE, reg.size)
                    val appeared = rec.games.flatMap { g -> g.lines.filter { it.team == side }.map { it.playerId } }.toSet()
                    // Everyone fit to play on the day (an all-star injured after being named cannot).
                    squads++; if (reg.all { it in appeared || w.players[it].injuryUntil > f.day }) played++
                    else {
                        val miss = reg.filter { it !in appeared }.map { w.players[it] }
                        out.appendLine("$id ${w.teams[tid].short} ${Dates.format(f.day)}: ${reg.count { it in appeared }}/${reg.size} played in ${rec.games.size} games; missing " +
                            miss.joinToString { p -> "${p.handle} (${p.roles.joinToString("/")}, inj ${p.injuryUntil > f.day}, club ${w.teams.getOrNull(p.teamId)?.short})" } +
                            "; subs " + rec.games.flatMap { it.subs }.joinToString(";"))
                    }
                }
            }
            out.appendLine("${c.name} ($id): ${c.entrants.size} leagues, ${fixtures.size} series, ${rotations} rotation substitutions, champion ${w.teams[c.placements[0]].name}")
            if (played < squads) bad.add("$id: every fit all-star played in every series: $played of $squads")
            if (rotations == 0) bad.add("$id: squads rotate")
        }
        // The Rivalry Cup: the two best-ranked leagues' select squads (best at each position + a substitute), one Bo5,
        // the coaches' usual substitutions only.
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val c = w.comps.firstOrNull { it.season == season && it.defKey == "$id:rivalry" }
            if (c == null) { bad.add("$id: no Rivalry Cup"); continue }
            if (c.entrants.size != 2 || c.status != 2) { bad.add("$id: Rivalry Cup ${c.entrants} status ${c.status}"); continue }
            val fx = w.fixtures.filter { it.compId == c.id }
            if (fx.size != 1 || fx[0].bestOf != 5 || maxOf(fx[0].scoreA, fx[0].scoreB) != 3) bad.add("$id: Rivalry Cup should be one Bo5 (${fx.map { "${it.bestOf} ${it.scoreA}-${it.scoreB}" }})")
            for (tid in c.teamIds) {
                val reg = c.registrations[tid]?.players.orEmpty()
                if (reg.size != t.teamSize + 1) bad.add("$id ${w.teams[tid].short}: ${reg.size} players, not ${t.teamSize} starters and a substitute")
            }
            val rec = fx.firstOrNull()?.let { BoxStore.get(w, it.id) }
            if (rec != null && rec.games.any { g -> g.subs.any { it.endsWith("|allstar") } }) bad.add("$id: rivalry squads must not rotate like all-stars")
            out.appendLine("${c.name}: ${c.teamIds.joinToString(" vs ") { w.teams[it].name }} → ${fx.firstOrNull()?.let { "${it.scoreA}-${it.scoreB}" }}, champion ${w.teams[c.placements[0]].name}")
        }
        // A game without two top leagues sends its two strongest continents' squads instead.
        val conts = AllStars.topContinents(w, "lol")
        if (conts.size != 2) bad.add("two continents for the fallback: $conts")
        else {
            val squad = AllStars.rivalContinent(w, "lol", conts[0], -1)
            // The page between events: who would be named today is who is named.
            val today = AllStars.today(w, squad)
            assertEquals(squad.roster.take(today.size).toSet(), today.map { it.starter }.toSet())
            out.appendLine("continent fallback: ${conts.joinToString { dev.uem.em.data.GameData.macroName(it) }} → ${squad.name} ${squad.roster.map { w.players[it].handle }}")
            if (squad.roster.size != Catalogue.get("lol").teamSize + 1) bad.add("continent squad: ${squad.roster.size} players")
            dev.uem.em.mgmt.Nations.stepDown(w, squad, -1)
        }
        println(out)
        assertTrue(bad.joinToString(), bad.isEmpty())
        assertTrue("events for several games", events >= 3)
    }

    /** 24 Dec 2026: between events a league's selection page said "an amateur would be called up" at every position. */
    @Test
    fun theSelectionPageNamesTodaysBest() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "all-star-page", "A", Dates.day(2026, 11, 21), titles = listOf("valorant"))
        val league = w.leagues.first { it.tier == 1 && it.teamIds.size >= 8 }
        val team = AllStars.team(w, league)
        assertTrue(team.roster.isEmpty())
        val today = AllStars.today(w, team)
        assertEquals(Catalogue.get("valorant").lineup, today.map { it.role })
        assertTrue("two at each position", today.all { it.starter >= 0 && it.bench >= 0 && it.starter != it.bench })
        val named = AllStars.select(w, league, -1)
        assertEquals(named.roster.toSet(), today.flatMap { listOf(it.starter, it.bench) }.toSet())
    }
}
