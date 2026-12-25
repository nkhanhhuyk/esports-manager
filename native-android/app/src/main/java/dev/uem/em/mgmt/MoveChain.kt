package dev.uem.em.mgmt

import dev.uem.em.core.formatMoney
import dev.uem.em.game.BoxStore
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.Transfer
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Transfer chains (idea NF133, approved 25 Dec 2026): when a leading player changes clubs, who took the place they left, who
 * took the place of that one, and so on, through completed moves only. A replacement who has started there since is told apart
 * from one who is only in the lineup and from one who merely looks like it. The social feed shows it as one post that grows
 * with every move (see mgmt.Social).
 */
object MoveChain {
    /** How sure it is that somebody fills a place: started an official game there since; in the lineup, no game yet; has signed for the position, no more. */
    enum class Proof { PLAYED, LINEUP, LIKELY, OPEN }
    /** One club after a departure. [by]: who fills the position (-1: nobody yet), [from]: their club before (-1: none), [how]: "signed", "loan", "academy", "bench" or "open"; [day]: of that move. */
    class Link(val club: Int, val slot: Int, val gone: Int, val by: Int, val from: Int, val how: String, val day: Int, val fee: Double, val proof: Proof)
    /** The move that began it, and what followed; [last]: the day of the last move in it. */
    class Chain(val player: Int, val from: Int, val to: Int, val day: Int, val fee: Double, val links: List<Link>, val last: Int)

    /** Moves this many days before the first one belong to it as well: clubs sign a replacement before they sell. */
    private const val BEFORE = 21
    private const val BACK = 75
    private const val LONGEST = 5
    private val NOT_MOVES = setOf("loan return", "demoted", "trial")

    private class Moves(w: World) {
        val into = HashMap<Int, MutableList<Transfer>>(); val of = HashMap<Int, MutableList<Transfer>>(); val arrivals = ArrayList<Transfer>()
        init {
            for (i in w.transfers.indices.reversed()) {
                val x = w.transfers[i]; if (x.day < w.day - BACK) break
                of.getOrPut(x.playerId) { ArrayList() }.add(x)
                if (x.toTeam >= 0) { into.getOrPut(x.toTeam) { ArrayList() }.add(x); arrivals.add(x) }
            }
        }
        /** Club and day a player left for the move [x]: a contract that ended before it counts as well. */
        fun left(x: Transfer): Pair<Int, Int>? = if (x.fromTeam >= 0) x.fromTeam to x.day else of[x.playerId]?.firstOrNull { it.day <= x.day && it.fromTeam >= 0 && it.toTeam < 0 }?.let { it.fromTeam to it.day }
    }

    /** The chains whose last move is at most [days] days old, the biggest names first. [teams]: only those that touch one of them. */
    fun recent(w: World, titleId: String?, teams: Set<Int>, days: Int = 14, most: Int = 4): List<Chain> {
        if (w.transfers.isEmpty() || w.transfers.last().day < w.day - days) return emptyList()
        val moves = Moves(w); val out = ArrayList<Pair<Chain, Double>>()
        for (x in moves.arrivals) {
            if (x.kind in NOT_MOVES || x.kind == "promoted" || x.kind == "loan") continue
            val p = w.players[x.playerId]; val to = w.teams[x.toTeam]
            if (titleId != null && to.titleId != titleId || p.teamId != to.id || to.parentId >= 0 || to.kind.isNotEmpty()) continue
            val mine = { id: Int -> w.isUserTeam(id) || id in w.followed }
            val (from, _) = moves.left(x) ?: continue
            if (p.ca < MAJOR && !mine(to.id) && !mine(from)) continue
            val c = follow(w, moves, x) ?: continue
            if (c.last < w.day - days || teams.isNotEmpty() && c.from !in teams && c.to !in teams && c.links.none { it.club in teams }) continue
            out.add(c to p.ca + (if (mine(to.id) || mine(from)) 12.0 else 0.0) + c.links.size * 3)
        }
        // (A move that is a link of another chain is told there.)
        val sorted = out.sortedByDescending { it.second }.map { it.first }; val told = HashSet<Int>(); val kept = ArrayList<Chain>()
        for (c in sorted) { if (kept.size == most) break; if (c.player in told) continue; kept.add(c); for (l in c.links) if (l.by >= 0) told.add(l.by) }
        return kept
    }
    internal const val MAJOR = 75.0

    private fun follow(w: World, moves: Moves, first: Transfer): Chain? {
        val (from, day) = moves.left(first) ?: return null
        if (from == first.toTeam || w.teams[from].orgId == w.teams[first.toTeam].orgId) return null
        val links = ArrayList<Link>(); val seen = hashSetOf(first.toTeam); val used = hashSetOf(first.playerId)
        var club = from; var gone = w.players[first.playerId]; var left = day; var last = first.day
        while (links.size < LONGEST && seen.add(club)) {
            val team = w.teams[club]; if (!team.active) break
            val slot = Catalogue.get(team.titleId).lineup.indexOf(gone.mainRole); if (slot < 0) break
            // (Somebody who only sat on the bench leaves no gap.)
            if (!started(w, team, gone.id, left - 1)) break
            val l = fill(w, moves, team, slot, gone, left, used); links.add(l)
            if (l.by < 0 || l.how == "bench") break
            last = maxOf(last, l.day); used.add(l.by)
            if (l.how != "signed" || l.from < 0) break
            val x = moves.into[club]!!.first { it.playerId == l.by }; val (c, d) = moves.left(x) ?: break
            club = c; gone = w.players[l.by]; left = d
        }
        if (links.isEmpty() || links.all { it.by < 0 } && last > w.day - 7) return null
        return Chain(first.playerId, from, first.toTeam, first.day, first.fee, links, last)
    }

    /** Who has the position of somebody who left on [left]. */
    private fun fill(w: World, moves: Moves, team: Team, slot: Int, gone: Player, left: Int, used: Set<Int>): Link {
        val role = Catalogue.get(team.titleId).lineup[slot]
        val new = moves.into[team.id].orEmpty().filter { x -> x.day >= left - BEFORE && x.playerId !in used && x.kind !in NOT_MOVES && w.players[x.playerId].let { it.teamId == team.id && it.mainRole == role && !it.retired } }
        val holder = team.lineup.getOrElse(slot) { -1 }.takeIf { it >= 0 && it != gone.id }
        fun link(x: Transfer, proof: Proof) = Link(team.id, slot, gone.id, x.playerId, moves.left(x)?.first ?: -1, when (x.kind) { "promoted" -> "academy"; "loan" -> "loan"; else -> "signed" }, x.day, x.fee, proof)
        new.firstOrNull { it.playerId == holder }?.let { x -> return link(x, if (played(w, team, slot, x.playerId, maxOf(left, x.day))) Proof.PLAYED else Proof.LINEUP) }
        // Somebody of the squad or called up from the academy has it; a newcomer for the position is the likely one until then.
        val h = holder?.let { w.players[it] }
        if (h != null && h.callUpFrom >= 0) return Link(team.id, slot, gone.id, h.id, h.callUpFrom, "academy", left, 0.0, if (played(w, team, slot, h.id, left)) Proof.PLAYED else Proof.LINEUP)
        if (h != null && played(w, team, slot, h.id, left)) return Link(team.id, slot, gone.id, h.id, -1, "bench", left, 0.0, Proof.PLAYED)
        new.maxByOrNull { w.players[it.playerId].ca }?.let { return link(it, Proof.LIKELY) }
        if (h != null) return Link(team.id, slot, gone.id, h.id, -1, "bench", left, 0.0, Proof.LINEUP)
        return Link(team.id, slot, gone.id, -1, -1, "open", left, 0.0, Proof.OPEN)
    }

    /** Whether somebody was in the team's last official series up to [day] (true when no box score says otherwise). */
    private fun started(w: World, team: Team, player: Int, day: Int): Boolean {
        for (d in day downTo day - 200) for (id in w.schedule[d].orEmpty()) { val f = w.fixtures[id]
            if (f.done && (f.a == team.id || f.b == team.id)) return BoxStore.get(w, id)?.games?.any { g -> g.lines.any { it.playerId == player } } ?: true }
        return true
    }

    /** Whether somebody has started an official game in a position since [day]. */
    private fun played(w: World, team: Team, slot: Int, player: Int, day: Int): Boolean {
        val role = Catalogue.get(team.titleId).lineupRoles[slot].id; var read = 0
        for (d in w.day downTo day) for (id in w.schedule[d].orEmpty()) { val f = w.fixtures[id]
            if (!f.done || (f.a != team.id && f.b != team.id)) continue
            if (BoxStore.get(w, id)?.games?.any { g -> g.lines.any { it.playerId == player && it.roleId == role } } == true) return true
            if (++read == 3) return false }
        return false
    }

    // ------------------------------------------------------------------ in words

    /** What happened at a club, in one sentence. */
    fun tell(w: World, l: Link): String {
        val team = w.teams[l.club]; val role = Catalogue.get(team.titleId).lineupRoles[l.slot].name.lowercase(); val gone = w.players[l.gone].handle
        val by = w.players.getOrNull(l.by) ?: return "${team.name} have nobody for the $role position of $gone yet."
        val fee = if (l.fee > 0) " for ${formatMoney(l.fee)}" else ""
        val source = when (l.how) {
            "academy" -> "${by.handle} comes up from the academy"
            "bench" -> "${by.handle} moves up from the bench"
            "loan" -> "${by.handle} arrives on loan" + (w.teams.getOrNull(l.from)?.let { " from ${it.name}" } ?: "")
            else -> "${by.handle} arrives" + (w.teams.getOrNull(l.from)?.let { " from ${it.name}" } ?: " as a free agent") + fee
        }
        return "${team.name}: $source for $gone" + when (l.proof) {
            Proof.PLAYED -> " and has started in the $role position since."
            Proof.LINEUP -> " and is in the lineup. No official game yet."
            else -> ". Likely the replacement: nobody has been given the $role position."
        }
    }
    fun mark(p: Proof): String = when (p) { Proof.PLAYED -> "has played there"; Proof.LINEUP -> "in the lineup"; Proof.LIKELY -> "likely"; Proof.OPEN -> "open" }
}
