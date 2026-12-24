package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.PastTeams
import dev.uem.em.gen.WorldGen
import dev.uem.em.ui.Pics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner, 24 Dec 2026: "for all the past teams, can u add all their real life logos and badges. allow me to download them also like
 * how u did with all the logos right now". The links are data (scripts/data/past_team_logos.py): every past team that has one shows it,
 * Settings → Pictures loads them all, and a team that was renamed keeps the badge of its own time.
 */
class PastLogosTest {
    @Test fun pastTeamsWearTheirOwnBadge() {
        TestData.init(); Pics.init(TestData.source)
        val w = WorldGen.create(TestData.source, "pastlogos", "L", Dates.day(2026, 11, 21))
        dev.uem.em.mgmt.PastPlaces.open(w)
        val least = mapOf("lol" to 600, "valorant" to 118, "cs2" to 72, "dota2" to 66, "mlbb" to 26, "wildrift" to 26, "hok" to 11)
        val all = Pics.everything(w).toSet()
        for ((id, n) in least) {
            val past = PastTeams.of(id)
            val shown = past.filter { Pics.teamLink(id, it.name) != null || Pics.teamLink(id, it.record) != null }
            println("$id: ${shown.size} of ${past.size} past teams with a real logo")
            assertTrue("$id: ${shown.size} of ${past.size}", shown.size >= n)
            for (p in shown) { val u = Pics.teamLink(id, p.name) ?: Pics.teamLink(id, p.record)!!; assertTrue(u, u.startsWith("https://") && u.length > 20); assertTrue("downloaded with the others: $u", u in all) }
            // The teams in the world: the same.
            val teams = w.teams.filter { it.titleId == id && it.real && shown.any { p -> p.name == it.name } }
            for (t in teams) assertNotNull("$id ${t.name}", Pics.team(t))
        }
        // Renamed teams are teams of their own (the owner, 23 Dec 2026), badge included.
        for ((old, now) in listOf("SK Telecom T1" to "T1", "Samsung Galaxy" to "Gen.G Esports", "Kingzone DragonX" to "KIWOOM DRX", "DAMWON Gaming" to "Dplus KIA")) {
            val a = Pics.teamLink("lol", old); val b = Pics.teamLink("lol", now)
            assertNotNull(old, a); assertNotNull(now, b); assertNotEquals("$old and $now", a, b)
        }
        assertEquals("one organisation, one badge", Pics.teamLink("lol", "SK Telecom T1"), Pics.teamLink("lol", "SK Telecom T1 1"))
    }
}
