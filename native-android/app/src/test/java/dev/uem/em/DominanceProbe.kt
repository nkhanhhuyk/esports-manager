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

    /**
     * UEM_DOMINANCE=factors: what makes the clubs that run away with a league stronger than the rest of it, in the middle
     * of the season: every factor of a lineup's strength (see sim.TeamContexts.build) for the club with the most games won
     * against the mean of the others, in points of `overall`, by level of league.
     */
    @Test fun factors() {
        assumeTrue("set UEM_DOMINANCE=factors", System.getenv("UEM_DOMINANCE") == "factors")
        TestData.init(); BoxStore.clear()
        val titles = System.getenv("UEM_DOM_TITLES")?.split(',') ?: listOf("lol")
        val w = WorldGen.create(TestData.source, TestData.seed("dominance"), "D", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        w.userOrg = -1
        class F(val v: DoubleArray)
        val names = listOf("ability", "staff", "team morale", "chemistry", "chem phases", "own morale", "form", "fatigue", "synergy", "meta", "overall")
        fun of(tid: Int): F? {
            val team = w.teams[tid]; val t = dev.uem.em.titles.Catalogue.get(team.titleId)
            val ids = team.lineup.filter { it >= 0 }
            if (ids.size < t.teamSize) return null
            val ps = ids.map { w.players[it] }
            val chem = dev.uem.em.mgmt.Chemistry.lineup(w, team, ids)
            val ctx = dev.uem.em.sim.TeamContexts.build(w, team, ids, 0, null, null, 0.0, null)
            dev.uem.em.sim.TeamContexts.SYNERGY = false
            val plain = dev.uem.em.sim.TeamContexts.build(w, team, ids, 0, null, null, 0.0, null).overall
            dev.uem.em.sim.TeamContexts.SYNERGY = true
            val m = dev.uem.em.mgmt.Morale
            return F(doubleArrayOf(ps.map { it.ca }.average(), 100 * dev.uem.em.mgmt.Staffing.matchFactor(w, team), 100 * m.teamFactor(m.lineup(w, ids)), 100 * m.chemAll(chem), 100 * m.chemFactor(chem),
                100 * ps.map { m.playerFactor(it.morale) }.average(), 100 * ps.map { 1 + it.form * 0.003 }.average(), 100 * ps.map { 1 - 0.12 * Math.pow(maxOf(0.0, it.fatigue) / 100, 1.5) }.average(),
                100 * ctx.overall / plain, 97 + 4 * team.metaAdapt / 100, ctx.overall))
        }
        val steps = System.getenv("UEM_DOM_DAYS")?.split(',')?.map { it.toInt() } ?: listOf(60, 200)
        var day = 0
        for (st in steps) {
            Advance.run(w, st - day); day = st
            println("== ${titles.joinToString()} on ${Dates.format(w.day)}: the club with the most games won against the others of its league (mean over the leagues)")
            for ((label, pick) in listOf<Pair<String, (dev.uem.em.model.League) -> Boolean>>("top leagues" to { l -> l.tier == 1 && !l.academy }, "second tier" to { l -> l.tier > 1 && !l.academy }, "academies" to { l -> l.academy })) {
                val best = DoubleArray(names.size); val rest = DoubleArray(names.size); val sd = DoubleArray(names.size); var n = 0; var wonBest = 0.0
                for (lg in w.leagues.filter { it.titleId in titles && pick(it) }) {
                    val won = HashMap<Int, Int>(); val played = HashMap<Int, Int>()
                    for (f in w.fixtures) {
                        val c = w.comps.getOrNull(f.compId) ?: continue
                        if (!f.done || c.leagueId != lg.id || c.split <= 0) continue
                        won.merge(f.a, f.scoreA, Int::plus); won.merge(f.b, f.scoreB, Int::plus)
                        played.merge(f.a, f.scoreA + f.scoreB, Int::plus); played.merge(f.b, f.scoreA + f.scoreB, Int::plus)
                    }
                    val clubs = lg.teamIds.mapNotNull { id -> of(id)?.let { id to it } }
                    if (clubs.size < 4) continue
                    val top = clubs.maxByOrNull { if ((played[it.first] ?: 0) >= 6) won.getValue(it.first).toDouble() / played.getValue(it.first) else it.second.v.last() / 1000 }!!
                    val others = clubs.filter { it.first != top.first }
                    for (i in names.indices) {
                        best[i] += top.second.v[i]; val mean = others.map { it.second.v[i] }.average(); rest[i] += mean
                        sd[i] += Math.sqrt(clubs.map { it.second.v[i] }.let { l -> val a = l.average(); l.sumOf { (it - a) * (it - a) } / l.size })
                    }
                    wonBest += (played[top.first] ?: 0).let { if (it > 0) 100.0 * won.getValue(top.first) / it else 50.0 }
                    n++
                }
                if (n == 0) continue
                println("$label ($n leagues, the best club won %.1f %% of its games)".format(wonBest / n))
                for (i in names.indices) println("   %-12s best %6.2f, others %6.2f, difference %+5.2f, spread inside a league %.2f".format(names[i], best[i] / n, rest[i] / n, (best[i] - rest[i]) / n, sd[i] / n))
            }
        }
    }
}
