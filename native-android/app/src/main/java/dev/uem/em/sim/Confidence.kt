package dev.uem.em.sim

import dev.uem.em.model.GameRecord
import dev.uem.em.model.Player

/** A small response on top of the existing series lead. Derive from the record so undo and resume agree. */
object Confidence {
    fun adjustment(side: Int, players: List<Player>, previous: GameRecord?, season: Int): Double {
        if (previous == null || players.isEmpty()) return 0.0
        var total = 0.0
        for (line in previous.lines) {
            if (line.team != side) continue
            val p = players.firstOrNull { it.id == line.playerId } ?: continue
            val experience = (season - (p.stats.firstOrNull()?.season ?: season)).coerceIn(0,6)
            val recovery = 1.0 - experience * .1
            val shock = when {
                line.rating < .70 -> -.006 * recovery
                line.rating >= 1.4 && previous.winner == side -> .003
                else -> 0.0
            }
            total += shock + if (previous.winner == side) .001 else -.001 * recovery
        }
        return (total / players.size).coerceIn(-.007,.004)
    }
}
