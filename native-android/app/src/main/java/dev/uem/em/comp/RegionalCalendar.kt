package dev.uem.em.comp

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.model.League
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.World

/**
 * The leagues' opening days and the transfer windows. The season follows the calendar year (24 Dec 2026): contracts end on
 * 31 December, and nobody joins or leaves a club before 1 January. The winter window lasts from that day to the day before the
 * league's first match of split 1; the summer window is all of June. The buyer's window counts.
 */
object RegionalCalendar {
    /** A league whose split 1 begins later than this many days into the year closes its window with the game's first event. */
    private const val LATE = 24
    /** Before the calendar is out: split 1 begins in the second week of January. */
    private const val USUAL = 8

    /** Leagues open their season in three groups, up to two days apart. */
    fun offset(title:String,region:String):Int {
        val area=when(if(region in listOf("NA","KR","CN","EU","BR","SA","OCE")) region else GameData.regions[region]?.macro ?: region) {
            "EU","Europe","EMEA","CIS","CN" -> 1
            "NA","SA","Americas","BR","LATAM","OCE","Oceania" -> 2
            else -> 0
        }
        val game=when(title) {
            "mlbb","hok","valorant" -> 1
            "cs2","dota2","wildrift" -> 2
            else -> 0
        }
        return (area+game)%3
    }

    /** The first match days of a season: by league and by game. [last]: the last league to begin. */
    class Days internal constructor(internal val season: Int, internal val comps: Int, internal val leagues: Map<Int, Int>, internal val games: Map<String, Int>, internal val last: Int)

    private fun days(w: World): Days {
        w.openings?.takeIf { it.season == w.season && it.comps == w.comps.size }?.let { return it }
        val start = Dates.day(w.season, 1, 1)
        val leagues = HashMap<Int, Int>(); val games = HashMap<String, Int>()
        for (i in w.comps.indices.reversed()) {
            val c = w.comps[i]
            if (c.season < w.season - 1) break
            if (c.season != w.season || c.customId >= 0 || c.circuit.isNotBlank()) continue
            val first = c.stages.firstOrNull() ?: continue
            var day = first.startDay
            if (first.type == StageType.RR || first.type == StageType.DRR) { var n = 0; while (Dates.dow(day) !in first.dows && n++ < 7) day++ }
            if (day < start) continue
            if (c.leagueId >= 0) leagues.merge(c.leagueId, day, ::minOf)
            games.merge(c.titleId, day, ::minOf)
        }
        return Days(w.season, w.comps.size, leagues, games, (leagues.values + games.values).filter { it <= start + LATE }.maxOrNull() ?: (start + USUAL)).also { w.openings = it }
    }

    /** The last day of the winter window for a league's clubs ([leagueId] below 0: a club without a league). */
    fun winterEnds(w: World, titleId: String, leagueId: Int): Int {
        val d = days(w); val start = Dates.day(w.season, 1, 1)
        val first = d.leagues[leagueId]?.takeIf { it <= start + LATE } ?: d.games[titleId]?.takeIf { it <= start + LATE } ?: (start + USUAL)
        return maxOf(first - 1, start + 4)
    }

    /** The last day of the window in [day]'s month for a club, or -1 when that month has none. */
    fun closes(w: World, team: Team, day: Int = w.day): Int = when (Dates.month(day)) {
        1 -> winterEnds(w, team.titleId, team.leagueId)
        6 -> Dates.day(Dates.year(day), 6, 30)
        else -> -1
    }

    fun open(w: World, team: Team): Boolean = w.day <= closes(w, team)

    /** The day the last league's window closes (-1: no window this month). */
    fun lastDay(w: World): Int = when (Dates.month(w.day)) {
        1 -> maxOf(days(w).last - 1, Dates.day(w.season, 1, 5))
        6 -> Dates.day(Dates.year(w.day), 6, 30)
        else -> -1
    }
    fun open(w: World): Boolean = w.day <= lastDay(w)

    /** A league's two windows this season. */
    fun dates(w: World, league: League): String = "1 – ${Dates.short(winterEnds(w, league.titleId, league.id))} · 1 – 30 Jun"
}
