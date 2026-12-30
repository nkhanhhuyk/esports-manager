package dev.uem.em

import dev.uem.em.comp.Coefficients
import dev.uem.em.comp.Formats
import dev.uem.em.comp.Invariants
import dev.uem.em.comp.Season
import dev.uem.em.comp.Unions
import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.League
import dev.uem.em.model.PendingChange
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A country leaves the league it shares, two weak leagues join and part again (the owner, 30 Dec 2026). */
class UnionsTest {
    private fun world(seed: String, vararg titles: String): World {
        TestData.init()
        return WorldGen.create(TestData.source, TestData.seed(seed), "U", Dates.day(2026, 11, 21), titles = titles.toList()).also { PastPlaces.open(it) }
    }

    private fun clubs(w: World, l: League): List<Team> = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }
    private fun league(w: World, short: String) = w.leagues.first { it.titleId == "lol" && it.short == short }

    /** Nobody else has a reason: every other club is as good as its level. */
    private fun calm(w: World, vararg but: League) { for (l in w.leagues) if (l.titleId == "lol" && l.until == 0 && l !in but) for (t in clubs(w, l)) t.elo = if (l.tier == 1) 1700.0 else 1450.0 }

    /** Seasons end until [kind] is announced (what speaks for it goes on; an agreement can take a few years), then New Year. */
    private fun until(w: World, kind: String): PendingChange {
        repeat(12) {
            w.day = Dates.day(w.season, 11, 22)
            Unions.review(w, "lol")
            val p = w.formats["lol"]!!.pending.lastOrNull { it.status == "announced" }
            w.season++; w.day = Dates.day(w.season, 1, 1)
            if (p != null) { assertEquals(kind, p.kind); assertEquals(w.season, p.effective); return p }
        }
        throw AssertionError("$kind was never announced: ${w.formats["lol"]!!.talks}")
    }

    /** What must hold after any of it: every club in one league, sizes that make a season, a calendar for everybody. */
    private fun sound(w: World) {
        for (l in w.leagues) for (tid in l.teamIds) assertEquals("${w.teams[tid].name} in ${l.name}", l.id, w.teams[tid].leagueId)
        for (l in w.leagues) if (l.until > 0) assertTrue("${l.name} ended with ${l.teamIds.size} clubs", l.teamIds.isEmpty())
        for (l in w.leagues) if (l.until == 0 && l.upperId >= 0) assertEquals("${l.name} is below a league that ended", 0, w.leagues[l.upperId].until)
        for (l in w.leagues) if (l.until == 0 && !l.academy) assertTrue("${l.name}: ${clubs(w, l).size} clubs", clubs(w, l).size >= 4)
        val r = Invariants.world(w); assertTrue(r.violations.take(5).toString(), r.ok)
        Season.planParts(w, w.season).runAll(); Circuits.plan(w, w.season); Amateur.enroll(w)
        for (l in w.leagues) if (l.until == 0 && !l.academy) assertTrue("${l.name} has no season", w.comps.any { it.season == w.season && it.leagueId == l.id })
        assertTrue("an ended league has a season", w.comps.none { it.season == w.season && it.leagueId >= 0 && w.leagues[it.leagueId].until > 0 })
    }

    @Test fun aCountryLeavesAndComesBack() {
        val w = world("unions", "lol")
        val sea = league(w, "LoL SEA"); calm(w, sea)
        val before = clubs(w, sea).size
        // Five clubs from the Philippines, better than the other three, and a country that has taken to the game.
        val ph = clubs(w, sea).take(5); for (t in ph) { t.country = "PH"; t.elo = 1480.0 }
        for (t in clubs(w, sea) - ph.toSet()) { if (t.country == "PH") t.country = "TH"; t.elo = 1390.0 }
        w.gamePop["lol:PH"] = 1.3
        val s = Unions.shares(w, sea).first()
        assertEquals("PH", s.country); assertTrue("${s.gap} ${s.following}/${s.needed}", s.ready); assertEquals(5, s.clubs.size)
        assertTrue("nobody else", Unions.shares(w, sea).drop(1).none { it.ready })
        // One season is not enough: it is talked about.
        w.day = Dates.day(w.season, 11, 22); Unions.review(w, "lol")
        assertTrue(w.news.any { it.title == "Talk of a league of its own for the Philippines" }); assertEquals(1, Unions.shares(w, sea).first().years)
        assertTrue(w.formats["lol"]!!.pending.none { it.kind in Unions.KINDS })
        w.season++
        val p = until(w, Unions.OUT)
        println("UNIONS ${p.text} | ${p.why}")
        w.formats["lol"]!!.coef["${w.season - 1}:${sea.id}"] = 3.0
        Unions.carryOut(w)
        assertEquals("effective", p.status)
        val own = w.leagues.last { it.titleId == "lol" && it.country == "PH" }
        println("UNIONS ${own.name} (${own.short}): ${clubs(w, own).joinToString { "${it.name} ${Amateur.home(w, it)}" }}; ${sea.short}: ${clubs(w, sea).joinToString { "${it.name} ${Amateur.home(w, it)}" }}")
        assertEquals("Philippines LoL League", own.name); assertEquals(sea.tier, own.tier); assertEquals(sea.upperId, own.upperId)
        assertTrue("all five", clubs(w, own).containsAll(ph)); assertEquals("filled up", 8, clubs(w, own).size)
        assertTrue("only its own clubs", clubs(w, own).all { Amateur.home(w, it) == "PH" })
        assertEquals("the old league is as big as before", before, clubs(w, sea).size); assertTrue(clubs(w, sea).none { Amateur.home(w, it) == "PH" })
        assertNotNull("counted on its own", w.formats["lol"]!!.coef["${w.season - 1}:${own.id}"])
        assertTrue(own.id in Coefficients.field(w, "lol").map { it.id })
        assertTrue(w.news.any { it.title == "${own.name} begins" && it.teamIds.isNotEmpty() })
        sound(w)
        assertTrue("clubs go up into their own league", !Circuits.takes(w, sea, "PH") && Circuits.takes(w, own, "PH") && Circuits.takes(w, sea, "TH"))
        // Bad years: both are among the weakest, and the Philippines play with the others again.
        for (l in listOf(own, sea)) for (t in clubs(w, l)) t.elo = 1200.0
        for (cc in listOf("PH", "TH", "MY", "SG", "ID")) w.gamePop["lol:$cc"] = 0.7
        calm(w, own, sea)
        val back = until(w, Unions.JOIN)
        println("UNIONS ${back.text} | ${back.why}")
        Unions.carryOut(w)
        assertEquals("effective", back.status); assertEquals(w.season - 1, own.until); assertEquals(0, sea.until)
        assertTrue("Philippine clubs in it", clubs(w, sea).any { Amateur.home(w, it) == "PH" }); assertTrue("${clubs(w, sea).size}", clubs(w, sea).size in 8..14)
        sound(w)
    }

    @Test fun twoLeaguesJoinAndPartAgain() {
        val w = world("unions", "lol")
        val lcs = league(w, "LCS"); val cblol = league(w, "CBLOL"); val nacl = league(w, "NACL"); val cd = w.leagues.first { it.titleId == "lol" && it.upperId == cblol.id && it.region == "BR" && !it.academy }
        calm(w); for (t in clubs(w, lcs)) t.elo = 1640.0; for (t in clubs(w, cblol)) t.elo = 1590.0
        for (cc in listOf("US", "CA", "MX", "BR", "AR")) w.gamePop["lol:$cc"] = 0.9
        for (l in listOf(lcs, cblol)) { val x = Unions.standing(w, l); println("UNIONS ${l.short}: strength ${x.strength.toInt()} of ${x.average.toInt()}, audience ${x.following.toInt()} of ${x.usual.toInt()}"); assertTrue(l.short, x.needs) }
        for (short in listOf("LCK", "LPL", "LEC")) assertFalse(short, Unions.standing(w, league(w, short)).needs)
        val seeds = Formats.KEYS.associateWith { k -> listOf(lcs, cblol).sumOf { w.formats["lol"]?.seeds?.get("$k:${it.id}") ?: 0 } }
        val p = until(w, Unions.JOIN)
        println("UNIONS ${p.text} | ${p.why} | places $seeds")
        assertTrue(p.text, "LCS" in p.text && "CBLOL" in p.text)
        Unions.carryOut(w)
        val lta = w.leagues.last { it.titleId == "lol" && it.tier == 1 }
        println("UNIONS ${lta.name} (${lta.short}), ${lta.region}: ${clubs(w, lta).joinToString { "${it.name} ${Amateur.home(w, it)}" }}")
        assertEquals("LTA", lta.short); assertEquals(listOf(lcs.id, cblol.id), lta.predecessors); assertEquals(12, clubs(w, lta).size)
        assertTrue("four of each", clubs(w, lta).count { Amateur.home(w, it) == "BR" } >= 4 && clubs(w, lta).count { it.region == "NA" } >= 4)
        assertTrue("both ended", lcs.until == w.season - 1 && cblol.until == w.season - 1 && lcs.teamIds.isEmpty() && cblol.teamIds.isEmpty())
        assertTrue("fed by the leagues below both", nacl.upperId == lta.id && cd.upperId == lta.id)
        assertEquals("one academy league", 1, w.leagues.count { it.academy && it.until == 0 && it.upperId == lta.id })
        assertSame("the region's league", lta, Circuits.ownerLeague(w, "lol", "BR")); assertSame(lta, Circuits.ownerLeague(w, "lol", "NA"))
        sound(w)
        // The game catches on again on both sides: they go their own ways, under their old names. (Not one country by itself, though the American clubs are the better ones.)
        calm(w); for (t in clubs(w, lta)) t.elo = if (t.region == "NA") 1760.0 else 1690.0
        for (cc in listOf("US", "CA", "MX", "BR", "AR")) w.gamePop["lol:$cc"] = 1.35
        val q = until(w, Unions.APART)
        println("UNIONS ${q.text} | ${q.why}")
        Unions.carryOut(w)
        assertEquals("effective", q.status)
        assertTrue(lta.until == w.season - 1 && lta.teamIds.isEmpty() && lcs.until == 0 && cblol.until == 0)
        println("UNIONS LCS: ${clubs(w, lcs).joinToString { it.name }}; CBLOL: ${clubs(w, cblol).joinToString { it.name }}")
        assertTrue("${clubs(w, lcs).size}/${clubs(w, cblol).size}", clubs(w, lcs).size >= 6 && clubs(w, cblol).size >= 6)
        assertTrue(clubs(w, cblol).none { it.region == "NA" }); assertTrue(clubs(w, lcs).none { Amateur.home(w, it) == "BR" })
        assertTrue("what is below each", nacl.upperId == lcs.id && cd.upperId == cblol.id)
        for (l in listOf(lcs, cblol)) assertEquals("${l.short}: one academy league", 1, w.leagues.count { it.academy && it.until == 0 && it.upperId == l.id })
        sound(w)
    }

    /** A league of two countries: when one leaves, both have a league of their own. */
    @Test fun aLeagueOfTwoCountriesEnds() {
        TestData.init()
        val w = WorldGen.create(TestData.source, TestData.seed("unions-two"), "U", Dates.day(2026, 11, 21), titles = listOf("wildrift")).also { PastPlaces.open(it) }
        val both = w.leagues.first { it.titleId == "wildrift" && it.region == "APS-PH.ID" }
        val ph = clubs(w, both).filter { Amateur.home(w, it) == "PH" }; val id = clubs(w, both) - ph.toSet()
        val tf = Formats.of(w, "wildrift")
        val p = PendingChange(Unions.OUT, w.season + 1, w.day, "t", "w", state = "l=${both.id};c=PH")
        tf.pending.add(p); w.season++; w.day = Dates.day(w.season, 1, 1)
        val seats = tf.seeds["worlds:${both.id}"] ?: 0
        Unions.carryOut(w)
        assertEquals("effective", p.status)
        val own = w.leagues.last { it.titleId == "wildrift" && it.country == "PH" }; val rest = w.leagues.last { it.titleId == "wildrift" && it.country == "ID" }
        println("UNIONS ${own.name}: ${clubs(w, own).joinToString { it.name }}; ${rest.name}: ${clubs(w, rest).joinToString { "${it.name} ${Amateur.home(w, it)}" }}")
        assertTrue(both.until == w.season - 1 && both.teamIds.isEmpty() && both.successors.toSet() == setOf(own.id, rest.id))
        assertTrue(clubs(w, own).containsAll(ph) && clubs(w, rest).containsAll(id)); assertTrue(clubs(w, own).size >= 8 && clubs(w, rest).size == 8)
        assertEquals("its places", seats, tf.seeds["worlds:${rest.id}"] ?: 0)
        sound(w)
    }

    /** The clubs of a country in a top league: the league of its own is a top league, above the second league the country has. */
    @Test fun aTopLeagueForVietnam() {
        val w = world("unions", "lol")
        val lcp = league(w, "LCP"); val vcs = league(w, "VCS"); calm(w, lcp)
        val own = clubs(w, lcp).filter { Amateur.home(w, it) == "VN" }
        val seconds = vcs.teamIds.size
        for (t in clubs(w, lcp) - own.toSet()) { t.elo = 1540.0; if (clubs(w, lcp).count { Amateur.home(w, it) == "VN" } < 4) t.country = "VN" }
        for (t in clubs(w, lcp)) if (Amateur.home(w, t) == "VN") t.elo = 1650.0
        w.gamePop["lol:VN"] = 1.1
        val p = until(w, Unions.OUT)
        Unions.carryOut(w)
        assertEquals(p.text, "effective", p.status)
        val vn = w.leagues.last { it.titleId == "lol" && it.tier == 1 }
        println("UNIONS ${vn.name}: ${clubs(w, vn).joinToString { it.name }}; LCP: ${clubs(w, lcp).joinToString { "${it.name} ${Amateur.home(w, it)}" }}; VCS ${clubs(w, vcs).size}")
        assertEquals("Vietnam LoL League", vn.name); assertEquals(vn.id, vcs.upperId); assertEquals(vcs.id, vn.lowerId)
        assertEquals(8, clubs(w, vn).size); assertTrue(clubs(w, lcp).size >= 6); assertTrue("nobody from Vietnam", clubs(w, lcp).none { Amateur.home(w, it) == "VN" })
        assertEquals("as big as before", seconds, vcs.teamIds.size)
        assertTrue("a place at the internationals", Formats.KEYS.all { (w.formats["lol"]!!.seeds["$it:${vn.id}"] ?: 0) >= 1 })
        assertSame(vn, Circuits.ownerLeague(w, "lol", "VN", "VN")); assertSame(lcp, Circuits.ownerLeague(w, "lol", "PCS", "TW"))
        sound(w)
    }
}
