package dev.uem.em.comp

import dev.uem.em.model.Competition
import dev.uem.em.model.World

/** Snapshot of the review inputs. No random draws, pending format application or world writes. */
object RegionReport {
    data class Row(val league: Int, val link: Int, val results: Pair<Double,Int>?, val strength: Double,
        val prestige: Double, val score: Double, val places: List<Int>, val bonuses: List<Int>,
        val finishes: List<Pair<Int, Int>>,
        /** League coefficient (Coefficients): points two seasons ago, last season, this season so far; the two-year
         *  coefficient this season's places came from, and next season's as it stands. */
        val prev: Double? = null, val last: Double? = null, val live: Double = 0.0, val coef: Double = 0.0, val nextCoef: Double = 0.0,
        /** Places next season if the coefficient stood as it does now (evolving games). */
        val next: List<Int> = emptyList(), val seedScore: Double = 0.0)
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
            "points" -> p[1].removePrefix("L").toIntOrNull()
            else -> null
        }
        if (league == id) p[if (p[0] == "invite") 3 else 2].toIntOrNull() ?: 0 else 0
    }

    /** The events that pages list, in the season's order: the three internationals and the championship of the leagues without a place at the last (see [Wildcard]). */
    val EVENTS = Formats.KEYS + Wildcard.KEY
    private const val WORLDS = 2

    /**
     * Each league's places at the season's internationals (First Stand, MSI, world championship; the last with the extra places its clubs won at the first
     * two; and the Wildcard Championship, in the seasons that have one) and its coefficient then.
     */
    data class Places(val league: Int, val coef: Double, val places: List<Int>)

    fun places(w: World, title: String, season: Int): List<Places> {
        val leagues = Coefficients.field(w, title)
        if (leagues.isEmpty()) return emptyList()
        val evolving = Formats.applies(title) && leagues.count { it.tier == 1 } >= 2
        val events = Formats.KEYS.map { key -> w.comps.firstOrNull { it.season == season && it.defKey == "$title:$key" } }
        val current = if (evolving && season == w.season) Formats.KEYS.map { Coefficients.actual(w, title, it, leagues, season) } else null
        val bonus = events.last()?.let { Season.bonusLeagues(w, it) }.orEmpty()
        val wild = if (Wildcard.of(w, title, season) == null) null else Wildcard.seats(w, title, season)
        return leagues.mapIndexed { i, l ->
            Places(l.id, Coefficients.coefficient(w, title, l.id, season), Formats.KEYS.mapIndexed { k, key ->
                (w.formats[title]?.seats?.get("$season:$key:${l.id}") ?: current?.get(k)?.get(i) ?: fixed(w, events[k], l.id)) +
                    (if (k == WORLDS) bonus.count { it == l.id } else 0)
            } + listOfNotNull(wild?.let { it[l.id] ?: 0 }))
        }.sortedWith(compareByDescending<Places> { it.coef }.thenByDescending { it.places.sum() })
    }

    fun read(w: World, title: String): Report {
        val leagues = Coefficients.field(w, title)
        val perf = Formats.performance(w, title, w.season - 1, w.season)
        val parts = mutableMapOf<Int, Pair<Double, Double>>()
        val scores = Formats.standing(w, title, leagues, perf) { id, strength, prestige -> parts[id] = strength to prestige }
        val comps = w.comps.filter { it.titleId == title && it.season >= w.season - 1 && it.season <= w.season }
        val events = Formats.KEYS.map { key -> comps.firstOrNull { it.season == w.season && it.defKey == "$title:$key" } }
        val worlds = events.last()
        val wild = Wildcard.of(w, title, w.season)
        val wildSeats = Wildcard.seats(w, title, w.season)
        val bonus = worlds?.let { Season.bonusLeagues(w, it) }.orEmpty()
        val evolving = Formats.applies(title) && leagues.count { it.tier == 1 } >= 2
        val moves = mutableListOf<Move>()
        val seeds = Formats.KEYS.mapIndexed { k, key ->
            if (!evolving) return@mapIndexed IntArray(leagues.size) { fixed(w, events[k], leagues[it].id) }
            val s = Coefficients.actual(w, title, key, leagues, w.season)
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
        // Next season's places on the coefficient as it stands now (this season so far and last season).
        val progress = Coefficients.live(w, title)
        val nextScores = if (evolving) Coefficients.nextScores(w, title, leagues, progress) else null
        val next = Formats.KEYS.mapIndexed { k, key ->
            if (nextScores == null) return@mapIndexed IntArray(0)
            val total = seeds[k].sum()
            if (progress.values.none { it > 0 } && !Coefficients.hasResults(w, title, w.season + 1)) seeds[k]
            else Coefficients.share(w, leagues, nextScores, total) { Formats.cap(key, it) }.let { if (k == WORLDS) Wildcard.seat(it, leagues, nextScores, Wildcard.promoted(w, title, w.season)) else it }
        }.let { n ->
            // And the Wildcard Championship's, for the leagues those places leave out.
            if (nextScores == null) n
            else n + Wildcard.places(w, leagues, nextScores, leagues.indices.filter { n[WORLDS].getOrElse(it) { 0 } > 0 }.mapTo(HashSet()) { leagues[it].id })
        }
        val rows = leagues.mapIndexed { i, l ->
            val link = comps.filter { it.leagueId == l.id && it.split > 0 }.maxWithOrNull(
                compareBy({ it.season }, { it.status > 0 }, { it.startDay }))?.id ?: -1
            val finishes = comps.filter { it.done && it.defKey.removePrefix("$title:") in EVENTS }
                .mapNotNull { c -> c.placements.indexOfFirst { Coefficients.origin(w, c, it) == l.id }
                    .takeIf { it >= 0 }?.let { c.id to it + 1 } }
            val (strength, prestige) = parts.getValue(l.id)
            val extras = events.take(2).filterNotNull().filter { worlds != null && l.id in Season.bonusLeagues(w, worlds, it.id) }
            val live = progress[l.id] ?: 0.0
            val last = Coefficients.points(w, title, l.id, w.season - 1)
            Row(l.id, link, perf[l.id], strength, prestige, scores.getValue(l.id),
                seeds.mapIndexed { k, s -> s[i] + if (k == WORLDS) bonus.count { it == l.id } else 0 } + (wildSeats[l.id]?.takeIf { wild != null } ?: 0),
                extras.map { it.id }, finishes,
                Coefficients.points(w, title, l.id, w.season - 2), last, live,
                Coefficients.coefficient(w, title, l.id, w.season), (last ?: 0.0) + live,
                next.map { it.getOrElse(i) { 0 } }.takeIf { nextScores != null } ?: emptyList(), nextScores?.get(i) ?: 0.0)
        }.sortedWith(compareByDescending<Row> { it.coef }.thenByDescending { it.score })
        return Report(rows, (events + wild).map { it?.id ?: -1 }, moves)
    }
}
