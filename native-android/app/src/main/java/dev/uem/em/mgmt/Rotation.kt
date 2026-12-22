package dev.uem.em.mgmt

import dev.uem.em.model.*
import kotlinx.serialization.Serializable

@Serializable
class ChangeRule(val trigger: String, val slot: Int, val player: Int, val target: String = "") {
    fun matches(last: GameRecord, side: Int, score: IntArray, starter: Int, nextMap: String) = when (trigger) {
        "Behind" -> score[side] < score[1-side]
        "Ahead" -> score[side] > score[1-side]
        "Poor game" -> last.lines.any { it.team == side && it.playerId == starter && it.rating < .8 }
        "Enemy pick" -> last.lines.any { it.team != side && it.charId == target && target.isNotBlank() }
        "Next map" -> nextMap == target && target.isNotBlank()
        else -> false
    }
}

object Rotation {
    val groups = listOf("Decider","Weaker opponent","International","Domestic")
    fun matching(w: World, f: Fixture, team: Team): Int {
        val opp = w.teams[if (team.id == f.a) f.b else f.a]
        val international = w.comps[f.compId].tier in listOf(CompTier.INTERNATIONAL,CompTier.WORLDS)
        for (i in groups.indices) {
            val slot = team.rotation.getOrNull(i) ?: continue
            if (slot == 0) continue
            if (when(i) {
                0 -> f.nodeId.isNotEmpty()
                1 -> team.elo >= opp.elo + 150
                2 -> international
                else -> !international
            }) return slot
        }
        return 0
    }
}
