package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.runAll
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Contracts
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Exits
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.OrgMove
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.Team
import dev.uem.em.model.TeamSeason
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Organisations give single teams up and keep the others, for reasons of many kinds (the owner, 30 Dec 2026: "orgs can also pull out their teams from
 * certain games and keep their teams for other games ya").
 */
class ExitsTest {
    @get:Rule val folder = TemporaryFolder()

    /** A world before its first New Year; every team has played a season, the weaker half of each league badly. */
    private fun world(vararg titles: String): World {
        TestData.init()
        val w = WorldGen.create(TestData.source, TestData.seed("exits"), "E", Dates.day(2026, 11, 21), titles = titles.toList())
        PastPlaces.open(w); season(w)
        return w
    }

    private fun season(w: World) {
        for (l in w.leagues) for ((i, t) in l.teamIds.map { w.teams[it] }.sortedByDescending { it.elo }.withIndex()) if (Expansion.senior(t)) {
            val n = l.teamIds.size.coerceAtLeast(2); val won = (28.0 * (1 - i.toDouble() / (n - 1)) + 1).toInt()
            t.history.add(TeamSeason(w.season, l.id, i + 1, won, 30 - won, t.elo, IntArray(0)))
        }
    }

    private fun autumn(w: World) { w.day = Dates.day(w.season, 11, 22); Exits.reviewParts(w).runAll() }
    private fun winter(w: World) {
        w.season++; w.day = Dates.day(w.season, 1, 1)
        val seats = w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }
        Deals.executePreContracts(w); Expansion.winterParts(w, seats).runAll(); Exits.settle(w)
    }

    /** A brand's first team in a game (its sponsor's name may be part of the team's: "Cloud9 Kia"). */
    private fun first(w: World, name: String, title: String) = w.teams.first { it.titleId == title && w.orgs[it.orgId].name.startsWith(name) && Expansion.senior(it) }
    private fun own(w: World, org: Int) = w.orgs[org].teams.map { w.teams[it] }.filter { Expansion.senior(it) }

    /** Nobody is on two lists, on nobody's or on a closed team's. */
    private fun sound(w: World) {
        for (t in w.teams) {
            if (!t.active) { assertTrue("${t.name} is closed and still has players", t.roster.none { w.players[it].teamId == t.id }); continue }
            for (id in t.roster) if (t.kind.isEmpty() && t.nationalOf.isEmpty()) assertEquals("${w.players[id].handle} at ${t.name}", t.id, w.players[id].teamId)
        }
        for (p in w.players) if (p.teamId >= 0) assertTrue("${p.handle} belongs to ${w.teams[p.teamId].name}", p.id in w.teams[p.teamId].roster && w.teams[p.teamId].active)
        for (l in w.leagues) if (l.until == 0) for (id in l.teamIds) assertTrue("${w.teams[id].name} in ${l.short}", w.teams[id].active && w.teams[id].leagueId == l.id)
    }

    @Test fun whoLeavesAndWhy() {
        val w = world("lol", "valorant", "cs2")
        w.day = Dates.day(w.season, 11, 22)
        val x = Exits.Look(w)
        fun cases(org: Int, seed: Int = 1) = Exits.cases(w, w.orgs[org], x, Rng.derive(w.seed, "case", seed))
        // Natus Vincere are a Counter-Strike club whatever their other teams do: two Majors before the career began.
        val navi = first(w, "Natus Vincere", "cs2").orgId
        for (seed in 1..40) assertTrue("${cases(navi, seed).map { it.t.titleId }}", cases(navi, seed).none { it.t.titleId == "cs2" })
        // Money: an organisation in the red looks at what costs it most, a rich one does not.
        val c9 = w.orgs[first(w, "Cloud9", "lol").orgId]; assertTrue(own(w, c9.id).size >= 2)
        assertTrue(cases(c9.id).none { c -> c.reasons.any { it.why == Exits.Why.MONEY } })
        c9.distress = 4
        assertTrue("${cases(c9.id).map { c -> c.reasons.map { it.why } }}", cases(c9.id).any { it.reasons[0].why == Exits.Why.MONEY && it.sum > .7 })
        c9.distress = 0
        // A title this season keeps a team that otherwise has much against it.
        val bad = cases(c9.id).firstOrNull()?.t ?: own(w, c9.id).last()
        val before = cases(c9.id).firstOrNull { it.t.id == bad.id }?.sum ?: 0.0
        bad.trophies.add(dev.uem.em.model.Trophy(w.season, -1, "A title"))
        assertTrue((cases(c9.id).firstOrNull { it.t.id == bad.id }?.sum ?: 0.0) < before)
        bad.trophies.removeAt(bad.trophies.size - 1)
        // Your own organisation decides for itself.
        w.userOrg = c9.id; c9.distress = 4
        assertTrue(cases(c9.id).isEmpty())
        w.userOrg = -1; c9.distress = 0
        // The reasons of a whole winter: several kinds, no organisation and no league twice.
        val why = HashSet<String>()
        for (seed in 1..6) {
            val rng = Rng.derive(w.seed, "draw", seed)
            val all = w.orgs.flatMap { Exits.cases(w, it, x, rng) }; val out = Exits.chosen(w, all, rng)
            assertTrue("$seed: ${out.size}", out.size in 1..(Exits.MOST * 3 / 7 + 1))
            assertEquals(out.size, out.map { it.o.id }.toSet().size)
            out.map { it.t.leagueId }.filter { it >= 0 }.let { assertEquals(it.size, it.toSet().size) }
            for (c in out) { why.add(c.reasons[0].why.name); assertTrue(c.sum > .7); assertTrue(c.reasons.all { it.text.endsWith(".") }) }
        }
        println("EXITS reasons told first over six draws: $why")
        assertTrue("$why", why.size >= 4)
    }

    @Test fun whatBecomesOfTheTeams() {
        val w = world("lol", "valorant", "cs2", "mlbb")
        val ways = HashMap<Int, Int>()
        for (year in 1..5) {
            autumn(w)
            val said = Exits.open(w)
            assertTrue("winter $year", said.isNotEmpty())
            val m = said[0]; val t = w.teams[m.teamId]
            assertTrue(Exits.leaving(w, t.id) && t.active && m.season == w.season + 1)
            assertTrue(w.news.any { it.day == w.day && t.id in it.teamIds && it.title == Exits.head(w, m) && it.body.startsWith(m.text) })
            // The players may look for a club at once, and nobody new comes for a year in which the team does not play.
            val p = t.roster.map { w.players[it] }.first { it.teamId == t.id && it.preContractTeam < 0 && it.loanFrom < 0 }
            p.contractEnd = w.season + 2
            assertTrue(Deals.mayAgree(w, p))
            val other = w.players.first { it.titleId == t.titleId && it.teamId >= 0 && it.teamId != t.id && !Exits.leaving(w, it.teamId) }
            assertNotNull(Deals.limits(w, t, other, other.salary, w.season + 1))
            // (A team of the past takes over a squad that is still together; in every second winter all of them are under contract for longer.)
            if (year % 2 == 0) for (x in said) for (id in w.teams[x.teamId].roster) w.players[id].let { q -> if (q.teamId == x.teamId && q.preContractTeam < 0) q.contractEnd = maxOf(q.contractEnd, w.season + 1) }
            val seats = w.leagues.filter { it.tier == 1 && it.until == 0 }.associate { it.id to it.teamIds.size }
            val squads = said.associate { it.teamId to w.teams[it.teamId].roster.filter { id -> w.players[id].teamId == it.teamId } }
            val fans = said.associate { it.orgId to w.orgs[it.orgId].fans }
            winter(w); sound(w)
            assertTrue(Exits.open(w).isEmpty())
            for (x in said) {
                ways.merge(x.way, 1, Int::plus)
                val o = w.orgs[x.orgId]; val old = w.teams[x.teamId]
                assertTrue("${o.name} go on", own(w, o.id).isNotEmpty())
                // (Whoever takes a team over in another game wins supporters with it, and a sister team in the same game keeps them.)
                if (w.orgMoves.none { !it.out && it.orgId == o.id && it.season == x.season } && own(w, o.id).none { it.titleId == x.titleId }) assertTrue("${o.name}: supporters", o.fans < fans.getValue(o.id))
                assertFalse(old.active); assertTrue(old.dataNote, old.dataNote.contains("until the ${x.season - 1} season"))
                val squad = squads.getValue(x.teamId)
                when (x.way) {
                    Exits.SOLD, Exits.HEIR -> {
                        val now = w.teams[x.other]
                        assertEquals(x.leagueId, now.leagueId); assertTrue(now.orgId != x.orgId)
                        assertTrue("${now.name} have the players", squad.count { w.players[it].teamId == now.id } >= squad.size - 1)
                        if (x.way == Exits.SOLD) { assertTrue(x.amount > 0); assertTrue(w.orgMoves.any { !it.out && it.teamId == now.id && it.season == x.season }) }
                    }
                    else -> {
                        assertEquals(Exits.CLOSED, x.way)
                        for (id in squad) w.players[id].let { q -> assertEquals(q.handle, -1, q.teamId); assertTrue(q.career.last().type in Contracts.ENDS) }
                        if (w.leagues.getOrNull(x.leagueId)?.tier == 1) assertEquals("${w.leagues[x.leagueId].short} keep their number of clubs", x.leagueId, w.teams[x.place].leagueId)
                    }
                }
                println("EXITS ${x.season} ${o.name} ${w.teams[x.teamId].name} ${x.titleId}: ${x.why}, ${listOf("said", "sold", "heir", "closed")[x.way]} ${w.teams.getOrNull(x.other)?.name ?: ""}${w.teams.getOrNull(x.place)?.let { " place " + it.name } ?: ""} | ${x.text}")
            }
            for ((id, n) in seats) if (w.leagues[id].until == 0) assertEquals(w.leagues[id].short, n, w.leagues[id].teamIds.size)
            season(w)
        }
        println("EXITS ways $ways")
        assertTrue("$ways", listOf(Exits.SOLD, Exits.HEIR, Exits.CLOSED).all { (ways[it] ?: 0) > 0 })
        // The list survives saving.
        val store = SaveStore(folder.newFolder()); store.save("a", w, "exits"); val back = store.load("a")
        assertEquals(w.orgMoves.map { "${it.season} ${it.teamId} ${it.way} ${it.other} ${it.why} ${it.text}" }, back.orgMoves.map { "${it.season} ${it.teamId} ${it.way} ${it.other} ${it.why} ${it.text}" })
    }

    @Test fun yoursIsYourDecision() {
        val w = world("lol", "valorant")
        val lol = first(w, "Cloud9", "lol"); val val0 = first(w, "Cloud9", "valorant"); val o = w.orgs[lol.orgId]
        w.userOrg = o.id; w.role = "owner"; Career.setupBoard(w); w.day = Dates.day(w.season, 10, 1)
        assertNull(Exits.blocked(w, val0))
        w.role = "head-coach"; assertNotNull(Exits.blocked(w, val0)); w.role = "owner"
        // Said, taken back and said again.
        assertTrue(Exits.give(w, val0).startsWith("${val0.name} play until the end of the year."))
        assertTrue(Exits.leaving(w, val0.id)); assertFalse(Exits.leaving(w, lol.id))
        assertTrue(Exits.stay(w, val0).startsWith("${val0.name} go on.")); assertFalse(Exits.leaving(w, val0.id)); assertTrue(w.orgMoves.none { it.out })
        Exits.give(w, val0)
        // Next to it only the last team is left: that one stays.
        assertNotNull(Exits.blocked(w, lol).takeIf { own(w, o.id).size == 1 } ?: "more teams")
        autumn(w); assertEquals("nothing else is decided for you", 1, w.orgMoves.count { it.out && it.orgId == o.id })
        val squad = val0.roster.filter { w.players[it].teamId == val0.id }; for (id in squad) w.players[id].contractEnd = w.season + 2
        val money = o.balance
        winter(w); sound(w)
        val m: OrgMove = w.orgMoves.single { it.out && it.orgId == o.id }
        assertTrue("${m.way}", m.way != Exits.SAID); assertFalse(val0.active); assertTrue(lol.active)
        if (m.way == Exits.CLOSED) assertTrue("you pay a part of the contracts", o.balance < money) else if (m.way == Exits.SOLD) assertEquals(money + m.amount, o.balance, 1.0)
        assertTrue(w.inbox.any { it.subject.contains(val0.name) })
        assertEquals("Your decision", Exits.Why.valueOf(m.why).label)
        println("EXITS yours: ${Exits.head(w, m)} way ${m.way} ${w.teams.getOrNull(m.other)?.name} | ${w.inbox.last { it.subject.contains(val0.name) }.let { it.subject + ": " + it.body }}")
        assertEquals(Catalogue.get("valorant").teamSize, val0.lineup.size)
    }
}
