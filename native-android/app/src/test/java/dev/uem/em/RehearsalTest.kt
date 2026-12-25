package dev.uem.em

import dev.uem.em.comp.Fearless
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Fixture
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Rehearsal
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The practice room (sim.Rehearsal): mock drafts, the pools of a Fearless series and map vetoes. */
class RehearsalTest {
    private fun world(titleId: String): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, TestData.seed("rehearsal-$titleId"), "T", Dates.day(2026, 11, 21), titles = listOf(titleId)).also { it.simDetail = "fast" }
    }
    private fun bytes(w: World) = ProtoBuf.encodeToByteArray(World.serializer(), w)
    /** The clubs of the game's leagues, the best first. */
    private fun clubs(w: World, titleId: String): List<Team> = w.teams.filter { it.titleId == titleId && it.active && it.leagueId >= 0 && it.kind.isEmpty() && it.parentId < 0 && it.nationalOf.isEmpty() && it.roster.size >= Catalogue.get(titleId).teamSize }.sortedByDescending { it.elo }
    private fun event(w: World, mode: String) = w.comps.first { Fearless.played(Catalogue.get(it.titleId), it) == mode }

    @Test fun aMockDraftFromTheFirstBanToTheLastPick() {
        val w = world("lol"); val before = bytes(w)
        val (a, b) = clubs(w, "lol").let { it[0] to it[2] }
        val m = Rehearsal.match(w, a.id, b.id)!!
        val me = if (m.a == a.id) 0 else 1
        for (analyst in listOf(false, true)) {
            val room = Rehearsal.Room(w, m, me, analyst, me, 5)
            val steps = ArrayList<Rehearsal.Step>()
            val start = room.chance(emptyList())
            assertTrue("$start", start in 0.1..0.95)
            var turns = 0
            while (true) {
                val codes = steps.map { it.code }
                val turn = room.turn(codes) ?: break
                if (turn.first == me) {
                    // Every other time something else than the advice.
                    assertNull("not their turn", room.auto(codes))
                    val tips = room.session(codes).suggest(me, turn.second)
                    // (A late ban can leave the analyst without an opinion.)
                    val id = if (tips.isEmpty()) { val d = room.session(codes); d.t.characters.first { d.legal(me, turn.second, it.id) }.id } else tips[if (turns++ % 2 == 0) 0 else tips.size - 1].first.id
                    val s = room.mine(codes, id)
                    assertNotNull(s); assertTrue(s!!.side == me && s.ban == turn.second && s.chance in 0.0..1.0)
                    if (tips.isEmpty()) assertTrue(s.other.isEmpty() && s.why.isEmpty())
                    else { assertEquals("the same as the analyst's first choice, or named beside it", s.id == tips[0].first.id, s.other.isEmpty()); assertTrue(s.why.isNotEmpty()) }
                    steps.add(s)
                    assertNull("nobody twice", room.mine(codes + s.code, s.id))
                } else { assertNull("not my turn", room.mine(codes, "lol-ahri")); steps.add(room.auto(codes)!!) }
            }
            val codes = steps.map { it.code }; val d = room.session(codes)
            assertTrue(d.done); assertEquals("every step is a step of the draft", d.order, codes)
            assertEquals(5, d.picks[0].size); assertEquals(5, d.picks[1].size); assertEquals(10, d.assign.sumOf { it.size })
            assertEquals("the last number is the finished draft's", Rehearsal.odds(room.s, d.result(), me), steps.last().chance, 1e-9)
            assertNull(room.auto(codes)); assertNull(room.mine(codes, "lol-ahri"))
            // Taking the last steps back and choosing the same again leads to the same place.
            val short = codes.dropLast(4)
            assertEquals(short, room.session(short).order)
            assertEquals(steps[steps.size - 5].chance, room.chance(short), 1e-9)
            println("PRACTICE ${a.short} v ${b.short} ${if (analyst) "analyst" else "habits "}: %.2f to %.2f · ${steps.joinToString(" ") { "%.0f".format(it.chance * 100) }}".format(start, steps.last().chance))
            // The other game of a Fearless series: what was played is gone.
            val f = Rehearsal.Match(event(w, "hard").id, m.a, m.b, 5)
            val next = Rehearsal.Room(w, f, me, analyst, me, 6, listOf(room.finished(codes)))
            assertTrue(d.picks.all { p -> p.all { it in next.locked[0] && it in next.locked[1] } })
            assertNull("locked", next.turn(emptyList())?.let { t -> if (t.second) null else next.mine(emptyList(), d.picks[0][0]) })
        }
        assertArrayEquals("nothing of the career changes", before, bytes(w))
    }

    /** What the page calls your chance is what the match engine gives: over many pairs of clubs the two agree. */
    @Test fun theChanceIsWhatTheEngineGives() {
        for (titleId in listOf("lol", "cs2")) {
            val w = world(titleId); val clubs = clubs(w, titleId); val t = Catalogue.get(titleId)
            var off = 0.0; var bias = 0.0; var n = 0
            for (k in 0 until 10) {
                val a = clubs[k * 2]; val b = clubs[(k * 7 + 9) % clubs.size]
                if (a.id == b.id) continue
                val m = Rehearsal.Match(w.comps.first { it.titleId == titleId && it.leagueId == a.leagueId }.id, a.id, b.id, 1)
                val s = Rehearsal.series(w, m)
                val said = if (t.isMoba) (0..1).map { Rehearsal.Room(w, m, 0, false, it, 11).chance(emptyList()) }.average()
                    else { val odds = Rehearsal.mapOdds(w, m, 0); t.maps.map { Rehearsal.veto(w, m, 0, it.id, odds, 12).chance }.average() }
                var won = 0; val games = 120
                for (g in 0 until games) if (SeriesSim.run(w, Fixture(-(1_000_000 + g), m.compId, 0, titleId, w.day, a.id, b.id, 1), arrayOf(s.lineups[0].toList(), s.lineups[1].toList()), quick = true).winner == 0) won++
                val real = won.toDouble() / games
                off += abs(said - real); bias += (said - 0.5) * (real - 0.5); n++
                println("PRACTICE $titleId ${a.short} v ${b.short}: said %.2f, won %.2f".format(said, real))
            }
            println("PRACTICE $titleId mean difference %.3f".format(off / n))
            assertTrue("$titleId: ${off / n}", off / n < 0.085); assertTrue(bias > 0)
        }
    }

    @Test fun aSeriesThatUsesUpThePool() {
        val w = world("lol"); val before = bytes(w)
        val (a, b) = clubs(w, "lol").let { it[1] to it[4] }
        val m = Rehearsal.Match(event(w, "hard").id, a.id, b.id, 5)
        val t = Catalogue.get("lol")
        val pid = Rehearsal.series(w, m).lineups[0][2]
        val own = Rehearsal.comfort(w, t, pid, 2)
        assertTrue("${own.size}", own.size >= 3)
        val paths = own.take(3).map { Rehearsal.path(w, m, 0, 2, it, runs = 3) }
        for (p in paths) {
            assertTrue("${p.chance}", p.chance in 0.0..1.0); assertTrue(p.banned in 0.0..1.0)
            assertEquals(5, p.seats.size); assertTrue(p.seats.all { it.left.size == 5 })
            for (s in p.seats) assertTrue("the best goes first: ${s.best.toList()}", s.best[4] <= s.best[0] + 1e-9 && s.best.all { it in 0.0..100.0 })
            for (s in p.seats) assertTrue("fewer from game to game: ${s.left.toList()}", s.left.toList().zipWithNext().all { (x, y) -> y <= x + 1e-9 } && s.left[4] < s.left[0])
            println("PRACTICE pools after ${p.opener}: %.2f banned %.2f ".format(p.chance, p.banned) + p.seats.joinToString(" | ") { s -> t.lineupRoles[s.slot].short + " " + s.left.joinToString(" ") { "%.1f".format(it) } })
        }
        // Without a lock nothing is used up.
        val free = Rehearsal.path(w, Rehearsal.Match(event(w, "none").id, a.id, b.id, 5), 0, 2, own[0], runs = 1)
        assertTrue(free.seats.all { it.left.first() == it.left.last() })
        assertArrayEquals(before, bytes(w))
    }

    @Test fun theVetoAfterEveryFirstBan() {
        for (titleId in listOf("cs2", "valorant")) {
            val w = world(titleId); val before = bytes(w); val t = Catalogue.get(titleId)
            val (a, b) = clubs(w, titleId).let { it[0] to it[5] }
            for (bo in listOf(1, 3, 5)) for (me in 0..1) {
                val m = Rehearsal.Match(w.comps.first { it.titleId == titleId && it.leagueId == a.leagueId }.id, if (me == 0) a.id else b.id, if (me == 0) b.id else a.id, bo)
                val odds = Rehearsal.mapOdds(w, m, me)
                assertEquals(t.maps.map { it.id }.toSet(), odds.keys); assertTrue("$odds", odds.values.all { it in 0.02..0.98 })
                val routes = t.maps.map { Rehearsal.veto(w, m, me, it.id, odds, 20) }
                for (r in routes) {
                    assertTrue("a banned map is not played", r.taken < 0.99 || r.maps.none { it.first == r.ban })
                    assertEquals("${r.maps}", bo.toDouble(), r.maps.sumOf { it.second }, 1e-6); assertEquals(1.0, r.deciders.sumOf { it.second }, 1e-6)
                    if (r.taken > 0) assertEquals(1.0, r.replies.sumOf { it.second }, 1e-6)
                    assertTrue(r.replies.none { it.first == r.ban }); assertTrue(r.chance in 0.0..1.0)
                }
                assertTrue("first to ban: the map is always still there", me == 1 || routes.all { it.taken == 1.0 })
                if (bo == 3) println("PRACTICE $titleId bo$bo as ${if (me == 0) "first" else "second"}: " + routes.joinToString(" | ") { r -> "%s %.2f → %s; %s".format(t.mapName(r.ban), r.chance, r.replies.take(2).joinToString { "${t.mapName(it.first)} %.0f".format(it.second * 100) }, r.deciders.take(2).joinToString { "${t.mapName(it.first)} %.0f".format(it.second * 100) }) })
            }
            assertArrayEquals(before, bytes(w))
        }
        assertEquals(0.5, Rehearsal.seriesChance(listOf(0.5, 0.5, 0.5), 3), 1e-9)
        assertEquals(0.648, Rehearsal.seriesChance(listOf(0.6, 0.6, 0.6), 3), 1e-9)
        assertEquals(0.3, Rehearsal.seriesChance(listOf(0.3), 1), 1e-9)
        assertEquals("two maps apart, the third even", 0.09 + 0.82 * 0.5, Rehearsal.seriesChance(listOf(0.9, 0.1, 0.5), 3), 1e-9)
    }
}
