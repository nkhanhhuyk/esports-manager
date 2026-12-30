package dev.uem.em

import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.ClubHomes
import dev.uem.em.gen.PastTeams
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.HistoryBook
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.mgmt.PastRosters
import dev.uem.em.mgmt.Staffing
import dev.uem.em.mgmt.Supporters
import dev.uem.em.model.AmScene
import dev.uem.em.model.Team
import dev.uem.em.model.TeamSeason
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The real teams of the past (the owner, 23 Dec 2026): every one is a team of its own beside what became of it and plays
 * its country's amateur league, or has a professional place that a made-up club held (PastPlacesTest), with generated
 * players and staff; clubs are made up only where these are too few.
 */
class PastTeamsTest {
    private fun world(seed: String, titles: List<String> = listOf("lol", "valorant", "cs2")): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, seed, "P", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        setUp(w)
        return w
    }

    private fun setUp(w: World) { Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w) }

    /** Every listed team has one record, at home in its country, and plays a league or the amateur league there. Returns the teams by list entry. */
    private fun everyoneThere(w: World, id: String): Map<PastTeams.Entry, Team> {
        val byName = w.teams.filter { it.titleId == id && it.nationalOf.isEmpty() && it.kind != PastTeams.ALIAS }.groupBy { Careers.norm(it.name) }
        val found = PastTeams.of(id).associateWith { e -> w.teams.filter { it.titleId == id && it.kind != PastTeams.ALIAS && PastTeams.find(it) === e } }
        val none = found.filter { it.value.isEmpty() }.keys.map { it.name }
        assertTrue("$id: no team for ${none.size} past teams: ${none.take(10)}", none.isEmpty())
        val twice = found.filter { it.value.size > 1 }.keys.map { it.name }
        assertTrue("$id: more than one team for ${twice.take(10)}", twice.isEmpty())
        val same = byName.filter { it.value.size > 1 && it.value.any { t -> PastTeams.find(t) != null } }
        assertTrue("$id: names shared with a past team: ${same.keys.take(10)}", same.isEmpty())
        val teams = found.mapValues { it.value.single() }
        val lost = teams.filter { (e, t) ->
            // (A place in a professional league of its part of the world, where the club was made up: see PastPlacesTest.)
            if (t.active && t.leagueId >= 0) return@filter !PastPlaces.fits(w.leagues[t.leagueId], e.country)
            val at = Amateur.clubOf(w, t)
            at == null || w.amScenes[at.first].country != e.country || w.amScenes[at.first].clubs[at.second].folded != 0
        }
        assertTrue("$id: neither in a league nor in the amateur league at home: ${lost.size} ${lost.entries.take(10).map { (e, t) -> "${e.name} (${e.country}, ${t.kind}, ${t.country}, league ${t.leagueId})" }}", lost.isEmpty())
        return teams
    }

    @Test
    fun everyPastTeamPlaysTheAmateurLeagueOfItsCountry() {
        val w = world("past-teams")
        val out = StringBuilder()
        for (id in w.titles) {
            val teams = everyoneThere(w, id)
            val awake = teams.values.filter { it.active }
            out.appendLine("$id: ${teams.size} past teams, ${awake.size} of them full teams of the circuits: ${awake.take(12).joinToString { "${it.name} (${it.country})" }}")
            // The circuits' amateur clubs and community clubs are past teams wherever one was free.
            val clubs = w.teams.filter { it.titleId == id && it.active && (it.kind == Circuits.AMATEUR || it.kind == Circuits.COUNTRY) }
            out.appendLine("  circuit clubs ${clubs.size}, made up ${clubs.count { !it.real }}")
            // Generated players and staff only.
            for (t in awake) {
                assertTrue("${t.name}: real players ${t.roster.map { w.players[it] }.filter { it.real }.map { it.handle }}", t.roster.none { w.players[it].real })
                assertTrue("${t.name}: five players", t.roster.size >= 5)
                assertTrue("${t.name}: real staff", Staffing.members(w, t).none { it.real })
            }
            val scenes = Amateur.scenes(w, id).map { w.amScenes[it] }
            // Made-up clubs only fill a league up to what its country can carry (five to ten).
            for (s in scenes) {
                val act = Amateur.active(s)
                assertTrue("$id ${s.country}: ${act.size} clubs", act.size >= Amateur.LEAST)
                val madeUp = act.count { ci -> s.clubs[ci].let { it.teamId < 0 && it.past < 0 } }
                assertTrue("$id ${s.country}: $madeUp made-up clubs beside ${act.size - madeUp} others", madeUp == 0 || act.size <= 10)
                divisionsFit(s)
            }
            val big = scenes.sortedByDescending { Amateur.active(it).size }.take(8)
            out.appendLine("  biggest: " + big.joinToString { "${it.country} ${Amateur.active(it).size} clubs in ${Amateur.divisions(it)} divisions" })
        }
        // Teams that became another one are teams of their own (the owner's examples).
        fun team(name: String) = w.teams.single { it.titleId == "lol" && it.name == name && it.kind != PastTeams.ALIAS }
        for ((old, now) in listOf("SK Telecom T1" to "T1", "Samsung Galaxy" to "Gen.G Esports", "DAMWON Gaming" to "Dplus KIA")) {
            val a = team(old); val b = team(now)
            assertTrue("$old beside $now", a.id != b.id && a.orgId != b.orgId && b.leagueId >= 0 && a.leagueId < 0)
            assertEquals("$old at home in Korea", "KR", w.amScenes[Amateur.clubOf(w, a)!!.first].country)
        }
        // A sponsor's name dropped is the club itself, not a team of its own.
        for (name in listOf("Cloud9", "DRX", "Gen.G")) assertTrue("$name is no separate team", w.teams.none { it.titleId == "lol" && it.name == name })
        assertNotNull("Cloud9 is Cloud9 Kia", PastTeams.clubOf("lol", "Cloud9"))
        assertNull("SK Telecom T1 is a team of its own", PastTeams.clubOf("lol", "SK Telecom T1"))
        // Their organisations have the supporters and the money of amateur clubs (until 24 Dec 2026 over a hundred had a professional club's).
        fun known(o: dev.uem.em.model.Org) = PastTeams.small(w, o) && o.teams.any { PastTeams.find(w.teams[it]) != null }
        val clubs = w.orgs.filter { known(it) }
        assertTrue("${clubs.size} organisations of past teams", clubs.size > 500)
        // (One organisation can be behind several of them, each with its own supporters: SK Telecom T1 K and S.)
        clubs.filter { o -> o.teams.count { PastTeams.find(w.teams[it]) != null }.let { n -> o.fans > 8_000 * n || o.balance > 100_000 * n } }.let { rich -> assertTrue("too big for an amateur club: ${rich.joinToString { "${it.name} ${it.fans.toInt()} supporters, ${it.balance.toInt()} dollars" }}", rich.isEmpty()) }
        // Second sides stay out.
        val second = PastTeams.of("lol").filter { Regex("(?i)\\bacademy\\b").containsMatchIn(it.name) }
        assertTrue("second teams on the list: ${second.map { it.name }}", second.isEmpty())
        // Their real rosters are the ones of their own years.
        val sg = PastRosters.of("lol", "Samsung Galaxy")
        assertTrue("Samsung Galaxy's rosters: ${sg.map { it.year }}", sg.isNotEmpty() && sg.all { it.year in 2013..2018 })
        println(out)
    }

    /** Divisions of ten clubs, the last ones with what is left (five or more), numbered without a gap. */
    private fun divisionsFit(s: AmScene) {
        val sizes = Amateur.active(s).groupBy { s.clubs[it].div }.toSortedMap().mapValues { it.value.size }
        assertEquals("${s.titleId} ${s.country}: division numbers", (0 until sizes.size).toList(), sizes.keys.toList())
        assertEquals("${s.titleId} ${s.country}: division sizes", Amateur.sizes(sizes.values.sum()), sizes.values.toList())
        assertTrue("${s.titleId} ${s.country}: division sizes ${sizes.values}", sizes.values.all { it in Amateur.LEAST..Amateur.DIVISION })
    }

    @Test
    fun aSeasonMovesClubsBetweenTheDivisions() {
        val w = world("past-season", listOf("lol"))
        val si = Amateur.scene(w, "lol", "KR"); val s = w.amScenes[si]
        assertTrue("Korea plays in several divisions (${Amateur.divisions(s)})", Amateur.divisions(s) >= 5)
        val season = w.season
        var d = Dates.day(season, 2, 1)
        while (d <= Amateur.finalsDay(season)) { w.day = d; Amateur.daily(w); d++ }
        // Everyone twice within the division.
        for ((div, l) in Amateur.active(s).groupBy { s.clubs[it].div }) assertEquals("division ${div + 1}: every club plays everyone twice", l.size * (l.size - 1), l.sumOf { s.table[it * 2] })
        val order = Amateur.standings(w, s)
        assertEquals("the champion tops the first division", order.first(), Amateur.champion(w, s, season))
        assertEquals(0, s.clubs[order.first()].div)
        // The champions' line-up is kept, with a name for every position.
        val five = Amateur.winners(w, s, 0)
        assertEquals("five winners", 5, five.size)
        assertTrue(five.all { it.handle.isNotBlank() && it.last.isNotBlank() })
        for (ci in order) assertEquals("${s.clubs[ci].name}: the season is in its record", season, s.clubs[ci].seasons.last().season)
        val tables = order.groupBy { s.clubs[it].div }.toSortedMap().values.toList()
        val div = tables.flatMapIndexed { k, l -> l.map { it to k } }.toMap()

        w.day = Dates.day(season, 11, 25)
        Amateur.seasonEnd(w)
        w.season++
        Amateur.enroll(w)
        divisionsFit(s)
        assertTrue("a new table", s.round == 0 && s.table.all { it == 0 })
        val stay = tables.map { l -> l.filter { s.clubs[it].folded == 0 } }
        // The two best of a division go up and the two last go down (clubs that folded make room for others).
        for (k in 1 until tables.size) for (ci in tables[k].take(2)) if (s.clubs[ci].folded == 0) assertTrue("${s.clubs[ci].name} (best two of division ${k + 1}) now in ${s.clubs[ci].div + 1}", s.clubs[ci].div < k)
        val down = (0 until tables.size - 1).sumOf { k -> tables[k].takeLast(2).count { s.clubs[it].folded == 0 && s.clubs[it].div > k } }
        println("Korea: ${tables.map { it.size }} clubs, ${tables.sumOf { it.size } - stay.sumOf { it.size }} folded, $down went down; now ${Amateur.active(s).groupBy { s.clubs[it].div }.toSortedMap().map { it.value.size }}")
        assertTrue("clubs go down ($down)", down >= tables.size - 1)
        assertTrue("most clubs stay in their division", Amateur.active(s).count { div[it] == s.clubs[it].div } > Amateur.active(s).size / 2)
    }

    @Test
    fun aPastTeamGoesUpAndComesBack() {
        val w = world("past-rise", listOf("lol"))
        // An expansion's candidates are led by famous teams of the past.
        val lck = w.leagues.first { it.titleId == "lol" && it.short == "LCK" }
        val cands = Leagues.dormant(w, lck)
        assertTrue("the LCK's candidates: ${cands.take(5).map { it.name }}", cands.take(3).all { (PastTeams.find(it)?.fame ?: 0) >= 40 })
        val team = cands.first()
        val (si, ci) = Amateur.clubOf(w, team)!!
        val s = w.amScenes[si]
        val clubs = Amateur.active(s).size
        // It gets a professional place: from the next season on it plays no amateur league, on the same page.
        Leagues.revive(w, team, lck, w.season, 1500.0, Rng.of("past-rise"))
        Amateur.enroll(w)
        assertTrue("${team.name} plays the LCK", team.active && team.leagueId == lck.id && team.kind.isEmpty())
        assertTrue("and left the amateur league", s.clubs[ci].folded != 0 && s.clubs[ci].roster.isEmpty())
        assertEquals("the others play on", clubs - 1, Amateur.active(s).size)
        assertNull(Amateur.placeOf(w, team))
        divisionsFit(s)
        // A club with prospects becomes a full team: players and coach generated, on the page it had.
        val light = Amateur.active(s).first { s.clubs[it].teamId < 0 }
        val rec = Amateur.clubRecord(w, si, light)
        assertFalse(rec.active)
        val name = Amateur.coach(w, si, light)
        val full = Amateur.clubTeam(w, si, light)!!
        assertEquals("the same team", rec.id, full.id)
        assertTrue(full.active && full.roster.size >= 5 && full.roster.none { w.players[it].real } && full.roster.all { w.players[it].nat == s.country })
        assertEquals("the coach shown before", name, Staffing.members(w, full).first { it.role == "head-coach" }.name())
        // At the season's end it is a light club again with the same players.
        val ids = full.roster.toSet()
        w.day = Dates.day(w.season, 11, 25)
        Amateur.seasonEnd(w)
        val pool = Amateur.pool(w, "lol")
        assertFalse("${full.name}: no full team between the finals", full.active)
        assertTrue("its players stay", s.clubs[light].roster.count { pool.pid[it] in ids } >= 3)
        assertEquals(full.id, s.clubs[light].past)
    }

    /** Careers from before 23 Dec 2026: every past team joins once, whatever version began them. */
    /** A career from before 24 Dec 2026: clubs that never played professionally in it get an amateur club's supporters and money, once. */
    @Test
    fun olderCareersCorrectTheirSupporters() {
        val w = world("past-fans", listOf("lol"))
        val clubs = w.orgs.filter { o -> PastTeams.small(w, o) && o.teams.any { PastTeams.find(w.teams[it]) != null } }.take(4)
        for (o in clubs) { Supporters.setTotal(o, 400_000.0); o.balance = 2_000_000.0 }
        val (plain, mine, fallen, late) = clubs
        w.userOrg = mine.id
        // One that played in a professional league in this career keeps what it earned there.
        fallen.teams.first().let { w.teams[it].history.add(TeamSeason(w.season, 0, 8, 4, 14, 1400.0)) }
        val pros = w.orgs.filter { !PastTeams.small(w, it) }.associate { it.id to it.fans }
        w.clubHomes = 0
        ClubHomes.correct(w)
        assertTrue("${plain.name}: ${plain.fans}", plain.fans in 1_000.0..8_000.0)
        assertTrue("${plain.name}: ${plain.balance}", plain.balance in 8_000.0..30_000.0)
        assertEquals("its segments add up", plain.fans, plain.fanSeg.sum(), 0.01)
        assertEquals("the user's own club", 400_000.0, mine.fans, 1.0); assertEquals(2_000_000.0, mine.balance, 1.0)
        assertEquals("a club that fell out of a professional league", 400_000.0, fallen.fans, 1.0)
        for ((id, fans) in pros) assertEquals("professional clubs keep theirs: ${w.orgs[id].name}", fans, w.orgs[id].fans, 0.01)
        Supporters.setTotal(late, 300_000.0)
        ClubHomes.correct(w)
        assertEquals("only once", 300_000.0, late.fans, 1.0)
    }

    @Test
    fun olderCareersGetThemOnce() {
        val w = world("past-older", listOf("lol", "cs2"))
        val keep = w.teams.size
        w.histTeams = 1
        Economy.ensureSetup(w, TestData.source)
        assertEquals("nothing twice", keep, w.teams.size)
        assertEquals(2, w.histTeams)
        // Amateur leagues that began without them (22 Dec 2026): they join between two seasons.
        val old = world("past-older-2", listOf("lol"))
        old.amScenes.clear(); old.prospects.clear(); old.amateurNat = 0
        val asleep = old.teams.filter { PastTeams.asleep(it) && PastTeams.find(it) != null }
        for (t in asleep) t.kind = "hidden"
        Amateur.ensure(old)
        old.amateurNat = 1
        for (t in asleep) t.kind = ""
        val kr = old.amScenes[Amateur.scene(old, "lol", "KR")]
        val before = old.amScenes.map { Amateur.active(it).toSet() }
        kr.round = 1
        Amateur.ensure(old)
        assertEquals("not in the middle of a season", 1, old.amateurNat)
        kr.round = 0
        Amateur.ensure(old)
        assertEquals(2, old.amateurNat)
        everyoneThere(old, "lol")
        // The real teams play above the made-up clubs that were there before them (the owner, 23 Dec 2026).
        var mixed = 0
        for ((si, sc) in old.amScenes.withIndex()) {
            fun real(ci: Int) = sc.clubs[ci].let { c -> old.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past)?.real == true }
            val act = Amateur.active(sc)
            val made = act.filter { it in before[si] && !real(it) }
            val lowest = act.filter { real(it) }.maxOfOrNull { sc.clubs[it].div } ?: continue
            if (made.isEmpty()) continue
            mixed++
            assertTrue("${sc.country}: made-up clubs in divisions ${made.map { sc.clubs[it].div }}, real ones down to $lowest", made.all { sc.clubs[it].div >= lowest })
        }
        assertTrue("countries where real and made-up clubs play: $mixed", mixed >= 10)
        divisionsFit(kr)
        assertTrue("in the news", old.news.any { it.title.contains("teams of the past return") })
        val n = old.amScenes.sumOf { it.clubs.size }
        Amateur.ensure(old)
        assertEquals("only once", n, old.amScenes.sumOf { it.clubs.size })
    }

    /** What a club won and whom it fielded under an earlier name is on that team's page, not on both. */
    @Test
    fun titlesAndRostersAreTheTeamsOwn() {
        val w = world("past-records")
        fun worlds(vararg names: String) = HistoryBook.forTeam("lol", names.toList()).filter { it.second && it.first.tier == "worlds" }.map { it.first.year }.sorted()
        assertEquals("SK Telecom T1", listOf(2013, 2015, 2016), worlds("SK Telecom T1", "SKT"))
        assertEquals("T1", listOf(2023, 2024, 2025), worlds("T1", "T1", "T1"))
        assertEquals("Samsung White", listOf(2014), worlds("Samsung White"))
        assertEquals("Samsung Galaxy", listOf(2017), worlds("Samsung Galaxy"))
        assertEquals("Gen.G has won none", emptyList<Int>(), worlds("Gen.G Esports", "GEN", "Gen.G"))
        assertEquals("DAMWON Gaming", listOf(2020), worlds("DAMWON Gaming"))
        val skt = PastRosters.of("lol", "SK Telecom T1").map { it.year }; val t1 = PastRosters.of("lol", "T1").map { it.year }
        assertTrue("SK Telecom T1's rosters $skt", skt.isNotEmpty() && skt.all { it in 2012..2019 })
        assertTrue("T1's rosters $t1", t1.isNotEmpty() && t1.all { it >= 2019 })
        // (SK Telecom T1 K, the second of its two teams of 2013-14, is on the way too.)
        assertEquals("T1 was", "SK Telecom T1", PastRosters.earlier("lol", "T1").firstOrNull()?.name)
        assertEquals("SK Telecom T1 became", "T1", PastRosters.later("lol", "SK Telecom T1")?.name)
        assertNull("G2 has not been renamed", PastRosters.later("lol", "G2 Esports"))
        // Every winner and every beaten finalist of the records leads to a team of the world, or is known to be no club's name.
        val people = StringBuilder()
        for (id in w.titles) {
            val ids = PastTeams.byRecord(w, id, HistoryBook::norm)
            val names = HistoryBook.events.filter { it.titleId == id }.flatMap { listOf(it.winner, it.runnerUp) }.filter { it.isNotBlank() }.distinct()
            val unknown = names.filter { HistoryBook.norm(it) !in ids && PastTeams.clubOf(id, it) != "" }
            assertTrue("$id: ${unknown.size} of ${names.size} names in the records lead nowhere: ${unknown.take(12)}", unknown.isEmpty())
            people.appendLine("$id: ${names.size} finalists in the records, ${names.count { HistoryBook.norm(it) in ids }} lead to a team")
        }
        println(people)
    }
}
