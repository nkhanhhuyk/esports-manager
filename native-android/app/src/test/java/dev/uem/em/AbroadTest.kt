package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Abroad
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.League
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One organisation with several teams in one game, each in a country of its own (the owner, 30 Dec 2026: "onic is Indonesian but their Philippines team is onic ph"). */
class AbroadTest {
    private fun world(vararg titles: String): World {
        TestData.init()
        return WorldGen.create(TestData.source, TestData.seed("abroad"), "E", Dates.day(2026, 11, 21), titles = titles.toList()).also { PastPlaces.open(it); played(it) }
    }

    private fun winter(w: World) {
        w.season++; w.day = Dates.day(w.season, 1, 1)
        Expansion.winterParts(w, w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }).runAll()
    }

    private fun root(w: World, l: League): Int { var x = l; while (x.upperId >= 0) x = w.leagues[x.upperId]; return x.id }
    private fun first(w: World, name: String, title: String) = w.teams.first { it.titleId == title && it.name == name && Expansion.senior(it) }

    /** What holds for every organisation with several teams in a game of which one was started now. */
    private fun sound(w: World, o: Org, title: String) {
        val all = Abroad.teams(w, o, title)
        val homes = all.map { Amateur.home(w, it) }
        assertEquals("${o.name}: ${all.map { it.name }} in $homes", homes.size, homes.toSet().size)
        assertTrue(all.size <= Abroad.MOST)
        val roots = all.filter { it.leagueId >= 0 }.map { root(w, w.leagues[it.leagueId]) }
        assertEquals("${o.name}: two teams in one pyramid", roots.size, roots.toSet().size)
    }

    @Test fun yoursInEveryWay() {
        for (way in Expansion.Way.entries) {
            val w = world("lol")
            val t1 = first(w, "T1", "lol"); val o = w.orgs[t1.orgId]
            w.userOrg = o.id; w.role = "owner"; o.balance = 90_000_000.0
            assertTrue(Abroad.reach(w, o, "lol").let { it.ok && it.why.contains("enough") })
            val all = Abroad.offers(w, o, "lol")
            assertTrue("none at home", all.none { it.country == "KR" })
            assertTrue("none below the LCK", all.none { x -> x.league?.let { root(w, it) == root(w, w.leagues[t1.leagueId]) } == true })
            assertTrue("many countries: ${all.map { it.country }.toSet().size}", all.map { it.country }.toSet().size >= 20)
            val x = all.first { it.way == way && it.country !in listOf("KR", "GB") }
            assertEquals("Arranged: T1 ${x.country} from 1 January.", Expansion.plan(w, o, x))
            assertEquals(x.club?.id, Expansion.arranged(w, o)!!.club?.id)
            winter(w)
            val team = Abroad.teams(w, o, "lol").single { it.id != t1.id }
            println("ABROAD $way: ${team.name} (${team.short}) of ${o.name}, ${if (team.leagueId >= 0) w.leagues[team.leagueId].name else team.kind}; ${w.news.last { team.id in it.teamIds }.let { it.title + ": " + it.body }}")
            assertEquals("T1 ${x.country}", team.name); assertEquals("T1${x.country}", team.short)
            assertEquals(x.country, team.country); assertEquals("the organisation stays at home", "KR", o.country)
            assertEquals(90_000_000.0 - x.cost, o.balance, 1.0)
            assertTrue(w.news.any { it.title.startsWith("T1 start a second LoL team, in ") && team.id in it.teamIds })
            assertTrue(w.inbox.any { it.subject == "${team.name} start" })
            sound(w, o, "lol")
            assertTrue("one team a country", Abroad.offers(w, o, "lol").none { it.country == x.country })
            if (way == Expansion.Way.AMATEUR) assertTrue(AmateurJobs.runs(w, team)) else assertEquals(x.league!!.id, team.leagueId)
            if (way == Expansion.Way.CLUB) sister(w, o, t1, team)
        }
    }

    /** A player goes to a sister team without a fee, and the other organisations use their benches. */
    private fun sister(w: World, o: Org, a: Team, b: Team) {
        w.day = Dates.day(w.season, 1, 4)
        // (Somebody the import limit of the other league allows.)
        fun bench(level: Double): Player = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.enrolled.isBlank() }.let { l -> val fits = dev.uem.em.mgmt.Imports.fitter(w, b); l.filter { fits(it) } }.maxBy { it.ca }.also { p ->
            p.teamId = a.id; p.salary = 30_000.0; p.contractEnd = w.season + 1; a.roster.add(p.id); p.ca = level
        }
        val p = bench(50.0)
        assertEquals(listOf(b.id), Abroad.sisters(w, p).map { it.id })
        val money = o.balance
        assertTrue(Abroad.move(w, p, b).let { println("ABROAD ${it.text}"); it.ok })
        assertEquals(b.id, p.teamId); assertTrue(p.id in b.roster && p.id !in a.roster); assertEquals(money, o.balance, .01)
        assertEquals(w.season + 1, p.contractEnd); assertEquals(Abroad.MOVED, w.transfers.last().kind)
        assertFalse("not while the window is closed", Dates.day(w.season, 4, 2).let { d -> val now = w.day; w.day = d; Abroad.move(w, p, a).also { w.day = now }.ok })
        // The same organisation without a manager: somebody far better than the sister's starter sits on the bench.
        val star = bench(99.0)
        a.lineup = a.roster.filter { it != star.id }.take(5).toMutableList()
        w.userOrg = -1
        Abroad.share(w)
        assertEquals("sent to the sister team", b.id, star.teamId)
        assertTrue(w.news.any { it.title == "T1 send ${star.handle} to ${b.name}" })
    }

    /** Nobody else than the strong and the popular; the answer says what is missing. */
    @Test fun aSmallClubCannot() {
        val w = world("lol")
        val scale = Abroad.Scale(w)
        val small = w.teams.filter { Expansion.senior(it) && it.titleId == "lol" }.minBy { w.orgs[it.orgId].fans }
        val o = w.orgs[small.orgId]
        w.userOrg = o.id; w.role = "owner"; o.balance = 90_000_000.0
        val no = Abroad.reach(w, o, "lol", scale)
        assertFalse(no.ok); assertTrue(no.why, no.why.startsWith("Not strong or popular enough yet.") && "supporters (now" in no.why)
        val x = Abroad.offers(w, o, "lol").first()
        assertEquals(no.why, Expansion.plan(w, o, x)); assertEquals(null, o.newTeam)
        val all = w.orgs.filter { q -> Abroad.teams(w, q, "lol").any { Expansion.senior(it) } }
        val may = all.count { Abroad.reach(w, it, "lol", scale).ok }
        println("ABROAD $may of ${all.size} organisations are strong or popular enough")
        assertTrue("$may of ${all.size}", may in all.size / 20..all.size / 3)
    }

    /** The other organisations do it too: a few in a winter over all games, never two in one country or pyramid. */
    @Test fun othersDoTheSame() {
        val w = world("mlbb", "valorant", "dota2")
        val before = w.teams.size; var n = 0
        repeat(5) {
            winter(w)
            for (o in w.orgs) for (id in w.titles) {
                val all = Abroad.teams(w, o, id)
                val new = all.filter { it.id >= before && it.foundedDay == w.day }
                if (all.size < 2 || new.isEmpty()) continue
                n++; sound(w, o, id)
                val t = new.single()
                println("ABROAD ${w.season}: ${o.name} [${o.country}] ${all.joinToString { "${it.name} (${Amateur.home(w, it)}, ${if (it.leagueId >= 0) w.leagues[it.leagueId].short else it.kind})" }}")
                assertTrue(t.name, if (Amateur.home(w, t) == o.country) t.name.startsWith(o.name) else t.name.startsWith("${o.name} ${Abroad.letters(t.country)}"))
                assertNotNull(w.news.lastOrNull { t.id in it.teamIds && it.title.startsWith("${o.name} start a ") })
            }
        }
        println("ABROAD $n in five winters over ${w.titles.size} games")
        assertTrue("$n", n in 1..15)
    }
}
