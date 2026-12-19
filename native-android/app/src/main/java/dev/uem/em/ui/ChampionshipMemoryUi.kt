package dev.uem.em.ui

import androidx.compose.runtime.Composable
import dev.uem.em.mgmt.ChampionshipMemory
import dev.uem.em.model.Competition
import dev.uem.em.model.World

@Composable
internal fun ChampionshipMemoryCard(vm: GameVm,w: World,c: Competition) {
    val memory = report(vm,w,"memory-${c.id}") { ChampionshipMemory.read(w,c) }
    Card("Championship memories") {
        if (memory == null) {
            Muted("Reading the tournament record when simulation is idle…")
            return@Card
        }
        TeamLink(w,memory.winner,label="${c.season} champions · ${w.teams[memory.winner].name}",color=Ui.gold)
        val f=memory.final
        if (f != null) {
            val first = f.a == memory.winner
            val score = if (first) "${f.scoreA}–${f.scoreB}" else "${f.scoreB}–${f.scoreA}"
            val runner = if (first) f.b else f.a
            TeamLink(w,runner,label="Final · $score vs ${w.teams[runner].name}",color=Ui.accent)
            if (memory.lineup.isNotEmpty()) PlayerNames(w,memory.lineup,label="Deciding game · ",color=Ui.text)
            else Muted("The deciding lineup is unavailable in the retained box scores.")
            if (f.mvp in w.players.indices) PlayerLink(w,f.mvp,label="Finals MVP · ${w.players[f.mvp].handle}",color=Ui.accent)
            Pill("Open final") { vm.go(Screen.Match(f.id)) }
        } else Muted("No deciding final recorded.")
        if (memory.participants.isNotEmpty() && memory.participants.toSet() != memory.lineup.toSet())
            PlayerNames(w,memory.participants,label="Played for the winners · ",color=Ui.text)
        if (c.mvp in w.players.indices) PlayerLink(w,c.mvp,label="Tournament MVP · ${w.players[c.mvp].handle}",color=Ui.accent)
    }
}
