package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.*

/** Derived from visible career results. No hidden ability, potential or negotiation effects. */
internal object Reputation {
    fun labels(w: World, p: Player): List<String> = buildList {
        val games=p.stats.totalGames()
        val mvps=p.stats.sumOf { it.mvps }
        val years=Milestones.clubSeasons(w,p).values.maxOfOrNull { it.size } ?: 0
        if (!p.retired && Dates.ageAt(p.birth,w.day) <= 21 && games >= 10 && mvps >= 2)
            add("Rising Star · $mvps series MVPs")
        if (games >= 300 || p.stats.filter { it.gp > 0 }.map { it.season }.distinct().size >= 6)
            add("Veteran · $games games")
        if (years >= 5) add("Club Legend · $years seasons at one club")
        var finals=0
        for (c in w.comps) {
            if (!c.done || c.defKey.endsWith(":playin") || p.id !in c.pstats) continue
            if (ChampionshipMemory.final(w,c)?.mvp == p.id) finals++
        }
        if (finals >= 2) add("Big Game Player · $finals finals MVPs")
    }
}
