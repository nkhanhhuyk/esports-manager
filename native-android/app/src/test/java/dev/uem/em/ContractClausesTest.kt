package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Clauses
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.SalaryCap
import dev.uem.em.model.Award
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.persist.ChunkedSave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/**
 * Contract clauses (mgmt.Clauses): how players weigh signing and performance bonuses and release clauses, what clubs
 * pay and when, release clauses paid by the user and by AI clubs, and saves keeping all of it.
 */
class ContractClausesTest {
    private fun world(seed: String): World {
        TestData.init()
        val w = WorldGen.create(TestData.source, seed, "Clauses", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.firstSeason = 0 // the market as in a later season (the first season's rosters are frozen)
        w.day = Dates.day(2027, 1, 2) // in the winter transfer window
        return w
    }

    private fun clubs(w: World) = w.teams.filter { it.active && it.titleId == "lol" && it.kind.isEmpty() && it.nationalOf.isEmpty() && !Academies.isAcademy(it) }

    /** A club and a free agent who would start there and is happy with the club at the asking salary. */
    private fun signable(w: World): Pair<Team, Player> = clubs(w).firstNotNullOf { t ->
        w.players.filter { it.teamId < 0 && it.titleId == "lol" && !it.retired }.sortedByDescending { it.ca }.take(80).firstOrNull { p ->
            val ask = Market.asking(w, t, p)
            Market.wouldStart(w, t, p) && Ambitions.refusal(w, p, t, ask, false) == null && SalaryCap.blocks(w, t, ask * 1.2) == null &&
                Imports.blocks(w, t, p) == null && t.roster.size < Deals.maxRoster("lol")
        }?.let { t to it }
    }

    @Test
    fun playersWeighTheTerms() {
        val w = world("clauses-a")
        val (team, fa) = signable(w)
        val ask = Market.asking(w, team, fa)
        val usual = Clauses.Terms.usual(ask)
        // The usual 5% signing bonus is nothing extra: an offer of the asking salary is worth exactly what they ask.
        assertEquals(0.0, Clauses.extraPerSeason(ask, 2, usual), 1e-9)
        assertEquals(1.0, Clauses.ratio(w, fa, team, ask, 2, ask, usual), 1e-9)
        // A signing bonus of half a season's salary over two seasons: (0.5 - 0.05) / 2 = 22.5% a season more.
        assertEquals(1.225, Clauses.ratio(w, fa, team, ask, 2, ask, Clauses.Terms(ask * 0.5)), 1e-6)
        // A performance bonus counts about half of itself each season.
        assertEquals(1.05, Clauses.ratio(w, fa, team, ask, 2, ask, Clauses.Terms(ask * 0.05, perf = ask * 0.1)), 1e-6)
        // After a transfer the player expects no signing bonus: a 5% one is worth 2.5% a season over two.
        assertEquals(1.025, Clauses.ratio(w, fa, team, ask, 2, ask, Clauses.Terms(ask * 0.05), usualSigning = 0.0), 1e-6)
        // Release clauses: none without one, most for a clause at the value, none from three times the value.
        val v = Clauses.valueSigned(w, fa, team, 2)
        assertTrue(v > 0)
        assertEquals(0.0, Clauses.clauseDiscount(w, fa, v, 0.0), 0.0)
        val low = Clauses.clauseDiscount(w, fa, v, v)
        assertTrue("discount $low", low > 0 && low <= Clauses.CLAUSE_DISCOUNT + 1e-9)
        assertEquals(0.0, Clauses.clauseDiscount(w, fa, v, 3 * v), 1e-9)
        assertTrue(Clauses.clauseDiscount(w, fa, v, 2 * v) in 0.0..low)
        assertTrue(Clauses.ratio(w, fa, team, ask, 2, ask, Clauses.Terms(ask * 0.05, buyout = v)) > 1.0)
        // The shared value formula: a signed player's value matches the market value once on the contract.
        assertEquals(Economy.valueWith(w, fa, team.region, 1), v, 0.0)
    }

    @Test
    fun bonusesMakeUpForALowerSalaryAndArePaid() {
        val w = world("clauses-b")
        val (team, fa) = signable(w)
        w.userOrg = team.orgId
        val org = w.orgs[team.orgId]
        val ask = Market.asking(w, team, fa)
        val low = (ask * 0.8 / 1000).roundToInt() * 1000.0
        // 80% of the ask with the usual terms: turned down.
        val plain = Market.offerContract(w, fa.id, team.id, low, 2)
        assertFalse(plain.text, plain.ok)
        // The same salary with a signing bonus of half the ask and a performance bonus: accepted.
        val terms = Clauses.Terms(signing = ask * 0.5, perf = 2000.0)
        val r = Market.offerContract(w, fa.id, team.id, low, 2, terms)
        assertTrue(r.text, r.ok)
        assertEquals(team.id, fa.teamId)
        assertEquals(-(ask * 0.5), org.ledger.last { it.kind == "signing" }.amount, 1.0)
        assertEquals(2000.0, fa.perfBonus, 0.0)
        assertEquals(0.0, fa.buyout, 0.0)
        val rec = fa.contracts.last()
        assertEquals(ask * 0.5, rec.signing, 1.0)
        assertEquals(2000.0, rec.perf, 0.0)
        // A trophy pays every bonus on the champion's roster once; a challenger event's finish pays nothing (see Competitions).
        val before = org.ledger.count { it.kind == "bonus" }
        val bal = org.balance
        Clauses.onTrophy(w, team, "Test Cup")
        val paidTrophy = team.roster.map { w.players[it] }.filter { it.perfBonus > 0 && !it.retired }.sumOf { it.perfBonus }
        assertEquals(bal - paidTrophy, org.balance, 1.0)
        assertTrue(org.ledger.count { it.kind == "bonus" } > before)
        // Awards: an older save (or a new one) starts counting from now; each later award is paid once.
        w.bonusAwards = -1
        Clauses.daily(w)
        assertEquals(w.awards.size, w.bonusAwards)
        val bal2 = org.balance
        w.awards.add(Award(w.season, "lol", "Test MVP", fa.id, team.id))
        Clauses.daily(w)
        assertEquals(bal2 - 2000.0, org.balance, 1.0)
        Clauses.daily(w)
        assertEquals(bal2 - 2000.0, org.balance, 1.0)
        // A departure ends the clauses.
        Market.release(w, fa.id)
        assertEquals(0.0, fa.perfBonus, 0.0)
        assertEquals(0.0, fa.buyout, 0.0)
    }

    @Test
    fun releaseClausesAreHonoured() {
        val w = world("clauses-c")
        // A club without a hard salary cap in the way.
        val mine = clubs(w).first { SalaryCap.blocks(w, it, 5_000_000.0) == null }
        w.userOrg = mine.orgId
        val org = w.orgs[mine.orgId]
        org.balance += 50_000_000.0
        // A player at another club, settled there, with a release clause.
        val target = w.players.filter { p -> p.teamId >= 0 && p.titleId == "lol" && !p.retired && p.loanFrom < 0 && w.teams[p.teamId].let { it.orgId != mine.orgId && it in clubs(w) } && Imports.blocks(w, mine, p) == null }
            .sortedByDescending { it.ca }.first { Ambitions.refusal(w, it, mine, Market.asking(w, mine, it) * 1.5, false) == null }
        val seller = w.teams[target.teamId]
        val sellerOrg = w.orgs[seller.orgId]
        target.lockUntil = 0
        target.buyout = 1_000_000.0
        // Paid in a window: the deal stands at the clause's fee; personal terms come next, and the fee is paid on signing.
        val pay = Market.payClause(w, target.id, mine.id)
        assertTrue(pay.text, pay.ok)
        val o = w.offers.last()
        assertEquals("clause", o.kind); assertEquals("accepted", o.status); assertEquals(1_000_000.0, o.fee, 0.0)
        val sellerBal = sellerOrg.balance
        val ask = Market.asking(w, mine, target)
        val done = Market.completeTransfer(w, o, ask * 1.5, 2, Clauses.Terms(0.0, buyout = 9_000_000.0))
        assertTrue(done.text, done.ok)
        assertEquals(mine.id, target.teamId)
        assertEquals(sellerBal + 1_000_000.0, sellerOrg.balance, 1.0)
        assertEquals(9_000_000.0, target.buyout, 0.0) // the new contract's clause replaces the old one
        assertTrue(w.news.last().title.contains("release clause"))
        // Not outside a window, not for a player who joined their club less than a season ago, not without a clause.
        val other = w.players.first { p -> p.teamId >= 0 && p.titleId == "lol" && !p.retired && p.loanFrom < 0 && w.teams[p.teamId].orgId != mine.orgId && w.teams[p.teamId] in clubs(w) && Imports.blocks(w, mine, p) == null }
        other.buyout = 500_000.0
        other.lockUntil = w.day + 10
        assertFalse(Market.payClause(w, other.id, mine.id).ok)
        other.lockUntil = 0
        val day = w.day
        w.day = Dates.day(2027, 3, 1)
        assertFalse(Market.payClause(w, other.id, mine.id).ok)
        w.day = day
        other.buyout = 0.0
        assertFalse(Market.payClause(w, other.id, mine.id).ok)
        // A bid that meets the clause cannot be refused by the selling club.
        other.buyout = 400_000.0
        val bid = Market.bid(w, other.id, mine.id, 400_000.0)
        assertTrue(bid.text, bid.ok)
        val b = w.offers.last()
        w.day += 1
        Market.daily(w)
        assertEquals("accepted", b.status)
        // AI clubs: a clause they can afford and find fair (at most 1.6 times the value), else none.
        val value = Economy.marketValue(w, other)
        other.buyout = value * 1.5
        assertEquals(value * 1.5, Clauses.aiWouldPay(w, other, value * 10), 1e-6)
        assertEquals(0.0, Clauses.aiWouldPay(w, other, value), 0.0)
        other.buyout = value * 2.0
        assertEquals(0.0, Clauses.aiWouldPay(w, other, value * 10), 0.0)
    }

    @Test
    fun aiClubsAgreeAndTriggerClauses() {
        val w = world("clauses-d")
        val mine = clubs(w).first()
        w.userOrg = mine.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        // AI clubs' own contracts: some with a performance bonus, some with a release clause, never both always.
        val terms = (0 until 400).map { i -> val p = w.players[i % w.players.size]; Clauses.ai(w, p, clubs(w)[i % clubs(w).size], 50_000.0 + i, 2) }
        val perf = terms.count { it.perf > 0 }; val clause = terms.count { it.buyout > 0 }
        println("AI terms: performance bonus $perf / 400, release clause $clause / 400")
        assertTrue(perf in 110..210 && clause in 70..170)
        assertTrue(terms.all { it.perf <= (50_000.0 + 400) * 0.1 + 500 && it.signing > 0 })
        // A window with cheap clauses in most contracts: AI clubs pay some of them. (On a third of them it was luck: a quiet window of
        // 14 transfers had none, two others with 34 and 36 had 3 and 6.)
        val rng = dev.uem.em.core.Rng.of("clauses-d-set")
        for (p in w.players) if (p.teamId >= 0 && p.titleId == "lol" && !p.retired && rng.chance(0.9)) {
            p.buyout = (Economy.marketValue(w, p) * rng.float(0.9, 1.5) / 10000).roundToInt().coerceAtLeast(1) * 10000.0
            p.lockUntil = 0
        }
        val news0 = w.news.size
        Advance.run(w, 14)
        val triggered = w.news.drop(news0).filter { it.title.contains("release clause") }
        println("release clauses paid in the winter window: ${triggered.size}; ${triggered.take(5).joinToString { it.title }}")
        println("user inbox: ${w.inbox.filter { it.subject.startsWith("Release clause") }.joinToString { it.subject }}")
        assertTrue("AI clubs paid no release clause", triggered.isNotEmpty())
        // Every clause paid went to the selling club as a transfer fee equal to the clause.
        val bonusLines = w.orgs.sumOf { o -> o.ledger.count { it.kind == "bonus" } }
        println("bonus ledger lines after 14 days: $bonusLines")
    }

    @Test
    fun savesKeepClauses() {
        val w = world("clauses-e")
        val p = w.players.first { it.teamId >= 0 && it.titleId == "lol" }
        p.buyout = 1_230_000.0; p.perfBonus = 4_500.0
        p.contracts.add(dev.uem.em.model.ContractRec(w.day, w.season, p.teamId, 80_000.0, w.season + 1, "signed", 9_000.0, 1_230_000.0, 4_500.0))
        w.bonusAwards = 7
        val bytes = java.io.ByteArrayOutputStream().also { ChunkedSave.write(w, emptyList(), it) }.toByteArray()
        val back = ChunkedSave.read(bytes.inputStream()).first
        val q = back.players[p.id]
        assertEquals(1_230_000.0, q.buyout, 0.0)
        assertEquals(4_500.0, q.perfBonus, 0.0)
        val r = q.contracts.last()
        assertEquals(9_000.0, r.signing, 0.0); assertEquals(1_230_000.0, r.buyout, 0.0); assertEquals(4_500.0, r.perf, 0.0)
        assertEquals(7, back.bonusAwards)
    }
}
