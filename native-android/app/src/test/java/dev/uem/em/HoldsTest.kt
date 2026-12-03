package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Holds
import dev.uem.em.mgmt.Market
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Offer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One season with a new club before another move: a player who joins from outside is held for a season (not
 * sold, not traded, not bid for successfully); academy prospects are not held; old saves get the hold their
 * recent signings would have had.
 */
class HoldsTest {
    @Test
    fun oneSeasonBeforeAnotherMove() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "holds", "H", Dates.day(2026, 11, 21))
        fun senior(t: dev.uem.em.model.Team) = t.active && t.kind.isEmpty() && t.nationalOf.isEmpty() && !Academies.isAcademy(t) && t.leagueId >= 0
        val team = w.teams.first { it.titleId == "lol" && senior(it) }
        val p = w.players[team.roster.first()]
        assertFalse("a starting roster is free to move", Holds.held(w, p))
        Holds.onJoin(w, p, team)
        assertTrue(Holds.held(w, p))
        assertFalse("not a transfer target while held", Market.settled(w, p))
        val d0 = w.day
        w.day = d0 + Holds.HOLD_DAYS - 1
        assertTrue("still held a day before the season is up", Holds.held(w, p))
        w.day = d0 + Holds.HOLD_DAYS
        assertFalse("free after a season", Holds.held(w, p))
        w.day = d0

        // Academy prospects are not held; a senior player parked in an academy is.
        val academy = w.teams.first { Academies.isAcademy(it) && it.active && it.titleId == "lol" }
        val young = w.players.first { it.titleId == "lol" && it.teamId < 0 && !it.retired && Dates.ageAt(it.birth, w.day) <= 21 && it.career.none { e -> w.teams.getOrNull(e.teamId)?.let(::senior) == true } }
        Holds.onJoin(w, young, academy)
        assertFalse("an academy prospect can be sold straight from the academy", Holds.held(w, young))
        val vet = w.players.first { it.titleId == "lol" && it.teamId < 0 && !it.retired && Dates.ageAt(it.birth, w.day) >= 24 }
        vet.career.add(CareerEntry(w.season, w.day - 5, team.id, "contract ended"))
        Holds.onJoin(w, vet, academy)
        assertTrue("a senior player signed by an academy is held", Holds.held(w, vet))

        // The user's bid for a held player is turned down the next day (no explanation of the rule).
        val other = w.teams.first { it.titleId == "lol" && senior(it) && it.orgId != team.orgId }
        w.userOrg = other.orgId
        p.lockUntil = w.day + 100
        w.offers.add(Offer(w.offers.size, w.day, p.id, other.id, team.id, "bid", 1e9, 0.0, 0, expiresDay = w.day))
        Market.daily(w)
        assertEquals("rejected", w.offers.last().status)
        assertTrue(w.inbox.any { it.day == w.day && it.body.contains("not looking to sell") })

        // Old saves: a signing a month ago gets the rest of its season's hold; an older one is free.
        val q = w.players[w.teams.first { it.titleId == "mlbb" && senior(it) }.roster.first()]
        val r = w.players[w.teams.last { it.titleId == "mlbb" && senior(it) }.roster.first()]
        q.lockUntil = 0; r.lockUntil = 0
        q.career.add(CareerEntry(w.season, w.day - 30, q.teamId, "signed"))
        r.career.add(CareerEntry(w.season - 1, w.day - 400, r.teamId, "signed"))
        Holds.migrate(w)
        assertEquals(w.day - 30 + Holds.HOLD_DAYS, q.lockUntil)
        assertEquals(0, r.lockUntil)
    }
}
