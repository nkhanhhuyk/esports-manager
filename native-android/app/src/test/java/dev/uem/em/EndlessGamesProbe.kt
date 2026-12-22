package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.stream.IntStream

/**
 * Full-engine MOBA games that never end properly (the owner, 22 Dec 2026: a 70:00 game with one player on 3/46/2 and
 * another on 42/2/13). Plays UEM_ENDLESS games of each MOBA and lists the games that reach the time cap or give a
 * player 18 deaths; the first few are played again with the engine's minute-by-minute trace.
 * Writes build/endless-games.txt. Titles: UEM_ENDLESS_TITLES (comma separated; default all five).
 */
class EndlessGamesProbe {
    private class Bad(val title: String, val i: Int, val game: Int, val text: String)

    @Test
    fun games() {
        val n = System.getenv("UEM_ENDLESS")?.toIntOrNull() ?: 0
        assumeTrue("set UEM_ENDLESS=games", n > 0)
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("endless"), "E", Dates.day(2026, 11, 21))
        val out = StringBuilder()
        val titles = (System.getenv("UEM_ENDLESS_TITLES") ?: "lol,mlbb,hok,wildrift,dota2").split(",")
        for (id in titles) {
            val t = Catalogue.get(id)
            val comp = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.circuit.isBlank() }
            val teams = w.teams.filter { it.titleId == id && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.roster.size >= t.teamSize }.sortedByDescending { it.elo }.take(24)
            for (x in teams) Lineups.ensure(w, x)
            val k = t.statIndex["k"]!!; val d = t.statIndex["d"]!!; val a = t.statIndex["a"]!!
            val cap = ((t.moba!!.maxLength + 15) * 60).toInt()
            fun fx(i: Int): Fixture? { val x = teams[i % teams.size]; val y = teams[(i * 7 + 3 + i / teams.size) % teams.size]; return if (x.id == y.id) null else Fixture(-(7_000_000 + i), comp.id, 0, id, w.day, x.id, y.id, 1) }
            fun run(i: Int) = fx(i)?.let { f -> SeriesSim.run(w, f, arrayOf(Lineups.ensure(w, w.teams[f.a]).toList(), Lineups.ensure(w, w.teams[f.b]).toList())) }
            val durs = java.util.Collections.synchronizedList(ArrayList<Int>())
            val topD = java.util.Collections.synchronizedList(ArrayList<Int>()); val topK = java.util.Collections.synchronizedList(ArrayList<Int>())
            val teamK = java.util.Collections.synchronizedList(ArrayList<Int>())
            val bad = java.util.Collections.synchronizedList(ArrayList<Bad>())
            val t0 = System.nanoTime()
            // Deaths within three seconds of coming back to life (a hero hit again before it left the place it died).
            val log = ThreadLocal.withInitial { ArrayList<IntArray>() }
            val again = java.util.concurrent.atomic.AtomicInteger(); val allDeaths = java.util.concurrent.atomic.AtomicInteger()
            MobaEngine.deathHook = java.util.function.Consumer { x -> log.get().add(x) }
            IntStream.range(0, n).parallel().forEach { i ->
                log.get().clear()
                val o = run(i) ?: return@forEach
                for ((_, l) in log.get().groupBy { it[11] }) { allDeaths.addAndGet(l.size); for (j in 1 until l.size) if (l[j][1] - l[j - 1][1] - l[j - 1][31] in 0..3) again.incrementAndGet() }
                for ((gi, g) in o.record.games.withIndex()) {
                    durs.add(g.duration)
                    topD.add(g.lines.maxOf { it.s[d].toInt() }); topK.add(g.lines.maxOf { it.s[k].toInt() }); teamK.add(maxOf(g.score[0], g.score[1]))
                    val worst = g.lines.maxBy { it.s[d] }
                    if (g.duration >= cap || worst.s[d] >= 18) {
                        val lines = g.lines.joinToString(" ") { l -> "${if (l.team == g.winner) "W" else "L"}:${l.roleId}/${l.charId} ${l.s[k].toInt()}/${l.s[d].toInt()}/${l.s[a].toInt()}" }
                        bad.add(Bad(id, i, gi, "game $i ${g.duration / 60}:${"%02d".format(g.duration % 60)} ${g.score[0]}-${g.score[1]} | $lines"))
                    }
                }
            }
            MobaEngine.deathHook = null
            val s = durs.sorted()
            fun q(p: Double) = "%.1f".format(s[((s.size - 1) * p).toInt()] / 60.0)
            out.appendLine("$id: ${s.size} games in ${(System.nanoTime() - t0) / 1_000_000_000} s; minutes p50 ${q(0.5)} p90 ${q(0.9)} p99 ${q(0.99)} max ${q(1.0)} (cap ${cap / 60}); at the cap ${s.count { it >= cap }}, bad ${bad.size}")
            out.appendLine("  deaths a game ${"%.1f".format(allDeaths.get().toDouble() / s.size)}, killed again within 3 s of coming back: ${again.get()} (${"%.1f".format(100.0 * again.get() / maxOf(1, allDeaths.get()))}%)")
            fun spread(name: String, l: List<Int>) = l.sorted().let { x -> "$name p50 ${x[x.size / 2]} p90 ${x[(x.size - 1) * 9 / 10]} p99 ${x[((x.size - 1) * 0.99).toInt()]} max ${x.last()}" }
            out.appendLine("  " + spread("most deaths of a player", topD) + " · " + spread("most kills of a player", topK) + " · " + spread("most kills of a team", teamK))
            for (b in bad.sortedBy { it.i }.take(20)) out.appendLine("  ${b.text}")
            for (b in bad.sortedBy { it.i }.take(System.getenv("UEM_ENDLESS_TRACE")?.toIntOrNull() ?: 2)) {
                out.appendLine("  --- trace of game ${b.i}")
                val from = (System.getenv("UEM_ENDLESS_FROM")?.toDoubleOrNull() ?: 0.7) * t.moba!!.avgLength
                MobaEngine.debug = { line -> val m = line.substringBefore("'").toIntOrNull() ?: 0; if (m >= from) out.appendLine("  $line") }
                // Every death: when, where (0: own fountain, 100: the enemy's), who was near and what the teams were doing.
                val deaths = ArrayList<IntArray>()
                MobaEngine.deathHook = java.util.function.Consumer { x -> deaths.add(x) }
                try { run(b.i) } finally { MobaEngine.debug = null; MobaEngine.deathHook = null }
                val worst = deaths.groupBy { it[11] }.maxByOrNull { it.value.size }?.value.orEmpty()
                out.appendLine("  deaths of the player who died most (side ${worst.firstOrNull()?.get(0)}): " + worst.joinToString(" | ") { x ->
                    "${x[1] / 60}:${"%02d".format(x[1] % 60)} at ${x[2]} with ${x[3]} v ${x[4]}${if (x[5] == 1) " tower" else ""} plan ${x[6]}/${x[7]} task ${x[8]} alive ${x[16]}-${x[17]} power ${x[19]} back in ${x[31]}s" })
            }
        }
        File("build/endless-games.txt").writeText(out.toString())
        println(out.toString().take(6000))
    }
}
