package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.ClubHomes
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Naturalise
import dev.uem.em.model.ContractRec
import dev.uem.em.model.World
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Seasons count toward the country a club plays in, not its organisation's: one organisation can field teams in
 * several regions (NAVI in the LEC and in Indonesia's MPL), and the organisation's country comes from whichever of its
 * teams was made first. Older saves that counted the wrong country are repaired.
 */
class ClubCountryTest {
    companion object {
        private lateinit var w: World
        fun world(): World {
            if (!::w.isInitialized) { TestData.init(); BoxStore.clear(); w = WorldGen.create(TestData.source, TestData.seed("clubcountry"), "B", Dates.day(2026, 11, 21)) }
            return w
        }
    }

    /** "game|club" → the home country set by hand in the roster snapshot (Counter-Strike). */
    private val homes: Map<String, String> by lazy {
        kotlinx.serialization.json.Json.parseToJsonElement(TestData.source.read("rosters.json")).jsonObject["teams"]!!.jsonArray.map { it.jsonObject }
            .mapNotNull { o -> o["home_country"]?.jsonPrimitive?.contentOrNull?.let { "${o["title_id"]!!.jsonPrimitive.content}|${o["name"]!!.jsonPrimitive.content}" to it } }.toMap()
    }

    private fun regions(w: World, t: dev.uem.em.model.Team): Set<String> =
        (w.leagues.getOrNull(t.leagueId)?.let { GameData.expand(it.region) }.orEmpty() + GameData.expand(t.region)).toSet()

    @Test
    fun everyClubCountsItsOwnRegionsCountry() {
        val w = world()
        var clubs = 0; var orgElsewhere = 0; var homesKnown = 0
        for (t in w.teams) {
            if (!t.active || t.nationalOf.isNotEmpty() || t.leagueId < 0) continue
            val c = Naturalise.clubCountry(w, t)
            // An academy is based with its club, wherever its academy league is (a Vietnamese club's academy in another
            // region's academy league still trains in Vietnam).
            val parent = w.teams.getOrNull(t.parentId)
            if (parent != null) { assertEquals("${t.name} (${t.titleId}) is based with ${parent.name}", Naturalise.clubCountry(w, parent), c); continue }
            val regs = regions(w, t)
            if (regs.isEmpty()) continue
            // (A home set by hand in the roster snapshot counts wherever the league is: Mongolia's The MongolZ play in Asia's.)
            if (t.real && "${t.titleId}|${t.name}" in homes) { assertEquals("${t.name} (${t.titleId})", homes["${t.titleId}|${t.name}"], c); continue }
            // (A league can name its home countries itself: Counter-Strike's East Asia League is Mongolia's as well.)
            // (So does the known home of a real organisation: Taiwan's Flash Wolves play Wild Rift in the league of mainland South-East Asia.)
            val known = if (t.real) ClubHomes.club(t.titleId, WorldGen.orgKey(w.orgs[t.orgId].name), GameData.expand(w.leagues[t.leagueId].region)) else null
            if (c != null && c == known && GameData.regionOf(c) !in regs) { homesKnown++; continue }
            val home = c != null && w.leagues[t.leagueId].isHome(c)
            clubs++
            assertTrue("${t.name} (${t.titleId}): $c is not in ${regs.joinToString()}", c != null && (home || GameData.regionOf(c) in regs))
            if (!home && GameData.regionOf(w.orgs[t.orgId].country) !in regs) orgElsewhere++
        }
        println("clubs $clubs, of which $orgElsewhere belong to an organisation based in another region; $homesKnown more are at home outside their league's region")
        assertTrue("no club of an organisation based elsewhere: the test proves nothing", orgElsewhere > 0)
    }

    @Test
    fun seasonsAndRepairUseTheClubsCountry() {
        val w = world()
        // A club based in another country than its organisation, with a player from neither country on it.
        val (team, p) = w.teams.asSequence().filter { t -> t.active && t.nationalOf.isEmpty() && t.leagueId >= 0 && t.parentId < 0 && t.roster.isNotEmpty() }.mapNotNull { t ->
            val org = w.orgs[t.orgId].country
            val home = Naturalise.clubCountry(w, t) ?: return@mapNotNull null
            if (home == org || org.isEmpty()) return@mapNotNull null
            t.roster.map { w.players[it] }.firstOrNull { org !in it.nats() && home !in it.nats() && it.nats().size < dev.uem.em.model.MAX_NATS }?.let { t to it }
        }.first()
        val orgCountry = w.orgs[team.orgId].country
        val club = Naturalise.clubCountry(w, team)!!
        val before = Naturalise.seasonsIn(p, orgCountry)
        val clubBefore = Naturalise.seasonsIn(p, club)
        Extras.residency(w)
        assertEquals("a season at ${team.name} counts for the club's country ($club)", clubBefore + 1, Naturalise.seasonsIn(p, club))
        assertEquals("…and not for the organisation's ($orgCountry)", before, Naturalise.seasonsIn(p, orgCountry))

        // An older save: six seasons counted toward the organisation's country and its nationality earned that way.
        val season = w.season
        p.natSeasons = "$orgCountry:6"
        assertTrue(p.addNat(orgCountry))
        Naturalise.note(p, orgCountry, 'n', season)
        p.contracts.clear()
        p.contracts.add(ContractRec(w.day, w.firstSeason.takeIf { it > 0 } ?: season, team.id, p.salary, season + 3, "signed"))
        if (w.firstSeason <= 0) w.firstSeason = season
        w.season = w.firstSeason + 3
        try {
            val lost = Naturalise.repair(w)
            assertTrue("${p.handle} loses $orgCountry", lost.any { it.first === p && it.second == orgCountry })
            assertFalse(orgCountry in p.nats())
            assertEquals("three seasons at ${team.name}, all in $club", 3, Naturalise.seasonsIn(p, club))
            assertEquals(0, Naturalise.seasonsIn(p, orgCountry))
            assertFalse(p.natVia.contains("$orgCountry:"))
        } finally { w.season = season }
    }
}
