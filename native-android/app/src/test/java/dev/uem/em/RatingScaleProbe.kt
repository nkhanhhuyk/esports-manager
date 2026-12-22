package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Player
import dev.uem.em.model.World
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Measures the spread of current ability, potential and attributes (UEM_SCALE=1): tier-1 starters, tier-2 starters,
 * academies, free agents, by game, at the start and (UEM_SCALE_SEASONS) after simulated seasons. The display scale
 * (sim.Scale) is calibrated from these numbers. Writes build/rating-scale.txt.
 */
class RatingScaleProbe {
    private fun q(v: List<Double>, p: Double): Double = if (v.isEmpty()) Double.NaN else v.sorted()[((v.size - 1) * p).toInt()]
    private fun line(name: String, v: List<Double>) = "%-26s n=%5d  p1 %5.1f  p10 %5.1f  p25 %5.1f  p50 %5.1f  p75 %5.1f  p90 %5.1f  p95 %5.1f  p99 %5.1f  p99.5 %5.1f  max %5.1f".format(
        name, v.size, q(v, 0.01), q(v, 0.10), q(v, 0.25), q(v, 0.50), q(v, 0.75), q(v, 0.90), q(v, 0.95), q(v, 0.99), q(v, 0.995), v.maxOrNull() ?: Double.NaN)

    private fun report(w: World, out: StringBuilder, label: String) {
        out.appendLine("== $label (season ${w.season})")
        fun group(p: Player): String {
            if (p.retired) return "retired"
            val team = w.teams.getOrNull(p.teamId) ?: return "free"
            if (team.kind.isNotEmpty()) return "amateur club"
            val l = w.leagues.getOrNull(team.leagueId)
            val academy = team.parentId >= 0 || l?.academy == true
            val starter = p.id in team.lineup
            return when {
                academy -> "academy"
                l?.tier == 1 -> if (starter) "tier-1 starter" else "tier-1 bench"
                l?.tier == 2 -> if (starter) "tier-2 starter" else "tier-2 bench"
                else -> "other club"
            }
        }
        val active = w.players.filter { !it.retired }
        val groups = active.groupBy { group(it) }
        for (g in listOf("tier-1 starter", "tier-1 bench", "tier-2 starter", "tier-2 bench", "academy", "amateur club", "other club", "free")) {
            val ps = groups[g] ?: continue
            out.appendLine(line("CA $g", ps.map { it.ca }))
        }
        out.appendLine(line("CA all contracted", active.filter { it.teamId >= 0 }.map { it.ca }))
        val t1 = groups["tier-1 starter"] ?: emptyList()
        out.appendLine(line("PA tier-1 starter", t1.map { it.pa }))
        out.appendLine(line("PA all active", active.map { it.pa }))
        out.appendLine(line("attr tier-1 starter", t1.flatMap { it.attrs.toList() }))
        out.appendLine(line("attr all active", active.flatMap { it.attrs.toList() }))
        out.appendLine("90+ CA: ${active.count { it.ca >= 90 }} of ${active.size}; 90+ PA: ${active.count { it.pa >= 90 }}; players with 5+ attributes at 90+: ${active.count { p -> p.attrs.count { it >= 90 } >= 5 }}")
        for ((id, ps) in t1.groupBy { it.titleId }) out.appendLine(line("  $id tier-1 starter CA", ps.map { it.ca }))
        // The standard of play (mgmt.Standard: the mean of a game's 100 best signed players).
        out.appendLine("standard now: " + w.titles.joinToString(", ") { "$it %.1f".format(dev.uem.em.mgmt.Standard.level(w, it)) })
        // As shown (sim.Scale): how many players fall in each band.
        fun bands(name: String, v: List<Double>) {
            val shown = v.map { dev.uem.em.sim.Scale.show(it) }
            out.appendLine("shown $name (n=${v.size}): " + dev.uem.em.sim.Scale.BANDS.joinToString(", ") { (min, label) ->
                val lo = min; val hi = dev.uem.em.sim.Scale.BANDS.getOrNull(dev.uem.em.sim.Scale.BANDS.indexOfFirst { it.first == min } - 1)?.first ?: Double.POSITIVE_INFINITY
                val n = shown.count { it >= lo && it < hi }
                "$label ${n} (%.1f%%)".format(100.0 * n / maxOf(1, v.size))
            } + "; median %.1f".format(q(shown, 0.5)))
        }
        bands("CA tier-1 starters", t1.map { it.ca })
        bands("CA all contracted", active.filter { it.teamId >= 0 }.map { it.ca })
        bands("PA all active", active.map { it.pa })
        bands("attributes of tier-1 starters", t1.flatMap { it.attrs.toList() })
        out.appendLine("shown: tier-1 starters with 5+ attributes at 85+: ${t1.count { p -> p.attrs.count { dev.uem.em.sim.Scale.show(it.toDouble()) >= 85 } >= 5 }} of ${t1.size}")
        out.appendLine("standard (mean of the top ${dev.uem.em.mgmt.Standard.TOP}): " + w.titles.joinToString(", ") { id -> "$id %.1f (from %.1f)".format(dev.uem.em.mgmt.Standard.level(w, id), w.standards[id]?.get(0) ?: Double.NaN) })
        // The same players a season on: the change in ability by their group and age a season ago (is the top drifting?).
        if (prev.isNotEmpty()) {
            val rows = HashMap<String, MutableList<Double>>()
            for (p in active) {
                val (ca0, g0) = prev[p.id] ?: continue
                val age = Dates.ageAt(p.birth, w.day) - 1
                val band = when { age < 21 -> "a <21"; age < 24 -> "b 21-23"; age < 27 -> "c 24-26"; else -> "d 27+" }
                rows.getOrPut("$g0 $band") { ArrayList() }.add(p.ca - ca0)
                if (ca0 >= 85) rows.getOrPut("anyone at 85+") { ArrayList() }.add(p.ca - ca0)
            }
            for (k in rows.keys.filter { it.startsWith("tier-1 starter") || it.startsWith("tier-2 starter") || it.startsWith("academy") || it.startsWith("anyone") }.sorted())
                out.appendLine("  change %-26s n=%5d mean %+5.2f".format(k, rows[k]!!.size, rows[k]!!.average()))
            out.appendLine("  retired since: ${prev.keys.count { w.players[it].retired }}")
        }
        // Potential: how it moved for young players, and where this season's new top-league starters came from.
        if (prevPa.isNotEmpty()) {
            val rows = HashMap<String, MutableList<Double>>()
            for (p in active) {
                val pa0 = prevPa[p.id] ?: continue
                val g0 = prev[p.id]?.second ?: continue
                val age = Dates.ageAt(p.birth, w.day) - 1
                rows.getOrPut("$g0 " + when { age < 21 -> "a <21"; age < 24 -> "b 21-23"; age < 27 -> "c 24-26"; else -> "d 27+" }) { ArrayList() }.add(p.pa - pa0)
            }
            for (k in rows.keys.filter { it.startsWith("tier-1 starter") || it.startsWith("academy") }.sorted()) out.appendLine("  potential %-23s n=%5d mean %+5.2f".format(k, rows[k]!!.size, rows[k]!!.average()))
            val fresh = t1.filter { prev[it.id]?.second != "tier-1 starter" }
            for ((g, ps) in fresh.groupBy { prev[it.id]?.second ?: "not in the world" }.entries.sortedByDescending { it.value.size }) out.appendLine("  new starters from %-18s n=%4d CA %.1f PA %.1f".format(g, ps.size, ps.map { it.ca }.average(), ps.map { it.pa }.average()))
            val left = prev.filter { it.value.second == "tier-1 starter" && group(w.players[it.key]) != "tier-1 starter" }
            out.appendLine("  starters who lost their place: ${left.size}, CA then %.1f".format(left.values.map { it.first }.average()))
        }
        prevPa = active.associate { it.id to it.pa }
        prev = active.associate { it.id to (it.ca to group(it)) }
        // Players created since the world was built: where they come from and where they are.
        if (born0 in 0 until w.players.size) {
            val fresh = w.players.subList(born0, w.players.size)
            out.appendLine("created since the start: ${fresh.size} (active ${fresh.count { !it.retired }})")
            for ((k, n) in fresh.groupingBy { it.realSrc.ifBlank { "(no label)" }.take(28) }.eachCount().entries.sortedByDescending { it.value }.take(8)) out.appendLine("  by label: $k $n")
            for ((k, n) in fresh.groupingBy { group(it) }.eachCount().entries.sortedByDescending { it.value }) out.appendLine("  now: $k $n")
            for ((k, n) in fresh.groupingBy { it.titleId }.eachCount().entries.sortedByDescending { it.value }) out.appendLine("  game: $k $n")
            out.appendLine("  amateur flag: ${fresh.count { it.amateur }}; first club an academy: ${fresh.count { p -> p.career.firstOrNull()?.let { e -> w.teams.getOrNull(e.teamId)?.parentId ?: -1 } ?: -1 >= 0 }}; never had a club: ${fresh.count { it.career.isEmpty() }}")
        }
    }

    private var born0 = -1
    private var prevPa: Map<Int, Double> = emptyMap()
    private var prev: Map<Int, Pair<Double, String>> = emptyMap()

    @Test
    fun spread() {
        assumeTrue(System.getenv("UEM_SCALE") == "1")
        TestData.init(); BoxStore.clear()
        val titles = System.getenv("UEM_SCALE_TITLES")?.split(',') ?: dev.uem.em.titles.Catalogue.IDS
        val w = WorldGen.create(TestData.source, TestData.seed("rating-scale"), "S", Dates.day(2026, 11, 21), titles = titles, fictional = System.getenv("UEM_SCALE_FICTIONAL") == "1")
        w.simDetail = "fast"
        // An inflated career (UEM_SCALE_LIFT=points): how fast it comes back.
        System.getenv("UEM_SCALE_LIFT")?.toDoubleOrNull()?.let { lift -> for (p in w.players) if (!p.retired) { dev.uem.em.mgmt.Swings.apply(p, lift * ((p.ca - 45) / 30).coerceIn(0.0, 1.0), dev.uem.em.core.Rng.of("lift|${p.id}")); p.pa = (p.pa + lift).coerceIn(p.ca, 99.0) } }
        val out = StringBuilder()
        report(w, out, "new world")
        born0 = w.players.size
        val seasons = System.getenv("UEM_SCALE_SEASONS")?.toIntOrNull() ?: 0
        repeat(seasons) { k ->
            val s0 = w.season
            while (w.season == s0) Advance.run(w, 7)
            report(w, out, "after ${k + 1} season(s)")
        }
        File("build/rating-scale.txt").apply { parentFile?.mkdirs() }.writeText(out.toString())
        println(out)
    }
}
