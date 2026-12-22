package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.GameRecord
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.StatBook
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp

/**
 * Ratings and series MVPs level the positions with running corrections (StatBook.calibrate, tallyMvp). A day's series
 * are all played before any of them is applied, so however many there are, the corrections have to settle and not swing:
 * with twenty professional leagues a Saturday brings a few hundred games of one title, and League of Legends supports
 * averaged 1.13 (28 % of the series MVPs) while every game corrected the same error by its full step.
 */
class RatingCalibrationTest {
    @Test
    fun aDayWithHundredsOfGamesSettlesEveryPosition() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "calibration", "Calibration", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val t = Catalogue.get("lol")
        val teams = w.teams.filter { it.active && it.leagueId >= 0 && it.parentId < 0 && it.roster.size >= 5 }.take(2)
        val ctxs = (0..1).map { s -> TeamContexts.build(w, teams[s], Lineups.auto(w, teams[s]), s, null, null, 0.0, null) }
        val rng = Rng.of("calibration")
        val out = StringBuilder()
        val bad = ArrayList<String>()

        // Each position's game impact, away from what the engine expects of it (StatBook.ROLE_NORM): the support does more.
        val impact = doubleArrayOf(1.00, 1.00, 1.05, 1.10, 1.00)
        fun game(quick: Boolean): GameRecord {
            val book = StatBook(ctxs, t); book.metaWorld = w; book.quick = quick
            val winner = rng.int(0, 1)
            val raw = book.lines.associateWith { l -> impact[t.lineup.indexOf(l.roleId)] * (if (l.team == winner) 1.15 else 0.85) * exp(rng.normal(0.0, 0.3)) }
            book.rate(winner) { raw[it]!! }
            return GameRecord(winner, 1800, "", lines = book.lines)
        }
        // UEM_CAL_OLD=1: every game against the calibration the day's earlier games already moved, as before (it swings).
        val old = System.getenv("UEM_CAL_OLD") == "1"
        for (perDay in listOf(20, 150, 400)) for (quick in listOf(false, true)) {
            w.ratingCal.clear()
            val late = Array(5) { ArrayList<Double>() }
            for (day in 1..14) {
                val used = if (old) null else StatBook.Used(w)
                val played = List(perDay) { game(quick) }
                for (g in played) StatBook.calibrate(w, t, listOf(g), booleanArrayOf(quick), used)
                if (day < 9) continue
                val avg = t.lineup.map { r -> played.flatMap { it.lines }.filter { it.roleId == r }.map { it.rating }.average() }
                avg.forEachIndexed { i, x -> late[i].add(x) }
                // One day's average still moves by a few hundredths (a few hundred ratings, each about ±0.3).
                if (perDay > 20 && avg.any { abs(it - 1.0) > 0.12 }) bad.add("$perDay games a day, day $day: " + avg.joinToString(" ") { "%.2f".format(it) })
            }
            val means = late.map { it.average() }
            out.appendLine("$perDay games a day, ${if (quick) "quick model" else "full engines"}, days 9-14: " + means.joinToString(" ") { "%.2f".format(it) })
            if (means.any { abs(it - 1.0) > (if (perDay > 20) 0.04 else 0.07) }) bad.add("$perDay games a day: " + means.joinToString(" ") { "%.2f".format(it) })
        }

        // Series MVPs: a position whose series ratings run a little higher still ends near a fifth of them.
        for (perDay in listOf(15, 100, 400)) {
            w.ratingCal.clear()
            val late = IntArray(5)
            for (day in 1..20) {
                val mvps = List(perDay) {
                    ctxs[0].players.maxByOrNull { pc -> StatBook.mvpScore(w, t, pc.roleId, 1.2 + (if (pc.roleId == t.lineup.last()) 0.1 else 0.0) + rng.normal(0.0, 0.22)) }!!
                }
                val record = GameRecord(0, 1800, "", lines = StatBook(ctxs, t).lines)
                for (m in mvps) StatBook.tallyMvp(w, t, listOf(record), m.p.id, perDay)
                if (day <= 10) continue
                val share = t.lineup.map { r -> mvps.count { it.roleId == r } * 1.0 / perDay }
                for (m in mvps) late[t.lineup.indexOf(m.roleId)]++
                if (perDay >= 100 && share.any { it < 0.07 || it > 0.33 }) bad.add("$perDay series a day, day $day: MVP shares " + share.joinToString(" ") { "%.2f".format(it) })
            }
            val shares = late.map { it * 1.0 / late.sum() }
            out.appendLine("$perDay series a day: MVP shares " + shares.joinToString(" ") { "%.2f".format(it) })
            if (shares.any { abs(it - 0.2) > 0.05 }) bad.add("$perDay series a day: MVP shares " + shares.joinToString(" ") { "%.2f".format(it) })
        }
        println(out)
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
}
