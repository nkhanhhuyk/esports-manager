package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.Nations
import dev.uem.em.mgmt.Naturalise
import dev.uem.em.mgmt.SalaryCap
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Import limits for whole rosters (substitutes included: 2, 3, 4, 5 or none), changed by league reviews announced a
 * season ahead; a player is local with a nationality of the league's region, and five seasons at clubs of a country
 * (counted over the career) earn its nationality; players with several nationalities choose their nation per event.
 */
class ImportRulesTest {
    private val start = Dates.day(2026, 11, 21)

    private fun world(seed: String): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, TestData.seed(seed), "Imports", start)
    }

    /** A LoL club of a league with a limit and a region of its own, with a local and a foreign country for it. */
    private class Club(val team: Team, val local: String, val foreign: String)

    private fun club(w: World): Club {
        val team = w.teams.filter { t ->
            t.titleId == "lol" && t.active && t.kind.isEmpty() && t.nationalOf.isEmpty() && t.parentId < 0 && !w.isUserTeam(t.id) && t.roster.size >= 6 &&
                w.leagues.getOrNull(t.leagueId)?.let { !it.academy && GameData.expand(it.region).isNotEmpty() } == true
        }.maxBy { it.roster.size }
        val regions = GameData.expand(w.leagues[team.leagueId].region).toSet()
        val local = GameData.countries.values.filter { GameData.regionOf(it.code) in regions }.maxBy { it.moba }.code
        val foreign = GameData.countries.values.filter { GameData.regionOf(it.code) !in regions }.maxBy { it.moba }.code
        return Club(team, local, foreign)
    }

    /** Exactly [n] imports on the roster: [subs] of them substitutes (not in the lineup) where the roster allows. */
    private fun setImports(w: World, c: Club, n: Int, subs: Int = 1) {
        val team = c.team
        if (team.lineup.isEmpty()) team.lineup = dev.uem.em.sim.Lineups.auto(w, team)
        val bench = team.roster.filter { it !in team.lineup }
        val starters = team.roster.filter { it in team.lineup }
        val order = bench.take(subs) + starters + bench.drop(subs)
        for ((i, pid) in order.withIndex()) {
            val p = w.players[pid]
            p.nat2 = ""; p.natMore = ""; p.natSeasons = ""; p.residency = ""
            p.nat = if (i < n) c.foreign else c.local
        }
        assertEquals(n, Imports.onRoster(w, team))
    }

    /** The [k]-th free agent of LoL, given one nationality. */
    private fun freeAgent(w: World, nat: String, k: Int) = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.natSeasons.isEmpty() }[k].also {
        it.nat = nat; it.nat2 = ""; it.natMore = ""; it.residency = ""
    }

    @Test
    fun theLimitCoversTheWholeRoster() {
        val w = world("imports-roster")
        val c = club(w)
        val team = c.team
        Imports.setByCommissioner(w, team.leagueId, 2)
        assertEquals(2, Imports.cap(w, team))
        // Two imports, one of them a substitute: the substitute counts as much as a starter.
        setImports(w, c, 2, subs = 1)
        assertTrue("a substitute is an import", team.roster.any { it !in team.lineup && Imports.isImport(w, w.players[it], team) })
        val abroad = freeAgent(w, c.foreign, 0)
        val why = Imports.blocks(w, team, abroad)
        println("blocked: $why")
        assertNotNull("a third import cannot join", why)
        assertTrue(why!!.contains("substitutes included"))
        assertTrue(Imports.blocks(w, team, freeAgent(w, c.local, 1)) == null)
        // Renewing one of the two imports is fine; a trade that sends an import away for another is too.
        val imp = team.roster.first { Imports.isImport(w, w.players[it], team) }
        assertNull(Imports.blocks(w, team, w.players[imp]))
        assertNull(Imports.blocks(w, team, abroad, leaving = listOf(imp)))
        // A stricter limit (or one import too many): contracts stand, but an import is not renewed until the roster fits.
        setImports(w, c, 3, subs = 1)
        val renewal = Imports.blocks(w, team, w.players[team.roster.first { Imports.isImport(w, w.players[it], team) }])
        println("renewal: $renewal")
        assertTrue(renewal != null && renewal.contains("new contract"))
        assertEquals(1, Imports.over(w, team))
        // Higher limits and no limit.
        Imports.setByCommissioner(w, team.leagueId, 4)
        assertNull(Imports.blocks(w, team, abroad))
        Imports.setByCommissioner(w, team.leagueId, -1)
        assertNull(Imports.blocks(w, team, abroad))
        assertEquals(-1, SalaryCap.rules(w, team.leagueId, w.season)?.imports ?: -1)
        // The fast check for many candidates agrees with the full one.
        Imports.setByCommissioner(w, team.leagueId, 3)
        val fits = Imports.fitter(w, team)
        for (p in w.players.filter { it.titleId == "lol" && !it.retired }.take(400) + team.roster.map { w.players[it] }) assertEquals(p.handle, Imports.room(w, team, p), fits(p))
        // A player with a nationality of the region is local, whatever the first one.
        abroad.addNat(c.local)
        assertTrue(!Imports.isImport(w, abroad, team))
    }

    @Test
    fun aiClubsSignWithinTheLimit() {
        val w = world("imports-ai")
        // Clubs of limited leagues let everyone go, then refill from the free agents: never above the limit.
        val teams = w.teams.filter { it.titleId == "lol" && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && !w.isUserTeam(it.id) && Imports.cap(w, it) >= 0 && it.roster.isNotEmpty() }.take(8)
        assertTrue(teams.size >= 4)
        for (team in teams) for (pid in team.roster.toList()) Market.release(w, pid)
        assertTrue(teams.all { it.roster.isEmpty() })
        Advance.fillRosters(w)
        for (team in teams) {
            val cap = Imports.cap(w, team)
            println("${team.name} (${w.leagues[team.leagueId].short}): ${team.roster.size} players, ${Imports.onRoster(w, team)} imports, limit $cap")
            assertTrue("${team.name} has a lineup", team.roster.size >= Catalogue.get(team.titleId).teamSize)
            assertTrue("${team.name} within the limit", Imports.onRoster(w, team) <= cap)
        }
    }

    @Test
    fun clubsOverANewLimitGetOneSeason() {
        val w = world("imports-review")
        val c = club(w)
        val team = c.team
        val lg = w.leagues[team.leagueId]
        val r = SalaryCap.rules(w, lg.id, w.season)!!
        r.imports = 4; r.importsNext = 2
        setImports(w, c, 4, subs = 2)
        // Long contracts: nobody leaves on their own.
        for (pid in team.roster) w.players[pid].contractEnd = w.season + 5
        // The next season: the limit announced a season ahead comes in, and the club has that season to get within it.
        w.season++
        SalaryCap.plan(w, w.season)
        Imports.review(w)
        val next = SalaryCap.rules(w, lg.id, w.season)!!
        println("${lg.short} ${w.season}: ${next.note}")
        assertEquals(2, next.imports)
        assertTrue(next.note.contains("as announced"))
        assertTrue(Imports.inGrace(w, team))
        assertEquals(w.season, team.importGrace)
        // All four keep their contracts and can play, but no other import can join.
        assertEquals(4, Imports.onRoster(w, team))
        assertEquals(4, Imports.lineupCap(w, team))
        val why = Imports.blocks(w, team, freeAgent(w, c.foreign, 0))
        println("in the grace: $why")
        assertTrue(why != null && why.contains("until the end of ${w.season}"))
        // The club lists the two it would lose: the substitutes first, the weakest first.
        val o = Imports.outlook(w, team)!!
        println("would go: ${o.released.map { "${it.handle} (CA ${it.ca.toInt()}${if (it.id in team.lineup) ", starter" else ""})" }}")
        assertEquals(2, o.released.size)
        assertTrue(o.released.all { it.listed })
        val bench = team.roster.filter { it !in team.lineup && Imports.isImport(w, w.players[it], team) }
        assertEquals(minOf(2, bench.size), o.released.count { it.id !in team.lineup })
        // Reviews during the grace change nothing.
        Imports.review(w)
        assertEquals(w.season, team.importGrace)
        // The season after: the two still over the limit are released, and the grace is over.
        val gone = o.released.map { it.id }
        w.season++
        SalaryCap.plan(w, w.season)
        Imports.enforce(w)
        Imports.review(w)
        assertEquals(2, Imports.onRoster(w, team))
        assertTrue(gone.all { w.players[it].teamId < 0 && it !in team.roster })
        assertTrue(!Imports.inGrace(w, team) && team.importGrace == 0)
        assertEquals(2, Imports.lineupCap(w, team))
        val news = w.news.last { it.title.startsWith("${team.name} release") }
        println("${news.title}: ${news.body}")

        // Thirty seasons of reviews in every league: one step at a time, each announced the season before.
        var changes = 0
        for (s in w.season + 1..w.season + 30) {
            SalaryCap.plan(w, s)
            for (l in w.leagues) {
                val a = SalaryCap.rules(w, l.id, s - 1) ?: continue
                val b = SalaryCap.rules(w, l.id, s) ?: continue
                if (a.imports == b.imports) continue
                changes++
                assertEquals("${l.short} $s: announced the season before", b.imports, a.importsNext)
                val step = Imports.STEPS.indexOf(b.imports) - Imports.STEPS.indexOf(a.imports)
                assertTrue("${l.short} $s: ${a.imports} → ${b.imports}", step == 1 || step == -1)
            }
        }
        println("import limit changes over 30 seasons: $changes")
        assertTrue("leagues review their limits", changes > 10)
        assertTrue(w.news.any { it.title.contains("import limit") })
    }

    @Test
    fun theUserHearsTheDeadlineAndWhoWouldGo() {
        val w = world("imports-user")
        val c = club(w)
        val team = c.team
        w.userOrg = team.orgId
        assertTrue(w.isUserTeam(team.id))
        setImports(w, c, 4, subs = 2)
        for (pid in team.roster) w.players[pid].contractEnd = w.season + 5
        // The commissioner sets a limit of 2 in a new world's first season (no transfers): until the end of the next.
        Imports.setByCommissioner(w, team.leagueId, 2)
        assertTrue(Imports.inGrace(w, team))
        assertEquals(w.season + 1, team.importGrace)
        val start = w.inbox.last { it.subject.startsWith("Over the import limit") }
        println("${start.subject}: ${start.body}")
        assertTrue(start.body.contains("until the end of the ${w.season + 1} season"))
        assertTrue("the user's imports are not put on the market", team.roster.none { w.players[it].listed })
        // A young substitute import loaned out still counts: it comes back when the season ends.
        val young = team.roster.map { w.players[it] }.firstOrNull { it.id !in team.lineup && Imports.isImport(w, it, team) }
        if (young != null) {
            young.birth = Dates.day(Dates.year(w.day) - 20, 3, 1)
            val loan = dev.uem.em.mgmt.Deals.loanOut(w, young.id)
            println("loan: ${loan.text}")
            if (loan.ok) {
                assertTrue(young.id !in team.roster)
                assertEquals(4, Imports.onRoster(w, team))
                assertNotNull(Imports.blocks(w, team, freeAgent(w, c.foreign, 0)))
                assertTrue(Imports.outlook(w, team)!!.released.any { it.id == young.id })
            }
        }
        // June of the last season of the grace: the window is open, and the user hears who would go.
        w.season = team.importGrace
        w.day = Dates.day(w.season, 6, 1)
        Imports.monthly(w)
        val june = w.inbox.last { it.subject.startsWith("Import limit:") }
        println("${june.subject}: ${june.body}")
        assertTrue(june.subject.contains("2 still too many"))
        assertTrue(june.body.contains("window is open"))
        // A release by the user leaves one too many.
        val first = Imports.outlook(w, team)!!.released.first { it.teamId == team.id }
        dev.uem.em.mgmt.Market.release(w, first.id)
        Imports.monthly(w)
        assertTrue(w.inbox.last { it.subject.startsWith("Import limit:") }.subject.contains("1 still too many"))
        // A looser limit ends the grace; a stricter one mid-season starts a new one (until the end of the next season).
        Imports.setByCommissioner(w, team.leagueId, 3)
        assertTrue(!Imports.inGrace(w, team))
        assertTrue(w.inbox.last().subject == "Within the import limit")
        Imports.setByCommissioner(w, team.leagueId, 2)
        assertEquals(w.season + 1, team.importGrace)
        // When it ends, the one still over the limit is released, and the user hears it.
        val last = Imports.outlook(w, team)!!.released.single()
        w.season = team.importGrace + 1
        dev.uem.em.mgmt.Deals.returnLoans(w)
        Imports.enforce(w)
        val out = w.inbox.last { it.subject.startsWith("Imports released") }
        println("${out.subject}: ${out.body}")
        assertTrue(out.body.contains(last.handle) && out.body.contains("paid off"))
        assertEquals(2, Imports.onRoster(w, team))
        assertTrue(last.teamId < 0)
    }

    @Test
    fun seasonsCountOverTheCareer() {
        val w = world("imports-seasons")
        val p = w.players.first { it.titleId == "lol" && it.nat == "KR" && it.nat2.isEmpty() && it.natMore.isEmpty() && !it.retired }
        repeat(2) { Naturalise.season(w, p, "CN") }
        Naturalise.season(w, p, "US")
        assertEquals(2, Naturalise.seasonsIn(p, "CN"))
        assertTrue(!Naturalise.season(w, p, "CN") && !Naturalise.season(w, p, "CN"))
        assertEquals(4, Naturalise.seasonsIn(p, "CN"))
        assertEquals(listOf("CN" to 4, "US" to 1), Naturalise.progress(p))
        assertTrue("the fifth season earns it", Naturalise.season(w, p, "CN"))
        assertEquals(listOf("KR", "CN"), p.nats())
        assertEquals("naturalised in ${w.season}", Naturalise.how(p, "CN"))
        assertEquals("by birth", Naturalise.how(p, "KR"))
        assertEquals(listOf("US" to 1), Naturalise.progress(p))
        // Five nationalities at most: seasons still count, no sixth.
        for (cc in listOf("JP", "VN", "BR")) p.addNat(cc)
        repeat(5) { Naturalise.season(w, p, "US") }
        assertEquals(5, p.nats().size)
        assertTrue("US" !in p.nats())
        assertEquals(6, Naturalise.seasonsIn(p, "US"))
    }

    @Test
    fun dualNationalsChooseTheirNationPerEvent() {
        val w = world("imports-nations")
        val all = w.players.filter { it.titleId == "lol" && !it.retired }
        val ol = Nations.Outlook(w, "lol", all)
        // A position whose best Korean is Korean only, and a Korean of that position well behind (no place for Korea).
        val t = Catalogue.get("lol")
        val role = t.lineup.first { r -> all.filter { "KR" in it.nats() && it.mainRole == r && ol.available(it) }.maxBy { Nations.nationalScore(w, it) }.nats() == listOf("KR") }
        val kr = all.filter { "KR" in it.nats() && it.mainRole == role && ol.available(it) }.sortedByDescending { Nations.nationalScore(w, it) }
        val star = kr[0]
        val fringe = kr.drop(3).first { it.nats() == listOf("KR") }
        // Two smaller LoL nations: the star also holds one, the other Korean the other.
        val small = "NZ"; val other = "AU"
        fringe.addNat(small); star.addNat(other)
        val ch = Nations.choose(w, "lol", setOf("KR", small, other), all)
        println("${fringe.handle}: ${ch[fringe.id]?.nat} (${ch[fringe.id]?.reasons}); ${star.handle}: ${ch[star.id]?.nat} (${ch[star.id]?.reasons})")
        assertEquals("a place in New Zealand's lineup over none in Korea's", small, ch[fringe.id]!!.nat)
        assertTrue(ch[fringe.id]!!.reasons.contains("a starting place"))
        assertEquals("a starter for both: the stronger squad", "KR", ch[star.id]!!.nat)
        assertTrue(ch[star.id]!!.reasons.contains("a stronger squad"))
        // Squads named together: each plays for the nation chosen, never both; the reason is in the selectors' notes.
        val korea = Extras.nationalTeam(w, "lol", "KR"); val nz = Extras.nationalTeam(w, "lol", small); val au = Extras.nationalTeam(w, "lol", other)
        val ev = w.comps.first { !it.done && it.titleId == "lol" }
        Nations.nameSquads(w, "lol", ev.id, listOf(korea, nz, au))
        assertTrue(fringe.id in nz.roster && fringe.id !in korea.roster)
        assertTrue(star.id in korea.roster && star.id !in au.roster)
        val note = w.squads.lastOrNull { it.teamId == nz.id }?.let { sq -> sq.notes[sq.players.indexOf(fringe.id)] }
        println("selectors: $note")
        assertTrue(note == null || note.contains("chose ${Naturalise.countryName(small)} over ${Naturalise.countryName("KR")}"))
        // The next event is a new choice: with Korea not taking part, the star plays for Australia.
        for (tm in listOf(korea, nz, au)) Nations.stepDown(w, tm, ev.id)
        val ev2 = w.comps.first { !it.done && it.titleId == "lol" && it.id != ev.id }
        Nations.nameSquads(w, "lol", ev2.id, listOf(au))
        assertTrue(star.id in au.roster)
        assertEquals(setOf("KR", other), Nations.represented(w, star).map { it.third.nationalOf }.toSet())
        // The player page's comparison: the nation chosen today first.
        Nations.stepDown(w, au, ev2.id)
        assertEquals(small, Nations.outlook(w, fringe).first().nat)
    }
}
