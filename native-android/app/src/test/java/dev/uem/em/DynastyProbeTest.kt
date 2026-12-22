package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Growth
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Market
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import dev.uem.em.model.CompTier
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (UEM_DYN=1; UEM_DYN_SEASONS, UEM_DYN_TITLES, UEM_DYN_SEED): why one club wins most of its league's titles
 * in long careers. Every season, for each top league's leading club (most titles so far) against the league's other
 * clubs: starters' ability and age, the season's ability change of players who stayed, the growth factors (Growth),
 * payroll and money, and where the starters came from (academy, transfer, free agent, original roster).
 * Writes build/dynasty.txt.
 */
class DynastyProbeTest {
    // Count waiting player-days, so moving a review to the first of the month
    // cannot by itself make the problem disappear from our measurements.
    private class Waiting {
        var days = 0
        var ready = 0
        var first = 0
        var outside = 0
        fun sample(w: World) {
            days++
            val onFirst = Dates.dom(w.day) == 1
            for (a in w.teams) {
                if (!a.active || a.parentId < 0) continue
                val club = w.teams[a.parentId]
                if (!club.active || club.kind.isNotEmpty() || w.isUserTeam(club.id)) continue
                val age = Catalogue.get(a.titleId).minAge
                for (pid in a.roster) {
                    val p = w.players[pid]
                    if (p.retired || Dates.ageAt(p.birth, w.day) < age) continue
                    var best = Double.NEGATIVE_INFINITY
                    for (id in club.roster) {
                        val other = w.players[id]
                        if (!other.retired && other.mainRole == p.mainRole) best = maxOf(best, other.ca)
                    }
                    if (!best.isFinite() || p.ca <= best + 3 || !Imports.fitter(w, club)(p)) continue
                    if (onFirst) first++
                    if (p.loanFrom >= 0 || p.callUpFrom >= 0 || !Lineups.available(w, p)) continue
                    ready++
                    if (!Market.inWindow(w, club)) outside++
                }
            }
        }
        override fun toString() = "$days days, $first on monthly checks, $ready ready player-days ($outside outside windows)"
    }

    @Test
    fun whyDynasties() {
        Assume.assumeTrue(System.getenv("UEM_DYN") != null)
        val seasons = System.getenv("UEM_DYN_SEASONS")?.toIntOrNull() ?: 12
        val titles = System.getenv("UEM_DYN_TITLES")?.split(',') ?: listOf("wildrift", "dota2")
        TestData.init(); BoxStore.clear()
        // As in the app, box scores page out to disk every week (without a store every record stayed in memory, and
        // a seven-game run of 24 seasons ran out of the test heap around its tenth season).
        BoxStore.store = SaveStore(File("build/dynasty-pages").apply { deleteRecursively(); mkdirs() }).pages()
        try {
            val w: World = WorldGen.create(TestData.source, System.getenv("UEM_DYN_SEED") ?: "qa-2", "Dyn", Dates.day(2026, 11, 21), titles = titles)
            w.simDetail = "fast"
            val out = StringBuilder()
            fun say(s: String) { println(s); out.appendLine(s); File("build/dynasty.txt").writeText(out.toString()) }
            val champs = HashMap<Int, MutableList<Int>>()
            val start = w.season
            val t0 = System.currentTimeMillis()
            val waiting = linkedMapOf<Int, Waiting>()
            // Per factor name: sums for the leading clubs' starters and the other top-league starters.
            while (w.season < start + seasons) {
                val s = w.season
                val caStart = HashMap<Int, Pair<Int, Double>>()
                for (p in w.players) if (!p.retired && p.teamId >= 0) caStart[p.id] = p.teamId to p.ca
                var sampled = false
                val fLead = HashMap<String, DoubleArray>(); val fOther = HashMap<String, DoubleArray>()
                while (w.season == s) {
                    Advance.run(w, 15, onDay = { waiting.getOrPut(w.season) { Waiting() }.sample(w) })
                    // Late in the season (before the off-season changes): the growth factors of every top-league starter.
                    if (!sampled && w.season == s && w.day - Dates.day(s, 1, 1) > 250) {
                        sampled = true
                        val ctx = Growth.ctx(w)
                        for (l in w.leagues) {
                            if (l.tier != 1 || l.until != 0 || l.academy) continue
                            val lead = champs[l.id]?.groupingBy { it }?.eachCount()?.maxByOrNull { it.value }?.key ?: continue
                            for (tid in l.teamIds) for (pid in w.teams[tid].lineup) {
                                if (pid < 0) continue
                                val o = Growth.outlook(w, w.players[pid], ctx)
                                val m = if (tid == lead) fLead else fOther
                                for (f in o.factors) m.getOrPut(f.name) { DoubleArray(2) }.let { it[0] += f.value; it[1] += 1.0 }
                                m.getOrPut("(score)") { DoubleArray(2) }.let { it[0] += o.score; it[1] += 1.0 }
                            }
                        }
                    }
                }
                for (c in w.comps) if (c.season == s && c.done && c.leagueId >= 0 && c.tier == CompTier.LEAGUE && c.placements.isNotEmpty() && w.leagues[c.leagueId].tier == 1) champs.getOrPut(c.leagueId) { ArrayList() }.add(c.placements[0])
                say("== season $s (${(System.currentTimeMillis() - t0) / 1000}s)")
                say("  academy season $s: ${waiting[s]}")
                // Money and fans (the richest organisation, the median; the biggest fan bases against their market).
                val orgs = w.orgs.filter { o -> w.teams.any { it.orgId == o.id && it.active } }
                if (orgs.isNotEmpty()) {
                    val bal = orgs.map { it.balance }.sorted()
                    val rich = orgs.maxByOrNull { it.balance }!!
                    say("  money: richest %s %.1fM, median %.2fM; most fans: %s".format(rich.short, rich.balance / 1e6, bal[bal.size / 2] / 1e6,
                        orgs.sortedByDescending { it.fans }.take(3).joinToString { o -> "%s %.0fK of %.0fK".format(o.short, o.fans / 1000, dev.uem.em.mgmt.Supporters.market(w, o) / 1000) }))
                }
                if (fLead.isNotEmpty()) say("  growth factors, leading clubs' starters vs other top-league starters: " + fLead.keys.joinToString(" | ") { k ->
                    val a = fLead[k]!!; val b = fOther[k] ?: doubleArrayOf(0.0, 1.0); "%s %+.2f/%+.2f".format(k, a[0] / a[1], b[0] / b[1]) })
                for (l in w.leagues) {
                    if (l.tier != 1 || l.until != 0 || l.academy) continue
                    val list = champs[l.id] ?: continue
                    val counts = list.groupingBy { it }.eachCount()
                    val (lead, n) = counts.maxByOrNull { it.value } ?: continue
                    if (n * 2 < list.size || list.size < 6) continue // only leagues with a club holding half the titles
                    fun starters(tid: Int) = w.teams[tid].lineup.filter { it >= 0 }.map { w.players[it] }
                    val others = l.teamIds.filter { it != lead && w.teams[it].active }
                    val leadCa = starters(lead).map { it.ca }.average()
                    val otherCa = others.map { tid -> starters(tid).map { it.ca }.average() }.sortedDescending()
                    // Ability change over the season of players who stayed with their team.
                    fun delta(tid: Int) = w.teams[tid].roster.mapNotNull { pid -> caStart[pid]?.takeIf { it.first == tid }?.let { w.players[pid].ca - it.second } }
                    val dl = delta(lead); val dOther = others.flatMap { delta(it) }
                    // Where the leader's starters came from: the move that brought each to the club.
                    val org = w.teams[lead].orgId
                    val src = starters(lead).map { p ->
                        val t = w.transfers.lastOrNull { it.playerId == p.id && it.toTeam == lead }
                        when {
                            t == null -> "orig"
                            t.fromTeam >= 0 && w.teams[t.fromTeam].orgId == org -> "academy"
                            t.fromTeam < 0 -> "FA"
                            else -> "${t.kind}(${(t.fee / 1000).toInt()}K)"
                        } + "/" + (Dates.ageAt(p.birth, w.day)) + "y/" + p.ca.toInt()
                    }
                    val pay = dev.uem.em.mgmt.Economy.payroll(w, w.teams[lead]); val payO = others.map { dev.uem.em.mgmt.Economy.payroll(w, w.teams[it]) }.average()
                    say("  ${l.short}: ${w.teams[lead].short} $n/${list.size} titles; starters CA %.1f vs next %.1f, league others avg %.1f; season Δ stayed %+.2f (n%d) vs others %+.2f (n%d); payroll %.0fK vs %.0fK; balance %.1fM; starters %s".format(
                        leadCa, otherCa.firstOrNull() ?: 0.0, otherCa.average(), dl.average(), dl.size, dOther.average(), dOther.size, pay / 1000, payO / 1000, w.orgs[org].balance / 1e6, src.joinToString(" ")))
                }
            }
            val fictional = champs.filterKeys { !w.leagues[it].real }
            val concentrated = fictional.values.count { results ->
                results.groupingBy { it }.eachCount().values.max() * 2 >= results.size
            }
            say("fictional leagues with at least half the titles at one club: $concentrated/${fictional.size}")
            say("most titles by one club: " + champs.entries.map { (lid, v) -> Triple(w.leagues[lid].short, v.groupingBy { it }.eachCount().maxOf { it.value }, v.size) }.sortedByDescending { it.second }.joinToString { "${it.first} ${it.second}/${it.third}" })
        } finally { BoxStore.store = null; BoxStore.clear() }
    }
}
