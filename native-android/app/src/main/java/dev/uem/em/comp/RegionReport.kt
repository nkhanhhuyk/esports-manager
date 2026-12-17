package dev.uem.em.comp

import dev.uem.em.model.Competition
import dev.uem.em.model.World

/** Snapshot of the review inputs. No random draws, pending format application or world writes. */
object RegionReport {
    data class Row(val league: Int, val link: Int, val results: Pair<Double,Int>?, val strength: Double,
        val prestige: Double, val score: Double, val places: List<Int>, val bonuses: List<Int>,
        val finishes: List<Pair<Int, Int>>)
    data class Move(val event: Int, val from: Int, val to: Int, val gap: Double)
    data class Report(val rows: List<Row>, val events: List<Int>, val moves: List<Move>)

    // Fixed calendars count guaranteed regional entries. A shared qualifier or global invitation
    // cannot be assigned to a region in advance.
    private fun fixed(w: World, event: Competition?, id: Int): Int = event?.entrants.orEmpty().sumOf { rule ->
        val p = rule.split(':')
        val source = w.comps.getOrNull(p.getOrNull(1)?.toIntOrNull() ?: -1)
        val league = when (p.first()) {
            "top", "qual" -> source?.defKey?.substringAfterLast(":L", "")?.toIntOrNull() ?: source?.leagueId
            "invite" -> p.getOrNull(2)?.removePrefix("L")?.toIntOrNull()
            "circuit" -> p[1].toIntOrNull()
            else -> null
        }
        if (league == id) p[if (p[0] == "invite") 3 else 2].toIntOrNull() ?: 0 else 0
    }

    fun read(w: World, title: String): Report {
        val leagues = Formats.tier1(w, title)
        val perf = Formats.performance(w, title, w.season - 1, w.season)
        val parts = mutableMapOf<Int, Pair<Double, Double>>()
        val scores = Formats.standing(w, title, leagues, perf) { id, strength, prestige -> parts[id] = strength to prestige }
        val comps = w.comps.filter { it.titleId == title && it.season >= w.season - 1 && it.season <= w.season }
        val events = Formats.KEYS.map { key -> comps.firstOrNull { it.season == w.season && it.defKey == "$title:$key" } }
        val worlds = events.last()
        val bonus = worlds?.let { Season.bonusLeagues(w, it) }.orEmpty()
        val evolving = Formats.applies(title) && leagues.size >= 2
        val moves = mutableListOf<Move>()
        val seeds = Formats.KEYS.mapIndexed { k, key ->
            if (!evolving) return@mapIndexed IntArray(leagues.size) { fixed(w, events[k], leagues[it].id) }
            val s = Formats.seeds(w, title, key, leagues)
            // Same eligibility and largest gap as Formats.change("seeds"), plus the closest near miss.
            var best: Move? = null
            for ((a, gain) in leagues.withIndex()) for ((b, lose) in leagues.withIndex()) {
                if (a == b || s[a] > s[b] || s[a] >= Formats.cap(key, gain) || s[b] <= 1) continue
                if ((perf[gain.id]?.second ?: 0) < 2 || (perf[lose.id]?.second ?: 0) < 2) continue
                val gap = scores.getValue(gain.id) - scores.getValue(lose.id)
                if (gap > (best?.gap ?: 0.0)) best = Move(k, b, a, gap)
            }
            best?.let { m ->
                if (Formats.isFair(s.copyOf().also { it[m.to]++; it[m.from]-- }))
                    moves.add(m.copy(from = leagues[m.from].id, to = leagues[m.to].id))
            }
            s
        }
        val rows = leagues.mapIndexed { i, l ->
            val link = comps.filter { it.leagueId == l.id && it.split > 0 }.maxWithOrNull(
                compareBy({ it.season }, { it.status > 0 }, { it.startDay }))?.id ?: -1
            val finishes = comps.filter { it.done && it.defKey.removePrefix("$title:") in Formats.KEYS }
                .mapNotNull { c -> c.placements.indexOfFirst { w.teams[it].leagueId == l.id }
                    .takeIf { it >= 0 }?.let { c.id to it + 1 } }
            val (strength, prestige) = parts.getValue(l.id)
            val extras = events.take(2).filterNotNull().filter { worlds != null && l.id in Season.bonusLeagues(w, worlds, it.id) }
            Row(l.id, link, perf[l.id], strength, prestige, scores.getValue(l.id),
                seeds.mapIndexed { k, s -> s[i] + if (k == 2) bonus.count { it == l.id } else 0 },
                extras.map { it.id }, finishes)
        }.sortedByDescending { it.score }
        return Report(rows, events.map { it?.id ?: -1 }, moves)
    }
}
