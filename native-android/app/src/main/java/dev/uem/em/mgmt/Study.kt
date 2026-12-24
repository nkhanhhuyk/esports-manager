package dev.uem.em.mgmt

import dev.uem.em.model.*
import kotlinx.serialization.Serializable

@Serializable
class MatchupRead(val opponent: Int, val day: Int, val pick: String, val map: String)

/** Private preparation stays on the practice side. Only official games teach opposing coaches. */
object Study {
    fun rehearse(a: Team, session: SessionBooking, picks: List<String>, style: String) {
        val book = session.book ?: return
        if (session.goal == Practice.goals[1]) {
            val id = book.board?.priority ?: return
            if (id in picks && a.shown.games(id) < .5f) a.surprisePick = id
        }
        if (session.goal == Practice.goals[2] && style.isNotBlank()) a.surpriseStyle = style
    }

    fun bonus(team: Team, picks: Collection<String>, style: String, first: Boolean): Double {
        if (!first) return 0.0
        return (if (team.surprisePick.isNotEmpty() && team.surprisePick in picks) .003 else 0.0) +
            (if (style.isNotEmpty() && style == team.surpriseStyle) .002 else 0.0)
    }

    fun remember(w: World, f: Fixture, games: List<GameRecord>) {
        if (games.isEmpty() || f.a < 0 || f.b < 0) return
        for (side in 0..1) {
            val team = w.teams[if (side == 0) f.a else f.b]
            val other = if (side == 0) f.b else f.a
            if (team.surprisePick.isNotEmpty() && games.any { g -> g.lines.any { it.team == side && it.charId == team.surprisePick } })
                team.surprisePick = ""
            if (team.surpriseStyle.isNotEmpty()) {
                val style = Prep.effective(w,f,side)?.style?.ifEmpty { team.style } ?: team.style
                if (style == team.surpriseStyle) team.surpriseStyle = ""
            }
            if ((team.kind.isNotEmpty() && !AmateurJobs.runs(w, team)) || team.nationalOf.isNotEmpty()) continue
            val losses = games.filter { it.winner != side }
            if (losses.isEmpty()) continue
            val best = losses.asSequence().flatMap { it.lines.asSequence() }
                .filter { it.team != side && it.charId.isNotEmpty() }.maxByOrNull { it.rating }
            val memory = MatchupRead(other,w.day,best?.charId.orEmpty(),losses.last().mapId)
            team.matchups = listOf(memory) + team.matchups.filter { it.opponent != other && w.day-it.day <= 180 }.take(7)
        }
    }

    fun previous(w: World, team: Team, other: Int) =
        team.matchups.firstOrNull { it.opponent == other && w.day-it.day in 0..180 }
}
