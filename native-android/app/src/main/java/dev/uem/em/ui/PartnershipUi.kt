package dev.uem.em.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import dev.uem.em.mgmt.Chemistry
import dev.uem.em.mgmt.Partnerships
import dev.uem.em.model.*

@Composable
internal fun PartnershipCard(vm: GameVm, w: World, team: Team, season: Int) {
    val data = report(vm,w,team.id to season) { Partnerships.read(w,team,season) }
    Card("Partnerships · $season") {
        if (data == null) { Instructions("Loading retained games…"); return@Card }
        Instructions("Retained games · ${data.retained}   Series without box scores · ${data.missingSeries}")
        if (data.rows.isEmpty()) { Instructions("No paired appearances in the retained games."); return@Card }
        Instructions("Shared games and combined KDA by position. Chemistry is current. Scroll across for totals.",11)
        for ((group, entries) in data.rows.entries.groupBy { it.key.group }) {
            Gap(8)
            Instructions(group)
            val rows = entries.sortedByDescending { it.value.games }
            Table(listOf(Col("Player",110.dp,false),Col("Partner",110.dp,false),Col("GP",40.dp),Col("Win%",56.dp),
                Col("KDA",56.dp),Col("Chem",54.dp),Col("K / D / A",110.dp)),rows.size) { r,c ->
                val (pair,stats) = rows[r]
                when (c) {
                    0 -> PlayerLink(w,pair.a,color=Ui.accent,maxLines=2)
                    1 -> PlayerLink(w,pair.b,color=Ui.accent,maxLines=2)
                    2 -> Num(stats.games.toString())
                    3 -> Num("%.1f".format(100.0 * stats.wins / stats.games))
                    4 -> Num("%.2f".format(stats.kda))
                    5 -> Num("%.0f".format(Chemistry.pair(w,w.players[pair.a],w.players[pair.b]).value))
                    else -> Num("${stats.kills} / ${stats.deaths} / ${stats.assists}")
                }
            }
        }
    }
}
