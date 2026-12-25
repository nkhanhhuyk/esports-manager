package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.PastRosters
import dev.uem.em.model.Transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real rosters before the save (pastRosters.json): known line-ups of famous teams, every game with real teams covered. */
class PastRostersTest {
    private fun has(title: String, team: String, year: Int, vararg handles: String) {
        val y = PastRosters.of(title, team).firstOrNull { it.year == year }
        assertTrue("$team $year missing", y != null)
        val got = y!!.players.map { it.handle.lowercase() }.toSet()
        for (h in handles) assertTrue("$team $year: $h not in $got", h.lowercase() in got)
    }

    /** Who left a club: contracts that ended at New Year and moves before the first match are not "during the season". */
    @Test
    fun leavingAtNewYearIsBeforeTheSeason() {
        fun out(month: Int, day: Int, id: Int) = Transfer(Dates.day(2028, month, day), 2028, id, 7, -1, 0.0, "free")
        val moves = listOf(out(1, 1, 1), out(1, 6, 2), out(1, 20, 3), out(6, 12, 4), out(1, 1, 5), out(9, 3, 5), out(1, 1, 6))
        // 3 played before going in January, 5 left at New Year, came back and left again, 6 came back and stayed.
        val (before, during) = PastRosters.left(moves, listOf(6, 9), mapOf(3 to 4, 4 to 20, 5 to 8), 2028)
        assertEquals(listOf(1, 2), before)
        assertEquals(listOf(3, 4, 5), during)
    }

    @Test
    fun famousRostersAreThere() {
        TestData.init()
        has("lol", "SK Telecom T1", 2013, "Faker", "Bengi", "Impact", "PoohManDu")
        has("lol", "Fnatic", 2019, "Bwipo", "Broxah", "Nemesis", "Rekkles", "Hylissang")
        has("lol", "G2 Esports", 2019, "Wunder", "Jankos", "Caps", "Perkz", "Mikyx")
        has("lol", "Los Ratones", 2025, "Baus", "Velja", "Nemesis", "Crownie", "Rekkles")
        has("dota2", "Team Spirit", 2021, "Yatoro", "TORONTOTOKYO", "Collapse", "Mira", "Miposhka")
        has("valorant", "Sentinels", 2021, "TenZ", "ShahZaM", "SicK", "dapr", "zombs")
        has("cs2", "Natus Vincere", 2021, "s1mple", "electroNic", "b1t", "Perfecto", "Boombl4")
        // A club that changed its name is two teams (the owner, 23 Dec 2026): the years as SK Telecom T1 are on that team's
        // page, T1's begin after them, and each page names the other team.
        val skt = PastRosters.of("lol", "SK Telecom T1"); val t1 = PastRosters.of("lol", "T1")
        assertTrue("SK Telecom T1: ${skt.map { it.year }}", listOf(2013, 2015, 2016, 2017).all { y -> skt.any { it.year == y } })
        assertTrue("T1: ${t1.map { it.year }}", t1.any { it.year == 2024 } && t1.none { it.year in 2013..2018 })
        assertTrue(PastRosters.earlier("lol", "T1").any { it.name == "SK Telecom T1" })
        assertTrue(PastRosters.later("lol", "SK Telecom T1")?.name == "T1")
        // Another spelling of a club is the same team (the records say "KT Rolster").
        assertTrue(PastRosters.of("lol", "kt Rolster").any { it.year == 2018 })
        // A spell's months: Faker joined in February 2013.
        assertTrue(skt.first { it.year == 2013 }.players.first { it.handle == "Faker" }.months().startsWith("Feb"))
        // Staff where known.
        assertTrue(skt.first { it.year == 2015 }.staff.isNotEmpty())
        for (title in listOf("lol", "dota2", "valorant", "cs2", "mlbb", "wildrift")) {
            assertTrue("no sources", PastRosters.sources.isNotEmpty() || title != "lol")
        }
        assertTrue(PastRosters.of("hok", "anything").isEmpty())
    }
}
