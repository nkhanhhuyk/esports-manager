package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue

@Composable
internal fun ScoutDesk(vm: GameVm,w: World,title: String) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val jobs=w.missions.filter { it.org==w.userOrg && it.title==title }.asReversed()
    Card("Scouting assignments") {
        jobs.firstOrNull()?.let { KV(if (it.complete) "Last report" else "Report due",Dates.format(it.due)) }
        Pill(if (open) "Close" else "Manage assignments") { open=!open }
        if (!open) return@Card
        if (jobs.isNotEmpty()) {
            var position by remember(title,jobs.size) { mutableIntStateOf(0) }
            SearchSelect("Reports",jobs.map { Dates.format(it.due) },position) { position=it }
            val job=jobs[position]
            if (job.event>=0) CompLink(w,job.event)
            if (job.league>=0) w.comps.lastOrNull { it.leagueId==job.league }?.let { CompLink(w,it.id) }
            Muted(listOf(job.country,job.role,if (job.fit) "for your lineup" else "",formatMoney(job.cost.toDouble())).filter { it.isNotBlank() }.joinToString(" · "))
            if (!job.complete) Note("Scouts are away.")
            else if (job.findings.isEmpty()) Note("No matches for this assignment.")
            else {
                // The report again with your lineup of today: who would lift its synergy comes first.
                val book=fitBook(vm,w,lineupsOf(w,title).firstOrNull(),"scouts-${job.due}-${job.cost}") { job.findings.asSequence().mapNotNull { w.players.getOrNull(it) } }
                if (book==null) PlayerNames(w,job.findings)
                else {
                    for (id in job.findings.sortedByDescending { book[it]?.synergy ?: -99.0 }) {
                        PlayerLink(w,id,size=14.sp,weight=FontWeight.SemiBold)
                        book[id]?.let { c -> Muted("Lineup synergy ${dev.uem.em.sim.LineupFit.percent(c.synergy)} · team strength ${gainText(c.strength)}" + (c.covers?.let { " · brings ${it.lowercase()}" } ?: "")) }
                    }
                }
            }
        }
        if (jobs.any { !it.complete }) return@Card
        val t=Catalogue.get(title)
        val events=report(vm,w,"scouting-options-$title") {
            w.comps.filter { it.titleId==title && it.season==w.season && it.teamIds.isNotEmpty() }.sortedBy { it.name }
        } ?: return@Card
        var area by rememberSaveable(title) { mutableIntStateOf(0) }
        var role by rememberSaveable(title) { mutableIntStateOf(0) }
        var budget by rememberSaveable(title) { mutableIntStateOf(0) }
        var goal by rememberSaveable(title) { mutableIntStateOf(0) }
        Select("Focus",listOf("Any region","Country","League","Tournament"),area) { area=it }
        var country=""
        var league=-1
        var event=-1
        if (area==1) {
            val countries=remember { GameData.countries.values.sortedBy { it.name } }
            var index by remember { mutableIntStateOf(0) }
            SearchSelect("Country",countries.map { it.name },index) { index=it }
            country=countries[index].code
        }
        if (area>=2) {
            val options=if (area==2) events.filter { it.leagueId>=0 }.distinctBy { it.leagueId } else events
            if (options.isEmpty()) { Note("No fields have been announced yet."); return@Card }
            var index by remember(area,options) { mutableIntStateOf(0) }
            Pill("Previous field") { index=(index+options.size-1)%options.size }
            CompLink(w,options[index].id)
            Pill("Next field · ${index+1}/${options.size}") { index=(index+1)%options.size }
            if (area==2) league=options[index].leagueId else event=options[index].id
        }
        Select("Position",listOf("All positions")+t.roles.map { it.name },role) { role=it }
        Select("Budget",Missions.costs.mapIndexed { i,cost -> "${formatMoney(cost.toDouble())} · ${Missions.days[i]} days · up to ${3+3*i} players" },budget) { budget=it }
        val fitting=lineupsOf(w,title).isNotEmpty()
        if (fitting) Select("Look for",listOf("The best prospects","Players who complete your lineup"),goal) { goal=it }
        Note(if (fitting && goal==1) "Scouts look for players whose skills would lift your first team's lineup synergy without costing it strength." else "Scouts prioritise ladder performance, recent progress and reputation.")
        Pill("Send scouts",Ui.accent) {
            if (!Missions.send(w,title,country,league,event,t.roles.getOrNull(role-1)?.id.orEmpty(),budget,fitting && goal==1))
                vm.toast="Check cash and ongoing assignments."
            vm.edit()
        }
    }
}
