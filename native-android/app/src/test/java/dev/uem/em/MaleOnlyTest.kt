package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.data.NameBank
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.MaleOnly
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The game's players and staff are men (the owner's choice, 15 Dec 2026): generated names are men's, new worlds run no
 * Game Changers circuit, and an older save is converted once (women's names of fictional people, former players on the
 * staff, Game Changers events and clubs).
 */
class MaleOnlyTest {
    @Test fun generatedNamesAreMens() {
        TestData.init()
        val rng = Rng.of("men")
        for (nat in listOf("KR", "CN", "VN", "RU", "PL", "US", "BR", "ES", "PH", "IN", "ID", "SA", "IS", "CZ")) {
            var women = 0
            val examples = ArrayList<String>()
            repeat(500) {
                val (f, l) = NameBank.person(rng, nat)!!
                if (NameBank.origin(nat, f, l)?.female == true) { women++; if (examples.size < 3) examples.add("$f $l") }
            }
            // A given name can be a man's in one of a country's name pools and a woman's in another (Andrea in Switzerland):
            // the look-up may then guess wrong now and then, but no name is drawn from the women's lists.
            assertTrue("$nat: $women of 500 read as women's names $examples", women <= 2)
        }
    }

    @Test fun newWorldsHaveMenOnly() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "menonly", "M", Dates.day(2026, 11, 21), fictional = true)
        Circuits.ensure(w)
        val women = w.players.filter { !it.real && NameBank.origin(it.nat, it.first, it.last)?.female == true }
        assertTrue("players with women's names: ${women.take(5).map { "${it.first} ${it.last} (${it.nat})" }}", women.isEmpty())
        val staff = w.staff.filter { !it.real && NameBank.origin(it.nat, it.first, it.last)?.female == true }
        assertTrue("staff with women's names: ${staff.take(5).map { "${it.first} ${it.last} (${it.nat})" }}", staff.isEmpty())
        assertTrue(w.teams.none { it.kind == Circuits.GC })
        assertTrue(w.comps.none { it.circuit == Circuits.GC })
        assertEquals(1, w.maleFix)
    }

    @Test fun olderSavesAreConvertedOnce() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "menfix", "M", Dates.day(2026, 11, 21), fictional = true)
        Circuits.ensure(w)
        // An older save: women's names on fictional players and staff, a former player coaching, a Game Changers club
        // whose players are registered for the circuit, and a Game Changers event not started yet.
        val kr = w.players.first { !it.real && it.nat == "KR" }
        kr.first = "Seo-yeon"; kr.last = "Kim"
        val ru = w.players.first { !it.real && it.nat == "RU" }
        ru.first = "Anna"; ru.last = "Ivanova"
        val handle = kr.handle
        val coach = w.staff.first { !it.real && it.playerId < 0 }
        coach.playerId = kr.id; coach.first = kr.first; coach.last = kr.last
        val analyst = w.staff.first { !it.real && it.playerId < 0 && it !== coach }
        analyst.nat = "KR"; analyst.first = "Seo-yeon"; analyst.last = "Park"
        val gc = w.teams.first { it.active && it.kind == Circuits.AMATEUR && it.roster.isNotEmpty() }
        gc.kind = Circuits.GC
        val gcPlayers = gc.roster.toList()
        for (pid in gcPlayers) w.players[pid].circuits = Circuits.GC
        val ev = w.comps.first { it.status == 0 && it.circuit == Circuits.AMATEUR }
        ev.circuit = Circuits.GC
        w.maleFix = 0
        val inbox = w.inbox.size

        MaleOnly.migrate(w)

        assertEquals(false, NameBank.origin("KR", kr.first, kr.last)?.female)
        assertEquals("a man's family name stays", "Kim", kr.last)
        assertEquals("the in-game name stays", handle, kr.handle)
        assertEquals(false, NameBank.origin("RU", ru.first, ru.last)?.female)
        assertNotEquals("a woman's form of a family name becomes a man's", "Ivanova", ru.last)
        assertEquals("a former player on the staff takes the new name", kr.first to kr.last, coach.first to coach.last)
        assertEquals(false, NameBank.origin("KR", analyst.first, analyst.last)?.female)
        assertEquals("Park", analyst.last)
        assertEquals(2, ev.status)
        assertTrue(ev.name, ev.name.endsWith("(cancelled)"))
        assertFalse("a Game Changers club with no event left folds", gc.active)
        assertTrue(gc.roster.isEmpty())
        assertTrue(gcPlayers.none { Circuits.GC in w.players[it].circuits.split(',') })
        assertEquals(inbox + 1, w.inbox.size)
        assertEquals(1, w.maleFix)

        // Once only: a second load changes nothing.
        val names = kr.first to ru.last
        MaleOnly.migrate(w)
        assertEquals(inbox + 1, w.inbox.size)
        assertEquals(names, kr.first to ru.last)
    }
}
