package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Kit
import dev.uem.em.mgmt.Shirt
import dev.uem.em.mgmt.Shirts
import dev.uem.em.model.Sponsor
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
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

/** The shirt of a season: its design, what supporters think of it, how it sells, and that the money adds up (see [Shirts]). */
class ShirtsTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun ready() { TestData.init(); BoxStore.clear(); BoxStore.store = null }

    private fun world(seed: String, club: String, day: Int = Dates.day(2026, 12, 28)): World = WorldGen.create(TestData.source, seed, "Shirts", day, titles = listOf("lol")).also { w ->
        w.simDetail = "fast"; w.role = "gm"; w.spectator = false
        w.userOrg = w.teams.first { it.titleId == "lol" && it.name == club }.orgId; Career.setupBoard(w)
    }
    private fun until(w: World, day: Int) { if (day > w.day) Advance.run(w, day - w.day) }

    @Test
    fun everyClubHasAShirtOfItsOwn() {
        val w = world("shirts one", "T1")
        val all = Shirts.voters(w).map { o -> o to Shirts.kit(w, o, w.season) }
        assertTrue(all.size > 100)
        for ((o, k) in all) { assertEquals(k, Kit.parse(k.encode())); assertEquals("the same every time", k, Shirts.kit(w, o, w.season)); assertTrue("${o.name}: name and number can be read", Shirts.contrast(k.c3, k.c1) > 2.0) }
        assertTrue("designs differ", all.map { it.second.encode() }.distinct().size > all.size * .95)
        assertTrue("a new one most years", all.count { (o, k) -> Shirts.kit(w, o, w.season + 1) != k } > all.size * .9)
        val looks = all.map { (o, k) -> Shirts.rate(w, o, k, w.season).also { l -> assertTrue(l.parts.all { it.got in 0..it.of }); assertEquals(100, l.parts.sumOf { it.of }) }.total }
        println("SHIRTS ${all.size} clubs, supporters give ${looks.min()} to ${looks.max()}, on average ${"%.1f".format(looks.average())}")
        assertTrue("as many sell better as worse than usual", looks.average() in Shirts.USUAL - 6.0..Shirts.USUAL + 6.0); assertTrue("some are loved, some are not: ${looks.min()} to ${looks.max()}", looks.max() > 88 && looks.min() < 58)
        // The fashion changes, and it is the same for everybody.
        assertTrue((2027..2036).map { Shirts.fashion(w, it).says }.distinct().size >= 9)
        assertNull(Kit.parse("nonsense")); assertEquals(0, Kit.parse("v1|p=99|a=red")!!.pattern)
    }

    @Test
    fun fromTheStudioToTheVoteAndTheSale() {
        val w = world("shirts two", "T1"); val o = w.orgs[w.userOrg]
        // (A new career begins without a sponsor of yours: you choose them yourself.)
        assertEquals("no company yet", emptyList<Any>(), Shirts.companies(w, o, 2027)); o.sponsors.add(Sponsor("Nexa Energy", 20_000.0, 2028)); o.sponsors.add(Sponsor("Volta Bank", 12_000.0, 2028))
        val s = Shirts.draft(w)!!
        assertEquals(2027, s.season); assertTrue("one draft", Shirts.draft(w) === s); assertEquals(Shirts.DRAFT, s.status); assertEquals("the best payer", "Nexa Energy", s.sponsor)
        // What supporters like: your colours, readable, new, in fashion.
        val f = Shirts.fashion(w, 2027); val k = Kit.parse(s.kit)!!
        val good = k.copy().also { it.pattern = f.patterns[0]; it.collar = f.collar; it.sleeves = f.sleeves }
        val bad = k.copy().also { it.c1 = "#F472B6"; it.c2 = "#22C55E"; it.c3 = "#F9A8D4" }
        val best = Shirts.rate(w, o, good, 2027).total; val worst = Shirts.rate(w, o, bad, 2027).total
        println("SHIRTS good $best, bad $worst; ${Shirts.describe(good)}")
        assertTrue(best >= Shirts.rate(w, o, k, 2027).total); assertTrue(worst < 50); assertTrue(best > worst + 25)
        s.kit = good.encode()
        // Dearer means fewer; a company on it means money now and fewer sold.
        val usual = Shirts.forecast(w, s); s.price += 30; val dear = Shirts.forecast(w, s); s.price -= 30; assertTrue(dear.usual < usual.usual)
        val sponsor = s.sponsor; s.sponsor = ""; val none = Shirts.forecast(w, s); s.sponsor = sponsor; assertTrue(none.usual > usual.usual); assertEquals(0.0, none.pays, 0.0); assertTrue(usual.pays > 0)
        println("SHIRTS T1 expect ${usual.low}..${usual.usual}..${usual.high} at ${s.price}, first batch ${usual.first} for ${usual.batch.toInt()}, company ${usual.pays.toInt()}, left ${usual.left.toInt()}")

        val before = Economy.monthly(w, o).revenue["Merchandise"]!!
        assertTrue(Shirts.present(w, s).ok); assertFalse(Shirts.present(w, s).ok)
        assertEquals(Shirts.ON_SALE, s.status); assertEquals(Dates.day(2027, 1, 2), s.from); assertNull("one a season", Shirts.draft(w)); assertEquals("T1 show their shirt for 2027", w.news.last().title)
        assertEquals("the rest of the merchandise goes on", before * (1 - Shirts.PART), Economy.monthly(w, o).revenue["Merchandise"]!!, 1.0)
        SaveStore(folder.newFolder()).let { x -> x.save("shirt", w, "shirt"); x.load("shirt").shirts.single() }.let { x -> assertEquals(s.kit, x.kit); assertEquals(s.made, x.made); assertEquals(s.sponsor, x.sponsor); assertEquals(s.book.size, x.book.size) }

        until(w, s.from + 6); assertEquals(0, s.sold)
        until(w, s.from + 7); assertEquals(1, s.weeks.size); assertTrue(s.sold > 0); assertTrue(w.inbox.any { it.subject == "The first week of the new shirt" && Shirts.wrote(it) })
        assertTrue("the first week is the best", s.weeks[0] > usual.usual / 25)
        assertTrue("names on the back", Shirts.names(s).sumOf { it.second } in s.sold / 2..s.sold)
        // The vote in February, and the books of two months.
        until(w, Shirts.voteDay(2027)); assertTrue(s.vote in 1..s.voters); assertTrue(w.news.any { it.title.endsWith("have the shirt of the season") })
        until(w, Dates.day(2027, 3, 2))
        println("SHIRTS weeks ${s.weeks}, vote ${s.vote} of ${s.voters}, names ${Shirts.names(s).take(3).joinToString { (id, n) -> "${w.players[id].handle} $n" }}")
        val booked = o.ledger.filter { it.kind == "shirts" }.sumOf { it.amount }
        assertTrue("what is booked and what waits for the next month is what the accounts say", abs(booked + s.open - (s.income - s.costs)) < 5)
        assertEquals(s.weeks.sum(), s.sold); assertTrue(s.sold <= s.made)
        assertTrue(Economy.monthly(w, o).revenue["Shirts"]!! > 0)
        Invariants.world(w).let { assertTrue(it.violations.joinToString(), it.ok) }

        // The new year: what is left goes in the sale, and the next can be designed.
        val left = s.left; w.season++; Shirts.newYear(w)
        assertEquals(Shirts.OVER, s.status); assertEquals((left * .6).toInt(), s.sold - s.weeks.sum()); assertEquals("The shirt of 2027 in numbers", w.inbox.last().subject)
        assertTrue(abs(o.ledger.filter { it.kind == "shirts" }.sumOf { it.amount } - (s.income - s.costs)) < 5)
        assertEquals(before, Economy.monthly(w, o).revenue["Merchandise"]!!, before * .25); assertEquals(2028, Shirts.draft(w)!!.season)
        assertEquals("last year's look counts as old", Kit.parse(s.kit), Shirts.kit(w, o, 2027))
    }

    @Test
    fun theStaffDoItWithoutYou() {
        val w = world("shirts three", "FURIA"); val o = w.orgs[w.userOrg]
        until(w, Shirts.latest(2027) - 1); assertNull(Shirts.onSale(w))
        until(w, Shirts.latest(2027))
        val s = Shirts.onSale(w)!!
        assertTrue(s.staff); assertTrue(w.inbox.any { it.subject == "The shirt for 2027" }); assertEquals(Shirts.design(w, o, 2027).encode(), s.kit); assertTrue(s.made > 0)
        // Too few made: they are gone, and more come when the staff may order them.
        val few = Shirt(2027, o.id, s.kit, price = 65.0).also { it.status = Shirts.ON_SALE; it.from = s.from; it.look = 90; it.made = 12; it.again = false }
        w.shirts.clear(); w.shirts.add(few)
        until(w, s.from + 7); assertEquals(12, few.sold); assertEquals(0, few.left); assertTrue(w.inbox.last { Shirts.wrote(it) }.subject in listOf("The shirt is sold out", "The first week of the new shirt"))
        few.again = true; few.made += 3
        until(w, s.from + 14); assertTrue("another batch is on its way", few.coming > 0)
        val more = few.coming; until(w, few.comes); assertEquals(0, few.coming); assertTrue(few.made >= 15 + more)
        // The price, the look and the cloth.
        few.price = 65.0; few.cloth = 1; val fair = Shirts.pull(o, few, 70); few.price = 120.0; assertTrue(Shirts.pull(o, few, 70) < fair * .5); few.price = 65.0; assertTrue(Shirts.pull(o, few, 90) > fair * 1.2)
        assertNotNull(Shirts.names(few).firstOrNull())
    }
}
