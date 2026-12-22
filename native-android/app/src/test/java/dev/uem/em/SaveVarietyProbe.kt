package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Probe (UEM_SAVES=1): what two new careers have in common. The owner (22 Dec 2026): "every save ends up having the
 * same players being generated in the same order as well and tend to have the same ratings and potential". Two worlds
 * with different seeds, as the app makes them, played for a few weeks; the generated (not real) people compared by
 * name, handle and ratings, and listed in creation order. build/save-variety.txt.
 */
class SaveVarietyProbe {
    private fun world(seed: String, days: Int): World {
        val w = WorldGen.create(TestData.source, seed, "P", Dates.day(2026, 11, 21))
        repeat(days) { Advance.day(w) }
        return w
    }

    @Test
    fun probe() {
        assumeTrue(System.getenv("UEM_SAVES") == "1")
        TestData.init()
        val days = System.getenv("UEM_SAVES_DAYS")?.toIntOrNull() ?: 20
        val a = world("1766400000000", days)
        val b = world("1766400123456", days)
        val out = StringBuilder()
        fun gen(w: World) = w.players.filter { !it.real }
        val ga = gen(a); val gb = gen(b)
        out.appendLine("players: A ${a.players.size} (${ga.size} generated), B ${b.players.size} (${gb.size} generated), after $days days")
        fun keys(l: List<dev.uem.em.model.Player>, k: (dev.uem.em.model.Player) -> String) = l.map(k).toHashSet()
        val byHandle = keys(ga) { "${it.titleId}|${it.handle}" }.intersect(keys(gb) { "${it.titleId}|${it.handle}" })
        val byName = keys(ga) { "${it.titleId}|${it.first} ${it.last}|${it.nat}" }.intersect(keys(gb) { "${it.titleId}|${it.first} ${it.last}|${it.nat}" })
        val byAll = keys(ga) { "${it.titleId}|${it.handle}|${it.first} ${it.last}|${it.birth}|${it.ca.toInt()}|${it.pa.toInt()}" }
            .intersect(keys(gb) { "${it.titleId}|${it.handle}|${it.first} ${it.last}|${it.birth}|${it.ca.toInt()}|${it.pa.toInt()}" })
        out.appendLine("generated in both: same handle ${byHandle.size}, same name+nation ${byName.size}, identical (handle, name, birth, CA, PA) ${byAll.size}")
        // Where the identical ones are.
        val same = ga.filter { "${it.titleId}|${it.handle}|${it.first} ${it.last}|${it.birth}|${it.ca.toInt()}|${it.pa.toInt()}" in byAll }
        val where = same.groupingBy { p -> a.teams.getOrNull(p.teamId)?.let { t -> if (t.nationalOf.isNotEmpty()) "national team" else if (a.leagues.getOrNull(t.leagueId)?.academy == true) "academy" else "club ${t.titleId}" } ?: if (p.retired) "retired" else "free agent" }.eachCount()
        out.appendLine("identical by place in A: $where")
        out.appendLine("examples: " + same.take(25).joinToString("; ") { "${it.titleId} ${it.handle} (${it.first} ${it.last}, ${it.nat}, CA ${it.ca.toInt()}, PA ${it.pa.toInt()}, team ${a.teams.getOrNull(it.teamId)?.name ?: "-"})" })
        // Creation order: the first generated people of each world.
        out.appendLine()
        out.appendLine("first 30 generated, A | B:")
        for (i in 0 until 30) {
            val pa = ga.getOrNull(i); val pb = gb.getOrNull(i)
            out.appendLine("${pa?.let { "${it.titleId} ${it.handle} ${it.nat} ${it.ca.toInt()}/${it.pa.toInt()}" } ?: "-"}  |  ${pb?.let { "${it.titleId} ${it.handle} ${it.nat} ${it.ca.toInt()}/${it.pa.toInt()}" } ?: "-"}")
        }
        // Rating spread of everyone active (the owner: too many 90+).
        out.appendLine()
        for ((label, w) in listOf("A" to a, "B" to b)) {
            val act = w.players.filter { !it.retired }
            fun share(lo: Double, hi: Double) = act.count { it.ca >= lo && it.ca < hi } * 100.0 / act.size
            fun shareP(lo: Double, hi: Double) = act.count { it.pa >= lo && it.pa < hi } * 100.0 / act.size
            out.appendLine("$label CA: 85+ %.1f%%, 75-84 %.1f%%, 65-74 %.1f%%, 55-64 %.1f%%, 45-54 %.1f%%, <45 %.1f%% (n=${act.size})".format(share(85.0, 999.0), share(75.0, 85.0), share(65.0, 75.0), share(55.0, 65.0), share(45.0, 55.0), share(-1.0, 45.0)))
            out.appendLine("$label PA: 85+ %.1f%%, 75-84 %.1f%%, 65-74 %.1f%%, 55-64 %.1f%%, 45-54 %.1f%%, <45 %.1f%%".format(shareP(85.0, 999.0), shareP(75.0, 85.0), shareP(65.0, 75.0), shareP(55.0, 65.0), shareP(45.0, 55.0), shareP(-1.0, 45.0)))
            val starters = w.teams.filter { it.nationalOf.isEmpty() && w.leagues.getOrNull(it.leagueId)?.let { l -> !l.academy && l.tier == 1 } == true }.flatMap { it.lineup }.mapNotNull { w.players.getOrNull(it) }
            if (starters.isNotEmpty()) out.appendLine("$label tier-1 starters CA: 85+ %.1f%%, 75-84 %.1f%%, 65-74 %.1f%%, <65 %.1f%% (n=${starters.size})".format(
                starters.count { it.ca >= 85 } * 100.0 / starters.size, starters.count { it.ca in 75.0..84.999 } * 100.0 / starters.size,
                starters.count { it.ca in 65.0..74.999 } * 100.0 / starters.size, starters.count { it.ca < 65 } * 100.0 / starters.size))
            // Quantiles, to calibrate the shown scale (BBGM-like bands).
            fun q(v: List<Double>) = if (v.isEmpty()) "-" else v.sorted().let { s -> listOf(0.01, 0.05, 0.1, 0.25, 0.5, 0.75, 0.9, 0.95, 0.99, 0.999).joinToString(" ") { f -> "p${(f * 1000).toInt()}=%.1f".format(s[((s.size - 1) * f).toInt()]) } }
            val pros = w.teams.filter { it.nationalOf.isEmpty() && it.leagueId >= 0 }.flatMap { it.roster }.mapNotNull { w.players.getOrNull(it) }.filter { !it.retired }
            out.appendLine("$label CA all active: ${q(act.map { it.ca })}")
            out.appendLine("$label CA on league rosters (n=${pros.size}): ${q(pros.map { it.ca })}")
            out.appendLine("$label CA tier-1 starters: ${q(starters.map { it.ca })}")
            out.appendLine("$label PA all active: ${q(act.map { it.pa })}")
            out.appendLine("$label PA under 21: ${q(act.filter { w.season - dev.uem.em.core.Dates.year(it.birth) < 21 }.map { it.pa })}")
            val attrs = starters.flatMap { p -> p.attrs.toList() }
            out.appendLine("$label attributes of tier-1 starters: ${q(attrs)}; 90+ %.1f%%, 80+ %.1f%%".format(attrs.count { it >= 90 } * 100.0 / maxOf(1, attrs.size), attrs.count { it >= 80 } * 100.0 / maxOf(1, attrs.size)))
            val all = act.flatMap { p -> p.attrs.toList() }
            out.appendLine("$label attributes of everyone active: ${q(all)}")
            out.appendLine("$label starters with 10+ attributes at 90+: ${starters.count { p -> p.attrs.count { it >= 90 } >= 10 }} of ${starters.size}")
        }
        File("build").mkdirs()
        File("build/save-variety.txt").writeText(out.toString())
        println(out)
    }
}
