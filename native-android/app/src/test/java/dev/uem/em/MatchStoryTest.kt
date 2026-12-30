package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MatchStory
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/** The written commentary of a game without a recording is told from its box score and always adds up to it (sim/MatchStory.kt, 30 Dec 2026). */
class MatchStoryTest {
    private fun world(): World { TestData.init(); return WorldGen.create(TestData.source, "story", "Story", Dates.day(2026, 11, 21)) }

    /** Played series between clubs of the first leagues: [quick] ones of the background model, the others on the full engine. */
    private fun series(w: World, t: TitleDef, n: Int, quick: Boolean): List<Pair<Fixture, List<GameRecord>>> {
        val teams = w.teams.filter { it.titleId == t.id && it.active && it.leagueId >= 0 && it.parentId < 0 && w.leagues[it.leagueId].tier == 1 && Lineups.auto(w, it).let { l -> l.size == t.teamSize && l.all { p -> p >= 0 } } }.take(12)
        val comp = w.comps.first { it.titleId == t.id && it.leagueId >= 0 }.id
        return (0 until n).map { k ->
            val a = teams[k % teams.size]; val b = teams[(k * 5 + 1) % teams.size].takeIf { it.id != a.id } ?: teams[(k + 2) % teams.size]
            val f = Fixture((if (quick) 700_000 else 750_000) + k, comp, 0, t.id, w.day + 40, a.id, b.id, 3)
            f to SeriesSim.run(w, f, arrayOf(Lineups.auto(w, a), Lineups.auto(w, b)), quick = quick).record.games
        }
    }

    private fun stat(t: TitleDef, l: Line, key: String) = l.s[t.statIndex.getValue(key)].roundToInt()

    /** What holds for every told game: in order, within the game, whole sentences, the same at every reading. */
    private fun read(w: World, t: TitleDef, f: Fixture, gi: Int, games: List<GameRecord>): List<MatchStory.Told> {
        val at = "${t.id} ${f.id}/$gi"
        val story = MatchStory.tell(w, t, f, gi, games)
        assertTrue("$at: before, the game and after", story.size >= 3 && story.all { it.title.isNotBlank() && it.lines.isNotEmpty() })
        val lines = story.flatMap { it.lines }
        assertTrue("$at: ${lines.size} lines", lines.size in 8..160)
        for ((x, y) in lines.zipWithNext()) assertTrue("$at: \"${y.text}\" at ${y.at} after ${x.at}", y.at >= x.at)
        val g = games[gi]
        val end = if (t.isMoba) g.duration else g.score.sum()
        for (l in lines) {
            assertTrue("$at: ${l.at} of $end", l.at == -1 || l.at == Int.MAX_VALUE || l.at in 0..end)
            assertTrue("$at: \"${l.text}\"", l.text.isNotBlank() && l.text.trim() == l.text && listOf("  ", "null", "?", " .", " ,", "..", "NaN", "a player").none { it in l.text })
            assertTrue("$at: \"${l.text}\" ends", l.text.last() in ".!:" || l.text.last() == ')')
        }
        assertEquals("$at: reads the same every time", lines.map { it.mark + it.text }, MatchStory.tell(w, t, f, gi, games).flatMap { it.lines }.map { it.mark + it.text })
        val won = w.teams[if (g.winner == 0) f.a else f.b]
        assertTrue("$at: says who won", story.takeLast(2).flatMap { it.lines }.any { won.short in it.text || won.name in it.text })
        return lines
    }

    @Test
    fun aMobaGameAddsUpToItsBoxScore() {
        val w = world()
        for (t in Catalogue.ALL.filter { it.isMoba }) for (quick in listOf(true, false)) for ((f, games) in series(w, t, if (quick) 10 else 2, quick)) for ((gi, g) in games.withIndex()) {
            read(w, t, f, gi, games)
            val kills = MatchStory.kills(w, t, f, gi, games)
            for ((i, l) in g.lines.withIndex()) {
                val who = "${t.id} ${f.id}/$gi ${w.players[l.playerId].handle}"
                assertEquals("$who kills", stat(t, l, "k"), kills.count { it.k == i })
                assertEquals("$who deaths", stat(t, l, "d"), kills.count { it.v == i })
            }
            assertTrue("${t.id}: a kill is of the other side", kills.all { it.k < 0 || it.v < 0 || g.lines[it.k].team != g.lines[it.v].team })
            assertTrue("${t.id}: kills within the game", kills.all { it.t in 0..g.duration })
        }
    }

    @Test
    fun aShootersMapAddsUpToItsBoxScore() {
        val w = world()
        for (t in Catalogue.ALL.filter { !it.isMoba }) for (quick in listOf(true, false)) for ((f, games) in series(w, t, if (quick) 14 else 3, quick)) for ((gi, g) in games.withIndex()) {
            val lines = read(w, t, f, gi, games)
            val rounds = MatchStory.rounds(w, t, f, gi, games)
            val at = "${t.id} ${f.id}/$gi"
            assertEquals("$at: every round", g.score.sum(), rounds.size)
            assertEquals("$at: a line for every round", g.score.sum(), lines.count { it.at in 1..rounds.size && it.mark.isNotEmpty() })
            assertEquals("$at: the score at the end", "${g.score[0]}–${g.score[1]}", lines.last { it.at in 1..rounds.size && it.mark.isNotEmpty() }.mark)
            for ((i, l) in g.lines.withIndex()) {
                val who = "$at ${w.players[l.playerId].handle}"
                assertEquals("$who opening kills", stat(t, l, "fk"), rounds.count { it[0] == i })
                // (Whoever has more of something than there are rounds for it is told as often as there are: never more than in the box score.)
                for ((k, key) in listOf(2 to "clutch", 3 to "mk", 4 to "plant", 5 to "defuse")) assertTrue("$who $key", rounds.count { it[k] == i } <= stat(t, l, key))
            }
            for (r in rounds) if (r[0] >= 0 && r[1] >= 0) assertTrue("$at: opened on the other side", g.lines[r[0]].team != g.lines[r[1]].team)
        }
    }

    /** The clock of a line, as the page shows it. */
    @Test
    fun theClock() { assertEquals(listOf("0:00", "0:07", "12:41", "61:05", "0:00"), listOf(0, 7, 761, 3665, -3).map { MatchStory.clock(it) }) }
}
