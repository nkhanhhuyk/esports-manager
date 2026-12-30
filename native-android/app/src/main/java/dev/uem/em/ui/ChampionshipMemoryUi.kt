package dev.uem.em.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.ChampionshipMemory
import dev.uem.em.model.Competition
import dev.uem.em.model.StageType
import dev.uem.em.model.World

@Composable
internal fun ChampionshipMemoryCard(vm: GameVm,w: World,c: Competition) {
    val memory = report(vm,w,"memory-${c.id}") { ChampionshipMemory.read(w,c) }
    Card("Championship memories") {
        if (memory == null) {
            Note("Reading the tournament record when simulation is idle…")
            return@Card
        }
        TeamLink(w,memory.winner,label="${dev.uem.em.mgmt.Legacy.yearOf(c.name, c.season)} champions · ${homeFlag(w, memory.winner)} ${w.teams[memory.winner].name}",color=Ui.gold)
        val f=memory.final
        if (f != null) {
            val first = f.a == memory.winner
            val score = if (first) "${f.scoreA}–${f.scoreB}" else "${f.scoreB}–${f.scoreA}"
            val runner = if (first) f.b else f.a
            TeamLink(w,runner,label="Final · $score vs ${homeFlag(w, runner)} ${w.teams[runner].name}",color=Ui.accent)
            if (memory.lineup.isNotEmpty()) PlayerNames(w,memory.lineup,label="Deciding game · ",color=Ui.text)
            // (An amateur season's page says itself that its line-ups are being worked out, or that they were not kept.)
            else if (LocalBook.current == null) Note("The box score of the deciding game is no longer on file: its line-up cannot be shown.")
            if (f.mvp in w.players.indices) MemoryMvp(w,"Finals MVP",f.mvp,teamInComp(w,c,f.mvp))
            Pill("Open final") { vm.go(Screen.Match(f.id)) }
        } else Note(if (c.stages.none { it.type == StageType.SINGLE_ELIM || it.type == StageType.DOUBLE_ELIM }) "The table decided the title: no final was played." else "No deciding final recorded.")
        if (memory.participants.isNotEmpty() && memory.participants.toSet() != memory.lineup.toSet())
            PlayerNames(w,memory.participants,label="Played for the winners · ",color=Ui.text)
        if (c.mvp in w.players.indices) MemoryMvp(w,"Tournament MVP",c.mvp,teamInComp(w,c,c.mvp))
    }
}

/** "Finals MVP · Shanks · AL": the player and the team they won it with, both links. */
@Composable
private fun MemoryMvp(w: World,label: String,player: Int,team: Int) =
    Row(verticalAlignment=Alignment.CenterVertically) {
        Muted("$label · ",13)
        AwardWinner(w,player,team,Ui.accent,13.sp,null)
    }
