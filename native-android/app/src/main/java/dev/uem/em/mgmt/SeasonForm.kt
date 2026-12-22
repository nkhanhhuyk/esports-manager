package dev.uem.em.mgmt

import dev.uem.em.game.BoxStore
import dev.uem.em.model.*

object SeasonForm {
    data class Point(val day: Int, val fixture: Int, val game: Int, val rating: Double, val win: Boolean)
    fun points(r: MatchRecord, player: Int): List<Point> = r.games.mapIndexedNotNull { i, game ->
        val line = game.lines.firstOrNull { it.playerId == player } ?: return@mapIndexedNotNull null
        Point(r.day, r.fixtureId, i + 1, line.rating, line.team == game.winner)
    }

    fun read(w: World, p: Player): List<Point> {
        val teams = p.stats.ofSeason(w.season).map { it.teamId }.toSet()
        if (teams.isEmpty()) return emptyList()
        // Read each weekly page together. Keep only chart values, never a second set of box scores.
        val fixtures = w.fixtures.filter { it.done && (it.a in teams || it.b in teams) &&
            w.comps.getOrNull(it.compId)?.season == w.season }.sortedBy { it.page }
        return fixtures.flatMap { f -> BoxStore.get(w, f.id)?.let { points(it, p.id) }.orEmpty() }
            .sortedWith(compareBy({ it.day }, { it.fixture }, { it.game }))
    }
}
