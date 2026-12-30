package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.GameChanges
import dev.uem.em.mgmt.HistoryBook
import dev.uem.em.mgmt.PastRosters
import dev.uem.em.ui.Pics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A real player who changes games keeps the photo, the real career, the honours and the place in the old clubs' rosters:
 * the records are kept under the game they came from. (The owner's report of 23 Dec 2026: Massu's photo was gone.)
 */
class HomeGameTest {
    @Test
    fun aChangeOfGameKeepsThePhotoAndTheRealRecords() {
        TestData.init(); BoxStore.clear(); Pics.init(TestData.source)
        val w = WorldGen.create(TestData.source, "home-game", "H", Dates.day(2026, 11, 21))
        val real = w.players.filter { it.real && !it.retired }
        val photo = real.associate { it.id to Pics.player(it) }.filterValues { it != null }
        assertTrue("players with a photo: ${photo.size}", photo.size > 500)
        val massu = real.single { it.titleId == "lol" && it.handle == "Massu" }
        val before = Triple(photo[massu.id], Careers.of("lol", "Massu").size, HistoryBook.of(w, massu).size)
        assertNotNull(before.first); assertTrue("$before", before.second > 0 && before.third > 0)

        // Free agents of every game, the ones with a photo first in line, through five winters of game changes.
        val free = real.filter { p -> photo[p.id] != null && p.ca >= 45 && Dates.ageAt(p.birth, w.day) in 18..24 }
        for (p in free) { w.teams.getOrNull(p.teamId)?.let { t -> t.roster.remove(p.id); t.lineup.replaceAll { if (it == p.id) -1 else it } }; p.teamId = -1; p.lockUntil = 0; p.pers[1] = 60 }
        w.firstSeason = w.season - 1
        val games = mapOf("lol" to "wildrift", "wildrift" to "mlbb", "mlbb" to "hok", "hok" to "dota2", "dota2" to "lol", "valorant" to "cs2", "cs2" to "valorant")
        for (p in free.shuffled(java.util.Random(7)).take(30)) GameChanges.change(w, p, games.getValue(p.titleId), 1)
        for (i in 0 until 5) { GameChanges.winter(w); w.season++; w.day += 365 }
        val moved = w.players.filter { it.path?.gameChange != null }
        assertTrue("${moved.size} changed games", moved.count { photo[it.id] != null } >= 10)
        for ((id, url) in photo) assertEquals("${w.players[id].handle}, ${w.players[id].titleId}, came from ${GameChanges.home(w.players[id])}", url, Pics.player(w.players[id]))

        // Massu, in another game now: the photo, the real career and honours, and the FlyQuest rosters still find them.
        if (massu.path?.gameChange == null) {
            massu.path = (massu.path ?: dev.uem.em.mgmt.PlayerPath()).also { it.gameChange = dev.uem.em.mgmt.GameChange(w.day, "lol", massu.roles, massu.mainRole, emptyMap(), emptyMap(), emptyMap(), 0.0) }
            massu.titleId = "hok"
        }
        assertEquals("lol", GameChanges.home(massu))
        assertEquals(before, Triple(Pics.player(massu), Careers.of(GameChanges.home(massu), massu.handle).size, HistoryBook.of(w, massu).size))
        assertEquals(massu, HistoryBook.people(w, "lol")["massu"])
        assertTrue(PastRosters.of("lol", "FlyQuest").first { it.year == 2026 }.players.any { it.handle == "Massu" })
        assertTrue("listed as absent from the game", HistoryBook.absent(w, "lol").none { HistoryBook.norm(it.handle) == "massu" })
    }
}
