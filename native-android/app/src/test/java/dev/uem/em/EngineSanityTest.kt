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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.stream.IntStream

/**
 * Games the full engine must not produce (the owner's 70:00 games with 3/46/2 and 42/2/13, 22 Dec 2026): a hero killed
 * again at the place of its death the moment its timer runs out, two teams waiting at an objective until the time cap,
 * and a team camping the enemy fountain while the core stands. [EndlessGamesProbe] plays thousands and lists them.
 */
class EngineSanityTest {
    private val w by lazy {
        TestData.init(); BoxStore.clear()
        WorldGen.create(TestData.source, TestData.seed("sanity"), "S", Dates.day(2026, 11, 21))
    }

    private fun games(id: String, n: Int, before: () -> Unit = {}): List<dev.uem.em.sim.SeriesOutcome> {
        val t = Catalogue.get(id)
        val comp = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.circuit.isBlank() }
        val teams = w.teams.filter { it.titleId == id && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.roster.size >= t.teamSize }.sortedByDescending { it.elo }.take(20)
        val lineups = teams.map { Lineups.ensure(w, it).toList() }
        val out = Collections.synchronizedList(ArrayList<dev.uem.em.sim.SeriesOutcome>())
        IntStream.range(0, n).parallel().forEach { i ->
            val a = i % teams.size; val b = (i * 7 + 3 + i / teams.size) % teams.size
            if (a != b) before()
            if (a != b) out.add(SeriesSim.run(w, Fixture(-(8_000_000 + i), comp.id, 0, id, w.day, teams[a].id, teams[b].id, 1), arrayOf(lineups[a], lineups[b])))
        }
        return out
    }

    @Test
    fun mobaGamesEndAndNobodyDiesTwiceOfOneDeath() {
        for (id in listOf("lol", "mlbb", "hok", "wildrift", "dota2")) {
            val t = Catalogue.get(id)
            val d = t.statIndex["d"]!!; val k = t.statIndex["k"]!!
            val cap = ((t.moba!!.maxLength + 15) * 60).toInt()
            val log = ThreadLocal.withInitial { ArrayList<IntArray>() }
            val deaths = java.util.concurrent.atomic.AtomicInteger(); val again = java.util.concurrent.atomic.AtomicInteger()
            // Counted per player and game: the hook runs on the game's own thread, whose list is emptied before each game.
            MobaEngine.deathHook = java.util.function.Consumer { x ->
                val l = log.get()
                val last = l.lastOrNull { it[11] == x[11] }
                if (last != null && x[1] - last[1] - last[31] in 0..3) again.incrementAndGet()
                l.add(x); deaths.incrementAndGet()
            }
            val series = try { games(id, 200) { log.get().clear() } } finally { MobaEngine.deathHook = null }
            val lines = series.flatMap { it.record.games }
            assertTrue("$id: ${lines.size} games", lines.size >= 150)
            val long = lines.count { it.duration >= cap }
            assertTrue("$id: $long games ran to the ${cap / 60}-minute cap", long == 0)
            assertTrue("$id: ${again.get()} of ${deaths.get()} deaths within three seconds of coming back to life", again.get() <= deaths.get() / 200)
            val worst = lines.maxOf { g -> g.lines.maxOf { it.s[d].toInt() } }
            val most = lines.maxOf { g -> g.lines.maxOf { it.s[k].toInt() } }
            assertTrue("$id: a player died $worst times in one game", worst <= if (id == "dota2") 21 else 16)
            assertTrue("$id: a player had $most kills in one game", most <= if (id == "dota2") 42 else 26)
        }
    }

    @Test
    fun shooterPlayersDieAtMostOnceARound() {
        for (id in listOf("valorant", "cs2")) {
            val d = Catalogue.get(id).statIndex["d"]!!
            for (g in games(id, 60).flatMap { it.record.games }) {
                val rounds = g.score[0] + g.score[1]
                for (l in g.lines) assertTrue("$id: ${l.s[d].toInt()} deaths in $rounds rounds", l.s[d].toInt() <= rounds)
            }
        }
    }
}
