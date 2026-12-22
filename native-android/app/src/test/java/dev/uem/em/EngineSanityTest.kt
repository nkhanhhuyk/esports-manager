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
    init { TestData.init() }

    private val w by lazy {
        BoxStore.clear()
        WorldGen.create(TestData.source, TestData.seed("sanity"), "S", Dates.day(2026, 11, 21))
    }

    private fun games(id: String, n: Int, quick: Boolean = false, before: () -> Unit = {}): List<dev.uem.em.sim.SeriesOutcome> {
        val t = Catalogue.get(id)
        val comp = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.circuit.isBlank() }
        val teams = w.teams.filter { it.titleId == id && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.roster.size >= t.teamSize }.sortedByDescending { it.elo }.take(20)
        val lineups = teams.map { Lineups.ensure(w, it).toList() }
        val out = Collections.synchronizedList(ArrayList<dev.uem.em.sim.SeriesOutcome>())
        IntStream.range(0, n).parallel().forEach { i ->
            val a = i % teams.size; val b = (i * 7 + 3 + i / teams.size) % teams.size
            if (a != b) before()
            if (a != b) out.add(SeriesSim.run(w, Fixture(-(8_000_000 + i), comp.id, 0, id, w.day, teams[a].id, teams[b].id, 1), arrayOf(lineups[a], lineups[b]), quick = quick))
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
            val series = try { games(id, 200, before = { log.get().clear() }) } finally { MobaEngine.deathHook = null }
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

    /**
     * No impossible numbers in a box score, on the full engine and on the quick model (the owner's screenshot had a support
     * Blitzcrank with 1,168 creeps after 70 minutes, 22 Dec 2026): kills and assists within the team's kills, deaths that
     * answer the enemy's kills, creeps and gold a minute within what a player can do.
     */
    @Test
    fun mobaBoxScoresAreWithinReach() {
        val out = StringBuilder(); val bad = ArrayList<String>()
        for (id in listOf("lol", "mlbb", "hok", "wildrift", "dota2")) for (quick in listOf(false, true)) {
            val t = Catalogue.get(id)
            fun ix(key: String) = t.statIndex[key]!!
            val k = ix("k"); val d = ix("d"); val a = ix("a"); val gold = ix("gold"); val cs = ix("cs")
            val name = "$id ${if (quick) "quick" else "full"}"
            val games = games(id, if (quick) 400 else 200, quick).flatMap { it.record.games }
            var csTop = 0.0; var csSup = 0.0; var csTopAt = ""; var csSupAt = ""; var goldTop = 0.0; var goldLow = 1e9; var kp = 0
            val csCore = ArrayList<Double>(); val csSups = ArrayList<Double>()
            for (g in games) {
                val min = g.duration / 60.0
                for (side in 0..1) {
                    val mine = g.lines.filter { it.team == side }; val theirs = g.lines.filter { it.team != side }
                    val kills = mine.sumOf { it.s[k] }
                    if (theirs.sumOf { it.s[d] } < kills - 1) bad.add("$name: ${kills.toInt()} kills but ${theirs.sumOf { it.s[d] }.toInt()} enemy deaths")
                    for (l in mine) {
                        if (l.s[k] + l.s[a] > kills + 0.5) kp++
                        val sup = t.role(l.roleId).isSupport
                        val c = l.s[cs] / min; val gm = l.s[gold] / min
                        val at = "${l.s[cs].toInt()} in %.0f min, ${t.role(l.roleId).short} ${t.charIndex[l.charId]?.name ?: ""}".format(min)
                        if (sup) { csSups.add(c); if (c > csSup) { csSup = c; csSupAt = at } } else { csCore.add(c); if (c > csTop) { csTop = c; csTopAt = at } }
                        goldTop = maxOf(goldTop, gm); goldLow = minOf(goldLow, gm)
                    }
                }
            }
            fun q(x: List<Double>, p: Double) = x.sorted().let { it[((it.size - 1) * p).toInt()] }
            // The pro average is about 8.5-10 for LoL's laners: the limits only reach the few best farmers.
            out.appendLine("%-15s %d games · creeps a minute: cores median %.1f, 99 %% %.1f, most %.1f (%s) · supports median %.1f, 99 %% %.1f, most %.1f (%s) · gold a minute %.0f–%.0f".format(name, games.size,
                q(csCore, 0.5), q(csCore, 0.99), csTop, csTopAt, q(csSups, 0.5), q(csSups, 0.99), csSup, csSupAt, goldLow, goldTop))
            if (kp > 0) bad.add("$name: $kp players with more kills and assists than their team has kills")
            if (csTop > (if (id == "dota2") 16.0 else 14.0)) bad.add("$name: %.1f creeps a minute ($csTopAt)".format(csTop))
            if (csSup > 7.0) bad.add("$name: a support with %.1f creeps a minute ($csSupAt)".format(csSup))
        }
        println(out)
        java.io.File("build/box-scores-reach.txt").writeText(out.toString())
        assertTrue(bad.take(20).joinToString("\n"), bad.isEmpty())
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
