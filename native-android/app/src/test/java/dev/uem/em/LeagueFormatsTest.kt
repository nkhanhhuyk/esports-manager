package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Progress
import dev.uem.em.comp.Season
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Competition
import dev.uem.em.model.CompTier
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Formats that change through the rules: a gauntlet plays its ladder and ranks every team; a league's format (regular
 * season, playoff size, format, best-of) is planned as reviewed; reviews happen and are announced; the world
 * championship's places by regular-season standings; regional finals of every size, selection and format plan.
 */
class LeagueFormatsTest {
    @Test
    fun gauntletLeagueFormatsAndRegionalFinals() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "lformats", "L", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        val out = StringBuilder()
        // A six-team gauntlet: five series, the lowest seeds first; the top seed only plays the final.
        val lol = w.teams.filter { it.titleId == "lol" && it.active && it.leagueId >= 0 && it.parentId < 0 }.sortedByDescending { it.elo }.take(6)
        val g = Competition(w.comps.size, "Gauntlet test", "GT", "lol", w.season, CompTier.CUSTOM, entrants = listOf("ids:" + lol.joinToString(",") { "${it.id}" }),
            stages = mutableListOf(Stage("Gauntlet", StageType.SINGLE_ELIM, w.day + 1, 3, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1, variant = "gauntlet")), startDay = w.day + 1)
        w.comps.add(g)
        g.teamIds = lol.map { it.id }.toMutableList(); g.status = 1
        Stages.start(w, g, 0, g.teamIds)
        var guard = 0
        while (g.stages[0].status == 1 && guard++ < 50) {
            val f = g.stages[0].fixtureIds.map { w.fixtures[it] }.firstOrNull { !it.done } ?: break
            f.done = true
            val aWins = (w.teams[f.a].elo + (f.id % 7) * 15) >= w.teams[f.b].elo
            f.winner = if (aWins) f.a else f.b
            val need = f.bestOf / 2 + 1
            f.scoreA = if (aWins) need else 0; f.scoreB = if (aWins) 0 else need
            Progress.onFixtureDone(w, f)
        }
        assertEquals("gauntlet finished", 2, g.stages[0].status)
        val st = g.stages[0]
        assertEquals("five series", 5, st.fixtureIds.size)
        val top = st.teamIds[0]
        assertEquals("the top seed plays once: the final", 1, st.fixtureIds.count { w.fixtures[it].a == top || w.fixtures[it].b == top })
        assertEquals("every team placed", 6, Stages.placements(w, st).toSet().size)
        out.appendLine("gauntlet: " + st.bracket.joinToString { "${it.label} ${w.teams.getOrNull(it.teamA)?.short}-${w.teams.getOrNull(it.teamB)?.short} → ${w.teams.getOrNull(it.winner)?.short}" })

        // A league's format as reviewed: single round robin, 8-team double elimination, Bo3.
        val lck = w.leagues.first { it.short == "LCK" }
        val tf = Formats.of(w, "lol")
        tf.leagueFmt[lck.id] = "rr|double|8|3"
        // Worlds places by regular season; regional finals of every team left, as a gauntlet.
        tf.events.getOrPut("worlds") { dev.uem.em.model.EventFormat() }.qual = "season"
        tf.rfPick = "all"; tf.rfFormat = "gauntlet"
        val first = w.comps.size
        Season.plan(w, w.season + 1)
        val next = w.comps.drop(first)
        val split = next.first { it.leagueId == lck.id && it.split == 1 }
        assertEquals(StageType.RR, split.stages[0].type)
        assertEquals(8, split.stages[0].advance)
        assertEquals(StageType.DOUBLE_ELIM, split.stages[1].type)
        assertEquals(3, split.stages[1].bestOf)
        val worlds = next.first { it.defKey == "lol:worlds" }
        assertTrue("places by regular season", worlds.entrants.filter { it.startsWith("circuit:") }.all { it.split(':').getOrNull(5) == "season" || it.split(':').size == 3 })
        val rfs = next.filter { it.defKey.startsWith("lol:rf:") }
        out.appendLine("${split.name}: ${Formats.stagesText(split)} | Worlds ${worlds.entrants} | RF: " + rfs.joinToString { "${it.name} ${it.entrants} ${Formats.stagesText(it)}" })
        for (rf in rfs) { assertTrue(rf.entrants[0].endsWith(":all")); assertEquals("gauntlet", rf.stages[0].variant) }

        // Reviews over many seasons: every league's format changes now and then, each one announced.
        var changes = 0
        for (s in w.season + 2..w.season + 12) {
            val f0 = w.comps.size
            Season.plan(w, s)
            changes += tf.log.count { it.season == s && it.kind == "leaguefmt" }
            assertTrue(w.comps.drop(f0).any { it.leagueId == lck.id })
        }
        out.appendLine("league format changes over 11 seasons: $changes; e.g. " + tf.log.filter { it.kind == "leaguefmt" }.take(4).joinToString(" | ") { it.text })
        assertTrue("league formats change through the rules", changes > 0)
        println(out)
    }
}
