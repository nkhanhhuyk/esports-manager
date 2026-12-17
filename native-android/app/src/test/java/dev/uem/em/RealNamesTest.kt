package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.data.NameBank
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.RealNames
import dev.uem.em.ui.FaceArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real players and staff whose real name is not in the data get a name of their country made by the game (the owner,
 * 17 Dec 2026: "some players dont have a real name ... its just their ign"): marked as generated, the same in every
 * world, never replacing a real name, never changing a face; older saves get the same names once.
 */
class RealNamesTest {
    private val titles = listOf("mlbb", "lol", "valorant", "dota2")

    @Test fun everyRealPersonHasAName() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "realnames", "R", Dates.day(2026, 11, 21), titles = titles)
        val real = w.players.filter { it.real }
        assertTrue("real players: ${real.size}", real.size > 500)
        val nameless = real.filter { it.first.isBlank() && it.last.isBlank() }
        assertTrue("real players shown by handle only: ${nameless.take(8).map { "${it.titleId}:${it.handle}" }}", nameless.isEmpty())
        val gen = real.filter { it.nameGen }
        val byTitle = gen.groupingBy { it.titleId }.eachCount()
        println("generated names by game: $byTitle of ${real.groupingBy { it.titleId }.eachCount()}")
        // MLBB rosters list handles only; most LoL players have their names in the data.
        assertTrue("MLBB players with generated names: ${byTitle["mlbb"]}", (byTitle["mlbb"] ?: 0) > 50)
        val lol = real.filter { it.titleId == "lol" && it.teamId >= 0 }
        assertTrue("LoL players on teams with a real name from the data: ${lol.count { !it.nameGen }} of ${lol.size}", lol.count { !it.nameGen } > lol.size * 0.9)
        // A generated name is a man's name of the player's country.
        for (p in gen.take(400)) {
            val o = NameBank.origin(p.nat, p.first, p.last)
            assertFalse("${p.handle} (${p.nat}): ${p.first} ${p.last} reads as a woman's name", o?.female == true)
        }
        // Fictional players never carry the mark.
        assertTrue(w.players.none { !it.real && it.nameGen })
        // Real staff too.
        val staffNameless = w.staff.filter { it.real && it.first.isBlank() && it.last.isBlank() }
        assertTrue("real staff without a name: ${staffNameless.take(5).map { it.handle }}", staffNameless.isEmpty())
        // The same handle in the same game and country gets the same name in another world.
        val w2 = WorldGen.create(TestData.source, "realnames-2", "R", Dates.day(2026, 11, 21), titles = titles)
        val again = w2.players.filter { it.real && it.nameGen }.associateBy { "${it.titleId}|${it.handle}|${it.nat}" }
        var same = 0; var compared = 0
        for (p in gen) again["${p.titleId}|${p.handle}|${p.nat}"]?.let { q -> compared++; if (q.first == p.first && q.last == p.last) same++ }
        assertTrue("compared $compared", compared > 100)
        assertEquals("generated names differ between worlds", compared, same)
    }

    @Test fun olderSavesGetTheSameNamesOnceAndKeepTheirFaces() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "realnames-old", "R", Dates.day(2026, 11, 21), titles = titles)
        val gen = w.players.filter { it.nameGen }
        assertTrue(gen.size > 50)
        val given = gen.associate { it.id to (it.first to it.last) }
        val faces = gen.take(200).associate { it.id to FaceArt.identity(it).profile }
        // An older save: those players had no name and no mark; a former player on the staff too.
        for (p in gen) { p.first = ""; p.last = ""; p.nameGen = false }
        val formerId = gen.first().id
        val coach = w.staff.first { !it.real && it.playerId < 0 }
        coach.playerId = formerId; coach.first = ""; coach.last = ""; coach.handle = w.players[formerId].handle
        w.nameFix = 0
        val inbox = w.inbox.size

        RealNames.migrate(w)

        for (p in gen) {
            assertTrue(p.nameGen)
            assertEquals("${p.handle}: the same name as a new world", given[p.id], p.first to p.last)
        }
        for ((id, look) in faces) assertEquals("face look of ${w.players[id].handle}", look, FaceArt.identity(w.players[id]).profile)
        assertEquals("a former player on the staff takes the player's name", given[formerId], coach.first to coach.last)
        assertTrue(coach.nameGen)
        assertEquals(1, w.nameFix)
        assertEquals("one message", inbox + 1, w.inbox.size)
        // Only once.
        RealNames.migrate(w)
        assertEquals(inbox + 1, w.inbox.size)
    }
}
