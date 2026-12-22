package dev.uem.em.ui

import androidx.compose.runtime.Composable
import dev.uem.em.mgmt.StageReputation
import dev.uem.em.model.World

@Composable
internal fun ReputationCard(vm: GameVm, w: World, team: Int = -1, player: Int = -1, coach: Int = -1) {
    val stats = report(vm,w,"stage-$team-$player-$coach") {
        StageReputation.read(w,team,player,coach)
    } ?: return
    Card("Competition reputation") {
        fun summary(r: StageReputation.Record) = if (r.events == 0) "No finished events" else
            "${r.points} pts · ${count(r.wins, "title")} · ${r.finals} top two · ${count(r.events, "event")}"
        KV("Top leagues",summary(stats.domestic))
        KV("International",summary(stats.international))
        Muted("In this career. A title earns the event’s prestige, second earns 60%, third or fourth 30% and other finishes 5%.")
    }
}
