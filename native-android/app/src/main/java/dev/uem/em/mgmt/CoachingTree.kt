package dev.uem.em.mgmt

import dev.uem.em.model.*

/** One mentor per career. Older mentors keep the graph acyclic even after job changes. */
object CoachingTree {
    fun teach(w: World) {
        val wins = w.comps.filter { it.season == w.season && Milestones.counts(it) && it.placements.isNotEmpty() }
        if (wins.isEmpty()) return
        val days = wins.associate { it.id to it.startDay }.toMutableMap()
        for (f in w.fixtures) if (f.done && f.day > (days[f.compId] ?: continue)) days[f.compId] = f.day
        for (c in wins) {
            val team = w.teams.getOrNull(c.placements.first()) ?: continue
            val head = ClubProjects.head(w, team) ?: continue
            val day = days.getValue(c.id)
            fun present(s: Staff) = s.spells.any { it.teamId == team.id && it.role == s.role &&
                it.from <= day && (it.to < 0 || it.to >= day) }
            if (!present(head)) continue
            val style = ClubProjects.school(head)
            for (id in team.staffIds) {
                val s = w.staff[id]
                if (s.retired || s.teamId != team.id || s.birth <= head.birth || s.mentorId >= 0 ||
                    s.role !in Staffing.COACHING || s.role == "head-coach" || !present(s) ||
                    s.attrs.size != Staffing.ATTRS.size) continue
                s.mentorId = head.id
                s.coachingSchool = style
                s.attrs[style] = minOf(100, s.attrs[style] + 2)
                Staffing.refresh(s)
            }
        }
    }
}
