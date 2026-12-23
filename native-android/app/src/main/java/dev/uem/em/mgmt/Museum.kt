package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.CareerBook.Entry
import dev.uem.em.model.*

internal fun CareerBook.records(): List<Entry> = buildList {
    val values=HashMap<Int,IntArray>()
    val keys=listOf("Appearances","Kills","Assists","Titles","Transfer fee")
    for (p in w.players) {
        val row=IntArray(keys.size)
        for (l in p.stats) if (l.titleId==title && l.season<=year && include(l.teamId)) {
            row[0]+=l.gp
            t.statIndex["k"]?.let { row[1]+=l.s.getOrElse(it){0.0}.toInt() }
            t.statIndex["a"]?.let { row[2]+=l.s.getOrElse(it){0.0}.toInt() }
        }
        if (row[0]>0) values[p.id]=row
    }
    for (c in w.comps) {
        if (c.titleId!=title || c.season>year || !Milestones.counts(c)) continue
        val winner=c.placements.firstOrNull() ?: continue
        if (!include(winner)) continue
        c.pstats.forEachHead { id,team,games ->
            if (team==winner && games>0) values[id]?.let { it[3]++ }
        }
    }
    for (m in w.transfers) if (m.season<=year && w.teams.getOrNull(m.toTeam)?.titleId==title &&
        (include(m.fromTeam)||include(m.toTeam))) {
        val row=values.getOrPut(m.playerId) { IntArray(keys.size) }
        row[4]=maxOf(row[4],m.fee.toInt())
    }
    for ((i,label) in keys.withIndex()) {
        val ranking=values.entries.filter { it.value[i]>0 }.sortedByDescending { it.value[i] }
        val first=ranking.firstOrNull() ?: continue
        val chase=ranking.drop(1).firstOrNull { !w.players[it.key].retired }
        fun number(n:Int) = if (i==4) formatMoney(n.toDouble()) else n.toString()
        val gap=chase?.let { " · next active challenger needs ${number(first.value[i]-it.value[i]+1)} to pass" }.orEmpty()
        add(Entry(label,number(first.value[i])+gap,listOfNotNull(first.key,chase?.key)))
    }
    val run=IntArray(w.teams.size)
    var record=0
    var leader=-1
    for (f in w.fixtures.asSequence().filter { it.titleId==title && it.done && it.winner>=0 &&
        w.comps[it.compId].season<=year }.sortedBy { it.day }) {
        val loser=if(f.winner==f.a) f.b else f.a
        run[loser]=0
        run[f.winner]++
        if (run[f.winner]>record && include(f.winner) && w.teams[f.winner].nationalOf.isEmpty() && w.teams[f.winner].kind.isEmpty()) { record=run[f.winner]; leader=f.winner }
    }
    val active=clubs.filter { include(it.id) }.maxByOrNull { run[it.id] }
    if (leader>=0 && active!=null) add(Entry("Series win streak","Record $record · longest open run ${run[active.id]} · ${counted(record-run[active.id]+1,"win")} to pass",
        teams=listOf(leader,active.id)))
}

internal fun CareerBook.eras():List<Entry> = buildList {
    val decade=year/10*10
    val players=ArrayList<Pair<Double,Entry>>()
    for (p in w.players) {
        val years=p.stats.filter { it.titleId==title && it.season in decade..year && include(it.teamId) }
            .groupBy { it.season }.mapNotNull { (season,ls) ->
                val gp=ls.sumOf { it.gp }
                if (gp<20) null else season to ls.sumOf { it.ratingSum }/gp
            }
        val peak=years.maxByOrNull { it.second } ?: continue
        val generation=Dates.year(p.birth)/5*5
        players.add(peak.second to Entry("Peak · ${peak.first}","%.2f rating · born %d–%d".format(peak.second,generation,generation+4),listOf(p.id)))
    }
    val byPeak=players.sortedByDescending { it.first }
    addAll(byPeak.take(20).map { it.second })
    for ((birth,group) in byPeak.groupBy { Dates.year(w.players[it.second.players.first()].birth)/5*5 }.toSortedMap())
        add(Entry("Generation · $birth–${birth+4}","Top five by season peak",group.take(5).flatMap { it.second.players }))
    for (row in Generations.lineups(w,title,year,club).filter { it.year>=decade }.distinctBy { it.team }.take(15))
        add(Entry("Team peak · ${row.year}","Elo ${row.elo.toInt()} · ${row.wins}–${row.losses}",row.players,listOf(row.team)))
}

internal fun CareerBook.museum(): List<Entry> = buildList {
    addAll(cabinet())
    addAll(legends().filter { it.label=="Club legend" }.take(10))
    for (m in w.transfers.filter { it.season==year && it.fee>0 && (include(it.fromTeam)||include(it.toTeam)) &&
        w.teams.getOrNull(it.toTeam)?.titleId==title }.sortedByDescending { it.fee }.take(10))
        add(Entry("Transfer · ${Dates.format(m.day)}",formatMoney(m.fee),listOf(m.playerId),listOf(m.fromTeam,m.toTeam).filter { it>=0 }))
    for (patch in w.patches.filter { it.titleId==title && it.day>dev.uem.em.comp.Season.endDay(year-1) &&
        it.day<=dev.uem.em.comp.Season.endDay(year) }.sortedByDescending { it.charDelta.size+it.styleDelta.size }.take(5))
        add(Entry("Patch ${patch.version} · ${patch.kind}","${patch.charDelta.size} character changes · ${patch.styleDelta.size} style changes · ${patch.roleMetas}"))
    addAll(rosters().take(8))
}

internal fun CareerBook.challenges(): List<Entry> = buildList {
    for (team in clubs.filter { it.parentId<0 && (if (club>=0) it.id==club else w.isUserTeam(it.id)) }) {
        val history=team.history.filter { it.season<=year && it.position>0 }.sortedBy { it.season }
        val comeback=history.firstOrNull { win -> win.position==1 && history.any { it.season<win.season && it.position>=6 } }
        add(Entry("Back to the top",comeback?.let { "Achieved in ${it.season}" } ?: "Finish sixth or lower and later win the league.",teams=listOf(team.id)))
        val worlds=w.comps.filter { it.season<=year && it.titleId==title && it.defKey=="$title:worlds" &&
            Milestones.counts(it) && it.placements.firstOrNull()==team.id }
        var best=emptyList<Int>()
        for (c in worlds) {
            val ids=ChampionshipMemory.read(w,c).participants.filter { id ->
                w.players[id].career.any { e -> e.season<=c.season && w.teams.getOrNull(e.teamId)?.parentId==team.id }
            }
            if (ids.size>best.size) best=ids
        }
        add(Entry("Homegrown world champions","Win Worlds with five academy graduates playing at the event · ${best.size}/5" +
            (if (best.size>=5) " · achieved" else ""),best,listOf(team.id)))
    }
}
