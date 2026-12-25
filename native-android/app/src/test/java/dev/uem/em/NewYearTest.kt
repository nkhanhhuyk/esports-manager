package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.NewYear
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The squad on 1 January (mgmt.NewYear): facts apart from guesses, and nothing of the career changes. (The turn of a real year: SeasonTurnTest.) */
class NewYearTest {
    @Test fun factsAndGuesses() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("new-year"), "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val t = Catalogue.get("lol")
        val mine = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        w.userOrg = mine.orgId; w.spectator = false; Career.setupBoard(w)
        val rival = w.teams.first { it.titleId == "lol" && it.leagueId == mine.leagueId && it.id != mine.id }
        val line = mine.lineup.map { w.players[it] }
        for (id in mine.roster) w.players[id].contractEnd = w.season + 1
        // The mid laner's contract ends, the support has signed for a rival, a rival's jungler has signed here, and the top laner is ours on loan elsewhere.
        val mid = line[2].also { it.contractEnd = w.season }
        val support = line[4].also { it.contractEnd = w.season; it.preContractTeam = rival.id }
        val comes = w.players[rival.lineup[1]].also { it.contractEnd = w.season; it.preContractTeam = mine.id; it.preContractSalary = 123_456.0 }
        val away = w.players[w.teams.first { it.titleId == "lol" && it.id != mine.id && it.id != rival.id && it.leagueId == mine.leagueId }.lineup[0]].also { it.loanFrom = mine.id; it.loanUntil = w.season; it.contractEnd = w.season + 1 }
        // (What a player wants from a club is worked out once, from the career's seed, and kept: known before the reading.)
        for (p in w.players) dev.uem.em.mgmt.Ambitions.of(w, p)
        val before = ProtoBuf.encodeToByteArray(World.serializer(), w)

        val v = NewYear.read(w, mine, NewYear.Tries())
        assertEquals(listOf(comes.id), v.facts.join); assertEquals(listOf(away.id), v.facts.back)
        assertEquals(setOf(mid.id, support.id), v.facts.out.map { it.first }.toSet()); assertEquals("only an open contract can be renewed", listOf(mid.id), v.facts.ending)
        assertEquals("joins ${rival.name}", v.facts.out.first { it.first == support.id }.second)
        assertEquals("today is today", mine.lineup.toList(), v.today.lineup)
        assertFalse(mid.id in v.then.players || support.id in v.then.players); assertTrue(comes.id in v.then.players && away.id in v.then.players)
        assertEquals(v.then.players.sumOf { id -> w.players[id].let { if (it.id == comes.id) 123_456.0 else it.salary } }, v.then.wages, 0.01)
        val cover = v.then.players.any { "mid" in w.players[it].roles }
        assertEquals("nobody in the middle: ${v.warnings}", !cover, 2 in v.then.holes)
        assertTrue("weaker without two starters", v.then.strength < v.today.strength)

        // Guesses: the mid laner renewed, a free support signed, somebody from the academy, somebody let go.
        val free = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.mainRole == "support" }.maxByOrNull { it.ca }!!
        val young = Academies.of(w, mine)?.roster?.map { w.players[it] }?.firstOrNull { it.contractEnd > w.season }
        val tries = NewYear.Tries(setOf(mid.id), setOf(free.id), setOfNotNull(young?.id), setOf(away.id))
        val x = NewYear.read(w, mine, tries)
        assertTrue(mid.id in x.then.players && free.id in x.then.players && away.id !in x.then.players); if (young != null) assertTrue(young.id in x.then.players)
        assertEquals(mid.id, x.then.lineup[2]); assertTrue(x.then.holes.isEmpty()); assertTrue(x.then.lineup.none { it < 0 })
        assertEquals("asking wages for guesses", Market.asking(w, mine, mid), NewYear.wage(w, mine, mid, tries), 0.0)
        assertTrue(tries.guess(mid.id) && tries.guess(free.id) && !tries.guess(comes.id))
        assertEquals("the facts stay the facts", v.facts.there, x.facts.there)
        assertTrue("stronger with the mid laner back", NewYear.read(w, mine, NewYear.Tries(renew = setOf(mid.id))).then.strength > v.then.strength)
        assertEquals("a renewal for somebody who has signed elsewhere is no renewal", v.then.players.toSet(), NewYear.read(w, mine, NewYear.Tries(renew = setOf(support.id))).then.players.toSet())
        assertEquals(t.teamSize, x.then.lineup.size)
        assertArrayEquals("nothing changes", before, ProtoBuf.encodeToByteArray(World.serializer(), w))
    }
}
