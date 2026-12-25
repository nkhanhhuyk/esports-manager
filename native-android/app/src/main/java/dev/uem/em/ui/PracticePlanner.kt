package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue

@Composable
internal fun PracticePlanner(vm: GameVm, w: World, team: Team) {
    if (!w.isUserTeam(team.id) || team.nationalOf.isNotEmpty()) return
    var opened by rememberSaveable(team.id) { mutableStateOf(false) }
    Card("Practice calendar") {
        for (booking in team.practice) {
            KV(Dates.format(booking.day),booking.goal)
            TeamLink(w,booking.opponent)
            booking.book?.let { b -> val t = Catalogue.get(team.titleId)
                (b.board?.priority?.takeIf { booking.goal == Practice.goals[1] && it.isNotEmpty() }?.let { StageCheck.name(t,StageCheck.PICK,it) } ?: b.map.takeIf { booking.goal == Practice.goals[3] }?.let { t.mapName(it) } ?: b.style.takeIf { booking.goal == Practice.goals[2] })?.let { Facts("To rehearse: $it") }
                PlayerNames(w,b.starters) }
            Pill("Cancel session") { team.practice = team.practice - booking; vm.edit() }
        }
        Pill(if (opened) "Close calendar" else "Arrange a scrim") { opened = !opened }
        if (!opened) return@Card
        val teams = report(vm,w,"practice-${team.id}") {
            w.teams.filter { Practice.partner(team,it) }.sortedBy { it.name }.map { it.id }
        } ?: return@Card
        if (teams.isEmpty()) { Note("No partners available."); return@Card }
        val dates = Practice.dates(w)
        val books = team.playbooks.sortedBy { it.slot }
        var day by remember(team.id,w.day) { mutableIntStateOf(0) }
        var opp by remember(team.id,teams) { mutableIntStateOf(0) }
        var slot by remember(team.id,books) { mutableIntStateOf(0) }
        var status by remember(team.id) { mutableStateOf("") }
        Select("Practice date",dates.map { Dates.format(it) },day) { day=it }
        var choosing by remember { mutableStateOf(false) }
        Pill("Choose opponent") { choosing = !choosing }
        if (choosing) SearchMenu("Practice partners",{ choosing=false }) {
            var query by remember { mutableStateOf("") }
            androidx.compose.material3.OutlinedTextField(query,{query=it},singleLine=true,
                label={ androidx.compose.material3.Text("Search") })
            val matches = teams.indices.filter { w.teams[teams[it]].name.contains(query,true) }
            var page by remember(query) { mutableIntStateOf(0) }
            if (page > 0) Pill("Previous") { page-- }
            for (i in matches.drop(page*8).take(8)) {
                TeamLink(w,teams[i])
                Pill("Select") { opp=i; choosing=false }
            }
            if (matches.size > (page+1)*8) Pill("Next") { page++ }
        }
        TeamLink(w,teams[opp])
        Select("Lineup",listOf("Regular starters")+books.map { "Plan ${it.slot}" },slot) { slot=it }
        val book = books.getOrNull(slot-1)
        PlayerNames(w,book?.starters ?: team.lineup.filter { it >= 0 })
        val goals = Practice.goals.filterIndexed { i,_ -> when(i) {
            1 -> !book?.board?.priority.isNullOrEmpty()
            2 -> !book?.style.isNullOrEmpty()
            3 -> !book?.map.isNullOrEmpty()
            else -> true
        } }
        var objective by remember(goals) { mutableIntStateOf(0) }
        Select("Focus",goals,objective) { objective=it }
        Note("One extra block per practice day. Save a playbook in Prepare for Match to rehearse specific picks, styles or maps. Unavailable lineups cancel the block.")
        Pill("Book session",Ui.accent) {
            status = if (Practice.book(w,team,w.teams[teams[opp]],dates[day],goals[objective],book))
                "Booked." else "Choose a free date and partner."
            vm.edit()
        }
        if (status.isNotEmpty()) Muted(status)
    }
}
