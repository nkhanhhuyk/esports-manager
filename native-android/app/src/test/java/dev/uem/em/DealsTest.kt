package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Economy
import org.junit.Assert.assertTrue
import org.junit.Test

class DealsTest {
    @Test fun frozenLoansAndStalePreContracts() {
        val w = dev.uem.em.model.World("seed", "Club", Dates.day(2028, 9, 10), 2028, listOf("lol", "cs2"))
        val a = dev.uem.em.model.Team(0, 0, "lol", "A", "A", "KR")
        val b = dev.uem.em.model.Team(1, 1, "lol", "B", "B", "KR")
        val c = dev.uem.em.model.Team(2, 2, "cs2", "C", "C", "KR")
        w.teams.addAll(listOf(a, b, c))
        val p = dev.uem.em.model.Player(0, "A", "B", "13", Dates.day(2008, 1, 1), "KR", "lol",
            listOf("mid"), dev.uem.em.model.Skills(86), DoubleArray(3))
        w.players.add(p)
        p.teamId = a.id
        p.contractEnd = w.season
        a.roster.add(p.id)
        w.firstSeason = w.season
        assertTrue(Deals.loanOut(w, p.id).text == dev.uem.em.mgmt.Market.FROZEN_TEXT)
        assertTrue(!Deals.preContract(w, p.id, c.id, 100000.0).ok)
        assertTrue(!dev.uem.em.mgmt.Market.bid(w, p.id, c.id, 100000.0).ok)
        p.preContractTeam = b.id
        p.preContractSalary = 150000.0
        p.contractEnd = w.season + 2
        w.season++
        Deals.executePreContracts(w)
        assertTrue(p.teamId == a.id && p.id in a.roster && b.roster.isEmpty())
        assertTrue(p.preContractTeam == -1 && p.preContractSalary == 0.0)
        assertTrue(w.transfers.isEmpty())
    }

    @Test
    fun loansTradesPreContractsRivalries() {
        TestData.init()
        BoxStore.clear()
        val w = WorldGen.create(TestData.source, "deals", "Deals", Dates.day(2026, 11, 21))
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        w.userOrg = t1.orgId
        Career.setupBoard(w)
        Advance.run(w, Dates.day(2027, 1, 2) - w.day) // into the winter window
        // First season: rosters stay as they started.
        val fa0 = w.players.filter { it.teamId < 0 && it.titleId == "lol" && !it.retired }.maxBy { it.ca }
        assertTrue(!dev.uem.em.mgmt.Market.offerContract(w, fa0.id, t1.id, dev.uem.em.mgmt.Market.asking(w, t1, fa0) * 1.5, 2).ok)
        w.firstSeason = 0 // exercise the market mechanics as in a later season
        // Loan: give T1 a young bench player first.
        // Players now check their playing time: only a free agent content to be T1's substitute signs.
        fun content(p: dev.uem.em.model.Player) = dev.uem.em.mgmt.Ambitions.benchRefusal(w, p, t1) == null
        val young = w.players.filter { it.teamId < 0 && it.titleId == "lol" && Dates.ageAt(it.birth, w.day) <= 20 && content(it) }.maxBy { it.ca }
        dev.uem.em.mgmt.Market.offerContract(w, young.id, t1.id, dev.uem.em.mgmt.Market.asking(w, t1, young) * 1.1, 2)
        val loan = Deals.loanOut(w, young.id)
        println("loan: ${loan.text}")
        // Trade: a bench player plus cash for a similar player at a weaker club (T1 starts with its real
        // five, so sign a substitute first).
        val sub = w.players.filter { it.teamId < 0 && it.titleId == "lol" && !it.retired && content(it) }.maxBy { it.ca }
        dev.uem.em.mgmt.Market.offerContract(w, sub.id, t1.id, dev.uem.em.mgmt.Market.asking(w, t1, sub) * 1.2, 2)
        val mine = t1.roster.map { w.players[it] }.filter { it.id !in t1.lineup && it.loanFrom < 0 }.maxBy { it.ca }
        val theirs = w.players.filter { it.titleId == "lol" && it.teamId >= 0 && it.teamId != t1.id && it.mainRole == mine.mainRole && it.loanFrom < 0 }.minBy { kotlin.math.abs(Economy.marketValue(w, it) - Economy.marketValue(w, mine)) }
        val tr = Deals.trade(w, mine.id, theirs.id, Economy.marketValue(w, theirs) * 0.3)
        println("trade: ${tr.text}")
        Advance.run(w, 260) // to September
        val expiring = w.players.firstOrNull { it.titleId == "lol" && it.teamId >= 0 && !w.isUserTeam(it.teamId) && it.contractEnd == w.season && it.loanFrom < 0 }
        val pre = expiring?.let { Deals.preContract(w, it.id, t1.id, dev.uem.em.mgmt.Market.asking(w, t1, it) * 1.2) }
        println("pre-contract (${Dates.format(w.day)}): ${pre?.text}")
        Advance.run(w, dev.uem.em.comp.Season.newYear(w.season) - w.day + 1)
        println("after rollover: loaned player team ${w.teams[w.players[young.id].teamId].name} loanFrom ${w.players[young.id].loanFrom}; pre-contract player team ${expiring?.let { w.teams.getOrNull(w.players[it.id].teamId)?.name }}")
        println("T1 rivals: ${Deals.rivalsOf(w, t1.id).map { w.teams[it.first].name + " " + it.second.toInt() }}")
        assertTrue(loan.ok)
        assertTrue(w.players[young.id].loanFrom < 0 && w.players[young.id].teamId == t1.id)
        if (pre?.ok == true) assertTrue(w.players[expiring.id].teamId == t1.id)
        assertTrue(Deals.rivalsOf(w, t1.id).isNotEmpty())
    }
}
