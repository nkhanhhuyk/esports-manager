package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.Player
import dev.uem.em.model.SquadArchive
import dev.uem.em.model.World

/** Read-only history for one player. A role id belongs to a particular game, even on the day they switch. */
internal class CareerPositions(private val w: World, private val p: Player) {
    companion object {
        /** [at] for a single question, without reading the whole career: the position [p] had in a game on a day (also in one they left since). */
        fun on(w: World, p: Player, titleId: String, day: Int): String? {
            val path = p.path
            var last: String? = null; var lastDay = Int.MIN_VALUE
            var first: String? = null; var firstDay = Int.MAX_VALUE
            if (path != null) for (m in path.moves) {
                if ((w.teams.getOrNull(m.team)?.titleId ?: GameChanges.gameOn(p, m.day)) != titleId) continue
                if (m.day in lastDay..day) { last = m.new; lastDay = m.day }
                if (m.day < firstDay) { first = m.old; firstDay = m.day }
            }
            val switch = path?.gameChange
            return last ?: first ?: when (titleId) {
                switch?.from -> switch?.roles?.firstOrNull()
                switch?.to -> switch?.role
                p.titleId -> switch?.role ?: p.roles.firstOrNull()
                else -> null
            }
        }
    }

    private val switch = p.path?.gameChange
    private val changes = p.path?.moves.orEmpty().sortedBy { it.day }

    fun game(teamId: Int, day: Int): String = w.teams.getOrNull(teamId)?.titleId
        ?: GameChanges.gameOn(p, day)

    private val byGame = changes.groupBy { game(it.team, it.day) }

    fun at(titleId: String, day: Int): String? {
        val moves = byGame[titleId].orEmpty()
        return moves.lastOrNull { it.day <= day }?.new ?: moves.firstOrNull()?.old ?: when (titleId) {
            switch?.from -> switch?.roles?.firstOrNull()
            switch?.to -> switch?.role
            p.titleId -> switch?.role ?: p.roles.firstOrNull()
            else -> null
        }
    }

    class Event(val row: CareerRows.Row, val title: String, val roles: List<String?>, val changed: Boolean)
    val events = (CareerRows.of(w, p).map { row ->
        val title = game(row.teamId, row.day)
        Event(row, title, listOf(at(title, row.day)), false)
    } + changes.map {
        Event(CareerRows.Row(Dates.year(it.day), it.day, it.team, "position change"),
            game(it.team, it.day), listOf(it.old, it.new), true)
    }).sortedBy { it.row.day }

    /** A renewal continues the same stint. A loan, return or role change starts another one. */
    class Stint(val team: Int, val start: Int, val end: Int?, val role: String?)
    val stints = buildList {
        var team = -1
        var start = 0
        fun finish(day: Int?) {
            if (team !in w.teams.indices) return
            val title = game(team, start)
            var since = start
            var role = at(title, start)
            for (change in byGame[title].orEmpty()) {
                if (change.team != team || change.day <= start || (day != null && change.day >= day)) continue
                add(Stint(team, since, change.day, role))
                since = change.day
                role = change.new
            }
            add(Stint(team, since, day, role))
        }
        for (entry in p.career.sortedBy { it.day }) {
            val next = when {
                entry.type.startsWith("released") || entry.type == "contract ended" || entry.type == "retired" -> -1
                else -> entry.teamId
            }
            // Transfers can name both teams in order on the same day. Don't create a stint for the outgoing row.
            if (next == team) continue
            finish(entry.day)
            start = entry.day
            team = next
        }
        // No inferred end date or "Present" for an incomplete old record.
        if (!p.retired && team == p.teamId) finish(null)
    }

    /** The seasons at a club, for its line in a player's career: those with games there, and those between them spent there without a game (so a gap is a time elsewhere). */
    fun seasonsAt(team: Int, played: Collection<Int>): List<Int> {
        val from = played.minOrNull() ?: return emptyList(); val to = played.max()
        return (from..to).filter { y -> y in played || Dates.day(y, 7, 1).let { mid -> stints.any { it.team == team && it.start <= mid && (it.end == null || it.end > mid) } } }
    }

    /** Club positions during the seasons with appearances. Avoid counting a change made after leaving that club. */
    fun roles(title: String, team: Int, seasons: List<Int>, squads: Map<Pair<Int, Int>, List<String>>): List<String> = buildList {
        for (season in seasons) {
            val selected = squads[team to season].orEmpty()
            if (selected.isNotEmpty()) {
                addAll(selected)
                continue
            }
            val jan = Dates.day(season, 1, 1)
            val next = Dates.day(season + 1, 1, 1)
            val recorded = stints.filter { it.team == team && it.start < next && (it.end == null || it.end > jan) }
            if (recorded.isNotEmpty()) {
                recorded.mapNotNullTo(this) { it.role }
            } else {
                // An all-star team or stand-in has no contract. Only the main position(s) that season are known.
                at(title, jan)?.let { add(it) }
                for (change in byGame[title].orEmpty()) if (change.day > jan && change.day < next) add(change.new)
            }
        }
    }.distinct()

    /** The national side may have selected them out of position. Read packed squads on the report worker only. */
    fun squadRoles(): Map<Pair<Int, Int>, List<String>> {
        val out = mutableMapOf<Pair<Int, Int>, List<String>>()
        for (line in p.stats) {
            if (w.teams.getOrNull(line.teamId)?.nationalOf.isNullOrEmpty()) continue
            val key = line.teamId to line.season
            if (key in out) continue
            out[key] = SquadArchive.of(w, line.teamId, line.season).mapNotNull { pick ->
                pick.roles.getOrNull(pick.players.indexOf(p.id))
            }.distinct()
        }
        return out
    }
}
