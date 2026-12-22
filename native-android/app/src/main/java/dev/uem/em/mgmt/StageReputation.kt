package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.model.*

/** In-save results only. The same event cannot count in both columns. */
class StageReputation {
    class Record {
        var events = 0
        var wins = 0
        var finals = 0
        var points = 0
        fun add(place: Int, prestige: Int) {
            events++
            if (place == 0) wins++
            if (place < 2) finals++
            val weight = when (place) { 0 -> 100; 1 -> 60; in 2..3 -> 30; else -> 5 }
            points += (weight * prestige.coerceIn(1,100) + 50) / 100
        }
    }
    val domestic = Record()
    val international = Record()

    companion object {
        fun read(w: World, team: Int = -1, player: Int = -1, coach: Int = -1): StageReputation {
            val result = StageReputation()
            val jobs = w.staff.getOrNull(coach)?.spells.orEmpty().filter { it.role in Staffing.COACHING }
            val last = HashMap<Int,Int>()
            if (coach >= 0) {
                val clubs = jobs.map { it.teamId }.toSet()
                for (f in w.fixtures) if (f.done && (f.a in clubs || f.b in clubs))
                    last[f.compId] = maxOf(last[f.compId] ?: 0, f.day)
            }
            for (c in w.comps) {
                if (!Milestones.counts(c) || c.placements.isEmpty() || Season.isEncQualifier(c)) continue
                val record = when (c.tier) {
                    CompTier.LEAGUE -> result.domestic
                    CompTier.WORLDS, CompTier.INTERNATIONAL -> result.international
                    else -> continue
                }
                val club = when {
                    team >= 0 -> team
                    player >= 0 -> c.pstats[player]?.takeIf { it.gp > 0 }?.teamId ?: continue
                    else -> {
                        val day = last[c.id] ?: c.startDay
                        jobs.firstOrNull { it.from <= day && (it.to < 0 || it.to >= day) &&
                            it.teamId in c.placements }?.teamId ?: continue
                    }
                }
                val place = c.placements.indexOf(club)
                if (place >= 0) record.add(place,c.prestige)
            }
            return result
        }
    }
}
