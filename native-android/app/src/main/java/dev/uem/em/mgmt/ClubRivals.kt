package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.model.*
import dev.uem.em.mgmt.CareerBook.Entry

/** Derive the rivalry at the selected date. Past finals count more than a routine series. */
object ClubRivals {
    private fun pair(a:Int,b:Int) = minOf(a,b) to maxOf(a,b)
    private class Record {
        var first=0; var second=0; var finals=0; var upsets=0; var transfers=0
        var fixture=-1; var day=-1; var points=0
    }
    fun table(w:World,title:String,year:Int,club:Int=-1,opponent:Int=-1): List<Entry> {
        val pairs=HashMap<Pair<Int,Int>,Record>()
        val finals=HashSet<Int>()
        fun relevant(a:Int,b:Int):Boolean {
            if (a==b || a !in w.teams.indices || b !in w.teams.indices) return false
            if (club>=0 && a!=club && b!=club || opponent>=0 && a!=opponent && b!=opponent) return false
            val x=w.teams[a]; val y=w.teams[b]
            return x.titleId==title && y.titleId==title && x.nationalOf.isEmpty() && y.nationalOf.isEmpty() &&
                x.kind.isEmpty() && y.kind.isEmpty() && x.orgId!=y.orgId
        }
        for(c in w.comps) if(c.titleId==title && c.season in year-3..year && c.done && (club<0 || club in c.teamIds))
            ChampionshipMemory.final(w,c)?.let { finals.add(it.id) }
        for (f in w.fixtures) {
            if(!f.done || f.titleId!=title || !relevant(f.a,f.b)) continue
            val season=w.comps.getOrNull(f.compId)?.season ?: continue
            if(season !in year-3..year) continue
            val key=pair(f.a,f.b)
            val r=pairs.getOrPut(key) { Record() }
            if(f.winner==key.first) r.first++ else r.second++
            if(f.day>r.day) { r.fixture=f.id; r.day=f.day }
            val weight=4-(year-season)
            r.points+=weight
            if(f.id in finals) { r.finals++; r.points+=weight*4 }
            if(f.winnerOdds in 1..300) { r.upsets++; r.points+=weight*2 }
            if(w.teams[f.a].region==w.teams[f.b].region) r.points+=weight
        }
        for(tr in w.transfers) {
            if(tr.season !in year-3..year || tr.fee<=0 || !relevant(tr.toTeam,tr.fromTeam)) continue
            val r=pairs[pair(tr.fromTeam,tr.toTeam)] ?: continue
            // A paid move between direct rivals adds tension. Neither side is accused of misconduct.
            if (r.finals>0 || w.teams[tr.fromTeam].region==w.teams[tr.toTeam].region) {
                r.transfers++
                r.points+=3*(4-(year-tr.season))
            }
        }
        return pairs.entries.filter { (_,r) -> r.first+r.second>=2 && r.points>=12 }
            .sortedWith(compareByDescending<Map.Entry<Pair<Int,Int>,Record>> { it.value.points }
                .thenBy { it.key.first }.thenBy { it.key.second }).take(50).map { (teams,r) ->
                val name=when {
                    r.finals>=2 -> "Finals rivals"
                    r.transfers>0 -> "Transfer rivals"
                    r.upsets>0 -> "Upset rivals"
                    w.teams[teams.first].region==w.teams[teams.second].region -> "Regional rivals"
                    else -> "Competitive rivals"
                }
                Entry("$name · ${r.points}", "${r.first}–${r.second} · ${counted(r.finals, "final")} · ${counted(r.upsets, "upset")} · ${counted(r.transfers, "paid move")}",
                    teams=teams.toList(),fixture=r.fixture)
            }
    }
}
