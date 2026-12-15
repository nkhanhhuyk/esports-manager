package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.data.NameBank
import dev.uem.em.model.Message
import dev.uem.em.model.World

/**
 * The game's players and staff are men (the owner's choice, 15 Dec 2026). New worlds make men's names only
 * ([NameBank.FEMALE]), fictional players get men's portraits (`ui.ArtPool.face`) and no VALORANT Game Changers circuit
 * runs ([Circuits.GAME_CHANGERS]).
 *
 * [migrate] brings an older save in line, once: fictional players and staff whose given name is a woman's get a man's
 * name of the same country and name pool ([NameBank.maleOf]); their handles, careers, stats and honours stay. Staff who
 * are former players take their player's new name. Game Changers events not yet started are cancelled and its clubs
 * fold once their last event is over ([Circuits.windDownGameChangers]). Real people keep their names. Old news items
 * keep the text they were written with.
 */
object MaleOnly {
    private const val LEVEL = 1

    fun migrate(w: World) {
        if (w.maleFix >= LEVEL) return
        // Without the name bank (data not loaded) nothing can be told apart: try again on the next load.
        if (!NameBank.loaded) return
        w.maleFix = LEVEL
        val renamed = HashMap<Int, Pair<String, String>>()
        for (p in w.players) {
            if (p.real || NameBank.origin(p.nat, p.first, p.last)?.female != true) continue
            val n = NameBank.maleOf(Rng.derive(w.seed, "male", p.id), p.nat, p.first, p.last) ?: continue
            p.first = n.first; p.last = n.second
            renamed[p.id] = n
        }
        var staff = 0
        for (s in w.staff) {
            val pl = w.players.getOrNull(s.playerId)
            if (pl != null) {
                // A former player: the same person, the same (new) name.
                val n = renamed[pl.id] ?: continue
                if (s.first != n.first || s.last != n.second) { s.first = n.first; s.last = n.second; staff++ }
                continue
            }
            if (s.real || NameBank.origin(s.nat, s.first, s.last)?.female != true) continue
            val n = NameBank.maleOf(Rng.derive(w.seed, "male-staff", s.id), s.nat, s.first, s.last) ?: continue
            s.first = n.first; s.last = n.second; staff++
        }
        var cancelled = 0
        for (c in w.comps) if (c.circuit == Circuits.GC && c.status == 0) {
            c.status = 2
            if (!c.name.endsWith("(cancelled)")) c.name += " (cancelled)"
            cancelled++
        }
        val gcClubs = w.teams.count { it.active && it.kind == Circuits.GC }
        Circuits.windDownGameChangers(w)
        if (renamed.isEmpty() && staff == 0 && cancelled == 0 && gcClubs == 0) return
        val lines = ArrayList<String>()
        if (renamed.isNotEmpty() || staff > 0) lines.add("${renamed.size} fictional players and $staff staff members with women's names now have men's names of the same country; their in-game names, careers, stats and honours are unchanged.")
        if (cancelled > 0 || gcClubs > 0) lines.add("The VALORANT Game Changers circuit has ended: $cancelled events that had not started are cancelled, and its clubs fold once their last event is over (their players are free to join any club).")
        lines.add("Real players and staff keep their real names.")
        w.inbox.add(Message(w.day, "Game", "Players and staff are men only", lines.joinToString(" ")))
    }
}
