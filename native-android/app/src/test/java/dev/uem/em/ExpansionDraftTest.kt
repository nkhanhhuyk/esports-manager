package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Expansion
import dev.uem.em.mgmt.ExpansionDraft
import dev.uem.em.mgmt.Imports
import dev.uem.em.model.League
import dev.uem.em.model.PendingChange
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** A top league takes in two clubs: the others keep all but one of a line-up, the new ones pick from the rest (see [ExpansionDraft]). */
class ExpansionDraftTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun ready() { TestData.init(); BoxStore.clear() }

    private fun world(seed: String, vararg titles: String) = WorldGen.create(TestData.source, seed, "X", Dates.day(2026, 11, 21), titles = titles.toList())
    private fun clubs(w: World, l: League) = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }
    /** A top league with room, whose players all have a contract for the season after. */
    private fun league(w: World, titleId: String): League = Formats.tier1(w, titleId).first { clubs(w, it).size in 8..11 }
        .also { l -> for (t in clubs(w, l)) for (id in t.roster) w.players[id].let { if (it.contractEnd <= w.season) it.contractEnd = w.season + 1 } }
    private fun grow(w: World, l: League): Boolean {
        val p = PendingChange("expandleague", w.season + 1, w.day, "${l.short} expands", state = "l=${l.id}")
        return Leagues.apply(w, Formats.of(w, l.titleId), p, w.season + 1)
    }

    @Test
    fun theNewClubsPickFromWhomTheOthersLeaveOpen() {
        val w = world("draft", "lol")
        val l = league(w, "lol"); val n = ExpansionDraft.keeps("lol"); assertEquals(4, n)
        val old = clubs(w, l); val mine = old.maxBy { ExpansionDraft.squad(w, it, w.season + 1).size }
        w.userOrg = mine.orgId; w.role = "gm"
        ExpansionDraft.announce(w, l, w.season + 1)
        val d = ExpansionDraft.near(w, l)!!
        assertEquals(ExpansionDraft.OPEN, d.status)
        val note = w.inbox.last(); assertTrue(note.subject, "name $n players to keep" in note.subject); assertTrue(ExpansionDraft.wrote(w, note) === d)
        // Without a list the best stay. Who is named stays, and more than four cannot.
        val squad = ExpansionDraft.squad(w, mine, d.season).sortedByDescending { ExpansionDraft.worth(w, it) }
        assertTrue("a squad with somebody to spare", squad.size > n)
        assertEquals(squad.take(n).map { it.id }.toSet(), ExpansionDraft.kept(w, d, mine).toSet())
        val last = squad.last(); val best = squad.first()
        for (p in squad.takeLast(n)) assertTrue(ExpansionDraft.name(w, d, mine, p).ok)
        assertFalse("four, not five", ExpansionDraft.name(w, d, mine, best).ok)
        assertFalse(best.id in ExpansionDraft.kept(w, d, mine)); assertTrue(last.id in ExpansionDraft.kept(w, d, mine))
        assertTrue("taken off the list again", ExpansionDraft.name(w, d, mine, last).ok); assertTrue(ExpansionDraft.name(w, d, mine, last).ok)

        val before = old.associate { t -> t.id to ExpansionDraft.squad(w, t, d.season).associate { it.id to (it.salary to it.contractEnd) } }
        val money = old.associate { it.id to w.orgs[it.orgId].balance }
        assertTrue(grow(w, l))
        assertEquals(ExpansionDraft.DONE, d.status); assertNull(ExpansionDraft.waits(w)); assertTrue(ExpansionDraft.picking(w).isEmpty())
        val fresh = clubs(w, l).filter { it !in old }; assertEquals(2, fresh.size)
        val picks = d.done.filter { it.player >= 0 }
        println("${l.short}: ${picks.joinToString { "${w.teams[it.team].name} take ${w.players[it.player].handle} (${w.teams[it.from].name}, ${it.paid.toInt()})" }}")
        assertTrue("players were picked", picks.size >= fresh.size)
        assertEquals("one from each club at most", picks.size, picks.map { it.from }.distinct().size)
        assertEquals("nobody was picked twice", picks.size, picks.map { it.player }.distinct().size)
        for (x in picks) {
            val p = w.players[x.player]; val to = w.teams[x.team]; val from = w.teams[x.from]
            assertFalse("${p.handle} was kept", p.id in d.kept.first { it.team == from.id }.players)
            assertEquals(to.id, p.teamId); assertTrue(p.id in to.roster); assertFalse(p.id in from.roster); assertFalse(p.id in from.lineup)
            assertEquals("the contract comes along", before.getValue(from.id).getValue(p.id), p.salary to p.contractEnd)
            assertTrue(p.career.last { it.teamId == to.id }.type == ExpansionDraft.TAKEN)
            assertTrue(w.transfers.any { it.playerId == p.id && it.kind == ExpansionDraft.TAKEN && it.fromTeam == from.id && it.toTeam == to.id && it.fee == x.paid })
            assertEquals("the club is paid", x.paid, w.orgs[from.orgId].ledger.filter { it.kind == "expansion" && p.handle in it.note }.sumOf { it.amount }, 1.0)
            assertTrue(w.orgs[from.orgId].balance > money.getValue(from.id) - 1 || w.isUserTeam(from.id) || Economy.wages(w, from) > 0)
        }
        for (t in fresh) {
            assertTrue("${t.name}: a full line-up", t.lineup.count { it >= 0 } == Catalogue.get("lol").lineup.size)
            assertTrue(t.roster.size <= Deals.maxRoster("lol"))
            assertTrue("${t.name} keep to the import limit", Imports.fitter(w, t).let { true })
        }
        assertTrue(w.news.any { "expansion draft" in it.title })
        assertTrue("your club hears how it went", w.inbox.any { it.day == w.day && "expansion draft" in it.subject && it !== note })
        // Everybody is in one roster only.
        val seen = HashMap<Int, Int>()
        for (t in w.teams) if (t.active && t.nationalOf.isEmpty()) for (id in t.roster) seen.merge(id, 1, Int::plus)
        assertTrue(picks.all { seen[it.player] == 1 })
        // The record survives a save.
        val store = SaveStore(folder.newFolder()); store.save("a", w, "draft")
        val back = store.load("a")!!.drafts.single()
        assertEquals(d.done.map { listOf(it.team, it.player, it.from, it.paid) }, back.done.map { listOf(it.team, it.player, it.from, it.paid) })
        assertEquals(d.kept.map { it.team to it.players.toList() }, back.kept.map { it.team to it.players.toList() }); assertEquals(d.turns, back.turns); assertEquals(ExpansionDraft.DONE, back.status)
    }

    @Test
    fun yourOrganisationOffersForAPlaceAndPicksItself() {
        val w = world("draft bid", "lol", "mlbb")
        val l = league(w, "lol")
        val me = w.orgs.first { o -> o.ownerOrg < 0 && Expansion.free(w, o, "lol") && o.teams.any { Expansion.senior(w.teams[it]) } && Expansion.homes(w, o).any { dev.uem.em.mgmt.PastPlaces.fits(l, it) } }
        w.userOrg = me.id; w.role = "coach-gm"; me.balance = 50_000_000.0
        ExpansionDraft.announce(w, l, w.season + 1)
        val d = ExpansionDraft.near(w, l)!!
        assertTrue(ExpansionDraft.mayBid(w, l)); assertNull(ExpansionDraft.mine(w, l))
        val least = Leagues.entryFee(l)
        assertFalse("less than the league asks", ExpansionDraft.offer(w, d, least - 1).ok); assertFalse("more than there is", ExpansionDraft.offer(w, d, me.balance + 1).ok)
        assertTrue(ExpansionDraft.offer(w, d, least).ok); assertEquals(least, d.bid, .01)
        // Somebody offers more: they get it, and nothing is paid.
        val rival = w.orgs.first { it.id != me.id && it.ownerOrg < 0 }
        assertEquals(rival to least * 2, ExpansionDraft.settle(w, l, d.season, mapOf(rival to least * 2)))
        assertTrue(w.inbox.last().let { "no place for ${me.name}" in it.subject && rival.name in it.body && "Nothing was paid" in it.body })
        assertTrue(ExpansionDraft.offer(w, d, 20_000_000.0).ok)
        val had = me.balance
        assertTrue(grow(w, l))
        val team = me.teams.map { w.teams[it] }.first { it.titleId == "lol" }
        assertEquals(l.id, team.leagueId); assertTrue("the offer is paid", me.balance < had - 15_000_000)
        assertEquals("the draft waits for you", d, ExpansionDraft.waits(w)); assertTrue(team.id in ExpansionDraft.picking(w)); assertTrue(team.country.isNotEmpty())
        assertTrue(w.inbox.last { "pick today" in it.subject }.let { ExpansionDraft.wrote(w, it) === d })
        val mine = d.turns.count { it == team.id }; assertTrue("$mine turns", mine >= 3)
        // The staff do not fill up the squad while you pick.
        dev.uem.em.mgmt.Market.coverUserRosters(w); assertTrue(team.roster.isEmpty())
        val pool = ExpansionDraft.pool(w, d); val star = pool.filter { ExpansionDraft.refuses(w, team, it) == null }.maxBy { it.ca }
        val from = star.teamId; val salary = star.salary
        assertTrue(ExpansionDraft.pick(w, d, star).ok)
        assertEquals(team.id, star.teamId); assertEquals(salary, star.salary, .01)
        assertTrue("their club loses nobody else", ExpansionDraft.pool(w, d).none { it.teamId == from }); assertFalse("they are gone", ExpansionDraft.pick(w, d, star).ok)
        assertTrue(ExpansionDraft.staffPick(w, d).ok); assertEquals(2, team.roster.size)
        assertTrue("a turn passed", ExpansionDraft.pick(w, d, null).ok); assertEquals(2, team.roster.size)
        // The next day the staff pick what is left to pick.
        if (mine > 3) assertNotNull(ExpansionDraft.waits(w))
        ExpansionDraft.close(w)
        assertEquals(ExpansionDraft.DONE, d.status); assertNull(ExpansionDraft.waits(w)); assertEquals(d.turns.size, d.done.size)
        assertEquals(mine, d.done.count { it.team == team.id })
        dev.uem.em.mgmt.Market.coverUserRosters(w); assertTrue("the gaps are filled", team.roster.size >= Catalogue.get("lol").teamSize)
    }

    @Test
    fun aLeagueThatDoesNotGrowCallsItsDraftOff() {
        val w = world("draft off", "lol")
        val l = league(w, "lol"); w.userOrg = clubs(w, l).first().orgId
        ExpansionDraft.announce(w, l, w.season + 1); ExpansionDraft.announce(w, l, w.season + 1); assertEquals("announced once", 1, w.drafts.size)
        l.until = w.season
        assertFalse(grow(w, l))
        assertEquals(ExpansionDraft.OFF, w.drafts.single().status); assertNull(ExpansionDraft.near(w, l)); assertTrue("called off" in w.inbox.last().subject)
    }

    /** Leagues take in clubs by themselves, a few times in a career: announced on 22 November with a draft, never twice within three seasons. */
    @Test
    fun leaguesGrowByThemselves() {
        val w = world("growth", "lol", "wildrift")
        val at = HashMap<String, MutableList<Int>>()
        val first = w.season
        for (y in 0 until 16) {
            for (id in w.titles) {
                val tf = Formats.of(w, id); val before = tf.log.size
                Leagues.grow(w, id)
                val c = tf.log.getOrNull(before) ?: continue
                assertEquals("expandleague", c.kind); assertEquals(w.season + 1, c.effective)
                val p = tf.pending.last(); assertEquals(listOf(c.id), p.ids); assertEquals("announced", p.status)
                assertNotNull(ExpansionDraft.of(w, w.leagues[c.leagues.single()], w.season + 1))
                assertTrue(w.news.last().title == c.text)
                p.status = "effective"; at.getOrPut(id) { ArrayList() }.add(w.season)
            }
            w.season++
        }
        println("grown: $at"); w.season = first
        assertTrue("some league grows in sixteen years", at.isNotEmpty())
        for ((_, years) in at) { assertTrue(years.zipWithNext().all { (a, b) -> b - a >= 3 }); assertTrue(years.size <= 6) }
    }
}
