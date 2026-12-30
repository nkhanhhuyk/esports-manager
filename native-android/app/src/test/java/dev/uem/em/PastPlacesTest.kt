package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.gen.PastTeams
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.AmScene
import dev.uem.em.model.CompTier
import dev.uem.em.model.League
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real teams of the past play where made-up clubs were (the owner, 23 Dec 2026: "why are past teams still inactive instead
 * of populating the leagues like the amateur ones or those who have fake teams currently?").
 */
class PastPlacesTest {
    private val titles = listOf("lol", "dota2", "valorant")

    private fun leagues(w: World, id: String) = w.leagues.filter { it.titleId == id && it.until == 0 && !it.academy }
    private fun clubs(w: World, l: League): List<Team> = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }

    /** Past teams of a game that neither play in a league or a circuit nor in their country's amateur league. */
    private fun idle(w: World, id: String) = PastTeams.waiting(w, id, full = false).filter { Amateur.placeOf(w, it.first) == null }

    @Test fun newCareersStartWithTeamsOfThePastInTheLeagues() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "past-places", "P", Dates.day(2026, 11, 21), titles = titles)
        Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w)
        for (id in titles) {
            var past = 0
            for (l in leagues(w, id)) {
                val made = clubs(w, l).filter { !it.real }
                past += clubs(w, l).count { PastTeams.find(it) != null }
                // A made-up club only where no team from the league's part of the world is left.
                val left = PastTeams.waiting(w, id).filter { PastPlaces.fits(l, it.second.country) }
                assertTrue("${l.name}: ${made.map { it.name }} are made up while ${left.take(3).map { it.second.name }} have no place", made.isEmpty() || left.isEmpty())
                for (x in clubs(w, l)) PastTeams.find(x)?.let { e ->
                    assertTrue("${x.name} (${e.country}) in ${l.name} (${l.region})", PastPlaces.fits(l, e.country))
                    assertTrue(x.dataNote, x.dataNote.startsWith("Real team of the past"))
                    assertTrue("${x.name} has a squad", x.roster.size >= dev.uem.em.titles.Catalogue.get(id).teamSize && x.roster.none { w.players[it].real })
                    assertTrue("${x.name}'s staff are generated", Staffing.members(w, x).let { s -> s.isNotEmpty() && s.none { it.real } })
                }
            }
            println("PAST $id: $past in professional leagues")
            assertTrue("$id: only $past past teams in its leagues", past >= if (id == "dota2") 50 else 18)
            // Every team once, and none left out.
            val names = w.teams.filter { it.titleId == id && it.real && it.nationalOf.isEmpty() && it.kind != PastTeams.ALIAS && it.parentId < 0 }.map { it.name.lowercase() }
            assertEquals("$id: a team twice: ${names.groupBy { it }.filter { it.value.size > 1 }.keys}", names.size, names.toSet().size)
            assertEquals("$id: past teams without a place", emptyList<String>(), idle(w, id).map { it.second.name }.take(5))
        }
        // (An organisation's teams in several games belong together; several in one game only under a common name, see gen.Brands.)
        for (o in w.orgs) if (dev.uem.em.gen.Brands.home(o.name) == null) for (id in titles) assertTrue(o.name, o.teams.count { w.teams[it].let { t -> t.titleId == id && t.active && t.parentId < 0 && t.nationalOf.isEmpty() } } <= 1)
        // …with its teams of today in front: pages open with the first one (T1's Wild Rift team of 2022 came before its League team).
        val mixed = w.orgs.map { o -> o to o.teams.map { PastTeams.find(w.teams[it]) != null } }.filter { (_, past) -> true in past && false in past }
        println("PAST ${mixed.size} organisations of today have a past team again: ${mixed.take(5).map { it.first.name }}")
        assertTrue("organisations of today with a past team", mixed.isNotEmpty())
        for ((o, past) in mixed) assertEquals("${o.name}: ${o.teams.map { w.teams[it].let { t -> "${t.titleId} ${t.name}" } }}", past.sorted(), past)
        assertEquals(emptyList<String>(), Invariants.world(w).violations)
    }

    /** A career as versions before 23 Dec 2026 made them: made-up clubs in the leagues. */
    private fun old(): World {
        TestData.init()
        val w = WorldGen.create(TestData.source, "past-sale", "P", Dates.day(2026, 11, 21), titles = titles, past = false)
        Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w)
        assertEquals(0, w.pastPlaces)
        return w
    }

    @Test fun madeUpClubsOfARunningCareerSellBetweenTwoSeasons() {
        val w = old()
        fun madeUp() = titles.flatMap { id -> leagues(w, id).flatMap { l -> clubs(w, l).filter { !it.real } } }
        val before = madeUp()
        assertTrue("made-up clubs to start with: ${before.size}", before.size > 60)
        // Your club is one of them, and you follow another one: both stay.
        val dota = leagues(w, "dota2").first { l -> clubs(w, l).count { !it.real } >= 4 && PastTeams.of("dota2").any { PastPlaces.fits(l, it.country) } }
        val mine = clubs(w, dota).filter { !it.real }.maxByOrNull { it.elo }!!
        val followed = clubs(w, dota).filter { !it.real && it.id != mine.id }.maxByOrNull { it.elo }!!
        w.userOrg = mine.orgId; Career.setupBoard(w); w.followed.add(followed.id)
        // "Follow all" in VALORANT is no choice of single clubs: they sell, and you follow the ones that come.
        w.followed.addAll(w.teams.filter { it.active && it.titleId == "valorant" }.map { it.id })
        // A player of a club that will sell is on loan elsewhere.
        val lender = before.first { it.titleId == "lol" && it.roster.size > 6 }
        val away = w.players[lender.roster.last()]
        val host = w.teams.first { it.titleId == "lol" && it.real && it.active && it.leagueId >= 0 && it.parentId < 0 }
        lender.roster.remove(away.id); host.roster.add(away.id); away.teamId = host.id; away.loanFrom = lender.id; away.loanUntil = w.season

        val sizes = w.leagues.associate { it.id to it.teamIds.size }
        val squads = before.associate { it.id to it.roster.toSet() }
        val staff = before.associate { x -> x.id to Staffing.members(w, x).map { it.id }.toSet() }
        val second = before.associate { x -> x.id to w.teams.firstOrNull { it.parentId == x.id }?.id }
        val seats = before.associate { it.id to it.leagueId }
        val name = before.associate { it.id to it.name }

        // Not while the league is on.
        val league = w.comps.first { it.season == w.season && it.tier == CompTier.LEAGUE && it.leagueId >= 0 }
        league.status = 1; PastPlaces.ensure(w); assertEquals(0, w.pastPlaces); league.status = 0
        PastPlaces.open(w)
        assertEquals(1, w.pastPlaces)

        assertEquals("your club", mine, w.teams[mine.id].takeIf { it.active && it.leagueId == dota.id })
        assertTrue("a club you follow", followed.active && followed.leagueId == dota.id)
        assertEquals("the leagues keep their size", sizes, w.leagues.associate { it.id to it.teamIds.size })
        val sold = before.filter { !it.active }
        println("PAST sale: ${sold.size} of ${before.size} made-up clubs sold")
        assertTrue("sold: ${sold.size}", sold.size > 40)
        for (from in sold) {
            val to = w.teams.first { x -> x.active && x.dataNote.contains("It took over ${dev.uem.em.core.whose(name.getValue(from.id))} place") && x.titleId == from.titleId }
            assertNotNull(to.name, PastTeams.find(to))
            assertEquals(seats[from.id], to.leagueId); assertEquals(-1, from.leagueId)
            assertTrue(to.id in w.leagues[to.leagueId].teamIds && from.id !in w.leagues[to.leagueId].teamIds)
            assertEquals("the squad", squads[from.id], to.roster.toSet()); assertTrue(from.roster.isEmpty())
            for (pid in to.roster) w.players[pid].let { p -> assertEquals(to.id, p.teamId); assertEquals(to.id, p.career.last().teamId) }
            assertEquals("the staff", staff[from.id], Staffing.members(w, to).map { it.id }.toSet())
            for (sid in to.staffIds) w.staff[sid].let { s -> assertEquals(to.orgId, s.orgId); assertEquals(to.id, s.spells.last().teamId) }
            second[from.id]?.let { sid -> w.teams[sid].let { a -> assertEquals(to.id, a.parentId); assertEquals(to.orgId, a.orgId); assertEquals(Academies.secondName(to), a.name); assertTrue(a.id in w.orgs[to.orgId].teams) } }
            assertTrue("the old club's page says what happened", from.dataNote.contains("sold its place") && from.name == name[from.id])
            assertTrue("${to.name} can pay its players", w.orgs[to.orgId].balance > 0)
            assertFalse("${from.name} is not followed any more", from.id in w.followed)
            assertEquals("${to.name} is followed in its place", from.titleId == "valorant", to.id in w.followed)
        }
        assertTrue("clubs followed with all the others sell, too", sold.count { it.titleId == "valorant" } > 5)
        w.followed.clear(); w.followed.add(followed.id)
        assertEquals("on loan from the new club now", w.teams.first { it.dataNote.contains("It took over ${dev.uem.em.core.whose(name.getValue(lender.id))} place") }.id, away.loanFrom)
        // Nobody made up is left where a past team could play (apart from yours and the one you follow).
        for (id in titles) for (l in leagues(w, id)) {
            val made = clubs(w, l).filter { !it.real && it.id != mine.id && it.id != followed.id }
            val left = PastTeams.waiting(w, id).filter { PastPlaces.fits(l, it.second.country) }
            assertTrue("${l.name}: ${made.map { it.name }} while ${left.take(3).map { it.second.name }} wait", made.isEmpty() || left.isEmpty())
        }
        for (id in titles) assertEquals("$id: past teams without a place", emptyList<String>(), idle(w, id).map { it.second.name }.take(5))
        assertTrue("told in the news", w.news.any { it.title.contains("back in professional") })
        assertTrue("and in the inbox", w.inbox.any { it.subject == "Real teams of the past are back" })
        assertEquals(emptyList<String>(), Invariants.world(w).violations)

        // Once only, and the season runs with them.
        val teams = w.teams.filter { it.active }.map { it.id }
        PastPlaces.ensure(w); assertEquals(teams, w.teams.filter { it.active }.map { it.id })
        Advance.run(w, 130, false, { }, { false })
        for (c in w.comps) if (c.season == w.season && c.tier == CompTier.LEAGUE && c.status != 0) for (tid in c.teamIds) assertTrue("${c.name}: ${w.teams[tid].name} play", w.teams[tid].active)
        assertTrue("past teams have played", w.comps.any { c -> c.tier == CompTier.LEAGUE && c.status != 0 && c.teamIds.any { PastTeams.find(w.teams[it]) != null } })
        assertEquals(emptyList<String>(), Invariants.world(w).violations)
    }

    @Test fun inTheAmateurLeaguesTheyPlayAboveTheMadeUpClubs() {
        val w = old()
        // As the first versions with amateur leagues had them: made-up clubs only.
        w.amScenes.clear(); w.prospects.clear(); w.amateurNat = 0
        val waiting = PastTeams.waiting(w, "lol").filter { it.second.country == "KR" }
        val none = w.teams.filter { PastTeams.asleep(it) }.onEach { it.kind = PastTeams.ALIAS }
        Amateur.ensure(w)
        for (x in none) x.kind = ""
        w.amateurNat = 1
        val s = w.amScenes[Amateur.scene(w, "lol", "KR")]
        val made = Amateur.active(s).filter { s.clubs[it].teamId < 0 }
        assertTrue("made-up clubs only: ${made.size}", made.size >= 3 && made.none { s.clubs[it].past >= 0 })
        PastPlaces.open(w)
        assertEquals(2, w.amateurNat)
        val first = Amateur.active(s).filter { s.clubs[it].div == 0 }
        println("PAST KR: ${first.map { s.clubs[it].name }}")
        fun real(ci: Int) = s.clubs[ci].let { c -> w.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past)?.real == true }
        assertTrue("the first division is the real teams'", first.size == Amateur.DIVISION && first.all { real(it) })
        // From the top: real teams, then the made-up clubs.
        val divs = Amateur.active(s).groupBy { s.clubs[it].div }
        val lowestReal = divs.filterValues { l -> l.any { real(it) } }.keys.max(); val highestMade = divs.filterValues { l -> l.any { !real(it) } }.keys.min()
        assertTrue("real clubs down to division ${lowestReal + 1}, made-up ones from division ${highestMade + 1}", highestMade >= lowestReal)
        assertTrue(waiting.all { (x, _) -> x.active || Amateur.placeOf(w, x) != null })
        assertFalse(w.amScenes.any { x -> x.status == AmScene.AMATEUR && Amateur.active(x).size < Amateur.LEAST })
    }
}
