package dev.uem.em.ui

import androidx.compose.runtime.Composable
import dev.uem.em.mgmt.Milestones
import dev.uem.em.model.Player
import dev.uem.em.model.World

@Composable
internal fun MilestoneCard(vm: GameVm, w: World, p: Player) {
    val data = report(vm, w, p.id) {
        Triple(Milestones.totals(p), Milestones.titles(w, p), Milestones.clubSeasons(w, p))
    }
    Card("Milestones") {
        Note("Includes earlier seasons in this save. Pre-save results and titles stay separate. Only titles where they played count. Qualifiers and play-ins are excluded.", 11)
        if (data == null) { Muted("Loading career…"); return@Card }
        @Composable fun progress(label: String, total: Int, step: Int, first: Int = step) {
            val next = if (total < first) first else (total / step + 1) * step
            KV(label, "$total · next $next")
        }
        progress("Kills", data.first[Milestones.KILLS], 1000)
        progress("Games", data.first[Milestones.GAMES], 100)
        progress("Wins", data.first[Milestones.WINS], 100)
        progress("Titles", data.second, 5, 1)
        progress("Seasons", p.stats.filter { it.gp > 0 }.map { it.season }.distinct().size, 5)
        for ((id, years) in data.third.entries.sortedByDescending { it.value.size }) {
            OrgLink(w, id, label = w.orgs[id].name + " · ${count(years.size, "season")}", color = Ui.accent, maxLines = 2)
        }
    }
}
