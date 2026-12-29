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
import kotlin.math.roundToInt

internal object Comparisons {
    val kinds=listOf("Players","Staff","Teams","Leagues","Organisations")
    class RowData(val id:Int,val details:List<Pair<String,String>>)
    /** [about]: who a candidate is, in a few words (namesakes look alike otherwise). */
    class Results(val candidates:List<Int>,val selected:List<RowData>,val events:Map<Int,Int>,val about:Map<Int,String> = emptyMap())

    /** The first 40 candidates: exact names first, then names that begin with the words looked for, the best known of each first. */
    fun read(w:World,kind:Int,query:String,a:Int,b:Int):Results {
        val q=Search.norm(query.trim())
        fun match(name:String)=q.isBlank() || Search.norm(name).contains(q)
        class Hit(val id:Int,val near:Int,val known:Double)
        fun hit(id:Int,name:String,known:Double)=Hit(id,if (q.isBlank()) 0 else Search.norm(name).let { if (it==q) 0 else if (it.startsWith(q)) 1 else 2 },known)
        val events=HashMap<Int,Int>()
        if (kind==3) for (c in w.comps) if (c.leagueId>=0) {
            val old=events[c.leagueId]
            if (old==null || w.comps[old].season<=c.season) events[c.leagueId]=c.id
        }
        val options=when(kind) {
            0 -> w.players.asSequence().filter { match(it.handle+" "+it.first+" "+it.last) }.map { hit(it.id,it.handle,it.rep) }
            1 -> w.staff.asSequence().filter { match(it.handle+" "+it.first+" "+it.last) }.map { hit(it.id,it.handle.ifBlank { it.first+" "+it.last },it.rep) }
            2 -> w.teams.asSequence().filter { match(it.name+" "+it.short) }.map { hit(it.id,if (Search.norm(it.short)==q) it.short else it.name,if (it.active) it.elo else it.elo-10000) }
            3 -> w.leagues.asSequence().filter { match(it.name+" "+it.short+" "+it.region) }.map { hit(it.id,if (Search.norm(it.short)==q) it.short else it.name,-it.tier-(if (it.until>0) 10.0 else 0.0)) }
            else -> w.orgs.asSequence().filter { match(it.name+" "+it.short) }.map { hit(it.id,if (Search.norm(it.short)==q) it.short else it.name,it.rep) }
        }.filter { it.id!=a && it.id!=b }.sortedWith(compareBy({ it.near },{ -it.known },{ it.id })).take(40).map { it.id }.toList()
        fun game(id:String)=Catalogue.IDS.firstOrNull { it==id }?.let { Catalogue.get(it).short } ?: "All"
        fun role(game:String,id:String)=Catalogue.IDS.firstOrNull { it==game }?.let { g -> Catalogue.get(g).roles.firstOrNull { it.id==id }?.short } ?: id
        val about=options.associateWith { id ->
            fun club(t:Int)=w.teams.getOrNull(t)?.name
            when(kind) {
                0 -> w.players[id].let { listOf(game(it.titleId),role(it.titleId,it.mainRole),if (it.retired) "retired" else club(it.teamId) ?: "no club") }
                1 -> w.staff[id].let { listOf(game(it.titleId),Staffing.def(it.role).label,club(it.teamId) ?: "no club") }
                2 -> w.teams[id].let { t -> listOf(game(t.titleId),if (!t.active) "no longer plays" else w.leagues.getOrNull(t.leagueId)?.short ?: t.region) }
                3 -> w.leagues[id].let { listOf(game(it.titleId),it.region,"tier ${it.tier}") }
                else -> w.orgs[id].let { o -> listOf(dev.uem.em.data.GameData.countries[o.country]?.name ?: o.country,
                    o.teams.mapNotNull { w.teams.getOrNull(it) }.filter { it.active }.map { game(it.titleId) }.distinct().joinToString()) }
            }.filter { it.isNotBlank() }.joinToString(" · ")
        }
        fun age(day:Int)=Dates.ageAt(day,w.day).toString()
        val selected=listOf(a,b).filter { it>=0 }.distinct().map { id ->
            val stats=when(kind) {
                0 -> w.players[id].let { listOf("Game" to game(it.titleId),"Age" to age(it.birth),
                    "Role" to role(it.titleId,it.mainRole),"Ability" to dev.uem.em.sim.Scale.text(it.ca),"Reputation" to it.rep.roundToInt().toString(),
                    "Salary" to formatMoney(it.salary),"Games" to it.stats.sumOf { line -> line.gp }.toString()) }
                1 -> w.staff[id].let { listOf("Game" to game(it.titleId),"Age" to age(it.birth),
                    "Role" to Staffing.def(it.role).label,"Quality" to it.quality.roundToInt().toString(),
                    "Reputation" to it.rep.roundToInt().toString(),"Salary" to formatMoney(it.salary),"Spells" to it.spells.size.toString()) }
                2 -> w.teams[id].let { listOf("Game" to game(it.titleId),"Region" to it.region,
                    "Elo" to it.elo.toInt().toString(),"Roster" to it.roster.size.toString(),"Chemistry" to "%.0f".format(dev.uem.em.mgmt.Chemistry.lineup(w, it, it.lineup)),
                    "Aggression" to it.aggression.roundToInt().toString(),"Meta adaptation" to it.metaAdapt.roundToInt().toString()) }
                3 -> w.leagues[id].let { listOf("Game" to game(it.titleId),"Region" to it.region,
                    "Tier" to it.tier.toString(),"Teams" to it.teamIds.size.toString(),"Strength" to "%.1f".format(Season.leagueStrength(it)),
                    "Mean Elo" to if (it.teamIds.isEmpty()) "—" else it.teamIds.map { tid -> w.teams[tid].elo }.average().toInt().toString()) }
                else -> w.orgs[id].let { listOf("Country" to it.country,"Region" to it.region,
                    "Reputation" to it.rep.roundToInt().toString(),"Prestige" to it.prestige.roundToInt().toString(),
                    "Divisions" to it.teams.size.toString(),"Fans" to it.fans.toLong().toString(),"Cash" to formatMoney(it.balance)) }
            }
            RowData(id,stats)
        }
        return Results(options,selected,events,about)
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
            2 -> TeamLink(w,id,maxLines=2)
            3 -> {
                val event=data?.events?.get(id)
                val label=w.leagues[id].name
                // ("Wild Rift SEA Icon Series — Philippines & Indonesia" needs its second line in a narrow column.)
                if (event!=null) CompLink(w,event,label,maxLines=2)
                else CardLink(label) { vm.go(Screen.Comps) }
            }
            else -> OrgLink(w,id,maxLines=2)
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
                        Column(Modifier.weight(1f)) { link(id); data.about[id]?.let { Muted(it,11) } }
                        HGap(8)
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
