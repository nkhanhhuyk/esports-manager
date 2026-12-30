package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.PendingChange
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * League expansions: the new places go to clubs from below, teams revived from the history database, or existing
 * organisations' new divisions in the game. Revived and new teams start without players (never their past roster)
 * and build a full roster from the expansion draft and the market before the season; every club stays in one league.
 */
class ExpansionTest {
    @Test
    fun expansionTeamsComeFromHistoryNewDivisionsOrBelow() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "expand", "X", Dates.day(2026, 11, 21), titles = listOf("lol", "mlbb", "valorant"))
        val out = StringBuilder()
        var revived = 0; var divisions = 0; var below = 0
        var dormantSeen = 0; var orgsSeen = 0
        for (titleId in w.titles) {
            val t = Catalogue.get(titleId)
            val tf = Formats.of(w, titleId)
            for (l in Formats.tier1(w, titleId)) {
                val clubs = l.teamIds.count { w.teams[it].active && w.teams[it].parentId < 0 }
                if (clubs !in 6..11) continue
                dormantSeen += Leagues.dormant(w, l).size; orgsSeen += Leagues.newDivisionOrgs(w, l).size
                val before = l.teamIds.toSet()
                val nTeams = w.teams.size
                val wasActive = w.teams.associate { it.id to it.active }
                val p = PendingChange("expandleague", w.season + 1, w.day, "${l.short} expands", state = "l=${l.id}")
                if (!Leagues.apply(w, tf, p, w.season + 1)) { out.appendLine("${l.short}: no expansion possible"); continue }
                val joined = l.teamIds.filter { it !in before }
                assertEquals("${l.short}: two clubs join", 2, joined.size)
                for (id in joined) {
                    val team = w.teams[id]
                    val kind = when { id >= nTeams -> "new division"; wasActive[id] == false -> "revived"; else -> "from below" }
                    when (kind) { "new division" -> divisions++; "revived" -> revived++; else -> below++ }
                    out.appendLine("${t.short} ${l.short}: ${team.name} ($kind) roster ${team.roster.size}: ${team.roster.joinToString { w.players[it].handle }}")
                    assertTrue(team.active && team.leagueId == l.id)
                    if (kind != "from below") {
                        // Built from nothing: every player joined today, picked, signed or bought (no past roster carried over).
                        assertTrue("${team.name}: a full roster", team.roster.size >= t.teamSize)
                        assertTrue("${team.name}: a full lineup", team.lineup.count { it >= 0 } == t.lineup.size)
                        for (pid in team.roster) {
                            val pl = w.players[pid]
                            assertTrue("${pl.handle} joined ${team.name} now", pl.career.any { it.teamId == id && it.day == w.day && (it.type == "signed" || it.type == "transferred" || it.type == dev.uem.em.mgmt.ExpansionDraft.TAKEN) })
                            assertTrue("${pl.handle}'s move is recorded", w.transfers.any { it.playerId == pid && it.toTeam == id && it.day == w.day })
                        }
                        assertTrue("news for ${team.name}", w.news.any { id in it.teamIds })
                    }
                }
            }
        }
        // Every club in exactly one league.
        val count = HashMap<Int, Int>()
        for (l in w.leagues) for (tid in l.teamIds) count.merge(tid, 1, Int::plus)
        for ((tid, n) in count) assertEquals("${w.teams[tid].name} in $n leagues", 1, n)
        out.appendLine("revived $revived, new divisions $divisions, from below $below (candidates: $dormantSeen historical teams, $orgsSeen organisations)")
        println(out); java.io.File("build/expansion.txt").writeText(out.toString())
        assertTrue("the history database offers teams to revive", dormantSeen > 0)
        assertTrue("organisations could open a division", orgsSeen > 0)
        assertTrue("expansion places go beyond the clubs below: $out", revived + divisions > 0)
    }
}
