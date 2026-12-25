package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.model.*
import dev.uem.em.mgmt.CareerBook.Entry

object ManagerRecord {
    private fun gain(w: World,key: String,n: Int) {
        w.managerStanding[key]=((w.managerStanding[key] ?: 0)+n).coerceIn(0,100)
    }
    fun win(w: World,f: Fixture) {
        if (f.winner>=0 && f.winner==w.nationalTeam) { gain(w,"Game · ${f.titleId}",1); gain(w,"Specialty · international",1); return }
        if (!w.isUserTeam(f.winner) || w.sacked || w.spectator) return
        val t=w.teams[f.winner]
        // (An amateur club you run counts too, play-offs no more than any series.)
        val amateur=AmateurJobs.amateur(t)
        if ((t.kind.isNotEmpty() && !amateur) || t.nationalOf.isNotEmpty()) return
        val points=if (f.nodeId.isEmpty() || amateur) 1 else 2
        gain(w,"Game · ${t.titleId}",points)
        gain(w,"Region · ${t.region}",points)
        if (f.winnerOdds in 1..350) gain(w,"Specialty · upsets",3)
        if (w.comps[f.compId].tier in listOf(CompTier.WORLDS,CompTier.INTERNATIONAL))
            gain(w,"Specialty · international",2)
    }
    fun promote(w: World,t: Team,p: Player) {
        if (w.isUserTeam(t.id) && !w.sacked && !w.spectator &&
            p.career.count { it.type=="promoted" && it.teamId==t.id }==1)
            gain(w,"Specialty · development",3)
    }
    fun fit(w: World,t: Team): Int {
        val title=w.managerStanding["Game · ${t.titleId}"] ?: 0
        val region=w.managerStanding["Region · ${t.region}"] ?: 0
        val specialty=when (w.orgs.getOrNull(t.orgId)?.strategy) {
            "development","patient" -> "development"
            "moneyball","domestic" -> "upsets"
            else -> "international"
        }
        return (title+region+(w.managerStanding["Specialty · $specialty"] ?: 0))/30
    }

    /** Dated general-manager spells and the user's recorded tenures share the same credit rules. */
    fun hall(w: World,title: String,year: Int,club: Int): List<Entry> {
        class Period(val id:Int,val from:Int,val until:Int)
        class Total(var series:Int=0,var wins:Int=0,var trophies:Int=0)
        val periods=HashMap<Int,MutableList<Period>>()
        fun add(org:Int,p:Period) { periods.getOrPut(org){ArrayList()}.add(p) }
        for (job in w.tenures) add(job.org,Period(-1,job.day,job.until))
        for (s in w.staff) for (job in s.spells) if (job.role=="general-manager")
            w.teams.getOrNull(job.teamId)?.let { add(it.orgId,Period(s.id,job.from,job.to)) }
        val totals=HashMap<Int,Total>()
        val ends=HashMap<Int,Int>()
        fun credit(team:Int,day:Int,action:(Total)->Unit) {
            if (club>=0 && team!=club) return
            val t=w.teams.getOrNull(team) ?: return
            if (t.nationalOf.isNotEmpty() || (t.kind.isNotEmpty() && !AmateurJobs.amateur(t))) return
            val jobs=periods[t.orgId] ?: return
            val active=jobs.filter { it.from<=day && (it.until<0 || it.until>=day) }
            val person=active.firstOrNull { it.id<0 } ?: active.maxByOrNull { it.from } ?: return
            action(totals.getOrPut(person.id){Total()})
        }
        for (f in w.fixtures) {
            if (!f.done || f.titleId!=title || w.comps[f.compId].season>year) continue
            ends[f.compId]=maxOf(ends[f.compId] ?: 0,f.day)
            for (id in intArrayOf(f.a,f.b)) credit(id,f.day) { it.series++; if (id==f.winner) it.wins++ }
        }
        for ((id,day) in ends) {
            val c=w.comps[id]
            if (Milestones.counts(c)) c.placements.firstOrNull()?.let { winner -> credit(winner,day) { it.trophies++ } }
        }
        return totals.entries.sortedByDescending { it.value.wins+25*it.value.trophies }.mapIndexed { index,(id,v) ->
            Entry("#${index+1} · "+(if (id<0) "Your career" else "General manager"),
                "${counted(v.wins+25*v.trophies,"point")} · ${v.wins}/${v.series} series · ${counted(v.trophies,"title")}",staff=id)
        }
    }
}
