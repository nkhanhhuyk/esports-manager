package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import dev.uem.em.mgmt.CareerBook.Entry
import kotlin.math.*

internal fun CareerBook.international(topic:String):List<Entry> {
    val history=w.comps.filter { it.titleId==title && it.season<=year && Milestones.counts(it) }
    val major=history.filter { it.defKey in listOf("$title:worlds","$title:msi","$title:fs") }
    return when(topic) {
        "Coefficients" -> {
            val pts=mutableMapOf<Int,MutableMap<Int,DoubleArray>>()
            for (c in major) for((i,id) in c.placements.withIndex()) {
                val team=w.teams[id]
                val league=team.history.firstOrNull { it.season==c.season }?.leagueId ?: team.leagueId
                if(league<0) continue
                val weight=when(c.defKey.substringAfter(':')) { "worlds" -> 1.4; "msi" -> 1.0; else -> .7 }
                val row=pts.getOrPut(league){mutableMapOf()}.getOrPut(c.season){DoubleArray(2)}
                row[0]=row[0]+weight*(1.0-i.toDouble()/max(1,c.placements.size-1))
                row[1]=row[1]+weight
            }
            pts.mapNotNull { (league,rows) ->
                val link=history.lastOrNull { it.leagueId==league } ?: return@mapNotNull null
                val trend=rows.toSortedMap().mapValues { 100*it.value[0]/it.value[1] }
                Entry("Regional results",trend.entries.joinToString(" · ") { "${it.key}  %.1f".format(it.value) },event=link.id,trend=trend.values.toList())
            }
        }
        "Rank history" -> {
            val results=mutableMapOf<Int,MutableMap<Int,Double>>()
            for(team in clubs) if(team.parentId<0) {
                for(s in team.history) if(s.season<=year && s.leagueId>=0)
                    results.getOrPut(s.season){mutableMapOf()}[team.id]=s.elo
                if(year==w.season && team.active && team.leagueId>=0)
                    results.getOrPut(year){mutableMapOf()}[team.id]=team.elo
            }
            val ranks=mutableMapOf<Int,MutableMap<Int,Int>>()
            for((season,values) in results.toSortedMap()) for((i,id) in values.keys.sortedByDescending { values[it] }.withIndex())
                if(include(id)) ranks.getOrPut(id){mutableMapOf()}[season]=i+1
            ranks.entries.sortedBy { it.value[year] ?: Int.MAX_VALUE }.map { (id,row) ->
                Entry("Peak #${row.values.min()}",row.entries.joinToString(" · ") { "${it.key} #${it.value}" },teams=listOf(id),trend=row.values.map { -it.toDouble() })
            }
        }
        "Finals" -> {
            val finals=history.filter { it.placements.size>=2 && it.stages.lastOrNull()?.bracket?.any { n -> n.isFinal && n.fixtureId>=0 }==true }
            clubs.filter { include(it.id) }.mapNotNull { team ->
                val played=finals.filter { it.placements.take(2).contains(team.id) }
                if(played.isEmpty()) return@mapNotNull null
                var streak=0
                for (series in finals.groupBy { it.defKey }.values) {
                    var n=0
                    for (c in series.sortedBy { it.startDay }) {
                        n=if (team.id in c.placements.take(2)) n+1 else 0
                        streak=max(streak,n)
                    }
                }
                val wins=played.count { it.placements.first()==team.id }
                wins to Entry("${counted(wins,"win")} · ${counted(played.size,"final")}","%.1f%% won · best run ${counted(streak,"final")} in the same event".format(100.0*wins/played.size),teams=listOf(team.id))
            }.sortedByDescending { it.first }.map { it.second }
        }
        "Golden Road" -> {
            val worlds=major.filter { it.tier==CompTier.WORLDS }
            worlds.mapNotNull { c ->
                val team=c.placements.firstOrNull() ?: return@mapNotNull null
                if(!include(team)) return@mapNotNull null
                val majors=major.filter { it.season==c.season }
                val domestic=history.filter { it.season==c.season && it.tier==CompTier.LEAGUE && team in it.teamIds }
                val path=domestic+majors
                val wins=path.count { it.placements.firstOrNull()==team }
                val full=domestic.isNotEmpty() && majors.size>=2 && wins==path.size
                Entry("${c.season} · ${if(full) "Golden Road" else "World champions"}","$wins of ${path.size} events won · ${domestic.size} domestic · ${majors.size} international",
                    teams=listOf(team),event=c.id)
            }.reversed()
        }
        "Championship sets" -> {
            val sets=mutableMapOf<Int,MutableList<Competition>>()
            for (c in major) c.pstats.forEachHead { id,team,gp ->
                if (team==c.placements.firstOrNull() && gp>0 && include(team)) sets.getOrPut(id){mutableListOf()}.add(c)
            }
            val available=major.map { it.defKey }.distinct()
            sets.entries.sortedByDescending { it.value.map { c -> c.defKey }.distinct().size }.map { (id,won) ->
                val keys=won.map { it.defKey }.distinct()
                val sweep=won.groupBy { it.season }.filter { (y,list) ->
                    val full=major.filter { it.season==y }
                    full.any { it.tier==CompTier.WORLDS } && full.size>=2 && full.all { it in list }
                }.keys
                Entry("${keys.size}/${available.size} international majors",keys.joinToString(" · ") { it.substringAfter(':').uppercase() } +
                    if(sweep.isEmpty()) "" else "\nInternational sweep · ${sweep.joinToString()}",listOf(id),event=won.last().id)
            }
        }
        "Predictions" -> competitions.filter { !it.done && it.teamIds.size>=2 && (club<0 || club in it.teamIds) }.flatMap { c ->
            val field=c.teamIds.filter { it>=0 && it !in c.placements.drop(1) }
            val weights=field.associateWith { 10.0.pow((w.teams[it].elo-1500)/400) }
            val sum=weights.values.sum()
            val ranked=field.sortedByDescending { weights[it] }
            ranked.mapIndexed { i,id ->
                val form=w.fixtures.asReversed().asSequence().filter { it.done && (it.a==id||it.b==id) }.take(5).count { it.winner==id }
                val tag=when { i==0 -> "Favourite"; i>=field.size/2 && form>=4 -> "Dark horse"; else -> "Contender" }
                Entry(tag,"%.1f%% title share · ${dev.uem.em.core.counted(form, "win")} in the last five results".format(100*weights.getValue(id)/sum),teams=listOf(id),event=c.id)
            }
        }
        "Upsets" -> w.fixtures.asSequence().filter { it.titleId==title && it.done && it.winnerOdds in 1..399 &&
            w.comps[it.compId].season<=year && (include(it.a)||include(it.b)) }.sortedBy { it.winnerOdds }.take(200).map {
                Entry("%.1f%% pre-match expectation".format(it.winnerOdds/10.0),"Winner first · ${w.comps[it.compId].season} · ${max(it.scoreA,it.scoreB)}–${min(it.scoreA,it.scoreB)}",teams=listOf(it.winner,if(it.winner==it.a) it.b else it.a),event=it.compId,fixture=it.id)
            }.toList()
        "Rivalries" -> {
            val games=w.fixtures.filter { f -> f.done && f.titleId==title && (include(f.a)||include(f.b)) &&
                w.comps[f.compId].let { c -> c.season<=year && c.tier in listOf(CompTier.INTERNATIONAL,CompTier.WORLDS) } }
            val teams=games.groupBy { min(it.a,it.b) to max(it.a,it.b) }
            val regions=games.groupBy { listOf(w.teams[it.a].region,w.teams[it.b].region).sorted() }
            ClubRivals.table(w,title,year,club) + regions.filter { it.key.first()!=it.key.last() }.entries.sortedByDescending { it.value.size }.map { (pair,fs) ->
                val wins=fs.count { w.teams[it.winner].region==pair.first() }
                Entry("Regional series","${pair.first()} $wins–${fs.size-wins} ${pair.last()}",fixture=fs.last().id)
            } + teams.filter { it.value.size>=2 }.entries.sortedByDescending { it.value.size }.map { (pair,fs) ->
                val wins=fs.count { it.winner==pair.first }
                Entry("International series","$wins–${fs.size-wins} · ${fs.count { it.bestOf>=5 }} long series",teams=pair.toList(),fixture=fs.last().id)
            }
        }
        "Big games" -> bigGames()
        else -> emptyList()
    }
}

private fun CareerBook.bigGames(): List<Entry> {
    val stats=mutableMapOf<Int,DoubleArray>()
    for (f in w.fixtures) {
        if(!f.done || f.titleId!=title || w.comps[f.compId].season!=year || !(include(f.a)||include(f.b))) continue
        val stage=w.comps[f.compId].stages.getOrNull(f.stageIdx) ?: continue
        val node=stage.bracket.firstOrNull { it.fixtureId==f.id }
        val record=BoxStore.get(w,f.id) ?: continue
        var a=0;var b=0
        for(g in record.games) {
            for (l in g.lines) {
                if(l.playerId<0 || !include(if(l.team==0) f.a else f.b)) continue
                val s=stats.getOrPut(l.playerId){ DoubleArray(8) }
                fun add(i:Int) { s[i]=s[i]+l.rating; s[i+1]++ }
                add(if(node==null) 0 else 2)
                if(node!=null && node.elimPlace>0 && (if(l.team==0)b else a)==f.bestOf/2) add(4)
                if(node?.isFinal==true) add(6)
            }
            if(g.winner==0) a++ else b++
        }
    }
    return stats.entries.sortedByDescending { it.value[3] }.map { (pid,s) ->
        fun avg(i:Int)=if(s[i+1]==0.0) "—" else "%.2f (%d)".format(s[i]/s[i+1],s[i+1].toInt())
        Entry("Rating · games","Group / league ${avg(0)} · knockout ${avg(2)}\nFacing exit ${avg(4)} · finals ${avg(6)}",listOf(pid))
    }
}
