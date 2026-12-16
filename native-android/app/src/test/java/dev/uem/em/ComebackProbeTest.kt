package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comebacks in a season's series, measured from the stored games in order: how often a team 2-0 up in a best-of-five
 * loses (a reverse sweep; about one in twenty in professional League of Legends) and how often the winner of game one
 * of a best-of-three loses the series (about one in four). By game and by the game-one winner's rating edge.
 */
class ComebackProbeTest {
    @Test
    fun reverseSweepsAreRare() {
        val titles = (System.getenv("UEM_COMEBACK_TITLES") ?: "lol,valorant").split(',')
        TestData.init()
        // Worlds (seeds) to pool, one season each (UEM_COMEBACK_SEEDS, comma-separated). Three by default: one season's
        // ~240 two-game leads moved the rate by about ±1.8 points from one code change to the next.
        val seeds = (System.getenv("UEM_COMEBACK_SEEDS") ?: "comeback,cb2,cb3").split(',').filter { it.isNotBlank() }
        val out = StringBuilder()
        var allUp = 0; var allRev = 0
        for (seed in seeds) {
            BoxStore.clear()
            val w = WorldGen.create(TestData.source, seed, "C", Dates.day(2026, 11, 21), titles = titles)
            System.getenv("UEM_COMEBACK_DETAIL")?.let { w.simDetail = it }
            val s0 = w.season
            while (w.season == s0) Advance.run(w, 7)
            out.appendLine("world $seed, sim detail ${w.simDetail}")
            for (t in titles) {
                var bo5 = 0; var up = 0; var rev = 0; var upFav = 0; var revFav = 0
                var bo3 = 0; var g1 = 0; var g1lost = 0
                var gamesTotal = 0; var decider = 0
                // What may favour the side behind: the previous loser's side choice, a substitution after a loss.
                var chose = 0; var choseWon = 0; var blueN = 0; var blueWon = 0; var subN = 0; var subWon = 0; var same = 0; var pairs = 0
                var g3 = 0; var g3won = 0
                var bo5Fav = 0; var bo3Fav = 0
                for (f in w.fixtures) {
                    if (!f.done || f.titleId != t || f.a < 0 || f.b < 0) continue
                    val r = BoxStore.get(w, f.id) ?: continue
                    val wins = IntArray(2)
                    val seq = r.games.map { it.winner }
                    if (seq.isEmpty()) continue
                    gamesTotal += seq.size
                    val first = seq[0]
                    for ((gi, g) in r.games.withIndex()) {
                        if (g.sel.size >= 3 && g.sel[2] == 1) { chose++; if (g.winner == g.sel[0]) choseWon++ }
                        if (g.sel.isNotEmpty()) { blueN++; if (g.winner == g.blue) blueWon++ }
                        if (gi > 0) {
                            pairs++; if (g.winner == r.games[gi - 1].winner) same++
                            val loser = 1 - r.games[gi - 1].winner
                            if (g.subs.any { it.substringBefore('|').toIntOrNull() == loser }) { subN++; if (g.winner == loser) subWon++ }
                        }
                    }
                    if (f.bestOf == 5 && seq.size >= 3 && seq[0] == seq[1]) { g3++; if (seq[2] == seq[0]) g3won++ }
                    // Rating edge of the series' leader (Elo now; close enough within a season).
                    val fav = { side: Int -> val ea = w.teams[f.a].elo; val eb = w.teams[f.b].elo; if (side == 0) ea >= eb else eb >= ea }
                    // The series winner was the favourite (by end-of-season Elo, which the results themselves move: a rough guide).
                    val seriesWinner = if (seq.count { it == 0 } > seq.count { it == 1 }) 0 else 1
                    if (f.bestOf == 5 && fav(seriesWinner)) bo5Fav++
                    if (f.bestOf == 3 && fav(seriesWinner)) bo3Fav++
                    if (f.bestOf == 5) {
                        bo5++
                        if (seq.size == 5) decider++
                        if (seq.size >= 2 && seq[0] == seq[1]) {
                            up++; if (fav(seq[0])) upFav++
                            for (x in seq) wins[x]++
                            if (wins[1 - seq[0]] == 3) { rev++; if (fav(seq[0])) revFav++ }
                        }
                    } else if (f.bestOf == 3) {
                        bo3++
                        for (x in seq) wins[x]++
                        g1++
                        if (wins[first] < 2) g1lost++
                    }
                }
                allUp += up; allRev += rev
                out.appendLine("$t: Bo5 $bo5 (went to game 5: ${pct(decider, bo5)}); 2-0 up $up, reverse sweeps $rev (${pct(rev, up)}); favourite 2-0 up $upFav, reversed ${pct(revFav, upFav)}; underdog 2-0 up ${up - upFav}, reversed ${pct(rev - revFav, up - upFav)}")
                out.appendLine("$t: Bo3 $bo3: game-one winner lost the series ${pct(g1lost, g1)}; the favourite won ${pct(bo5Fav, bo5)} of Bo5s, ${pct(bo3Fav, bo3)} of Bo3s")
                out.appendLine("$t: previous loser chose and won ${pct(choseWon, chose)} of $chose; first side won ${pct(blueWon, blueN)}; a loser's sub then won ${pct(subWon, subN)} of $subN; same winner as the game before ${pct(same, pairs)}; 2-0 leader won game 3 ${pct(g3won, g3)}")
            }
        }
        out.appendLine("all worlds: 2-0 up $allUp, reverse sweeps $allRev (${pct(allRev, allUp)})")
        println(out)
        assertTrue("some best-of-fives 2-0 up", allUp > 20)
        // Professional play: about 5-7% of 2-0 leads are lost; allow up to 9% in the pooled sample.
        assertTrue("reverse sweeps ${pct(allRev, allUp)}", allRev <= allUp * 0.09)
    }

    private fun pct(a: Int, b: Int) = if (b == 0) "—" else "%.1f%%".format(100.0 * a / b)
}
