package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Farewells
import dev.uem.em.mgmt.Market
import dev.uem.em.model.Fixture
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.abs

/** One more evening for a legend who has stopped: who comes, what it costs, and that it counts for nothing (see [Farewells]). */
class FarewellsTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun ready() { TestData.init(); BoxStore.clear(); BoxStore.store = null }

    private fun world(seed: String, club: String): World = WorldGen.create(TestData.source, seed, "Goodbye", Dates.day(2027, 1, 2), titles = listOf("lol")).also { w ->
        w.simDetail = "fast"; w.role = "gm"; w.spectator = false
        w.userOrg = w.teams.first { it.titleId == "lol" && it.name == club }.orgId; Career.setupBoard(w)
    }
    private fun until(w: World, day: Int) { if (day > w.day) Advance.run(w, day - w.day) }
    private fun player(w: World, handle: String) = w.players.first { it.titleId == "lol" && it.handle == handle && it.real }
    private fun stops(w: World, p: Player) { Market.leave(w, p, "retired"); p.retiredSeason = w.season }

    @Test
    fun aLegendSaysGoodbye() {
        val w = world("goodbye one", "T1")
        val faker = player(w, "Faker"); val t1 = w.teams[faker.teamId]; val o = w.orgs[t1.orgId]
        assertEquals(w.userOrg, o.id); assertEquals("They have not stopped playing.", Farewells.blocked(w, faker))
        stops(w, faker)
        Farewells.winter(w)
        val f = Farewells.of(w, faker)!!
        assertEquals(t1.id, f.teamId); assertEquals(Farewells.DRAFT, f.status); assertEquals(w.day + 30, f.decide)
        println("FAREWELL ${faker.handle}: ${f.years}, ${f.titles} titles, ${f.points} points, legacy ${f.legacy.toInt()}")
        assertTrue("years with T1", f.years.containsAll((2020..2026).toList())); assertTrue("titles with T1", f.titles >= 3); assertTrue(f.points >= Farewells.LEGEND)
        assertTrue(w.inbox.last().subject == "Faker has stopped playing" && Farewells.wrote(w, w.inbox.last()) === f)

        // Old teammates come, also from other clubs; today's players are on the other side.
        val who = Farewells.people(w, f)
        assertTrue(who.mates.any { it.p.handle == "Gumayusi" }); assertTrue(who.mates.any { it.p.handle == "Keria" && it.years >= 5 && it.titles >= 3 })
        val five = Farewells.lineup(w, f, who, false)
        println("FAREWELL beside: ${five.joinToString { w.players[it].let { p -> "${p.handle} ${p.mainRole}" } }}")
        assertEquals(5, five.distinct().size); assertTrue(five.all { it >= 0 }); assertTrue(five.none { it in t1.roster }); assertEquals(faker.id, five[2])
        for ((i, id) in five.withIndex()) assertTrue(Catalogue.get("lol").lineup[i] in w.players[id].roles)
        // Against old rivals your own players can be on their side.
        f.rivals = true; assertTrue(Farewells.lineup(w, f, who, false).any { it in t1.roster }); assertTrue("rivals for every position", Farewells.lineup(w, f, who, true).all { it >= 0 }); f.rivals = false

        // You ask somebody else for the support position.
        val other = Farewells.choices(w, f, who, false, "support").map { it.p.id }.first { it !in five }
        Farewells.ask(w, f, false, 4, other); assertEquals(other, Farewells.lineup(w, f, who, false)[4])

        // Announced: a Friday, at least two weeks away; the plan stands, the hall can still be changed.
        assertTrue(Farewells.announce(w, f).ok); assertFalse(Farewells.announce(w, f).ok)
        assertEquals(Farewells.SET, f.status); assertEquals(5, Dates.dow(f.start)); assertTrue(f.start >= w.day + 14); assertEquals("T1 say goodbye to Faker", w.news.last().title)
        assertTrue(Farewells.changeable(f)); assertFalse(Farewells.open(f))
        SaveStore(folder.newFolder()).let { s -> s.save("bye", w, "bye"); s.load("bye").farewells.single() }.let { x -> assertEquals(f.side, x.side); assertEquals(f.start, x.start); assertEquals(f.years, x.years); assertEquals(f.hall, x.hall) }

        // A week before: the teams are named and the hall is paid.
        until(w, f.start - Farewells.NAMED - 1); assertEquals(Farewells.SET, f.status)
        until(w, f.start - Farewells.NAMED); assertEquals(Farewells.READY, f.status); assertFalse(Farewells.changeable(f)); assertFalse(Farewells.drop(w, f).ok)
        val side = w.teams[f.sideTeam]; val c = w.comps[f.compId]
        assertEquals("Faker & Friends", side.name); assertTrue(faker.id in side.roster && other in side.roster); assertEquals(t1.id, f.otherTeam); assertTrue(Farewells.isMatch(c)); assertTrue(Farewells.of(w, c) === f)
        assertTrue(f.costs > 0); assertEquals(0.0, f.income, 0.0)

        // Either side can win.
        val today = dev.uem.em.sim.Lineups.auto(w, t1)
        fun share(n: Int, quick: Boolean, from: Int): Int = (0 until n).count { i -> SeriesSim.run(w, Fixture(from + i, c.id, 0, "lol", f.start, side.id, t1.id, 3), arrayOf(side.lineup, today), quick = quick).let { it.wins[0] > it.wins[1] } } * 100 / n
        val quick = share(40, true, 8_000_000); val full = share(8, false, 8_100_000)
        println("FAREWELL ${side.name} win $quick % (quick model), $full % (full engine)")
        assertTrue("$quick %", quick in 20..80); assertTrue("$full %", full in 12..88)

        // The evening: it is played, people come, and it counts for nothing.
        until(w, f.start - 1)
        val games = faker.stats.sumOf { it.gp }; val season = other.let { w.players[it].stats.sumOf { s -> s.gp } }; val before = o.fans
        until(w, f.start)
        val fx = Farewells.match(w, f)!!
        assertEquals(Farewells.PLAYED, f.status); assertTrue(fx.done && fx.day == f.start && c.done); assertTrue(c.placements.isEmpty()); assertTrue(maxOf(fx.scoreA, fx.scoreB) == 2)
        assertEquals("no career statistics", games, faker.stats.sumOf { it.gp }); assertEquals(season, w.players[other].stats.sumOf { it.gp })
        assertTrue(faker.retired && faker.teamId < 0); assertTrue(side.trophies.isEmpty() && !side.active); assertTrue(t1.trophies.none { it.compId == c.id })
        assertNotNull("their line of the evening", c.pstats[faker.id]?.takeIf { it.gp >= 2 })
        assertTrue(f.crowd > 100); assertEquals(f.crowd, c.attendance); assertTrue(o.fans > before)
        val lines = o.ledger.filter { it.kind == "farewell" }
        assertTrue("the books say the same", abs(lines.sumOf { it.amount } - f.book.sumOf { it.sum }) < 1); assertEquals(5, f.book.size)
        println("FAREWELL ${Farewells.state(w, f)} | ${w.news.last { "goodbye to Faker" in it.title }.let { it.title + ": " + it.body }} | ${f.book.joinToString { "${it.what} ${it.sum.toInt()}" }}")
        assertTrue(w.inbox.any { it.subject.startsWith("Faker's farewell match: ") && Farewells.wrote(w, it) === f })
        assertEquals(listOf(f), Farewells.ofClub(w, o.id))
        Invariants.world(w).let { assertTrue(it.violations.joinToString(), it.ok) }
        // It is over: one farewell is enough.
        assertTrue(Farewells.plan(w, faker) === f)
        SaveStore(folder.newFolder()).let { s -> s.save("bye", w, "bye"); s.load("bye") }.let { x -> assertEquals(Farewells.state(w, f), Farewells.state(x, x.farewells.single())); assertEquals(f.book.size, x.farewells.single().book.size) }
    }

    @Test
    fun otherClubsDoItForTheirGreatest() {
        val w = world("goodbye two", "FURIA")
        val faker = player(w, "Faker"); val t1 = w.teams[faker.teamId]; val notes = w.inbox.size
        stops(w, faker)
        Farewells.winter(w)
        val f = Farewells.of(w, faker)!!
        assertEquals(t1.orgId, f.orgId); assertEquals(Farewells.SET, f.status); assertTrue("the money goes to somebody", f.purse in 1..2); assertEquals(notes, w.inbox.size)
        assertEquals("T1 say goodbye to Faker", w.news.last().title); assertEquals("T1 hold their farewell match.", Farewells.blocked(w, faker))
        assertNull(Farewells.plan(w, faker)); assertEquals(listOf(f), Farewells.ofClub(w, t1.orgId)); assertTrue(Farewells.ofClub(w, w.userOrg).isEmpty())
    }

    @Test
    fun whatYouDecide() {
        val w = world("goodbye three", "T1")
        val keria = player(w, "Keria"); val stranger = player(w, "Chovy")
        stops(w, keria); stops(w, stranger)
        assertEquals("They never played for your team.", Farewells.blocked(w, stranger)); assertNull(Farewells.plan(w, stranger))
        val f = Farewells.plan(w, keria)!!
        assertEquals(Farewells.DRAFT, f.status); assertTrue(Farewells.plan(w, keria) === f)
        // Money, visitors and the ticket: the dearer it is, the fewer come.
        f.hall = 5; f.ticket = 10.0; val cheap = Farewells.estimate(w, f); f.ticket = 80.0; val dear = Farewells.estimate(w, f)
        assertTrue(cheap.visitors > dear.visitors); assertTrue(cheap.lines.map { it.what }.containsAll(listOf("Tickets", "Broadcast"))); assertEquals(cheap.costs, dear.costs, 0.0)
        // Taken back before anybody knows, and planned again.
        val news = w.news.size
        assertTrue(Farewells.drop(w, f).ok); assertEquals(news, w.news.size); assertNull(Farewells.of(w, keria))
        val g = Farewells.plan(w, keria)!!; assertFalse(g === f)
        assertTrue(Farewells.announce(w, g).ok); assertTrue(Farewells.drop(w, g).ok); assertEquals("No farewell match for Keria", w.news.last().title); assertEquals(Farewells.OFF, g.status)
        // A year later it is too late.
        w.season += 2; assertEquals("They stopped too long ago.", Farewells.blocked(w, keria))
    }
}
