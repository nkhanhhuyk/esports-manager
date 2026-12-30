package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.core.runAll
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** As if every club had played a season in its league: one that has only just come up does not sell its place. */
internal fun played(w: World) {
    for (t in w.teams) if (Expansion.senior(t)) t.history.add(dev.uem.em.model.TeamSeason(w.season, t.leagueId, 5, 5, 5, t.elo, IntArray(0)))
}

/** Organisations start teams in games they were not in (the owner, 30 Dec 2026). */
@OptIn(ExperimentalSerializationApi::class)
class NewTeamsTest {
    private fun world(): World {
        TestData.init()
        return WorldGen.create(TestData.source, TestData.seed("expansion"), "E", Dates.day(2026, 11, 21), titles = listOf("mlbb", "hok", "dota2", "cs2")).also { PastPlaces.open(it); played(it) }
    }

    /** The first New Year after the season in which nobody moves. */
    private fun winter(w: World): HashMap<Int, Int> {
        w.season++
        w.day = Dates.day(w.season, 1, 1)
        val seats = w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }
        Expansion.winterParts(w, seats).runAll()
        return seats
    }

    private fun own(w: World, org: Int) = w.orgs[org].teams.map { w.teams[it] }.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() }

    /** What must hold after any winter: a place for every team, nobody twice in a game in one country, rosters and contracts on one page. */
    private fun sound(w: World, seats: Map<Int, Int>) {
        for (l in w.leagues) {
            assertEquals("${l.name}: clubs", seats[l.id], l.teamIds.size)
            for (id in l.teamIds) assertTrue("${w.teams[id].name} in ${l.name}", w.teams[id].active && w.teams[id].leagueId == l.id)
        }
        for (o in w.orgs) for ((id, list) in own(w, o.id).groupBy { it.titleId }) assertTrue("${o.name} in $id: ${list.map { it.name }}",
            list.size == 1 || list.none { it.foundedDay >= 0 } || (list.map { dev.uem.em.mgmt.Amateur.home(w, it) }.let { it.size == it.toSet().size } && list.size <= dev.uem.em.mgmt.Abroad.MOST))
        for (t in w.teams) for (pid in t.roster) w.players[pid].let { p -> assertTrue("${p.handle} at ${t.name}", p.teamId == t.id || (p.teamId < 0 && AmateurJobs.amateur(t)) || t.nationalOf.isNotEmpty() || p.callUpFrom == p.teamId) }
        for (p in w.players) if (p.teamId >= 0) assertTrue("${p.handle}: contract with ${w.teams[p.teamId].name}", w.teams[p.teamId].active && p.id in w.teams[p.teamId].roster)
        for (s in w.staff) if (s.teamId >= 0 && w.teams[s.teamId].nationalOf.isEmpty()) assertTrue("${s.name()} at ${w.teams[s.teamId].name}", s.orgId == w.teams[s.teamId].orgId)
    }

    @Test fun organisationsWithTheMeansGoIntoOtherGames() {
        val w = world()
        val teams = w.teams.size
        // Nothing moves in the first season.
        Expansion.winterParts(w, HashMap()).runAll()
        assertEquals(teams, w.teams.size)
        val money = w.orgs.map { it.balance }
        val news = w.news.size
        val seats = winter(w)
        sound(w, seats)
        val new = w.teams.filter { it.foundedDay == w.day && it.parentId < 0 } + w.teams.take(teams).filter { it.dataNote.contains("returned to the game before the ${w.season} season") }
        println("EXPANSION ${new.size}: ${new.joinToString { "${it.name} ${it.titleId} ${if (it.leagueId >= 0) w.leagues[it.leagueId].short else it.kind}" }}")
        assertTrue("some go: ${new.size}", new.size in 3..Expansion.MOST)
        for (t in new) {
            val o = w.orgs[t.orgId]
            assertTrue("${o.name} had a professional team", own(w, o.id).any { it.id != t.id && it.kind.isEmpty() && it.leagueId >= 0 })
            assertTrue("${o.name} paid", o.balance < money[o.id])
            assertTrue("${o.name} can go on", o.balance > Economy.monthly(w, o).costs)
            assertTrue("a place to play: ${t.name}", t.leagueId >= 0 || AmateurJobs.amateur(t))
            assertTrue("told", w.news.drop(news).any { t.id in it.teamIds && o.name in it.title })
        }
        // Clubs that sold are gone or play on as amateurs; at most one place a league.
        val sold = w.teams.take(teams).filter { it.dataNote.contains("sold its place") }
        for (t in sold) assertTrue(t.name, if (t.real) AmateurJobs.amateur(t) && t.roster.size >= Catalogue.get(t.titleId).teamSize else !t.active && t.roster.isEmpty())
        // Whoever starts in a new place finds players on the market.
        Expansion.squads(w, Rng.of("squads"))
        for (t in new) if (t.leagueId >= 0) {
            assertTrue("${t.name}: ${t.roster.size} players", t.roster.size >= Catalogue.get(t.titleId).teamSize)
            val usual = w.leagues[t.leagueId].teamIds.map { Economy.wages(w, w.teams[it]) }.sorted().let { it[it.size / 2] }
            assertTrue("${t.name} costs ${Economy.wages(w, t)}, usual $usual", t.dataNote.contains("took over") || Economy.wages(w, t) <= usual * 1.6)
        }
        // Two more winters: nobody goes twice in a row, and the leagues stay whole.
        val first = new.map { it.orgId }.toSet()
        val again = winter(w); sound(w, again)
        assertTrue(w.teams.filter { it.foundedDay == w.day && it.parentId < 0 }.none { it.orgId in first && new.any { n -> n.orgId == it.orgId && n.foundedDay >= 0 } })
        val r = ProtoBuf.decodeFromByteArray(World.serializer(), ProtoBuf.encodeToByteArray(World.serializer(), w))
        assertEquals(w.teams.map { it.name }, r.teams.map { it.name })
        assertEquals(w.teams.map { it.foundedDay }, r.teams.map { it.foundedDay })
    }

    @Test fun yourOrganisationArrangesItsOwn() {
        for (way in Expansion.Way.entries) {
            val w = world()
            val home = w.teams.filter { it.active && it.parentId < 0 && it.kind.isEmpty() && it.leagueId >= 0 }
            // A club from whose country every way is open in some game.
            fun offer(t: Team) = w.titles.filter { Expansion.free(w, w.orgs[t.orgId], it) }.firstNotNullOfOrNull { id -> Expansion.offers(w, w.orgs[t.orgId], id).firstOrNull { it.way == way } }
            val mine = home.filter { w.orgs[it.orgId].rep > 40 }.firstOrNull { offer(it) != null } ?: error("$way: nobody can go; second leagues ${w.leagues.filter { it.tier == 2 && !it.academy }.joinToString { "${it.short} ${it.teamIds.size}" }}")
            val o = w.orgs[mine.orgId]
            w.userOrg = o.id; w.role = "owner"
            o.balance = 90_000_000.0
            val x = offer(mine)!!
            assertTrue(Expansion.plan(w, o, x).startsWith("Arranged"))
            val r = ProtoBuf.decodeFromByteArray(World.serializer(), ProtoBuf.encodeToByteArray(World.serializer(), w))
            assertEquals(way.ordinal, r.orgs[o.id].newTeam!!.way)
            assertEquals(x.cost, r.orgs[o.id].newTeam!!.cost, .01)
            val seats = winter(w)
            sound(w, seats)
            val team = own(w, o.id).single { it.titleId == x.titleId }
            assertNull(o.newTeam)
            assertEquals(90_000_000.0 - x.cost, o.balance, 1.0)
            when (way) {
                Expansion.Way.CLUB -> { assertEquals(x.league!!.id, team.leagueId); assertTrue(team.roster.size >= 5); assertFalse(x.club!!.leagueId >= 0) }
                Expansion.Way.PLACE -> { assertEquals(x.league!!.id, team.leagueId); assertTrue(team.roster.isEmpty()) }
                Expansion.Way.AMATEUR -> { assertTrue(AmateurJobs.runs(w, team)); assertTrue(team.roster.size >= 5) }
            }
            assertTrue(w.inbox.any { it.subject.contains("team starts") })
            // Your organisation is never sent anywhere by the draw, and its new team needs players: the staff cover the gaps.
            Advance.fillRosters(w); dev.uem.em.mgmt.Market.coverUserRosters(w)
            assertTrue("${way}: ${team.roster.size}", team.roster.size >= Catalogue.get(team.titleId).teamSize)
        }
    }

    @Test fun aPlaceThatHasGoneCostsNothing() {
        val w = world()
        val mine = w.teams.first { t -> t.active && t.parentId < 0 && t.kind.isEmpty() && t.leagueId >= 0 && Expansion.free(w, w.orgs[t.orgId], "mlbb") &&
            Expansion.offers(w, w.orgs[t.orgId], "mlbb").any { it.way == Expansion.Way.CLUB } }
        val o = w.orgs[mine.orgId]
        w.userOrg = o.id; w.role = "owner"; o.balance = 50_000_000.0
        val x = Expansion.offers(w, o, "mlbb").first { it.way == Expansion.Way.CLUB }
        Expansion.plan(w, o, x)
        assertNotNull(Expansion.arranged(w, o))
        // Somebody follows the club: it is not for sale any more.
        w.followed.add(x.club!!.id)
        assertNull(Expansion.arranged(w, o))
        winter(w)
        assertEquals(50_000_000.0, o.balance, .01)
        assertNull(o.newTeam)
        assertTrue(Expansion.free(w, o, "mlbb"))
        assertTrue(w.inbox.any { it.subject.startsWith("No ") && it.subject.endsWith("team yet") })
        // Too poor to arrange anything.
        o.balance = 10.0
        assertFalse(Expansion.plan(w, o, Expansion.offers(w, o, "mlbb").first()).startsWith("Arranged"))
        assertNull(o.newTeam)
    }
}
