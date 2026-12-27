package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FoundationTest {
    private val geo = Geography { File("src/main/assets", it).readText() }
    private val w = Universe(geo, "initial", 2027)

    @Test fun allTerritoriesHaveDistinctClubsAndTwoSquads() {
        val clubs = (0 until w.size).map { w.club(it) }
        assertEquals(1000, clubs.map { it.name }.distinct().size)
        assertEquals(250, clubs.map { it.home.code }.distinct().size)
        val ids = HashSet<Int>()
        for (team in clubs) for (game in Sport.entries) {
            val roster = w.players(team.id, game)
            assertEquals(8, roster.map { it.handle }.distinct().size)
            roster.forEach {
                assertTrue(ids.add(it.id))
                assertTrue(it.name.isNotBlank() && it.skills.current <= it.skills.potential)
            }
        }
        assertEquals(16000, ids.size)
        assertEquals(w.players(56, Sport.WIRE), Universe(geo, "initial", 2027).players(56, Sport.WIRE))
        assertNotEquals(w.club(1), Universe(geo, "second", 2027).club(1))
        assertThrows(IllegalArgumentException::class.java) { Orders(slots = List(8) { 0 }) }
    }

    @Test fun everyChampionQualifiesAndBothTitlesFinish() {
        var c = Career(w.seed, w.start, 56).withOrders(Sport.TIDE, Orders(Plan.RUSH).swap(1, 6))
        val schedule = mutableSetOf<Triple<Sport, Int, Int>>()
        val began = System.nanoTime()
        var matches = 0
        repeat(14) { week ->
            val t = Calendar.advance(w, c)
            matches += t.results.size
            for (game in Sport.entries) {
                val scores = t.results.filter { it.fixture.game == game }
                val teams = scores.flatMap { listOf(it.fixture.home, it.fixture.away) }
                assertEquals(teams.size, teams.distinct().size)
                if (week < 6) {
                    assertEquals(1000, teams.size)
                    scores.forEach {
                        val f = it.fixture
                        assertEquals(f.home / 4, f.away / 4)
                        assertTrue(schedule.add(Triple(game, f.home, f.away)))
                        if (f.contains(c.mine)) assertEquals(c.orders[game.ordinal], if (f.home == c.mine) it.planA else it.planB)
                    }
                }
                if (week == 5) assertEquals((0 until 250).map { Calendar.table(w, t.after, game, it * 4).first() }.toSet(),
                    t.after.brackets[game.ordinal].toSet())
                if (week >= 6) assertTrue(t.after.brackets[game.ordinal].containsAll(scores.map { it.winner }))
                Engine.replay(w, scores.last())
            }
            c = t.after
        }
        println("Full season and assertions in ms: " + (System.nanoTime() - began) / 1_000_000)
        assertEquals(6498, matches)
        assertEquals(6000, schedule.size)
        assertEquals(Career(c.seed, c.start, c.mine, year = 2028, orders = c.orders), c.nextYear())
    }

    @Test fun recordingsAreReproducibleAndOrdersAffectPlay() {
        for (game in Sport.entries) {
            var different = 0
            repeat(200) { n ->
                val f = Fixture(game, 2027, 0, 4 * n, 4 * n + 1)
                val orders = Orders(Plan.RUSH).swap(0, 6)
                val score = Engine.play(w, f, orders, Orders(), false).score
                val match = Engine.replay(w, score)
                assertEquals(match, Engine.replay(w, score))
                if (match.beats != Engine.play(w, f, Orders(), Orders(), true).beats) different++
                val last = match.beats.last()
                assertEquals(score.left to score.right, last.left to last.right)
                assertEquals(score.winner, f.club(last.actor / 6))
                assertTrue(match.beats.zipWithNext().all { (a,b) -> a.time <= b.time })
                assertTrue(match.beats.all { it.actor in 0..11 && (it.victim < 0 || it.victim / 6 != it.actor / 6) })
                if (game == Sport.TIDE) {
                    assertEquals(Action.CORE, last.action)
                    assertEquals(last.left + last.right, match.beats.count { it.action == Action.KILL })
                } else {
                    assertEquals(last.round, last.left + last.right)
                    assertTrue(last.round in 13..35 && maxOf(last.left, last.right) >= 13)
                    for (round in match.beats.groupBy { it.round }.values) {
                        val out = hashSetOf<Int>()
                        round.forEach { b ->
                            // A timer can expire after the player who planted the relay was eliminated.
                            if (b.action == Action.BLAST) {
                                assertEquals(round.single { it.action == Action.INSTALL }.actor, b.actor)
                                assertEquals(round.last(), b)
                            } else if (b.actor in out) {
                                val scene=match.scenes[b.round-1]
                                if (b.action==Action.HOLD) {
                                    assertEquals(round.last(),b)
                                    assertTrue(scene.frames.last().units.none { it.hp>0 })
                                    assertTrue(round.none { it.action==Action.INSTALL })
                                } else {
                                    assertEquals(Action.KILL,b.action)
                                    val hit=scene.casts.single { it.from==b.actor && it.to==b.victim && it.lethal }
                                    assertEquals("Incendiary",hit.name)
                                    assertEquals(Effect.FLAME,hit.type)
                                    assertTrue(scene.frames[hit.tick].field!!.zones.any { it.owner==b.actor && it.fire })
                                    assertEquals(b.time,scene.time+hit.tick/4)
                                }
                            }
                            if (b.action == Action.KILL) assertTrue(out.add(b.victim))
                        }
                    }
                }
            }
            assertTrue(different > 100)
        }
    }

    @Test fun tenSeasonRolloverAndHistoricalReplay() {
        var c = Career(w.seed, w.start, 24)
        val old = mutableListOf<Match>()
        var total = 0
        val elapsed = LongArray(10) { season ->
            val start = System.nanoTime()
            repeat(14) {
                val t = Calendar.advance(w, c)
                total += t.results.size
                c = t.after
                if (c.week == 14) {
                    assertEquals(2, t.results.size)
                    t.results.forEach { score -> old.add(Engine.replay(w, score)) }
                }
            }
            c = c.nextYear()
            assertEquals(w.start + season + 1, c.year)
            (System.nanoTime() - start) / 1_000_000
        }
        assertEquals(64980, total)
        val reopened = Universe(geo, c.seed, c.start)
        for (m in old) assertEquals(m, Engine.replay(reopened, m.score))
        println("Ten seasons in ms by year: " + elapsed.joinToString(","))
    }
}
