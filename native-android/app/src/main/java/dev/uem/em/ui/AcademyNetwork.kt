package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.*
import dev.uem.em.model.*

@Composable
internal fun GraduateStandings(vm: GameVm,w: World,title: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card("Academy graduation rankings") {
        Pill(if (open) "Close rankings" else "Show rankings") { open=!open }
        if (!open) return@Card
        val years = (w.season downTo (if (w.firstSeason>0) w.firstSeason else w.season)).toList()
        var index by remember(title,w.season) { mutableIntStateOf(0) }
        SearchSelect("Year",years.map { it.toString() },index) { index=it }
        Note("Last academy before a senior debut in this career. Earn 10 per active graduate, one per game, one per win and three per MVP. Current club ownership applies.")
        val rows=report(vm,w,"graduate-$title-$index") { Graduates.ranking(w,title,years[index]) } ?: return@Card
        if (rows.isEmpty()) Note("No recorded graduates with senior appearances.")
        var page by remember(rows) { mutableIntStateOf(0) }
        if (page>0) Pill("Previous") { page-- }
        for ((i,row) in rows.withIndex().drop(page*6).take(6)) {
            OrgLink(w,row.org)
            Muted("#${i+1} · ${count(row.points, "point")} · ${count(row.games, "game")} · ${count(row.wins, "win")} · ${count(row.mvps, "MVP")}")
            PlayerNames(w,row.players)
        }
        if ((page+1)*6<rows.size) Pill("Next") { page++ }
    }
}

@Composable
internal fun YouthInvestment(vm: GameVm,w: World,title: String,teams: List<Team>) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Card("Youth development") {
        Pill(if (open) "Close" else "Regional pipelines and academy budgets") { open=!open }
        if (!open) return@Card
        Note("Domestic competition, international results and academy investment raise the starting level of local prospects. The effect fades over time.")
        val rows = w.pipelines.filterKeys { it.startsWith("$title:") }.entries.sortedByDescending { it.value }
        if (rows.isEmpty()) Note("First review at season close.")
        var page by remember(title,rows.size) { mutableIntStateOf(0) }
        if (page>0) Pill("Previous") { page-- }
        for ((key,value) in rows.drop(page*6).take(6)) KV(key.substringAfter(":"),"+%.2f ability".format(value))
        if ((page+1)*6<rows.size) Pill("Next") { page++ }
        for (academy in teams.filter { it.parentId>=0 }) {
            TeamLink(w,academy.id)
            val plan=academy.academyPlan ?: AcademyPlan()
            KV("Academy budget",formatMoney(plan.funds.toDouble()))
            Note("Each upgrade costs 15,000. Coaching and training improve development, accommodation speeds recovery and recruitment expands youth intake. Funding stays with this academy.")
            if (Roles.can(w,"facilities")) {
                if (plan.funds < (12-plan.levels().sum())*15000) Pill("Allocate 15,000") {
                    if (!AcademyPlan.fund(w,academy)) vm.toast="Insufficient funds."
                    vm.edit()
                }
                for ((i,level) in plan.levels().withIndex()) {
                    KV(AcademyPlan.names[i],"$level / 3")
                    if (level<3 && plan.funds>=15000) Pill("Upgrade " + AcademyPlan.names[i]) {
                        AcademyPlan.improve(w,academy,i)
                        vm.edit()
                    }
                }
            }
        }
    }
}

@Composable
internal fun YouthHonours(w: World,title: String) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Card("Youth championships") {
        Pill(if (open) "Close results" else "National squads and results") { open=!open }
        if (!open) return@Card
        Note("In July up to eight complete national squads per age group play best-of-three series. A rating model uses the selected players’ role strengths. Ties go to the higher seed. Junior camps improve game familiarity.")
        val events=w.youthCups.filter { it.title==title }.asReversed()
        if (events.isEmpty()) { Note("No completed events. Each age group needs at least two complete squads."); return@Card }
        var selected by remember(title,events.size) { mutableIntStateOf(0) }
        SearchSelect("Championship",events.map { "${it.season} · U${it.age}" },selected) { selected=it }
        val cup=events[selected]
        val n=cup.countries.size
        for ((rank,i) in cup.order().withIndex()) {
            var detail by remember(cup,i) { mutableStateOf(false) }
            KV("#${rank+1} · ${cup.countries[i]}","${cup.wins[i]}–${n-1-cup.wins[i]}")
            Pill(if (detail) "Hide squad" else "Squad and scores") { detail=!detail }
            if (detail) {
                PlayerNames(w,cup.players(i))
                for (j in cup.countries.indices) if (j!=i)
                    KV("vs ${cup.countries[j]}","${cup.results[i*n+j]}–${cup.results[j*n+i]}")
            }
        }
    }
}

@Composable
internal fun TrialReports(vm: GameVm,w: World,title: String) {
    val t = dev.uem.em.titles.Catalogue.get(title)
    var opened by rememberSaveable(title) { mutableStateOf(false) }
    Card("Youth scouting tournaments") {
        Note("Unsigned players aged 15–20 compete in three position tests in April. Regional winners and uncontested entries advance to the international final.")
        Pill(if (opened) "Close results" else "Tournament results") { opened = !opened }
        if (!opened) return@Card
        val history = report(vm,w,"trials-$title") { w.trials.filter { it.title==title } } ?: return@Card
        val years = history.asSequence().filter { it.title==title }.map { it.season }.distinct().sortedDescending().toList()
        if (years.isEmpty()) { Note("No completed trials yet."); return@Card }
        var year by remember(title,years) { mutableIntStateOf(0) }
        Select("Season",years.map { it.toString() },year) { year=it }
        val rows=history.filter { it.title==title && it.season==years[year] }
        val regions=rows.map { it.region }.distinct().sorted()
        var stage by remember(title,regions) { mutableIntStateOf(0) }
        SearchSelect("Field",regions.map { it.ifEmpty { "International" } },stage) { stage=it }
        for (row in rows.filter { it.region==regions[stage] }) {
            Muted(t.role(row.role).name + " · out of 300")
            for ((i,id) in row.podium.withIndex()) {
                PlayerLink(w,id)
                KV("Place ${i+1}",row.scores[i].toString())
            }
        }
    }
}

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
                if (options.isEmpty()) Note("No eligible clubs in this game.")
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
