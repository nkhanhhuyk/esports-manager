package dev.uem.em.comp

import dev.uem.em.core.Dates
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.model.Message
import dev.uem.em.model.World

/**
 * No team plays two series on one day. Every competition draws its own calendar, so a club can be due in two at once: a
 * Challengers club that came through an open qualifier plays at the Masters while its own league's playoffs go on. The
 * less important series moves to the first day both clubs are free; its stage waits for it like for any other match.
 */
object Clashes {
    /** A series being played live never moves; then world championships, internationals, leagues, lower leagues and qualifiers, development circuits. */
    private fun weight(w: World, f: Fixture): Int {
        if (w.live?.fixtureId == f.id) return Int.MAX_VALUE
        val c = w.comps[f.compId]
        if (c.circuit.isNotBlank()) return c.prestige
        return c.prestige + 1000 * when (c.tier) { CompTier.WORLDS -> 4; CompTier.INTERNATIONAL -> 3; CompTier.LEAGUE, CompTier.CUSTOM -> 2; CompTier.CHALLENGER -> 1 }
    }

    /** Settles the series due on [day]; how many moved. */
    fun settle(w: World, day: Int): Int {
        val ids = w.schedule[day] ?: return 0
        val due = ids.map { w.fixtures[it] }.filter { !it.done }
        val on = HashMap<Int, Fixture>(due.size * 4)
        if (due.none { f -> val a = on.put(f.a, f) != null; val b = on.put(f.b, f) != null; a || b }) return 0
        on.clear()
        var moved = 0
        for (f in due.sortedWith(compareByDescending<Fixture> { weight(w, it) }.thenBy { it.id })) {
            val other = on[f.a] ?: on[f.b]
            if (other == null) { on[f.a] = f; on[f.b] = f; continue }
            fun taken(d: Int) = w.schedule[d].orEmpty().any { id -> w.fixtures[id].let { !it.done && (it.a == f.a || it.b == f.a || it.a == f.b || it.b == f.b) } }
            var to = day + 1
            while (to < day + 60 && taken(to)) to++
            ids.remove(f.id)
            f.day = to
            w.schedule.getOrPut(to) { ArrayList() }.add(f.id)
            moved++
            if (w.isUserTeam(f.a) || w.isUserTeam(f.b)) {
                val busy = w.teams[if (f.a == other.a || f.a == other.b) f.a else f.b]
                val c = w.comps[f.compId]
                w.inbox.add(Message(w.day, c.short, "Match moved to ${Dates.format(to)}",
                    "${w.teams[f.a].name} v ${w.teams[f.b].name} (${c.name}) is played on ${Dates.format(to)} instead of ${Dates.format(day)}: ${busy.name} play in ${w.comps[other.compId].name} that day."))
            }
        }
        return moved
    }
}
