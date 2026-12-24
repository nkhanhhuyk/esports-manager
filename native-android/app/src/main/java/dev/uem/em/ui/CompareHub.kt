package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

internal object Comparisons {
    val kinds=listOf("Players","Staff","Teams","Leagues","Organisations")
    class RowData(val id:Int,val details:List<Pair<String,String>>)
    class Results(val candidates:List<Int>,val selected:List<RowData>,val events:Map<Int,Int>)

    fun read(w:World,kind:Int,query:String,a:Int,b:Int):Results {
        val q=Search.norm(query.trim())
        fun match(name:String)=q.isBlank() || Search.norm(name).contains(q)
        val events=HashMap<Int,Int>()
        if (kind==3) for (c in w.comps) if (c.leagueId>=0) {
            val old=events[c.leagueId]
            if (old==null || w.comps[old].season<=c.season) events[c.leagueId]=c.id
        }
        val options=when(kind) {
            0 -> w.players.asSequence().filter { match(it.handle+" "+it.first+" "+it.last) }.map { it.id }
            1 -> w.staff.asSequence().filter { match(it.handle+" "+it.first+" "+it.last) }.map { it.id }
            2 -> w.teams.asSequence().filter { match(it.name+" "+it.short) }.map { it.id }
            3 -> w.leagues.asSequence().filter { match(it.name+" "+it.short+" "+it.region) }.map { it.id }
            else -> w.orgs.asSequence().filter { match(it.name+" "+it.short) }.map { it.id }
        }.filter { it!=a && it!=b }.take(40).toList()
        fun game(id:String)=Catalogue.IDS.firstOrNull { it==id }?.let { Catalogue.get(it).short } ?: "All"
        fun age(day:Int)=Dates.ageAt(day,w.day).toString()
        val selected=listOf(a,b).filter { it>=0 }.distinct().map { id ->
            val stats=when(kind) {
                0 -> w.players[id].let { listOf("Game" to game(it.titleId),"Age" to age(it.birth),
                    "Role" to it.mainRole,"Ability" to dev.uem.em.sim.Scale.text(it.ca),"Reputation" to it.rep.toInt().toString(),
                    "Salary" to formatMoney(it.salary),"Games" to it.stats.sumOf { line -> line.gp }.toString()) }
                1 -> w.staff[id].let { listOf("Game" to game(it.titleId),"Age" to age(it.birth),
                    "Role" to Staffing.def(it.role).label,"Quality" to it.quality.toInt().toString(),
                    "Reputation" to it.rep.toInt().toString(),"Salary" to formatMoney(it.salary),"Spells" to it.spells.size.toString()) }
                2 -> w.teams[id].let { listOf("Game" to game(it.titleId),"Region" to it.region,
                    "Elo" to it.elo.toInt().toString(),"Roster" to it.roster.size.toString(),"Chemistry" to it.chemistry.toInt().toString(),
                    "Aggression" to it.aggression.toInt().toString(),"Meta adaptation" to it.metaAdapt.toInt().toString()) }
                3 -> w.leagues[id].let { listOf("Game" to game(it.titleId),"Region" to it.region,
                    "Tier" to it.tier.toString(),"Teams" to it.teamIds.size.toString(),"Strength" to "%.1f".format(Season.leagueStrength(it)),
                    "Mean Elo" to if (it.teamIds.isEmpty()) "—" else it.teamIds.map { tid -> w.teams[tid].elo }.average().toInt().toString()) }
                else -> w.orgs[id].let { listOf("Country" to it.country,"Region" to it.region,
                    "Reputation" to it.rep.toInt().toString(),"Prestige" to it.prestige.toInt().toString(),
                    "Divisions" to it.teams.size.toString(),"Fans" to it.fans.toLong().toString(),"Cash" to formatMoney(it.balance)) }
            }
            RowData(id,stats)
        }
        return Results(options,selected,events)
    }
}

@Composable
internal fun CompareHub(vm:GameVm,w:World) {
    var kind by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var a by rememberSaveable { mutableIntStateOf(-1) }
    var b by rememberSaveable { mutableIntStateOf(-1) }
    val category=kind
    val first=a
    val second=b
    val search=query
    val data=report(vm,w,"compare/$category/$first/$second/$search") { Comparisons.read(w,category,search,first,second) }
    @Composable fun link(id:Int) {
        when(category) {
            0 -> PlayerLink(w,id)
            1 -> StaffChip(w.staff[id],vm)
            2 -> TeamLink(w,id)
            3 -> {
                val event=data?.events?.get(id)
                val label=w.leagues[id].name
                if (event!=null) CompLink(w,event,label)
                else CardLink(label) { vm.go(Screen.Comps) }
            }
            else -> OrgLink(w,id)
        }
    }
    Workspace(vm,"Compare","Side by side",listOf(Screen.Players,Screen.Teams),.42f,summary={
        item { Tabs(Comparisons.kinds,kind) { kind=it; a=-1; b=-1; query="" } }
        item { OutlinedTextField(query,{ query=it },label={Text("Find a name")},singleLine=true,
            modifier=Modifier.fillMaxWidth().padding(12.dp)) }
        if (a<0 || b<0) {
            if (data==null) item { Aside(if (vm.sim!=null) "Available after simulation." else "Searching…",12,help=true) }
            else {
                item { Aside(if (data.candidates.isEmpty()) "Nobody of that name." else "Choose two. Search to narrow the first 40 results.",12,help=true) }
                items(data.candidates.size) { i ->
                    val id=data.candidates[i]
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { link(id) }
                        Pill("Select") { if (a<0) a=id else b=id; query="" }
                    }
                }
            }
        }
    }) {
        item {
            Card("Comparison") {
                if (data==null || data.selected.isEmpty()) Note("Choose a name to begin.")
                else {
                    Row(Modifier.fillMaxWidth()) {
                        for (entry in data.selected) Column(Modifier.weight(1f)) {
                            link(entry.id)
                            Pill("Change") { if (a==entry.id) a=-1 else b=-1 }
                        }
                    }
                    for ((i,stat) in data.selected.first().details.withIndex()) {
                        Muted(stat.first)
                        Row(Modifier.fillMaxWidth()) {
                            for (entry in data.selected) Column(Modifier.weight(1f)) {
                                Text(entry.details[i].second,color=Ui.text)
                            }
                        }
                    }
                    if (kind==0 && a>=0 && b>=0) CardLink("Full player comparison") { vm.go(Screen.Compare(a,b)) }
                }
            }
        }
    }
}
