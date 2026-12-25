package dev.uem.em.mgmt

import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import java.util.Locale

/**
 * The play of the split (the owner, 22 Dec 2026: "for all the individual split awards, include best play of the split
 * as well") and of every main event: the edition's standout single-game performance, kept as each series is applied
 * ([consider], so no box score has to be read again when the split ends) in [Competition.bestPlay].
 *
 * A game is judged on what makes a highlight: a MOBA line's kills and assists against its deaths, a shooter line's
 * clutches and multi-kills, the game's rating, and the stakes (a win, the playoffs, a final, a deciding game).
 *
 * Kept as a few numbers (about forty characters an edition, so long careers do not carry a sentence per event); the
 * description is written when it is shown ([text]).
 */
object Plays {
    private const val WON = 1
    private const val PLAYOFFS = 2
    private const val FINAL = 4
    private const val DECIDER = 8

    class Play(
        val score: Double, val playerId: Int, val teamId: Int, val fixtureId: Int, val game: Int,
        val k: Int, val d: Int, val a: Int, val clutch: Int, val mk: Int, val charId: String, val mapId: String,
        val opponent: Int, val flags: Int,
    ) {
        val won get() = flags and WON != 0
    }

    /** The amateur leagues, continental finals and World Amateur Finals: their own scene's main events. */
    fun amateur(c: Competition): Boolean = c.entrants.any { it.startsWith("amleague:") || it.startsWith("amfinals:") || it.startsWith("amworld:") }

    /** Editions that give a play award: league splits (not academy leagues) and every main event but qualifiers and exhibitions. */
    fun tracked(w: World, c: Competition): Boolean {
        if (c.leagueId >= 0 && c.split > 0) return w.leagues.getOrNull(c.leagueId)?.academy != true
        if (amateur(c) || c.circuit == OpenCups.CIRCUIT) return true
        if (c.tier == CompTier.CHALLENGER || c.defKey.endsWith(":playin")) return false
        return c.entrants.none { it.startsWith("allstar") || it.startsWith("rivalstar") || it.startsWith("rivalcont") }
    }

    fun of(c: Competition): Play? {
        if (c.bestPlay.isBlank()) return null
        val p = c.bestPlay.split('|')
        if (p.size < 14) return null
        return Play(p[0].toDoubleOrNull() ?: return null, p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: -1, p[3].toIntOrNull() ?: -1,
            p[4].toIntOrNull() ?: 0, p[5].toIntOrNull() ?: 0, p[6].toIntOrNull() ?: 0, p[7].toIntOrNull() ?: 0, p[8].toIntOrNull() ?: 0,
            p[9].toIntOrNull() ?: 0, p[10], p[11], p[12].toIntOrNull() ?: -1, p[13].toIntOrNull() ?: 0)
    }

    /** "ShowMaker (DK): 12/0/7 on Ahri against T1, game 2 of the final, won". */
    fun text(w: World, c: Competition, p: Play): String {
        val t = Catalogue.get(c.titleId)
        val handle = w.players.getOrNull(p.playerId)?.handle ?: "?"
        val feat = if (t.isMoba) "${p.k}/${p.d}/${p.a}" else listOfNotNull(dev.uem.em.core.counted(p.k, "kill"),
            p.clutch.takeIf { it > 0 }?.let { "$it clutch${if (it > 1) "es" else ""}" },
            p.mk.takeIf { it > 0 }?.let { "$it multi-kill${if (it > 1) "s" else ""}" }).joinToString(", ")
        val char = t.characters.firstOrNull { it.id == p.charId }?.name
        val map = if (!t.isMoba && t.maps.size > 1) t.maps.firstOrNull { it.id == p.mapId }?.name else null
        val opp = w.teams.getOrNull(p.opponent)?.short ?: "?"
        val own = w.teams.getOrNull(p.teamId)?.let { " (${it.short})" } ?: ""
        val f = w.fixtures.getOrNull(p.fixtureId)?.takeIf { it.id == p.fixtureId && it.compId == c.id }
        val node = f?.let { fx -> if (fx.nodeId.isEmpty()) null else c.stages.getOrNull(fx.stageIdx)?.bracket?.firstOrNull { it.id == fx.nodeId } }
        val where = when {
            p.flags and FINAL != 0 -> "game ${p.game + 1} of the final"
            node != null && node.label.isNotBlank() -> "game ${p.game + 1} of the ${node.label.lowercase(Locale.ROOT)}"
            p.flags and PLAYOFFS != 0 -> "game ${p.game + 1} of a playoff series"
            f != null && f.bestOf > 1 -> "game ${p.game + 1} of the series"
            else -> c.stages.getOrNull(f?.stageIdx ?: -1)?.name?.lowercase(Locale.ROOT) ?: "the group stage"
        }
        val decider = if (p.flags and DECIDER != 0) " (the deciding game)" else ""
        return "$handle$own: $feat${char?.let { " on $it" } ?: ""}${map?.let { " ($it)" } ?: ""} against $opp, $where$decider, ${if (p.won) "won" else "lost"}"
    }

    /** A series was applied: its games' lines are measured against the edition's best play so far. */
    fun consider(w: World, c: Competition, f: Fixture, games: List<GameRecord>, teamIds: IntArray) {
        if (games.isEmpty() || !tracked(w, c)) return
        val t = Catalogue.get(f.titleId)
        val ix = t.statIndex
        val iK = ix["k"] ?: -1; val iD = ix["d"] ?: -1; val iA = ix["a"] ?: -1
        val iC = ix["clutch"] ?: -1; val iM = ix["mk"] ?: -1
        fun st(l: dev.uem.em.model.Line, i: Int) = if (i >= 0) l.s.getOrNull(i) ?: 0.0 else 0.0
        val stage = c.stages.getOrNull(f.stageIdx)
        val node = stage?.bracket?.let { br -> (if (f.nodeId.isNotEmpty()) br.firstOrNull { it.id == f.nodeId } else null) ?: br.firstOrNull { it.fixtureId == f.id } }
        val playoffs = node != null || (c.stages.size >= 2 && f.stageIdx > 0)
        val final = node?.isFinal == true
        val distance = games.size == f.bestOf && f.bestOf > 1
        var bestScore = of(c)?.score ?: Double.NEGATIVE_INFINITY
        var bestLine: String? = null
        for ((gi, g) in games.withIndex()) for (l in g.lines) {
            val k = st(l, iK); val d = st(l, iD); val a = st(l, iA)
            val clutch = st(l, iC); val mk = st(l, iM)
            val won = l.team == g.winner
            var score = 8 * (l.rating - 1)
            score += if (t.isMoba) k + 0.45 * a - 1.2 * d else 0.7 * k - 0.4 * d + 5 * clutch + 2 * mk
            val decider = distance && gi == games.size - 1
            if (won) score += 2.0
            if (playoffs) score += 1.5
            if (final) score += 2.0
            if (decider) score += 1.5
            if (score <= bestScore || w.players.getOrNull(l.playerId) == null) continue
            bestScore = score
            val flags = (if (won) WON else 0) or (if (playoffs) PLAYOFFS else 0) or (if (final) FINAL else 0) or (if (decider) DECIDER else 0)
            val tid = teamIds.getOrElse(l.team) { -1 }
            val opp = teamIds.getOrElse(1 - l.team) { -1 }
            bestLine = String.format(Locale.ROOT, "%.2f|%d|%d|%d|%d|%d|%d|%d|%d|%d|%s|%s|%d|%d", score, l.playerId, tid, f.id, gi,
                k.toInt(), d.toInt(), a.toInt(), clutch.toInt(), mk.toInt(), l.charId.replace('|', '/'), g.mapId.replace('|', '/'), opp, flags)
        }
        if (bestLine != null) c.bestPlay = bestLine
    }
}
