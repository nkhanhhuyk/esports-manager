package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Careers
import dev.uem.em.ui.PastLife
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Clubs in the careers before the save go by the names people use, not by the titles of a wiki's pages. */
class CareerNamesTest {
    @Before fun data() = TestData.init()

    @Test
    fun aClubGoesByItsName() {
        val said = Careers.plain("lol", mapOf(
            "T1" to 40, "PSG.LGD" to 9, "Pentanet.GG" to 8,
            // A past team of the game, a club of today, and one that is neither.
            "Griffin (Korean Team)" to 18, "Unicorns of Love.CIS" to 11, "LYON (2024 American Team)" to 18, "LYON" to 2, "Ninjas in Pyjamas.CN" to 22, "Giants (Spanish Team)" to 6,
            // Another club of that name, and a club of one person.
            "Team Secret (Vietnamese Team)" to 17, "Team Secret" to 3, "Team Secret (American Team)" to 1, "VeLocitY (Japanese Team)" to 2, "VeLocitY" to 4, "Team Phoenix (Chinese Team)" to 1,
        ))
        assertEquals(mapOf(
            "Griffin (Korean Team)" to "Griffin", "Unicorns of Love.CIS" to "Unicorns of Love CIS", "LYON (2024 American Team)" to "LYON", "Ninjas in Pyjamas.CN" to "Ninjas in Pyjamas",
            "Giants (Spanish Team)" to "Giants", "Team Secret (Vietnamese Team)" to "Team Secret",
        ), said)
        // (The note of these has the name itself.)
        assertEquals(mapOf("JD Mall JDG Esports (JD Gaming)" to "JD Gaming", "Movistar KOI (KOI)" to "KOI", "Wuxi Titan Esports Club (Titan Esports Club)" to "Titan Esports Club"),
            Careers.plain("valorant", mapOf("JD Mall JDG Esports (JD Gaming)" to 4, "Movistar KOI (KOI)" to 3, "Wuxi Titan Esports Club (Titan Esports Club)" to 2)))
    }

    /** The titles of a coach are in another file, which has the clubs under the wiki's names. */
    @Test
    fun aCoachsTitlesStandAtTheClubThatWonThem() {
        val w = WorldGen.create(TestData.source, "coachnames", "Names", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val noted = w.staff.filter { it.real && it.past.any { l -> l.split('|').let { f -> f[5] == "1" && Careers.called("lol", f[2]) != f[2] } } }
        assertTrue("${noted.size} coaches", noted.size >= 5)
        val shown = noted.count { s -> val life = PastLife(w, s); life.jobs.any { j -> life.won(s, j).isNotEmpty() && s.past.any { l -> l.split('|').let { f -> f[2] != j.team && Careers.called("lol", f[2]) == j.team } } } }
        assertTrue("$shown of ${noted.size} have them at that club", shown >= noted.size / 2 && shown > 0)
    }

    @Test
    fun theRecordsFindAClubByEitherName() {
        for ((name, record, people) in listOf(Triple("Griffin", "Griffin (Korean Team)", 18), Triple("LYON", "LYON (2024 American Team)", 20), Triple("KOI", "KOI (Spanish Team)", 7))) {
            val a = Careers.ofTeam("lol", name).map { it.second.team }
            assertEquals("everybody who was with $name", people, a.size); assertTrue(a.all { it == name })
            assertEquals(a, Careers.ofTeam("lol", record).map { it.second.team })
        }
    }
}
