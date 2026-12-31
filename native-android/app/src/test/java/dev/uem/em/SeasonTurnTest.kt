package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Business
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Clauses
import dev.uem.em.mgmt.Commerce
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.NewYear
import dev.uem.em.mgmt.SalaryCap
import dev.uem.em.model.Player
import dev.uem.em.model.SponsorOffer
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The turn of the year (24 Dec 2026): the competitions end on 22 November, contracts on 31 December. Until New Year every club keeps
 * the players and staff who played the season; whoever signs in those weeks joins on 1 January, the first day of the next season and
 * of the transfer window, which closes the day before the league's split 1.
 */
class SeasonTurnTest {
    /** Everybody's players and staff. (An academy player called up for the cup matches of December, while somebody is injured, still belongs to the academy.) */
    private fun rosters(w: World): Map<String, Pair<List<Int>, List<Int>>> {
        val up = w.players.filter { it.callUpFrom >= 0 }.groupBy({ it.callUpFrom }, { it.id })
        return w.teams.filter { it.active && it.nationalOf.isEmpty() }.associate { t -> t.name to ((t.roster.filter { w.players[it].callUpFrom < 0 } + up[t.id].orEmpty()).sorted() to t.staffIds.sorted()) }
    }

    @Test
    fun everybodyStaysUntilNewYear() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "turn", "Turn", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        val mine = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        w.userOrg = mine.orgId; w.spectator = false; Career.setupBoard(w)
        val org = w.orgs[mine.orgId]; org.balance += 60_000_000.0
        assertTrue("the first season keeps its rosters", w.transfers.isEmpty())
        Advance.run(w, Dates.day(2027, 9, 2) - w.day)

        // September: somebody at another club agrees to come, for three seasons with a bonus and a release clause.
        val clubs = w.teams.filter { it.active && it.titleId == "lol" && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.orgId != mine.orgId }
        fun suits(p: Player) = !p.retired && p.loanFrom < 0 && p.preContractTeam < 0 && Imports.blocks(w, mine, p) == null
        val far = clubs.flatMap { it.roster }.map { w.players[it] }.first { suits(it) && it.contractEnd > w.season }
        assertFalse("their contract runs on", Deals.preContract(w, far.id, mine.id, 5_000_000.0).ok)
        val pre = clubs.flatMap { it.roster }.map { w.players[it] }.filter(::suits).sortedByDescending { it.ca }.drop(20).first { Ambitions.refusal(w, it, mine, Market.asking(w, mine, it) * 2, false) == null }
        pre.contractEnd = w.season
        val club = w.teams[pre.teamId]
        val terms = Clauses.Terms(100_000.0, 5_000.0, 3_000_000.0)
        val yes = Deals.preContract(w, pre.id, mine.id, Market.asking(w, mine, pre) * 1.6, 3, terms)
        assertTrue(yes.text, yes.ok); assertEquals(club.id, pre.teamId); assertTrue("until the end of 2030" in yes.text)
        assertFalse("nobody else can have them", Market.offerContract(w, pre.id, mine.id, 9_000_000.0, 2).ok)

        // The season's last day: awards, review and the board; the season does not change.
        Advance.run(w, Season.endDay(2027) - w.day)
        assertEquals(2027, w.season); assertTrue(Season.over(w)); assertFalse(Market.inWindow(w))
        assertTrue("the season's awards", w.awards.any { it.season == 2027 && it.name == "LoL Season MVP" })
        assertTrue(w.news.any { it.title == "The 2027 season is over" })
        assertTrue("the club's record comes with the new year", mine.history.none { it.season == 2027 })
        val before = rosters(w); val moves = w.transfers.size; val balance = org.balance

        // December: a free agent agrees terms. They join on 1 January too.
        Advance.run(w, Dates.day(2027, 12, 5) - w.day)
        mine.roster.map { w.players[it] }.filter { it.contractEnd == 2027 }.drop(1).forEach { it.contractEnd = 2028 }
        val leaver = w.players[mine.roster.first()].also { it.contractEnd = 2027 }
        while (mine.roster.count { w.players[it].contractEnd > 2027 } > 6) w.players[mine.roster.last { w.players[it].contractEnd > 2027 }].contractEnd = 2027
        val free = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.ca > 50 && Imports.blocks(w, mine, it) == null }.sortedByDescending { it.ca }
            .first { Ambitions.refusal(w, it, mine, Market.asking(w, mine, it) * 1.5, false) == null && SalaryCap.blocks(w, mine, Market.asking(w, mine, it) * 1.5) == null }
        val said = Market.offerContract(w, free.id, mine.id, Market.asking(w, mine, free) * 1.5, 2)
        assertTrue(said.text, said.ok && "joins on 1 January" in said.text)
        assertEquals("not yet", -1, free.teamId); assertEquals(mine.id, free.preContractTeam); assertEquals("nothing is paid yet", balance, org.balance, 3_000_000.0)
        assertFalse("a bid waits for the window", Market.bid(w, far.id, mine.id, 1e9).ok)
        assertFalse("no loans now", Deals.loanOut(w, mine.roster.last()).ok)
        // A sponsor and a content creator signed now count from the next season on: neither leaves after three weeks.
        val offer = SponsorOffer(w.nextOfferId++, org.id, "December Drinks", 10_000.0, 1, 0.0, w.day + 21, industry = "Energy drinks").also { w.sponsorOffers.add(it) }
        Commerce.accept(w, offer.id).let { assertTrue(it, it.endsWith("until the end of 2028")) }
        val creator = Business.market(w, org).first()
        Business.sign(w, org, creator, 1).let { assertTrue(it, it.endsWith("until the end of 2028")) }

        // New Year's Eve: the same players and staff everywhere as on the season's last day.
        Advance.run(w, Dates.day(2027, 12, 31) - w.day)
        assertEquals(2027, w.season)
        val now = rosters(w)
        val changed = before.filter { (k, v) -> now[k] != v }
        assertTrue("${changed.size} clubs changed, ${changed.entries.take(3).map { (k, v) -> "$k ${v.first - now[k]!!.first.toSet()} → ${now[k]!!.first - v.first.toSet()}, staff ${v.second} → ${now[k]!!.second}" }}", changed.isEmpty())
        assertEquals("no moves", moves, w.transfers.size)

        // (Somebody from the academy who came up and stayed belongs to the season too; [rosters] counts them at the academy.)
        val up = mine.roster.filter { w.players[it].callUpFrom >= 0 }

        // The planner's squad of 1 January, read on New Year's Eve: exactly who is there a day later.
        val plan = NewYear.read(w, mine, NewYear.Tries())
        assertTrue("agreed to come", pre.id in plan.facts.join && free.id in plan.facts.join)
        assertTrue("a contract that ends", leaver.id in plan.facts.ending)

        // New Year's Day: everything at once, dated 1 January.
        Advance.run(w, 1)
        assertEquals("the squad the planner showed", plan.then.players.map { w.players[it].handle }.sorted(), mine.roster.map { w.players[it].handle }.sorted())
        val day = Dates.day(2028, 1, 1)
        assertEquals(day, w.day); assertEquals(2028, w.season); assertEquals(2028, w.yearStart); assertEquals(day, Season.turn(w, 2028))
        assertTrue(Market.inWindow(w, mine)); assertTrue("moves on 1 January: ${w.transfers.size - moves}", w.transfers.size - moves > 100)
        assertEquals("every move is dated 1 January", emptyList<String>(), w.transfers.drop(moves).filter { it.day != day || it.season != 2028 }.take(5).map { t -> "${w.players[t.playerId].handle} ${t.kind} ${w.teams.getOrNull(t.fromTeam)?.name} → ${w.teams.getOrNull(t.toTeam)?.name} on ${Dates.format(t.day)}, season ${t.season}" })
        assertEquals("the season's roster is in the club's record", (before.getValue(mine.name).first + up).sorted(), mine.history.last { it.season == 2027 }.roster.sorted())
        assertTrue("contract over: ${leaver.teamId}", leaver.teamId != mine.id)
        for (p in w.players) if (p.teamId >= 0 && !p.retired) assertTrue("${p.handle} until ${p.contractEnd}", p.contractEnd >= 2028)
        assertEquals(mine.id, pre.teamId); assertEquals(2030, pre.contractEnd); assertEquals(3_000_000.0, pre.buyout, 0.0); assertEquals(5_000.0, pre.perfBonus, 0.0); assertNull(pre.preTerms)
        assertTrue("the signing bonus", org.ledger.any { it.kind == "signing" && it.amount == -100_000.0 && it.day == day })
        assertEquals(mine.id, free.teamId); assertEquals(2029, free.contractEnd); assertEquals(-1, free.preContractTeam)
        assertTrue("the sponsor signed in December stays", org.sponsors.any { it.name == "December Drinks" && it.untilSeason == 2028 })
        assertTrue("so does the content creator", org.creators.any { it.name == creator.name })
        assertTrue("the next calendar", w.comps.any { it.season == 2028 && it.leagueId == mine.leagueId && it.split == 1 })
        assertTrue("the new board objectives", w.board!!.season == 2028)

        // The window: until the day before the league's first match.
        val first = w.comps.filter { it.season == 2028 && it.leagueId == mine.leagueId }.minOf { c -> c.startDay }
        val closes = RegionalCalendar.closes(w, mine)
        assertTrue("closes ${Dates.format(closes)}, split 1 from ${Dates.format(first)}", closes in first - 1..first + 5)
        Advance.run(w, closes - w.day)
        assertTrue(Market.inWindow(w, mine)); assertTrue("no match yet", w.fixtures.none { it.done && it.day >= day && w.comps[it.compId].leagueId == mine.leagueId })
        Advance.run(w, 1)
        assertFalse(Market.inWindow(w, mine))
        assertTrue("split 1 begins", w.fixtures.any { it.day == w.day && w.comps[it.compId].leagueId == mine.leagueId })
        val r = Invariants.world(w).also { x -> Invariants.season(w, 2027, r = x) }
        assertTrue("${r.violations.take(3)}", r.violations.isEmpty())
    }

    /** A career whose seasons still changed on 22 November (saved before 24 Dec 2026) goes over to the calendar year once. */
    @Test
    fun anOlderCareerGoesOver() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "older", "Older", Dates.day(2026, 11, 21), titles = listOf("mlbb"))
        w.simDetail = "fast"; w.firstSeason = 2026
        val seasons = ArrayList<Pair<Int, Int>>()
        var s = w.season
        while (w.day < Dates.day(2028, 1, 12)) { Advance.day(w); if (w.season != s) { s = w.season; seasons.add(w.day to s) } }
        assertEquals("one change of season", listOf(Dates.day(2028, 1, 1) to 2028), seasons)
        assertEquals(2028, w.yearStart); assertEquals(Dates.day(2026, 11, 22), Season.turn(w, 2027))
        // (National teams keep one record a competition.)
        assertEquals("every club's record once", 0, w.teams.count { t -> t.nationalOf.isEmpty() && t.history.groupingBy { it.season }.eachCount().any { it.value > 1 } })
        assertEquals("the calendar once", w.comps.filter { it.season == 2028 }.map { "${it.name}|${it.leagueId}|${it.split}|${it.region}" }.let { it.size - it.toSet().size }, 0)
        assertNotNull(Market.windowLabel(w))
    }

    /** UEM_WINDOWS=<seasons>: how many moves are made in each window of the year, by kind. */
    @Test
    fun movesByWindow() {
        val seasons = System.getenv("UEM_WINDOWS")?.toInt() ?: return
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, System.getenv("UEM_WINDOWS_SEED") ?: "windows", "W", Dates.day(2026, 11, 21), titles = System.getenv("UEM_WINDOWS_TITLES")?.split(',') ?: listOf("lol", "cs2", "mlbb"))
        w.simDetail = "fast"
        val end = Dates.day(2027 + seasons, 2, 1)
        while (w.day < end) Advance.run(w, minOf(30, end - w.day))
        val pros = w.teams.filter { it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 }.mapTo(HashSet()) { it.id }
        fun part(d: Int): String { val y = Dates.year(d); val m = Dates.month(d); return when (m) { 11, 12 -> "${y + 1} winter"; 1 -> "$y winter"; 5, 6 -> "$y summer"; else -> "$y other" } }
        val counts = java.util.TreeMap<String, java.util.TreeMap<String, Int>>()
        for (t in w.transfers) if (t.toTeam in pros || t.fromTeam in pros) counts.getOrPut(part(t.day)) { java.util.TreeMap() }.merge(if (t.fee > 0) "paid ${t.kind}" else t.kind, 1, Int::plus)
        for ((k, v) in counts) println("WINDOWS $k ${v.values.sum()} $v")
        println("WINDOWS rosters ${pros.map { w.teams[it] }.filter { it.active }.groupingBy { it.roster.size }.eachCount().toSortedMap()}")
    }
}
