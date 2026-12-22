package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class WindowPlanTest {
    @Test fun comparisonCannotSpendOrMovePlayers() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "planner", "P", Dates.day(2026,11,21), titles = listOf("lol"))
        val team = w.teams.first { it.active && it.lineup.firstOrNull()?.let { id -> id >= 0 } == true && Academies.of(w,it) != null }
        val role = Catalogue.get(team.titleId).lineup.first()
        val target = w.players.first { it.teamId >= 0 && role in it.roles && w.teams[it.teamId].orgId != team.orgId && !it.retired }
        w.shortlist.add(target.id)
        target.buyout = 10000000.0
        val org = w.orgs[team.orgId]
        org.balance = 1.0
        val before = listOf(w.day, team.lineup.toList(), team.roster.toList(), target.teamId, w.offers.size, w.transfers.size, org.balance)
        val plan = WindowPlan.read(w, team, 0)
        val sign = plan.options[2].first { it.player == target.id }
        assertEquals(0, sign.shortfall)
        assertEquals(target.buyout, sign.fee, 0.0)
        assertEquals(team.lineup.first(), plan.options[0].single().player)
        assertEquals(before, listOf(w.day, team.lineup.toList(), team.roster.toList(), target.teamId, w.offers.size, w.transfers.size, org.balance))
    }
}
