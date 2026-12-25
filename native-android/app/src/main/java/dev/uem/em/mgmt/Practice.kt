package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.*
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable

@Serializable
class SessionBooking(val day: Int, val opponent: Int, val goal: String, val book: Playbook?)

object Practice {
    val goals = listOf("Lineup chemistry","Private draft","Style rehearsal","Map practice")
    fun dates(w: World) = (w.day+1..w.day+28).filter { Dates.dow(it) == 1 }
    fun partner(a: Team,b: Team) = a.id != b.id && a.titleId == b.titleId && a.active && b.active &&
        a.nationalOf.isEmpty() && b.nationalOf.isEmpty() && a.orgId != b.orgId

    fun book(w: World, a: Team, b: Team, day: Int, goal: String, system: Playbook?): Boolean {
        if (!w.isUserTeam(a.id) || !partner(a,b) || day !in dates(w) || goal !in goals ||
            a.practice.any { it.day == day } || b.practice.any { it.day == day } ||
            w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().any { id ->
                w.teams[id].practice.any { it.day == day && it.opponent == b.id }
            }) return false
        if (system != null && system !in a.playbooks) return false
        if (goal == goals[1] && system?.board?.priority.isNullOrEmpty()) return false
        if (goal == goals[2] && system?.style.isNullOrEmpty()) return false
        if (goal == goals[3] && system?.map.isNullOrEmpty()) return false
        a.practice = (a.practice + SessionBooking(day,b.id,goal,system)).sortedBy { it.day }
        return true
    }

    /** Books one thing for a block with the regular starters (see [StageCheck]): a pick, a map or a strategy. */
    fun rehearse(w: World, a: Team, b: Team, day: Int, kind: String, key: String): Boolean {
        val pick = kind == StageCheck.PICK
        if (!w.isUserTeam(a.id) || !partner(a,b) || day !in dates(w) || key.isBlank() || a.practice.any { it.day == day } || b.practice.any { it.day == day }) return false
        val plan = Playbook(0, a.lineup.toList(), "", if (kind == StageCheck.STYLE) key else "", if (kind == StageCheck.MAP) key else "", if (pick) DraftBoard(priority = key) else null)
        a.practice = (a.practice + SessionBooking(day, b.id, goals[if (pick) 1 else if (kind == StageCheck.STYLE) 2 else 3], plan)).sortedBy { it.day }
        return true
    }

    /** Whether a block for a pick, a map or a strategy is in the calendar. */
    fun booked(a: Team, kind: String, key: String) = a.practice.any { s -> when (s.goal) { goals[1] -> kind == StageCheck.PICK && s.book?.board?.priority == key; goals[2] -> kind == StageCheck.STYLE && s.book?.style == key; goals[3] -> kind == StageCheck.MAP && s.book?.map == key; else -> false } }

    fun ready(w: World, team: Team, ids: List<Int>) = ids.size == Catalogue.get(team.titleId).teamSize &&
        ids.distinct().size == ids.size && ids.all { it in team.roster && Subs.canPlay(w,null,team,w.players[it]) }

    fun consume(w: World, a: Team): SessionBooking? {
        val session = a.practice.firstOrNull { it.day == w.day }
        if (a.practice.any { it.day <= w.day }) a.practice = a.practice.filter { it.day > w.day }
        if (session == null || !w.isUserTeam(a.id)) return null
        val b = w.teams.getOrNull(session.opponent) ?: return null
        val ids = session.book?.starters ?: a.lineup
        val mapOk = session.goal != goals[3] || Catalogue.get(a.titleId).maps.any { it.id == session.book?.map }
        if (partner(a,b) && mapOk && ready(w,a,ids) && ready(w,b,b.lineup)) return session
        w.news.add(News(w.day,"Practice cancelled","The booked teams, starters or map are no longer available.",listOf(a.id,b.id)))
        return null
    }
}
