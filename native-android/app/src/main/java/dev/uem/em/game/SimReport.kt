package dev.uem.em.game

import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.model.CompTier
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * What a simulation brought, in a few lines: made when it starts, read when it is over, for the notification that tells the owner of the phone that it is
 * done (dev.uem.em.SimNotice; the owner, 30 Dec 2026). Results somebody asked not to be told are left out (mgmt.Spoilers).
 */
class SimReport(w: World) {
    private val from = w.day
    private val read = w.inbox.count { !it.read }

    /** The most important lines first: your teams' titles and results, the world champions, what waits for you. */
    fun lines(w: World): List<String> {
        val out = ArrayList<String>()
        val mine = w.teams.filter { it.active && w.isMine(it.id) }
        val over = w.comps.filter { c -> c.done && c.placements.isNotEmpty() && c.stages.maxOfOrNull { s -> s.fixtureIds.maxOfOrNull { w.fixtures[it].day } ?: -1 }?.let { it > from } == true &&
            c.stages.last().fixtureIds.none { dev.uem.em.mgmt.Spoilers.hidden(w, it) } }
        val won = over.filter { c -> mine.any { it.id == c.placements.first() } }
        if (won.isNotEmpty()) out.add("Titles: " + won.sortedByDescending { it.prestige }.take(4).joinToString(", ") { it.name } + if (won.size > 4) " and ${won.size - 4} more" else "")
        val wins = HashMap<Int, Int>(); val losses = HashMap<Int, Int>()
        for (d in from + 1..w.day) for (id in w.schedule[d].orEmpty()) {
            val f = w.fixtures[id]
            if (!f.done || f.scoreA == f.scoreB || dev.uem.em.mgmt.Spoilers.hidden(w, id)) continue
            for (tid in intArrayOf(f.a, f.b)) if (w.isMine(tid)) (if ((f.scoreA > f.scoreB) == (tid == f.a)) wins else losses).merge(tid, 1, Int::plus)
        }
        for (t in mine.filter { (wins[it.id] ?: 0) + (losses[it.id] ?: 0) > 0 }.sortedByDescending { (wins[it.id] ?: 0) + (losses[it.id] ?: 0) }.take(3))
            out.add("${t.short} (${Catalogue.get(t.titleId).short}): ${counted(wins[t.id] ?: 0, "match", "matches")} won, ${losses[t.id] ?: 0} lost")
        val champions = over.filter { it.tier == CompTier.WORLDS }
        if (champions.isNotEmpty()) out.add("World champions: " + champions.takeLast(7).joinToString(", ") { "${w.teams[it.placements.first()].short} (${Catalogue.get(it.titleId).short})" })
        val new = w.inbox.count { !it.read } - read
        if (new > 0 && w.userOrg >= 0) out.add(counted(new, "new message"))
        return out
    }

    /** "1 year", "3 months", "12 days": how much of the career went by. */
    fun span(w: World): String {
        val days = w.day - from
        return when {
            days >= 330 -> counted((days + 35) / 365, "year").let { if (days % 365 in 36..329) "about $it" else it }
            days >= 60 -> "about ${counted((days + 15) / 30, "month")}"
            else -> counted(days, "day")
        }
    }

    companion object {
        /** "48 s", "5 min 31 s", "1 h 12 min". */
        fun took(ms: Long): String {
            val s = (ms + 500) / 1000
            return if (s < 60) "$s s" else if (s < 3600) "${s / 60} min ${s % 60} s" else "${s / 3600} h ${s % 3600 / 60} min"
        }
        fun title(w: World): String = "Simulated to ${Dates.format(w.day)}"
    }
}
