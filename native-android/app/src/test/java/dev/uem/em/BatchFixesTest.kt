package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Scrims
import dev.uem.em.model.Fixture
import dev.uem.em.model.SeasonLine
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.SeriesSim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchFixesTest {
    private val w by lazy {
        TestData.init()
        BoxStore.clear()
        WorldGen.create(TestData.source, "batch", "Batch", Dates.day(2026, 11, 21))
    }

    @Test
    fun insaneFearlessNeverRepeatsOrWastesBans() {
        val league = w.comps.first { it.titleId == "lol" && it.leagueId >= 0 && it.season == w.season }
        league.fearlessMode = "insane"
        val a = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        val b = w.teams.first { it.titleId == "lol" && it.name.startsWith("Gen.G") && it.parentId < 0 }
        for (k in 0 until 6) {
            val f = Fixture(100_000 + k, league.id, 0, "lol", w.day, a.id, b.id, 5)
            val out = SeriesSim.run(w, f, arrayOf(Lineups.auto(w, a), Lineups.auto(w, b)))
            val gone = HashSet<String>()
            for (g in out.record.games) {
                val picks = g.lines.map { it.charId }.filter { it.isNotEmpty() }
                assertTrue("a champion picked or banned earlier was played again: ${picks.filter { it in gone }}", picks.none { it in gone })
                assertTrue("a ban was spent on a champion already out: ${g.bans.filter { it in gone }}", g.bans.none { it in gone })
                gone.addAll(picks); gone.addAll(g.bans)
            }
        }
        // Soft Fearless: a ban on a champion the opponent already played (it cannot pick it) is wasted too.
        val s = dev.uem.em.sim.DraftSession(dev.uem.em.titles.Catalogue.get("lol"), dev.uem.em.sim.Patch.of(w, dev.uem.em.titles.Catalogue.get("lol")),
            arrayOf(Lineups.auto(w, a).map { w.players[it] }, Lineups.auto(w, b).map { w.players[it] }), arrayOf(a.style, b.style), 0,
            arrayOf(setOf("lol-ahri"), setOf("lol-azir")), dev.uem.em.core.Rng.of("fearless"))
        assertTrue(!s.legal(0, true, "lol-azir") && s.legal(0, true, "lol-ahri"))
        // A pool used up by a long Fearless series (only 8 champions left): the draft still completes.
        val lol = dev.uem.em.titles.Catalogue.get("lol")
        val lockedAll = lol.characters.drop(8).map { it.id }.toSet()
        val d = dev.uem.em.sim.DraftSession(lol, dev.uem.em.sim.Patch.of(w, lol), arrayOf(Lineups.auto(w, a).map { w.players[it] }, Lineups.auto(w, b).map { w.players[it] }),
            arrayOf(a.style, b.style), 0, arrayOf(lockedAll, lockedAll), dev.uem.em.core.Rng.of("exhausted")).runAll()
        assertEquals(10, d.picks[0].size + d.picks[1].size)
        assertEquals(10, (d.picks[0] + d.picks[1]).toSet().size)
        // Pool sizes decide the strongest rule: Insane from 150, Fearless from 120, Soft from 100.
        val F = dev.uem.em.comp.Fearless
        fun eff(id: String, m: String) = F.effective(dev.uem.em.titles.Catalogue.get(id), m)
        assertEquals("insane", eff("lol", "insane"))
        for (id in listOf("wildrift", "mlbb", "dota2", "hok")) {
            val n = dev.uem.em.titles.Catalogue.get(id).characters.size
            val want = when { n >= 150 -> "insane"; n >= 120 -> "hard"; n >= 100 -> "soft"; else -> "none" }
            assertEquals("$id ($n characters)", want, eff(id, "insane"))
        }
    }

    @Test
    fun pacificLowerLeaguesFeedTheLcp() {
        val lcp = w.leagues.first { it.titleId == "lol" && it.short == "LCP" }
        val lowers = w.leagues.filter { it.upperId == lcp.id && !it.academy }
        // Its second teams have an academy league of their own (no promotion with it).
        assertTrue(w.leagues.any { it.upperId == lcp.id && it.academy })
        // Three real national leagues, and generated ones for the regions without one (Southeast and South Asia, Oceania).
        assertEquals(setOf("LJL", "PCS", "VCS"), lowers.filter { it.real }.map { it.short }.toSet())
        assertTrue("${lowers.map { it.short to it.teamIds.size }}", lowers.size == 6 && lowers.all { it.tier == 2 && it.teamIds.size >= 5 })
        val dupes = w.teams.filter { it.titleId == "lol" && it.nationalOf.isEmpty() }.groupBy { it.name.lowercase() }.filter { it.value.size > 1 }.keys
        assertTrue("teams twice: $dupes", dupes.isEmpty())
        val dupP = w.players.filter { it.titleId == "lol" && it.real && !it.retired }.groupBy { it.handle.lowercase() }.filter { it.value.size > 1 }.keys
        assertTrue("players twice: $dupP", dupP.isEmpty())
        // Real academies of LCP teams play below their parent.
        val dfm = w.teams.first { it.name == "DFM Academy" }
        assertEquals("DetonatioN FocusMe", w.teams[dfm.parentId].name)
        assertEquals("LJL", w.leagues[dfm.leagueId].short)
        // The promotion tournament: LCP's last two against the best two of the Regional Masters, where each lower league (no
        // academies) sends two.
        val pc = w.comps.first { it.promoLeague == lcp.id && it.season == w.season }
        val masters = w.comps[pc.entrants.single { it.startsWith("promo:") }.split(':')[1].toInt()]
        assertTrue("${pc.entrants} from ${masters.name}", masters.name.startsWith("LCP Regional Masters") && pc.entrants.any { it.startsWith("bottom:") })
        assertEquals("${masters.entrants}", lowers.map { it.id }.toSet(), masters.entrants.map { it.split(':').let { r -> assertEquals("top", r[0]); assertEquals("2", r[2]); w.comps[r[1].toInt()].leagueId } }.toSet())
        // Winners go up, the LCP teams that missed out go down to their home league.
        val down = lcp.teamIds.take(2)
        val up = lowers.first { it.short == "VCS" }.teamIds.first { w.teams[it].parentId < 0 }
        val other = lowers.first { it.short == "LJL" }.teamIds.first { w.teams[it].parentId < 0 }
        pc.teamIds = (down + up + other).toMutableList()
        pc.placements = mutableListOf(up, down[0], other, down[1])
        pc.status = 2
        dev.uem.em.comp.Season.applyPromotions(w)
        assertEquals(lcp.id, w.teams[up].leagueId)
        assertEquals(lcp.id, w.teams[down[0]].leagueId)
        assertTrue(w.teams[down[1]].leagueId in lowers.map { it.id })
        assertEquals(8, lcp.teamIds.size)
    }

    @Test
    fun nationalitiesFromRealNamesAndResidency() {
        val viper = w.players.first { it.titleId == "lol" && it.handle == "Viper" && it.teamId >= 0 }
        val tarzan = w.players.first { it.titleId == "lol" && it.handle == "Tarzan" && it.teamId >= 0 }
        val knight = w.players.first { it.titleId == "lol" && it.handle == "Knight" && it.teamId >= 0 }
        assertEquals("KR", viper.nat); assertEquals("KR", tarzan.nat); assertEquals("CN", knight.nat)
        assertEquals(Dates.day(2000, 10, 19), viper.birth)
        // Five seasons at clubs in a country (counted over the career) earn its nationality; until then an import.
        val team = w.teams[viper.teamId]
        val country = w.orgs[team.orgId].country
        assertTrue(Imports.isImport(w, viper, team))
        dev.uem.em.mgmt.Naturalise.atLeast(viper, country, dev.uem.em.mgmt.Naturalise.SEASONS - 2)
        Extras.residency(w)
        assertEquals(listOf("KR"), viper.nats())
        assertTrue("four seasons: still an import", Imports.isImport(w, viper, team))
        Extras.residency(w)
        assertEquals(listOf("KR", country), viper.nats())
        assertEquals("naturalised in ${w.season}", dev.uem.em.mgmt.Naturalise.how(viper, country))
        assertTrue("a national now: no longer an import", !Imports.isImport(w, viper, team))
    }

    @Test
    fun callUpsFollowForm() {
        val kr = w.players.filter { it.titleId == "lol" && it.nat == "KR" && !it.retired && it.mainRole == "mid" }.sortedByDescending { it.ca }
        val star = kr[0]; val other = kr[3]
        // Recent form (the latest split and internationals): the lesser player has a great split, the star a poor one.
        val c = w.comps.first { it.titleId == "lol" && it.leagueId >= 0 && it.split > 0 && it.season >= w.season - 1 }
        val start0 = c.startDay
        c.startDay = w.day - 20
        c.pstats[star.id] = dev.uem.em.model.CompStats(star.teamId, gp = 30, w = 10, r = 30 * 0.7)
        c.pstats[other.id] = dev.uem.em.model.CompStats(other.teamId, gp = 30, w = 25, r = 30 * 1.6)
        dev.uem.em.mgmt.Nations.forgetForm()
        try {
            assertTrue(dev.uem.em.mgmt.Nations.nationalScore(w, other) > dev.uem.em.mgmt.Nations.nationalScore(w, star))
            val team = Extras.callUp(w, Extras.nationalTeam(w, "lol", "KR"))
            assertTrue(other.id in team.roster)
        } finally { c.startDay = start0; c.pstats.remove(star.id); c.pstats.remove(other.id); dev.uem.em.mgmt.Nations.forgetForm() }
    }

    /** Region strength (its top league's elo) counts, moderately: clearly better form in a slightly weaker region wins. */
    @Test
    fun regionCountsModerately() {
        val N = dev.uem.em.mgmt.Nations
        fun club(lg: String) = w.teams.filter { t -> t.titleId == "lol" && t.active && t.parentId < 0 && w.leagues.getOrNull(t.leagueId)?.short == lg }.maxBy { it.elo }
        val lck = club("LCK"); val lec = club("LEC"); val lcs = club("LCS")
        val gaps = listOf(lck, lec, lcs).map { N.regionGap(w, it) }
        println("region gaps LCK/LEC/LCS: $gaps")
        assertTrue(gaps[0] > gaps[1] && gaps[1] > gaps[2] && gaps[2] >= -12.0 && gaps[0] > -2.0)
        // An academy and a second-division club are in their region (the academy: its parent's).
        w.teams.firstOrNull { it.parentId == lec.id }?.let { assertEquals(gaps[1], N.regionGap(w, it), 1e-9) }
        val a = w.players.first { it.teamId == lck.id && !it.retired }; val b = w.players.first { it.teamId == lec.id && !it.retired }
        val c = w.comps.first { it.titleId == "lol" && it.leagueId >= 0 && it.split > 0 && it.season >= w.season - 1 }
        val start0 = c.startDay; val ca = a.ca to b.ca
        fun form(ra: Double, rb: Double): Pair<Double, Double> {
            c.pstats[a.id] = dev.uem.em.model.CompStats(a.teamId, gp = 30, w = 15, r = 30 * ra)
            c.pstats[b.id] = dev.uem.em.model.CompStats(b.teamId, gp = 30, w = 15, r = 30 * rb)
            N.forgetForm()
            return N.nationalScore(w, a) to N.nationalScore(w, b)
        }
        try {
            c.startDay = w.day - 20; a.ca = 80.0; b.ca = 80.0
            val same = form(1.1, 1.1)
            val better = form(1.05, 1.35)
            println("same form: LCK %.1f LEC %.1f; LEC clearly better: LCK %.1f LEC %.1f".format(same.first, same.second, better.first, better.second))
            assertTrue("the same form counts more in the stronger region", same.first > same.second)
            assertTrue("the gap is moderate", same.first - same.second < 4.0)
            assertTrue("clearly better form in a slightly weaker region is preferred", better.second > better.first)
        } finally { c.startDay = start0; a.ca = ca.first; b.ca = ca.second; c.pstats.remove(a.id); c.pstats.remove(b.id); N.forgetForm() }
    }

    @Test
    fun scrimsArePlayedAndRemembered() {
        Advance.run(w, 21)
        val played = w.teams.filter { it.active && it.scrimLog.isNotEmpty() }
        assertTrue(played.size > 100)
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        assertTrue(t1.scrimLog.isNotEmpty() && Scrims.bonus(w, t1).isNotEmpty())
        println("T1 scrims: " + t1.scrimLog.joinToString { "${w.teams[it.opp].short} ${it.won}-${it.lost}" })
    }
}
