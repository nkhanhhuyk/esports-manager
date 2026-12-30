package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.SoloMatches
import dev.uem.em.mgmt.SoloQueue
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The single ranked games behind the ladder (the owner, 30 Dec 2026): real matches of ten, the same from everybody's side, adding up to the ladder's numbers. */
class SoloMatchesTest {
    @get:Rule val folder = TemporaryFolder()

    private fun world(vararg titles: String): World {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        return WorldGen.create(TestData.source, TestData.seed("solo-matches"), "S", Dates.day(2027, 1, 4), titles = titles.toList()).also { it.simDetail = "fast" }
    }
    /** Ladder weeks, one after another. */
    private fun weeks(w: World, n: Int) = repeat(n) { w.day += 7; SoloQueue.weekly(w) }
    private fun shape(m: SoloMatches.Match) = m.key + m.day + "/" + m.minute + m.seats.joinToString { s -> s?.let { "${it.pid}:${it.role}:${it.hero}:${it.why}:${it.won}" } ?: "-" }

    @Test fun aMatchIsTheSameFromEverySide() {
        val w = world("lol", "cs2"); weeks(w, 4)
        for (id in w.titles) {
            val t = Catalogue.get(id); val top = SoloQueue.ladder(w, id, null).filter { it.soloGames > 0 }
            var met = 0
            for (p in top.take(12)) {
                val games = SoloMatches.recent(w, p)
                assertEquals("$id ${p.handle}: ten games", minOf(10, p.soloGames), games.size)
                assertEquals("newest first", games.map { it.day * 10_000 + it.minute }.sortedDescending(), games.map { it.day * 10_000 + it.minute })
                for (m in games) {
                    val here = m.seats.filterNotNull()
                    assertEquals("nobody twice", here.size, here.map { it.pid }.distinct().size)
                    if (t.isMoba) { assertEquals("no hero twice", here.size, here.map { it.hero }.distinct().size); for ((k, s) in m.seats.withIndex()) if (s != null) assertEquals("everybody on their own position", k % 5, s.role) }
                    else assertTrue("one map", here.all { it.hero == m.map })
                    for ((k, s) in m.seats.withIndex()) if (s != null) assertEquals("the winners' side is the first", k < 5, s.won)
                    met += here.size - 1
                    // The same game in the list of somebody else who was in it (their last ten may lie later).
                    here.firstOrNull { it.pid != p.id }?.let { o ->
                        val theirs = SoloMatches.recent(w, w.players[o.pid], 60).firstOrNull { it.key == m.key }
                        assertNotNull("${w.players[o.pid].handle} has it too", theirs); assertEquals(shape(m), shape(theirs!!))
                    }
                }
            }
            assertTrue("$id: the best meet each other ($met)", met > 60)
        }
    }

    @Test fun theBoxScoreFitsTheMatch() {
        for (id in listOf("lol", "dota2", "valorant", "cs2", "mlbb", "hok", "wildrift")) {
            val w = world(id); weeks(w, 1); val t = Catalogue.get(id)
            val people = w.players.size
            var n = 0; var k = 0.0; var d = 0.0
            for (p in SoloQueue.ladder(w, id, null).filter { it.soloGames > 0 }.take(4)) for (m in SoloMatches.recent(w, p, 5)) {
                val x = SoloMatches.play(w, m); n++
                assertEquals(10, x.lines.size); assertEquals("five a side", 5, x.lines.count { it.team == 0 })
                assertEquals("each position once a side", if (t.isMoba) 5 else x.lines.filter { it.team == 0 }.map { it.roleId }.distinct().size, x.lines.filter { it.team == 0 }.map { it.roleId }.distinct().size)
                for ((i, s) in m.seats.withIndex()) if (s != null) { val l = x.line(s.pid)!!; assertEquals("on their side", i / 5, l.team); if (t.characters.isNotEmpty()) assertEquals("with the hero they picked", s.hero, l.charId) }
                if (t.characters.isNotEmpty() && t.isMoba) assertEquals("ten different heroes", 10, x.lines.map { it.charId }.distinct().size)
                val kills = IntArray(2) { s -> x.lines.filter { it.team == s }.sumOf { it.s[t.statIndex.getValue("k")] }.toInt() }
                if (t.isMoba) { assertEquals("the kill score is what the players have", x.score.toList(), kills.toList()); assertEquals("ten bans", 10, x.bans.size); assertTrue(x.bans.none { b -> x.lines.any { it.charId == b } }) }
                else assertTrue("the winners have more rounds: ${x.score.toList()}", x.score[0] > x.score[1])
                k += kills.sum(); d += x.lines.sumOf { it.s[t.statIndex.getValue("d")] }
                val again = SoloMatches.play(w, m)
                assertEquals("the same every time", x.lines.map { it.charId to it.s.toList() }, again.lines.map { it.charId to it.s.toList() })
                assertTrue(x.unknown.keys.all { it >= SoloMatches.UNKNOWN }); assertEquals(10 - m.seats.count { it != null }, x.unknown.size)
            }
            assertTrue("$id played", n >= 10); println("SOLO $id: $n games, kills ${"%.1f".format(k / n)} deaths ${"%.1f".format(d / n)} a game")
            assertEquals("nobody joins the career", people, w.players.size)
        }
    }

    @Test fun theSheetAddsUp() {
        val w = world("mlbb", "valorant"); weeks(w, 9)
        for (id in w.titles) {
            val t = Catalogue.get(id); var away = 0; var games = 0; val whys = HashSet<SoloMatches.Why>()
            for (p in SoloQueue.ladder(w, id, null).filter { it.soloGames > 0 }.let { l -> l.take(20) + l.filterIndexed { i, _ -> i % (l.size / 40 + 1) == 0 } }) {
                val s = SoloMatches.sheet(w, p)
                assertEquals("${p.handle}: every game", p.soloGames, s.games); assertEquals("every win", p.soloWins, s.wins)
                assertEquals(p.soloGames, s.heroes.sumOf { it.games }); assertEquals(p.soloWins, s.heroes.sumOf { it.wins })
                assertEquals("all five positions, the most played first", t.lineup.toSet(), s.roles.map { it.id }.toSet()); assertEquals(5, s.roles.size)
                assertEquals(p.soloGames, s.roles.sumOf { it.games }); assertEquals(s.roles.map { it.games }.sortedDescending(), s.roles.map { it.games })
                assertEquals(s.heroes.map { it.games }.sortedDescending(), s.heroes.map { it.games })
                away += s.roles.filter { it.id != p.mainRole }.sumOf { it.games }; games += s.games; s.heroes.mapNotNullTo(whys) { it.why }
                // The last games are part of it.
                val last = SoloMatches.recent(w, p).mapNotNull { m -> m.seats.firstOrNull { it?.pid == p.id }?.hero }.groupingBy { it }.eachCount()
                for ((hero, n) in last) assertTrue("$hero of the last games is counted", (s.heroes.firstOrNull { it.id == hero }?.games ?: 0) >= n)
            }
            println("SOLO $id: ${away * 100 / games}% of the games in another position, reasons $whys")
            assertTrue("other positions are played too, not mostly", away * 100 / games in 4..30); assertTrue(whys.size >= 5)
        }
    }

    @Test fun threeWeeksAreKeptAndSaved() {
        val w = world("lol"); weeks(w, 5)
        assertEquals("three weeks", 3, w.soloLogs.map { it.day }.distinct().size)
        val now = w.soloLogs.last { it.titleId == "lol" }
        for (i in 0 until now.size step 97) { val p = w.players[now.id(i)]; assertEquals(p.soloGames, now.total(i)); assertTrue(now.wins(i) <= now.games(i)) }
        val p = SoloQueue.ladder(w, "lol", null).first { it.soloGames > 0 }
        val before = SoloMatches.recent(w, p).map(::shape); val sheet = SoloMatches.sheet(w, p)
        val store = SaveStore(folder.newFolder()); store.save("slot1", w)
        val r = store.load("slot1")
        assertEquals("the same after opening the save", before, SoloMatches.recent(r, r.players[p.id]).map(::shape))
        assertEquals(sheet.heroes.map { it.id to it.games }, SoloMatches.sheet(r, r.players[p.id]).heroes.map { it.id to it.games })
        // The next season starts from nothing; last season's heroes can still be read.
        w.season++; w.day = dev.uem.em.comp.Season.turn(w, w.season); SoloQueue.rollover(w)
        assertEquals(listOf(w.season - 1), SoloMatches.seasons(w, p))
        assertEquals("last season's games", sheet.games, SoloMatches.sheet(w, p, w.season - 1).games)
    }

    /** A career from before the records: the weeks are told from the season's totals, and stay as they were shown when the next week is played. */
    @Test fun anOlderCareerHasThemToo() {
        val w = world("hok", "wildrift"); weeks(w, 6); w.soloLogs.clear()
        val p = SoloQueue.ladder(w, "hok", null).first { it.soloGames > 20 }
        val shown = SoloMatches.recent(w, p)
        assertEquals(10, shown.size); assertTrue("nothing is written by looking", w.soloLogs.isEmpty())
        assertEquals(p.soloGames, SoloMatches.sheet(w, p).games); assertEquals(p.soloWins, SoloMatches.sheet(w, p).wins)
        weeks(w, 1)
        assertEquals(3, w.soloLogs.map { it.day }.distinct().size)
        val later = SoloMatches.recent(w, p, 60).map { it.key }
        assertTrue("what was shown is still there", shown.count { it.key in later } >= 8)
        // Somebody who starts in a new game has no games there yet.
        p.titleId = "wildrift"; p.roles.let { p.roles = dev.uem.em.model.RoleLists.of(listOf("mid", "support")) }; SoloQueue.restart(p)
        assertNull(SoloMatches.sheet(w, p).heroes.firstOrNull()); assertTrue(SoloMatches.recent(w, p).isEmpty())
    }
}
