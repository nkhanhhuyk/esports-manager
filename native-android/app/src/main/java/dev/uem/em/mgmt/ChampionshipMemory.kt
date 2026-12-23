package dev.uem.em.mgmt

import dev.uem.em.game.BoxStore
import dev.uem.em.model.*

internal object ChampionshipMemory {
    /** [participants]: everyone who played for the winners, in position order. */
    data class Memory(val winner: Int, val final: Fixture?, val lineup: List<Int>, val participants: List<Int>)

    fun final(w: World, c: Competition): Fixture? {
        for (stage in c.stages.asReversed()) {
            val node=stage.bracket.lastOrNull { it.isFinal && it.fixtureId >= 0 } ?: continue
            return w.fixtures.getOrNull(node.fixtureId)?.takeIf { it.done && it.compId == c.id }
        }
        return null
    }

    /** Read via report(). Only the deciding game's lines can establish the final lineup. */
    fun read(w: World,c: Competition): Memory {
        val winner = c.placements.first()
        val f = final(w,c)?.takeIf { it.winner == winner && (it.a == winner || it.b == winner) }
        val lineup = if (f == null) emptyList() else {
            val game = BoxStore.get(w,f.id)?.games?.lastOrNull()
            game?.lines.orEmpty().filter { it.team == (if (f.a == winner) 0 else 1) && it.playerId in w.players.indices }
                .map { it.playerId }.distinct()
        }
        return Memory(winner,f,lineup,Champions.squad(w,c,winner).all)
    }
}
