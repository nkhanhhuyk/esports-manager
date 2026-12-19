package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.*

@Composable
internal fun AcademyNetwork(vm: GameVm, w: World, team: Team) {
    if (team.parentId >= 0 || team.kind.isNotEmpty()) return
    var open by rememberSaveable(team.id) { mutableStateOf(false) }
    Card("Affiliated club") {
        if (team.affiliate >= 0 && team.partnerUntil == w.season) {
            val club = w.teams[team.affiliate]
            TeamLink(w,club.id)
            Muted("Partner through ${team.partnerUntil} · weekly joint training and roster reports")
            PlayerNames(w,club.roster)
        } else {
            Muted("A ${formatMoney(Affiliates.GRANT)} grant covers this season. Both sides build chemistry. Your scouts monitor the partner’s squad.")
            Pill(if (open) "Close list" else "Find a partner") { open = !open }
            if (open) {
                val options = report(vm,w,"affiliates-${team.id}") {
                    val taken = w.teams.filter { it.partnerUntil >= w.season }.map { it.affiliate }.toSet()
                    w.teams.filter { it.id !in taken && Affiliates.eligible(w,team,it) }
                        .sortedWith(compareByDescending<Team> { it.region==team.region }.thenBy { it.name })
                } ?: return@Card
                var page by remember(team.id,options) { mutableIntStateOf(0) }
                if (options.isEmpty()) Muted("No eligible clubs in this game.")
                if (page>0) Pill("Previous") { page-- }
                for (club in options.drop(page*6).take(6)) {
                    TeamLink(w,club.id)
                    Muted(club.region + if (club.kind.isEmpty()) " · lower league" else " · amateur")
                    Pill("Fund partnership") {
                        if (!Affiliates.connect(w,team,club)) vm.toast="Check available cash and partnership eligibility."
                        vm.edit()
                    }
                }
                if (options.size>(page+1)*6) Pill("Next") { page++ }
            }
        }
    }
}
