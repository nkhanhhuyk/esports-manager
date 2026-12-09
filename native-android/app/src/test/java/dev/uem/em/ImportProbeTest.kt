package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Imports
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_IMPORT_PROBE=1`): how many clubs start a new world over their league's import limit (real rosters are
 * counted by nationality), by game and league.
 */
class ImportProbeTest {
    @Test
    fun clubsOverTheLimitAtTheStart() {
        Assume.assumeTrue(System.getenv("UEM_IMPORT_PROBE") != null)
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("import-probe"), "Imports", Dates.day(2026, 11, 21))
        val out = StringBuilder()
        var clubs = 0; var over = 0; var extra = 0
        for (lg in w.leagues) {
            val teams = lg.teamIds.mapNotNull { w.teams.getOrNull(it) }.filter { it.active && it.leagueId == lg.id && it.kind.isEmpty() && it.nationalOf.isEmpty() }
            if (teams.isEmpty()) continue
            val cap = Imports.leagueCap(w, lg)
            if (cap < 0) continue
            clubs += teams.size
            val bad = teams.filter { Imports.over(w, it) > 0 }
            if (bad.isEmpty()) continue
            over += bad.size; extra += bad.sumOf { Imports.over(w, it) }
            out.appendLine("${lg.titleId} ${lg.short} (tier ${lg.tier}${if (lg.academy) ", academy" else ""}, limit $cap): " + bad.joinToString { "${it.short} ${Imports.onRoster(w, it)}" })
        }
        out.insert(0, "season ${w.season}: $over of $clubs clubs in leagues with a limit start over it ($extra imports too many)\n")
        println(out)
        File("build/import-probe.txt").writeText(out.toString())
    }
}
