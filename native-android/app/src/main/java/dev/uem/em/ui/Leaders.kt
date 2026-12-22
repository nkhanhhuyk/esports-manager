package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.Leadership
import dev.uem.em.mgmt.Roles
import dev.uem.em.model.*
import kotlin.math.roundToInt

@Composable
internal fun Leaders(vm: GameVm, w: World, team: Team) {
    @Suppress("UNUSED_EXPRESSION") vm.version
    var edit by rememberSaveable(team.id) { mutableStateOf(false) }
    val canChoose = w.isUserTeam(team.id) && Roles.handles(w,"lineups")
    Card("Team leaders", right = {
        if (canChoose) Pill(if (edit) "Done" else "Change") { edit = !edit }
    }) {
        for (captain in listOf(true,false)) {
            val title = if (captain) "Captain" else "Shotcaller"
            val preferred = if (captain) team.captain else team.caller
            val p = Leadership.pick(w,team,team.lineup,captain)
            val manual = preferred in team.roster
            val status = when {
                !manual -> "Auto"
                preferred != p?.id -> "Cover"
                else -> "Chosen"
            }
            if (p != null) PlayerLink(w,p.id,label="$title · ${p.handle} · $status",color=Ui.accent,maxLines=2)
            else Instructions("$title will be picked when the lineup is ready.")
            if (manual && preferred != p?.id)
                PlayerLink(w,preferred,label="When starting · ${w.players[preferred].handle}",color=Ui.text)
            if (edit && canChoose) {
                val ids = team.roster.filter { !w.players[it].retired }.sortedByDescending { Leadership.skill(w.players[it],captain) }
                val names = ids.map { id ->
                    val candidate=w.players[id]
                    "${candidate.handle} · ${Leadership.skill(candidate,captain).roundToInt()}"
                }
                Select(title,listOf("Auto") + names,ids.indexOf(preferred)+1) { index ->
                    if (Leadership.assign(w,team,captain,ids.getOrNull(index-1) ?: -1)) vm.edit()
                }
            }
        }
        if (edit) Instructions("Captains lift morale after losses. Shotcallers coordinate team play. Auto picks from the starters and covers absences. One player can do both.")
    }
}
