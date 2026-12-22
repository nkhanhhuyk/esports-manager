package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.Generations
import dev.uem.em.model.World

@Composable
internal fun Exhibition(vm: GameVm,w: World,title: String,year: Int,club: Int) {
    val data=report(vm,w,"generations-$title-$year") { Generations.lineups(w,title,year) } ?: return
    val first=if (club<0) data else data.filter { it.team==club }
    if (first.isEmpty() || data.size<2) {
        Card("Compare eras") { Muted("Two archived squads with enough rated players are needed.") }
        return
    }
    var left by rememberSaveable(title,club,year) { mutableIntStateOf(0) }
    var right by rememberSaveable(title,club,year) { mutableIntStateOf(0) }
    val a=first.getOrElse(left) { first.first() }
    val others=data.filter { it !== a }
    val b=others.getOrElse(right) { others.first() }
    var run by rememberSaveable(title,club,year,left,right) { mutableIntStateOf(0) }
    @Composable fun side(label: String,rows: List<Generations.Season>,current: Generations.Season,set: (Int)->Unit) {
        Card(label) {
            var filter by remember(title,year,club) { mutableStateOf("") }
            androidx.compose.material3.OutlinedTextField(filter,{ filter=it },singleLine=true,
                label={ androidx.compose.material3.Text("Find a club or season") })
            val options=rows.indices.filter { w.teams[rows[it].team].name.contains(filter,true) || rows[it].year.toString().contains(filter) }
            if (filter.isNotBlank()) for (i in options.take(6)) {
                TeamLink(w,rows[i].team)
                Pill("Use ${rows[i].year} · Elo ${rows[i].elo.toInt()}") { set(i);filter="" }
            }
            val index=rows.indexOf(current)
            if (index>0) Pill("Higher rated") { set(index-1) }
            if (index+1<rows.size) Pill("Next lineup") { set(index+1) }
            TeamLink(w,current.team)
            KV("${current.year} · ${current.wins}–${current.losses}","Elo ${current.elo.toInt()}")
            for ((i,id) in current.players.withIndex())
                PlayerLink(w,id,label=w.players[id].handle+" · %.2f".format(current.ratings[i]))
        }
    }
    side("First lineup",first,a) { left=it;right=0 }
    side("Second lineup",others,b) { right=it }
    Card("Exhibition · best of five") {
        KV("First lineup per game","%.1f%%".format(100*Generations.chance(a,b)))
        Pill("Play exhibition") { run++ }
        if (run>0) {
            val score=Generations.exhibition(a,b,w.seed,run)
            KV("Score","${score.first}–${score.second}")
        }
        Muted("Uses season-end Elo and ratings for the most-used players on each archived roster. The game, contracts and records stay unchanged.")
    }
}
