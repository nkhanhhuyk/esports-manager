package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Professional leagues everywhere (the owner, 22 Dec 2026: "can u add more pro leagues for each game? i feel like some
 * games dont even have leagues to represent some regions/continents"): in every game every region of the world is in at
 * least one professional league; the real national leagues below LoL's and VALORANT's top leagues are there with their
 * own clubs; their clubs play for promotion or for their Masters.
 */
class RegionalLeaguesTest {
    private val all = listOf("lol", "valorant", "mlbb", "hok", "wildrift", "cs2", "dota2")

    private fun world(seed: String, titles: List<String>, fictional: Boolean = false): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, seed, "R", Dates.day(2026, 11, 21), titles = titles, fictional = fictional).also { it.simDetail = "fast" }
    }

    private fun check(w: World) {
        for (t in w.titles) {
            val leagues = w.leagues.filter { it.titleId == t && it.until == 0 && !it.academy }
            val covered = leagues.flatMap { GameData.expand(it.region).ifEmpty { listOf(it.region) } }.toSet()
            val missing = GameData.regions.keys - covered
            assertTrue("$t (fictional ${w.fictional}): no professional league in $missing", missing.isEmpty())
            assertTrue("$t: countries without a league", dev.uem.em.mgmt.Circuits.uncovered(w, t).isEmpty())
            for (l in leagues) {
                assertTrue("${l.name}: ${l.teamIds.size} clubs", l.teamIds.size >= 6)
                assertTrue("${l.name}: second-tier league without a league above", l.tier == 1 || w.leagues[l.upperId].let { it.tier == 1 && it.titleId == t })
                assertEquals("${l.name}: league and team records agree", l.teamIds.toSet(), w.teams.filter { it.leagueId == l.id }.map { it.id }.toSet())
            }
            assertTrue("$t: at most eight top leagues at the start", leagues.count { it.tier == 1 } <= 8)
            val names = w.teams.filter { it.titleId == t && it.active && it.nationalOf.isEmpty() }.groupBy { it.name.lowercase().trim() }.filter { it.value.size > 1 }
            assertTrue("$t: clubs sharing a name: ${names.keys}", names.isEmpty())
            val shorts = leagues.groupBy { it.short }.filter { it.value.size > 1 }
            assertTrue("$t: leagues sharing a short name: ${shorts.keys}", shorts.isEmpty())
        }
        val second = w.teams.filter { it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId >= 0 }.groupBy { it.parentId }.filter { it.value.size > 1 }
        assertTrue("clubs with several second teams: ${second.map { (p, l) -> "${w.teams[p].name}: ${l.joinToString { it.name }}" }.take(8)}", second.isEmpty())
        // Nobody is on two rosters, and every roster player knows their club.
        val seen = HashMap<Int, Int>()
        for (team in w.teams) if (team.active && team.kind.isEmpty() && team.nationalOf.isEmpty()) for (pid in team.roster) {
            val other = seen.put(pid, team.id)
            assertTrue("${w.players[pid].handle} on ${team.name} and ${other?.let { w.teams[it].name }}", other == null)
            assertEquals("${w.players[pid].handle} of ${team.name}", team.id, w.players[pid].teamId)
        }
    }

    @Test
    fun everyRegionHasAProfessionalLeagueInEveryGame() {
        for (fictional in listOf(false, true)) check(world("regional-$fictional", all, fictional))
    }

    @Test
    fun theRealNationalLeaguesAreThere() {
        val w = world("regional-real", listOf("lol", "valorant"))
        val lec = w.leagues.first { it.titleId == "lol" && it.short == "LEC" }
        val by = w.leagues.filter { it.titleId == "lol" && it.until == 0 }.associateBy { it.short }
        for ((short, upper) in listOf("LFL" to "LEC", "LES" to "LEC", "PRM" to "LEC", "RL" to "LEC", "TCL" to "LEC", "AL" to "LEC", "NACL" to "LCS", "LRN" to "LCS", "CD" to "CBLOL", "LRS" to "CBLOL")) {
            val l = by[short] ?: error("$short is missing: ${by.keys}")
            assertEquals("$short plays under $upper", upper, w.leagues[l.upperId].short)
            assertTrue("$short real", l.real && l.tier == 2)
            assertTrue("$short: real clubs ${l.teamIds.count { w.teams[it].real }}", l.teamIds.count { w.teams[it].real } >= 6)
        }
        assertEquals("FR", by["LFL"]!!.country)
        // A relegated club plays in its country's league, a club without one in its region's.
        fun home(country: String) = Season.lowerFor(w.leagues.filter { it.upperId == lec.id && !it.academy }, country, GameData.regionOf(country))!!.short
        assertEquals("LFL", home("FR")); assertEquals("LES", home("ES")); assertEquals("PRM", home("DE")); assertEquals("TCL", home("TR")); assertEquals("RL", home("PL"))
        assertEquals("AL", home("SA"))
        assertTrue("a Danish club: ${home("DK")}", home("DK") in setOf("LFL", "LES", "PRM"))
        // The LEC is franchised; the LCS and the CBLOL are not.
        assertFalse(Formats.hasProRel(w, lec))
        for (s in listOf("LCS", "CBLOL")) assertTrue("$s has promotion", Formats.hasProRel(w, by[s]!!))
        val masters = w.comps.first { it.season == w.season && it.defKey == "lol:masters:L${lec.id}" }
        assertEquals("EMEA Masters ${w.season}", masters.name)
        // VALORANT's Challengers leagues, each with its three splits although the VCT itself is open.
        val vcl = w.leagues.filter { it.titleId == "valorant" && it.real && it.tier == 2 && !it.academy }
        println("VALORANT: " + vcl.joinToString { "${it.short} (${it.teamIds.size}, ${it.teamIds.count { t -> w.teams[t].real }} real)" })
        assertTrue("Challengers leagues: ${vcl.size}", vcl.size >= 8)
        for (l in vcl) assertEquals("${l.short}'s splits", 3, w.comps.count { it.season == w.season && it.leagueId == l.id })
    }

    /** Counter-Strike: ten regional leagues of the clubs in Valve's standings below the three top leagues, and one of generated clubs for the rest of Asia. */
    @Test
    fun counterStrikesRegionalLeaguesAreThere() {
        val w = world("regional-cs", listOf("cs2"))
        val by = w.leagues.filter { it.until == 0 }.associateBy { it.short }
        println("CS2: " + w.leagues.filter { !it.academy }.joinToString { "${it.name} (${it.short}, ${it.region}, tier ${it.tier}: ${it.teamIds.size}, ${it.teamIds.count { t -> w.teams[t].real }} real)" })
        for ((short, upper, real) in listOf(Triple("CS NOR", "CS EU", 8), Triple("CS WEU", "CS EU", 10), Triple("CS CEU", "CS EU", 8), Triple("CS EEU", "CS EU", 10), Triple("CS MENA", "CS EU", 6),
            Triple("CS NA", "CS AM", 8), Triple("CS BR", "CS AM", 8), Triple("CS LAT", "CS AM", 2), Triple("CS OCE", "CS AP", 7), Triple("CS EAS", "CS AP", 3))) {
            val l = by[short] ?: error("$short is missing: ${by.keys}")
            assertEquals("$short plays under $upper", upper, w.leagues[l.upperId].short)
            // (Teams of the past play where the source names too few clubs of today; see PastPlacesTest.)
            val today = l.teamIds.map { w.teams[it] }.filter { it.real && dev.uem.em.gen.PastTeams.find(it) == null }.map { it.name }
            assertTrue("$short: clubs of today $today", l.tier == 2 && today.size == real)
            assertFalse("$short is the game's own league", l.real)
        }
        fun home(name: String) = w.leagues[w.teams.single { it.name == name && it.active && it.parentId < 0 }.leagueId].short
        for ((club, league) in listOf("Ninjas in Pyjamas" to "CS NOR", "FaZe" to "CS WEU", "Virtus.pro" to "CS EEU", "Eternal Fire" to "CS MENA", "Fluxo" to "CS BR", "Vitality" to "CS EU", "FURIA" to "CS AM", "The MongolZ" to "CS AP"))
            assertEquals(club, league, home(club))
        // Every top league has its clubs, and none is left over in an overflow division.
        for ((short, n) in listOf("CS EU" to 12, "CS AM" to 12, "CS AP" to 10)) assertEquals(short, n, by[short]!!.teamIds.size)
        assertFalse("no second division for the clubs that did not fit", "CS EU C" in by)
        // Where a club goes when it leaves the European league: the Nordic countries share a league.
        val eu = by["CS EU"]!!
        fun down(country: String) = Season.lowerFor(w.leagues.filter { it.upperId == eu.id && !it.academy }, country, GameData.regionOf(country))!!.short
        for ((country, league) in listOf("DK" to "CS NOR", "FI" to "CS NOR", "FR" to "CS WEU", "DE" to "CS WEU", "PL" to "CS CEU", "UA" to "CS EEU", "TR" to "CS MENA")) assertEquals(country, league, down(country))
        for (l in listOf(eu, by["CS AM"]!!, by["CS AP"]!!)) assertTrue("${l.short} has promotion", Formats.hasProRel(w, l))
        // The clubs of the top leagues know their home, wherever the league is (Mongolia's play in Asia).
        fun drop(club: String, league: String) = Season.homeLower(w, by[league]!!, w.teams.single { it.name == club && it.active && it.parentId < 0 })!!.short
        for ((club, league, to) in listOf(Triple("Vitality", "CS EU", "CS WEU"), Triple("Astralis", "CS EU", "CS NOR"), Triple("Natus Vincere", "CS EU", "CS EEU"), Triple("Falcons", "CS EU", "CS MENA"),
            Triple("paiN", "CS AM", "CS BR"), Triple("Liquid", "CS AM", "CS NA"), Triple("9z", "CS AM", "CS LAT"), Triple("FlyQuest", "CS AP", "CS OCE"), Triple("The MongolZ", "CS AP", "CS EAS"), Triple("Alter Ego", "CS AP", "CS2 S.SEA")))
            assertEquals("$club goes down to", to, drop(club, league))
    }

    @Test
    fun aCounterStrikeSeasonIsPlayedAndTheWaysUpWork() {
        val w = world("regional-cs-season", listOf("cs2"))
        val s0 = w.season
        val lower = w.leagues.filter { it.tier == 2 && !it.academy }.map { it.id }
        while (w.season == s0 && w.day < Season.endDay(s0) - 1) Advance.run(w, 1)
        for (id in lower) for (c in w.comps.filter { it.season == s0 && it.leagueId == id }) assertTrue("${c.name} played", c.done && c.placements.isNotEmpty())
        val masters = w.comps.filter { it.season == s0 && it.name.contains("Regional Masters") }
        println("Regional Masters: " + masters.joinToString { m -> "${m.name}: ${m.placements.take(4).joinToString { w.teams[it].name + " (" + w.leagues[w.teams[it].leagueId].short + ")" }}" })
        assertTrue("the European leagues' best meet: ${masters.map { it.name }}", masters.any { it.name.startsWith("CS EU") && it.done && it.teamIds.size >= 10 })
        val promos = w.comps.filter { it.season == s0 && it.promoLeague >= 0 }
        assertTrue("promotion tournaments played: ${promos.map { it.name to it.done }}", promos.size >= 3 && promos.all { it.done })
        val majors = w.comps.filter { it.season == s0 && (it.defKey == "cs2:msi" || it.defKey == "cs2:worlds") }
        assertTrue("both Majors played: ${majors.map { it.name to it.done }}", majors.size == 2 && majors.all { it.done })
        for (m in majors) println("${m.name}: " + m.teamIds.groupBy { w.leagues.getOrNull(w.teams[it].leagueId)?.short }.map { "${it.key} ${it.value.size}" })
        noDoubleBookings(w)
        val top = promos.associate { it.promoLeague to w.leagues[it.promoLeague].teamIds.toSet() }
        // The two other promotion formats for the next season (a rule change can bring them): a survival series and playoffs.
        val eu = w.leagues.single { it.short == "CS EU" }; val ap = w.leagues.single { it.short == "CS AP" }
        Formats.of(w, "cs2").promo.let { it[eu.id] = "survival"; it[ap.id] = "playoff" }
        while (w.season == s0) Advance.run(w, 1)
        for ((lid, before) in top) {
            val gone = before - w.leagues[lid].teamIds.toSet()
            println("${w.leagues[lid].short}: down ${gone.map { "${w.teams[it].name} → ${w.leagues.getOrNull(w.teams[it].leagueId)?.short}" }}, up ${(w.leagues[lid].teamIds.toSet() - before).map { w.teams[it].name }}")
            for (tid in gone) if (w.teams[tid].active) assertEquals("${w.teams[tid].name} plays below ${w.leagues[lid].short}", lid, w.leagues[w.teams[tid].leagueId].upperId)
        }
        for (l in w.leagues.filter { it.until == 0 && !it.academy }) assertTrue("${l.name}: ${l.teamIds.size} clubs", l.teamIds.size >= 5)

        // Both formats take the lower leagues' best from the Regional Masters where the top league has one.
        val s1 = w.season
        val survival = w.comps.single { it.season == s1 && it.promoLeague == eu.id }; val playoffs = w.comps.single { it.season == s1 && it.promoLeague == ap.id }
        val euMasters = w.comps.single { it.season == s1 && it.name.startsWith("CS EU Regional Masters") }
        assertTrue("${survival.name} ${survival.entrants}", survival.name.contains("Survival Series") && survival.entrants.any { it == "promonth:${euMasters.id}:2" })
        assertTrue("${playoffs.name} ${playoffs.stages.map { it.type }}", playoffs.name.contains("Promotion Playoffs") && playoffs.stages.single().type == dev.uem.em.model.StageType.SINGLE_ELIM)
        while (w.season == s1 && w.day < Season.endDay(s1) - 1) Advance.run(w, 1)
        assertTrue("survival series played by ${survival.teamIds.map { w.teams[it].name }}", survival.done && survival.teamIds.size == 2 && survival.teamIds.count { w.teams[it].leagueId == eu.id } == 1)
        assertTrue("promotion playoffs played by ${playoffs.teamIds.map { w.teams[it].name }}", playoffs.done && playoffs.teamIds.size == 4 && playoffs.teamIds.count { w.teams[it].leagueId == ap.id } == 2)
        noDoubleBookings(w)
        val euBefore = eu.teamIds.toSet()
        val best = euMasters.placements.first { w.teams[it].parentId < 0 && w.teams[it].active }
        while (w.season == s1) Advance.run(w, 1)
        val euAfter = eu.teamIds.toSet()
        println("CS EU after its survival series: down ${(euBefore - euAfter).map { w.teams[it].name }}, up ${(euAfter - euBefore).map { w.teams[it].name }}")
        assertEquals("as many clubs as before", euBefore.size, euAfter.size)
        assertTrue("the Masters' best club, ${w.teams[best].name}, comes up directly", best in euAfter)
        assertTrue("one or two clubs change places", (euAfter - euBefore).size in 1..2)
    }

    /** No team played two series on one day. */
    private fun noDoubleBookings(w: World) {
        val on = HashMap<Long, Int>()
        for (f in w.fixtures) if (f.done) for (t in intArrayOf(f.a, f.b)) on.merge(t.toLong() * 100_000 + f.day, 1, Int::plus)
        assertEquals("played twice on a day", emptyList<String>(), on.filter { it.value > 1 }.keys.map { "${w.teams[(it / 100_000).toInt()].name} ${Dates.format((it % 100_000).toInt())}" })
    }

    @Test
    fun theirSeasonIsPlayedAndTheWaysUpWork() {
        val w = world("regional-season", listOf("lol"))
        val s0 = w.season
        val lower = w.leagues.filter { it.tier == 2 && !it.academy }.map { it.id }
        val started = System.nanoTime()
        // Up to the last days of the season (promotions are applied at its end).
        while (w.season == s0 && w.day < Season.endDay(s0) - 1) Advance.run(w, 1)
        println("a LoL season in %.0f s".format((System.nanoTime() - started) / 1e9))
        noDoubleBookings(w)
        for (id in lower) for (c in w.comps.filter { it.season == s0 && it.leagueId == id }) assertTrue("${c.name} played", c.done && c.placements.isNotEmpty())
        val masters = w.comps.first { it.season == s0 && it.name == "EMEA Masters $s0" }
        assertTrue("EMEA Masters played: ${masters.teamIds.size} clubs", masters.done && masters.teamIds.size >= 12)
        assertTrue("two clubs a league", masters.teamIds.groupBy { w.teams[it].leagueId }.values.all { it.size == 2 })
        println("EMEA Masters: " + masters.placements.take(4).joinToString { w.teams[it].name })
        val promos = w.comps.filter { it.season == s0 && it.promoLeague >= 0 }
        assertTrue("promotion tournaments played: ${promos.map { it.name }}", promos.isNotEmpty() && promos.all { it.done })
        assertTrue("none for the LEC", promos.none { w.leagues[it.promoLeague].short == "LEC" })
        // The next season: clubs that went down play in a lower league under the one they left.
        val top = promos.associate { it.promoLeague to w.leagues[it.promoLeague].teamIds.toSet() }
        while (w.season == s0) Advance.run(w, 1)
        for ((lid, before) in top) {
            val down = before - w.leagues[lid].teamIds.toSet()
            println("${w.leagues[lid].short}: down ${down.map { "${w.teams[it].name} → ${w.leagues.getOrNull(w.teams[it].leagueId)?.short}" }}, up ${(w.leagues[lid].teamIds.toSet() - before).map { w.teams[it].name }}")
            for (tid in down) if (w.teams[tid].active) assertEquals("${w.teams[tid].name} plays below ${w.leagues[lid].short}", lid, w.leagues[w.teams[tid].leagueId].upperId)
        }
        for (l in w.leagues.filter { it.until == 0 && !it.academy }) assertTrue("${l.name}: ${l.teamIds.size} clubs", l.teamIds.size >= 5)
    }
}
