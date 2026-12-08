package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Test

class LeagueCoverProbeTest {
    @Test
    fun probe() {
        if (System.getenv("UEM_COVER") == null) return
        TestData.init(); BoxStore.clear()
        val titles = listOf("lol", "valorant", "mlbb", "hok", "wildrift", "cs2", "dota2")
        val w = WorldGen.create(TestData.source, "cover", "C", Dates.day(2026, 11, 21), titles = titles)
        val sb = StringBuilder("players ${w.players.size}, teams ${w.teams.size}, dev teams ${w.teams.count { it.kind.isNotEmpty() }}\n")
        for (t in titles) {
            val ls = w.leagues.filter { it.titleId == t && it.until == 0 }
            sb.appendLine("$t: " + ls.joinToString { "${it.short}[${it.tier}${if (it.academy) "a" else ""}:${it.region}]" })
            val exact = ls.filter { !it.academy }.flatMap { l -> if ('-' in l.region) emptyList() else listOf(l.region) }.toSet()
            val subs = ls.filter { !it.academy && '-' in it.region }.flatMap { GameData.expand(it.region) }.toSet()
            val uncovered = GameData.countries.values.filter { it.region !in exact && it.continent != "Antarctica" }
            sb.appendLine("   exact regions $exact; in multi-region leagues $subs; countries without an own-region league: ${uncovered.size} (weight>=1: ${uncovered.count { it.weight >= 1 }}) by continent ${uncovered.groupBy { it.continent }.mapValues { it.value.size }}")
        }
        println(sb)
    }
}
