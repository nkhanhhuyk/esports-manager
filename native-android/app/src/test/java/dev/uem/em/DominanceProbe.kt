package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in (UEM_DOMINANCE=1, UEM_DOM_TITLES, UEM_DOM_DAYS): how one-sided every league is after a season in Fast: the
 * clubs' share of games won against their lineups' ability, the strongest clubs by Elo, and who wins the MVP awards by
 * position. For the owner's leagues of 22 Dec 2026 (second divisions won by one club with 95 % of its games).
 */
class DominanceProbe {
    @Test fun leagues() {
        assumeTrue("set UEM_DOMINANCE=1", System.getenv("UEM_DOMINANCE") == "1")
        TestData.init(); BoxStore.clear()
        val titles = System.getenv("UEM_DOM_TITLES")?.split(',') ?: listOf("lol")
        val w = WorldGen.create(TestData.source, TestData.seed("dominance"), "D", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        w.userOrg = -1
        fun mean(tid: Int): Double {
            val t = w.teams[tid]; val ids = (if (t.lineup.any { it >= 0 }) t.lineup else t.roster.toMutableList()).filter { it >= 0 }
            return if (ids.isEmpty()) 0.0 else ids.map { w.players[it].ca }.average()
        }
        val before = w.teams.indices.associateWith { mean(it) }
        Advance.run(w, System.getenv("UEM_DOM_DAYS")?.toInt() ?: 330)
        for (id in titles) {
            println("== $id, season ${w.season} on ${Dates.format(w.day)}")
            println("%-8s %-4s %2s  %-34s  %-34s %s".format("league", "tier", "n", "games won % best/2nd/median/last", "ability best/2nd/median/last", "best club"))
            for (lg in w.leagues.filter { it.titleId == id }.sortedBy { (if (it.academy) 100 else 0) + it.tier * 10 }) {
                val won = HashMap<Int, Int>(); val played = HashMap<Int, Int>()
                for (f in w.fixtures) {
                    val c = w.comps.getOrNull(f.compId) ?: continue
                    if (!f.done || c.leagueId != lg.id || c.split <= 0) continue
                    won.merge(f.a, f.scoreA, Int::plus); won.merge(f.b, f.scoreB, Int::plus)
                    played.merge(f.a, f.scoreA + f.scoreB, Int::plus); played.merge(f.b, f.scoreA + f.scoreB, Int::plus)
                }
                val rows = played.keys.filter { played.getValue(it) >= 10 }.map { it to 100.0 * won.getValue(it) / played.getValue(it) }.sortedByDescending { it.second }
                if (rows.size < 4) continue
                val ab = rows.map { before.getValue(it.first) }.sortedDescending()
                fun four(l: List<Double>) = "%5.1f %5.1f %5.1f %5.1f".format(l[0], l[1], l[l.size / 2], l.last())
                println("%-8s %-4s %2d  %-34s  %-34s %s %.1f, now %.1f, Elo %.0f".format(lg.short, if (lg.academy) "acad" else "${lg.tier}", rows.size, four(rows.map { it.second }), four(ab), w.teams[rows[0].first].name, before.getValue(rows[0].first), mean(rows[0].first), w.teams[rows[0].first].elo))
            }
            val top = w.teams.filter { it.active && it.titleId == id && it.leagueId >= 0 }.sortedByDescending { it.elo }.take(30)
            println("strongest by Elo: " + top.joinToString { "${it.short} ${it.elo.toInt()} (${w.leagues[it.leagueId].short}${if (w.leagues[it.leagueId].tier > 1 || w.leagues[it.leagueId].academy) "*" else ""})" })
            val t = dev.uem.em.titles.Catalogue.get(id)
            fun share(name: String, ids: List<Int>) { val by = ids.filter { it >= 0 }.groupingBy { w.players[it].mainRole }.eachCount(); println("$name (${ids.size}): " + t.lineup.distinct().joinToString { r -> "${t.role(r).short} ${by[r] ?: 0}" }) }
            val comps = w.comps.filter { it.titleId == id && it.done }
            share("competition MVPs", comps.map { it.mvp })
            share("competition MVPs, top leagues and internationals", comps.filter { c -> c.leagueId < 0 && c.circuit.isBlank() || c.leagueId >= 0 && w.leagues[c.leagueId].tier == 1 && !w.leagues[c.leagueId].academy }.map { it.mvp })
            share("stage MVPs", comps.flatMap { c -> c.stages.indices.map { dev.uem.em.comp.Progress.stageMvp(w, c, it) } })
            share("series MVPs", w.fixtures.filter { it.done && it.titleId == id }.map { it.mvp })
        }
    }
}
