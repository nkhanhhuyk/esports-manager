package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.game.BoxStore
import dev.uem.em.model.*

/** Selected player's deals only. Time windows stop at the next departure. */
internal fun dealReview(w:World,p:Player):List<CareerBook.Entry> = buildList {
    val deals=w.transfers.filter { it.playerId==p.id }
    for((i,d) in deals.withIndex()) {
        if(d.toTeam<0 || d.kind !in listOf("transfer","signed","trade","pre-contract")) continue
        val team=d.toTeam
        val leave=deals.drop(i+1).firstOrNull { it.fromTeam==team }?.day ?: Int.MAX_VALUE
        fun cutoff(m:Long)=Dates.date(d.day).plusMonths(m).toEpochDay().toInt()
        val end=minOf(leave,w.day+1,cutoff(24))
        val games=mutableListOf<Pair<Int,Double>>()
        var missing=0
        for(f in w.fixtures.filter { it.done && it.day in d.day until end && (it.a==team||it.b==team) }.sortedBy { it.page }) {
            val record=BoxStore.get(w,f.id)
            if(record==null) { missing++; continue }
            for(g in record.games) {
                val line=g.lines.firstOrNull { it.playerId==p.id && it.team==if(f.a==team) 0 else 1 } ?: continue
                games.add(f.day to line.rating)
            }
        }
        fun window(months:Long):String {
            val stop=minOf(cutoff(months),end)
            val played=games.filter { it.first<stop }
            val rating=if(played.isEmpty()) "—" else "%.2f".format(played.map { it.second }.average())
            val contract=p.contracts.indexOfFirst { it.teamId==team && it.day==d.day }
            var pay=0.0
            if(contract>=0) for(j in contract until p.contracts.size) {
                val c=p.contracts[j]
                if(c.teamId!=team || c.day>=stop || c.salary<=0) break
                val limit=minOf(stop,p.contracts.getOrNull(j+1)?.day ?: stop)
                pay+=c.signing+c.salary*(limit-c.day).coerceAtLeast(0)/365.25
            }
            val cost=if(contract<0) "—" else formatMoney(pay)
            return "$months mo${if(cutoff(months)>w.day && leave>w.day) " to date" else ""} · ${counted(played.size,"game")} · $rating · $cost"
        }
        add(CareerBook.Entry("${Dates.format(d.day)} · ${formatMoney(d.fee)}",
            listOf(6L,12L,24L).joinToString("\n") { window(it) }+"\n$missing series without box scores",teams=listOf(d.fromTeam,d.toTeam)))
    }
}
