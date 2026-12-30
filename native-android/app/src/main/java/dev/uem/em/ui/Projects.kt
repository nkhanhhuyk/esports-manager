package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.World

@Composable internal fun Projects(vm:GameVm,w:World,title:String) {
    val org=w.orgs.getOrNull(w.userOrg) ?: return
    val teams=org.teams.map { w.teams[it] }.filter { it.active && it.titleId==title }
    var index by rememberSaveable(title){ mutableIntStateOf(0) }
    val team=teams.getOrNull(index)
    val assets=report(vm,w,title to index) {
        val hosts=if(team==null) emptyList() else w.teams.filter { it.titleId==title && it.region!=team.region &&
            it.orgId!=org.id && ClubProjects.ready(w,it) && it.campUntil<w.day }.sortedByDescending { it.elo }
        val targets=w.orgs.filter { b -> b.teams.any { w.teams[it].titleId==title } && ClubProjects.canJoin(w,org,b) }
        hosts to targets
    } ?: return
    if (Roles.can(w,"transfers")) ScoutDesk(vm,w,title)
    TrialReports(vm,w,title)
    YouthHonours(w,title)
    YouthInvestment(vm,w,title,teams)
    GraduateStandings(vm,w,title)
    if (Roles.can(w,"expansion")) DivisionBids(vm,w,org,title)
    if (Roles.can(w,"expansion") && team==null) NewTeamCard(vm,w,org,title)
    if(team!=null && Roles.can(w,"expansion")) AcademyNetwork(vm,w,team)
    if(team!=null) Card("International bootcamp") {
        if(teams.size>1) Select("Division",teams.map { it.short },index){ index=it }
        TeamLink(w,team.id)
        if(team.campUntil>=w.day) {
            Instructions("Hosting or travelling until ${Dates.format(team.campUntil)}")
            if(team.campHost>=0) TeamLink(w,team.campHost)
        } else {
            var amateurs by rememberSaveable { mutableStateOf(true) }
            Tabs(listOf("Amateur hosts","Pro hosts"),if(amateurs) 0 else 1){ amateurs=it==0 }
            val hosts=assets.first.filter { ClubProjects.amateur(it)==amateurs && (amateurs || it.kind.isEmpty()) }
            var h by rememberSaveable(title,index,amateurs){ mutableIntStateOf(0) }
            if(hosts.isEmpty()) Instructions("No eligible foreign hosts.")
            else {
                val host=hosts.getOrElse(h){hosts.first()}
                SearchSelect("Host",hosts.map { it.short+" · "+it.region },hosts.indexOf(host)){ h=it }
                TeamLink(w,host.id,color=Ui.accent)
                Instructions("Two weekly blocks · +6 travel fatigue. Both sides practise their picks or maps. Amateur hosts receive half the fee.")
                if(Roles.can(w,"finance") && Roles.can(w,"tactics"))
                    Pill("Book · ${formatMoney(ClubProjects.cost(host))}") { vm.toast=ClubProjects.camp(w,team,host);vm.edit() }
            }
        }
    }
    Card("Ownership") {
        OrgLink(w,org.id)
        if(org.ownerOrg>=0) OrgLink(w,org.ownerOrg)
        if(org.backed) Instructions("Investors take 12% of positive operating profit.")
        else if(org.ownerOrg<0 && Roles.can(w,"finance")) {
            Instructions("Permanent 12% share of future positive monthly operating profit.")
            Pill("Accept ${formatMoney(ClubProjects.INVESTMENT)} investment") { vm.toast=ClubProjects.invest(w,org);vm.edit() }
        }
        for(b in w.orgs.filter { it.ownerOrg==org.id }) OrgLink(w,b.id,color=Ui.accent)
        if(Roles.can(w,"expansion") && org.ownerOrg<0) {
            val targets=assets.second
            var i by rememberSaveable(title) { mutableIntStateOf(0) }
            Instructions("Choose a different game above to find clubs without overlapping divisions. Clubs retain independent squads and accounts.")
            if(targets.isNotEmpty()) {
                val b=targets.getOrElse(i){targets.first()}
                SearchSelect("Target",targets.map { it.short },targets.indexOf(b)){ i=it }
                OrgLink(w,b.id,color=Ui.gold)
                Instructions("Permanent ownership. A takeover returns 20% of monthly profits. A merger invests the fee in the partner and returns 10%.")
                var check by rememberSaveable(b.id){ mutableStateOf(false) }
                if(!check) Pill("Review agreement") { check=true }
                else {
                    Pill("Acquire · ${formatMoney(ClubProjects.price(b))}") { vm.toast=ClubProjects.acquire(w,org,b,false);vm.edit() }
                    Pill("Merge · ${formatMoney(ClubProjects.price(b)*.5)}") { vm.toast=ClubProjects.acquire(w,org,b,true);vm.edit() }
                    Pill("Cancel") { check=false }
                }
            }
        }
    }
}
