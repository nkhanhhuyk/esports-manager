package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.CupGuest
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.OwnCup
import dev.uem.em.mgmt.OwnCups
import dev.uem.em.model.CompTier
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

/** Your organisation holds a cup: it asks clubs, they answer, the cup is played, and the accounts add up (see [OwnCups]). */
class OwnCupsTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun ready() { TestData.init(); BoxStore.clear() }

    private fun world(seed: String, club: String, day: Int = Dates.day(2026, 12, 1)): World = WorldGen.create(TestData.source, seed, "Cups", day, titles = listOf("lol")).also { w ->
        w.simDetail = "fast"; w.role = "gm"; w.spectator = false
        w.userOrg = w.teams.first { it.titleId == "lol" && it.name == club }.orgId; Career.setupBoard(w)
    }
    private fun until(w: World, day: Int) { if (day > w.day) Advance.run(w, day - w.day) }
    /** The clubs most likely to come. */
    private fun willing(w: World, c: OwnCup) = OwnCups.candidates(w, c).sortedByDescending { OwnCups.chance(w, c, it) }

    @Test
    fun fromTheInvitationsToTheAccounts() {
        val w = world("cup one", "FURIA")
        val o = w.orgs[w.userOrg]; val me = w.teams.first { it.orgId == o.id && it.titleId == "lol" && it.parentId < 0 }
        val c = OwnCups.plan(w)!!
        assertEquals(listOf(c), OwnCups.mine(w)); assertEquals(o.id, c.orgId); assertEquals("lol", c.titleId); assertEquals(OwnCups.PLANNED, c.status)
        // Every weekend is at least two weeks away and ends on a Sunday, the one in January before the leagues begin.
        for (i in OwnCups.DATES.indices) { val d = OwnCups.next(w, c, i); assertTrue(d >= w.day + OwnCups.LEAD); if (OwnCups.DATES[i].sunday) assertEquals(0, Dates.dow(d + OwnCups.days(c) - 1)) else assertTrue(Dates.dom(d) in 4..6) }
        c.date = 0; c.size = 4; c.hall = 4; c.ticket = 20.0; c.prize = 25_000.0
        assertEquals(Dates.day(2027, 1, 5), OwnCups.first(w, c))
        // Big clubs ask for more than small ones and come less readily; a better offer helps.
        val all = OwnCups.candidates(w, c); val big = all.first { it.name == "T1" }; val small = willing(w, c).first()
        assertTrue(all.none { it.orgId == o.id || it.parentId >= 0 || it.nationalOf.isNotEmpty() })
        assertTrue(OwnCups.asks(w, c, big) > OwnCups.asks(w, c, small)); assertTrue(OwnCups.chance(w, c, big) < 0.2); assertTrue(OwnCups.chance(w, c, small) > 0.6)
        val usual = OwnCups.chance(w, c, small); c.purse = 0; assertTrue(OwnCups.chance(w, c, small) < usual); assertTrue(OwnCups.offered(w, c, small) < OwnCups.asks(w, c, small)); c.purse = 1

        // Three are asked. The plan stands from then on, and companies make offers.
        for (t in willing(w, c).take(3)) OwnCups.invite(w, c, t).let { assertTrue(it.text, it.ok) }
        assertEquals(OwnCups.ASKING, c.status); assertFalse(OwnCups.open(c)); assertEquals(0, OwnCups.places(c)); assertEquals(3, c.offers.size)
        assertFalse("no place left", OwnCups.invite(w, c, big).ok)
        assertTrue(c.guests.all { it.status == OwnCups.ASKED && it.answer in w.day + 2..w.day + 5 })
        OwnCups.rename(w, c, "Another name"); assertFalse(c.name == "Another name")
        val sponsor = c.offers.maxBy { it.bonus }; assertTrue(OwnCups.sign(w, c, sponsor).ok); assertFalse("one only", OwnCups.sign(w, c, sponsor).ok)

        // The cup survives saving.
        val store = SaveStore(folder.newFolder()); store.save("cup", w, "cup")
        val again = store.load("cup").ownCups.single()
        assertEquals(c.guests.map { it.team to it.fee }, again.guests.map { it.team to it.fee }); assertEquals(sponsor.name, again.sponsor?.name); assertEquals(c.start, again.start); assertEquals(c.name, again.name)

        // Within a week everybody has answered; who said no leaves a place, which is filled before the start at the latest.
        val before = o.balance; val notes = w.inbox.size
        until(w, w.day + 6)
        assertTrue(c.guests.none { it.status == OwnCups.ASKED }); assertTrue(w.inbox.drop(notes).any { OwnCups.wrote(w, it) === c })
        assertTrue(c.guests.filter { it.status == OwnCups.NOT }.all { it.why.isNotEmpty() })
        until(w, OwnCups.closes(w, c))
        val comp = w.comps[c.compId]
        assertEquals(OwnCups.SET, c.status); assertEquals(CompTier.CUSTOM, comp.tier); assertEquals(4, comp.entrants.single().removePrefix("ids:").split(',').size); assertTrue("ids" in comp.entrants.single())
        assertEquals(2027, comp.season); assertTrue(comp.host.endsWith(", BR")); assertTrue(OwnCups.cupOf(w, comp) === c)
        assertTrue("clubs, hall and prize money are paid", c.book.count { it.sum < 0 } == 3); assertTrue(c.book.any { sponsor.name in it.what && it.sum == sponsor.sum })
        assertFalse("too late to ask", OwnCups.invite(w, c, big).ok)

        // It is played on its two days; in the evening the people are counted.
        val start = c.start
        until(w, start - 1); assertTrue(c.crowds.isEmpty()); assertEquals(0, comp.attendance)
        until(w, start); assertEquals(1, c.crowds.size); assertEquals(c.crowds[0], comp.attendance); assertEquals(2, w.fixtures.count { it.compId == comp.id && it.done })
        assertFalse("no way back once it has begun", OwnCups.callOff(w, c).ok)
        until(w, start + 3)
        assertTrue(comp.done); assertEquals(OwnCups.PLANNED, c.status); assertEquals(4, comp.placements.size); assertTrue(me.id in comp.placements)
        val y = c.years.single()
        assertEquals(comp.id, y.compId); assertEquals(comp.placements, y.clubs); assertTrue(y.crowd in 2..y.seats); assertEquals(600 * 2, y.seats)
        // What the books of the organisation say is what the cup's accounts say.
        val lines = o.ledger.filter { it.kind == "own-cup" }
        assertTrue(abs(lines.filter { it.amount > 0 }.sumOf { it.amount } - y.income) < 10); assertTrue(abs(-lines.filter { it.amount < 0 }.sumOf { it.amount } - y.costs) < 10)
        assertTrue(y.costs > 25_000); assertTrue(y.income > 0); assertTrue(o.balance < before + y.income)
        assertEquals(w.teams[y.clubs.first()].trophies.last().compId, comp.id)
        assertTrue(w.inbox.last { OwnCups.wrote(w, it) === c }.subject.endsWith("win it"))
        println("OWNCUP ${comp.name}: ${y.clubs.joinToString { w.teams[it].name }} · ${y.crowd} of ${y.seats} · in ${y.income.toInt()}, out ${y.costs.toInt()} · renown ${"%.1f".format(c.renown)}")
        // The next one is the same weekend a year later, and nobody has been asked for it yet.
        assertTrue(c.guests.isEmpty()); assertEquals(2028, Dates.year(OwnCups.first(w, c)))
        // (Once a year: not in March or July of the same one, but in November.)
        assertEquals(listOf(2028, 2028, 2028, 2027), OwnCups.DATES.indices.map { Dates.year(OwnCups.next(w, c, it)) })
        assertTrue(OwnCups.chance(w, c, w.teams[y.clubs.first { it != me.id }]) > 0)
        val r = Invariants.world(w); assertTrue(r.violations.joinToString("\n"), r.ok)
    }

    @Test
    fun theStaffFillTheFieldAndHoldItEveryYear() {
        val w = world("cup two", "Gen.G Esports")
        val o = w.orgs[w.userOrg]; o.balance = 5_000_000.0
        val c = OwnCups.plan(w)!!
        c.date = 0; c.size = 8; c.yearly = true
        assertEquals(Dates.day(2027, 1, 4), OwnCups.first(w, c)); assertEquals(3, OwnCups.days(c))
        // (45 days before the start the staff begin by themselves.)
        until(w, w.day + 1)
        assertEquals(OwnCups.ASKING, c.status); assertTrue(c.staff); assertEquals(7, c.guests.size); assertEquals(0, OwnCups.places(c))
        until(w, OwnCups.closes(w, c))
        assertEquals(OwnCups.SET, c.status); assertNotNull("the staff took a sponsor", c.sponsor); assertEquals(7, c.guests.count { it.status == OwnCups.COMING })
        val comp = w.comps[c.compId]
        until(w, Dates.day(2027, 1, 8))
        assertTrue(comp.done); assertEquals(8, c.years.single().clubs.size); assertEquals(3, w.fixtures.filter { it.compId == comp.id }.map { it.day }.distinct().size)
        assertTrue("it stays yearly", c.yearly); assertEquals(OwnCups.PLANNED, c.status)
        println("OWNCUP ${comp.name}: ${c.years.single().clubs.joinToString { w.teams[it].name }} · ${c.years.single().crowd} of ${c.years.single().seats}")
    }

    @Test
    fun aCupThatIsCalledOff() {
        val w = world("cup three", "FURIA")
        val o = w.orgs[w.userOrg]; val c = OwnCups.plan(w)!!; c.date = 0; c.size = 4
        // While clubs are still being asked it costs nothing.
        val money = o.balance
        assertTrue(OwnCups.leaveToStaff(w, c).ok); assertTrue(OwnCups.callOff(w, c).ok)
        assertEquals(OwnCups.PLANNED, c.status); assertTrue(c.guests.isEmpty()); assertEquals(0, c.start); assertEquals(money, o.balance, 0.5)
        // Nobody can come: it is not held, and nobody is paid.
        c.start = w.day + 4; c.status = OwnCups.ASKING
        for (t in OwnCups.candidates(w, c)) c.guests.add(CupGuest(t.id, 1_000.0, OwnCups.NOT, w.day, "busy"))
        OwnCups.daily(w)
        assertEquals(OwnCups.PLANNED, c.status); assertEquals(money, o.balance, 0.5); assertTrue(w.inbox.last().subject.endsWith("not this time")); assertEquals(-1, c.compId)
        // Once the field is complete, the clubs and the hall have been paid; the prize money comes back.
        c.guests.clear(); assertTrue(OwnCups.leaveToStaff(w, c).ok)
        until(w, OwnCups.closes(w, c)); assertEquals(OwnCups.SET, c.status)
        val comp = w.comps[c.compId]; val prize = c.prize; val sum = c.sponsor!!.sum; val now = o.balance
        assertTrue(OwnCups.callOff(w, c).ok); assertEquals(2, comp.status); assertTrue(comp.name.endsWith("(cancelled)")); assertEquals(now + prize - sum, o.balance, 1.0)
        // The day it would have begun nothing is played.
        until(w, comp.startDay + 1); assertTrue(w.fixtures.none { it.compId == comp.id }); assertTrue(c.years.isEmpty())
        assertTrue(OwnCups.close(w, c).ok); assertTrue(OwnCups.mine(w).isEmpty())
        // A role without a say in the money has none in this either.
        w.role = "head-coach"; assertNotNull(OwnCups.blocked(w)); assertNull(OwnCups.plan(w))
        assertTrue(Economy.prizeShares(4).sum() in 0.5..1.001)
    }
}
