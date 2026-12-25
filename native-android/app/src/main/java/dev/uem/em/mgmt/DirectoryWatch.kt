package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

@Serializable
data class PlayerFilter(
    val text:String="", val title:String="", val role:String="", val status:Int=0, val maxAge:Int=99,
    val country:String="", val ability:Int=0, val salary:Int=0
) {
    fun accepts(p:Player, day:Int, season:Int):Boolean {
        if (p.retired || p.ca<ability || (title.isNotEmpty() && p.titleId!=title)) return false
        if (role.isNotEmpty() && p.mainRole!=role || Dates.ageAt(p.birth,day)>maxAge) return false
        if (salary>0 && p.teamId>=0 && p.salary>salary) return false
        if (country.isNotEmpty() && country!=p.nat && country!=p.nat2 && country !in p.nats()) return false
        when (status) {
            1 -> if (p.teamId>=0) return false
            2 -> if (p.teamId<0 || p.contractEnd>season) return false
            3 -> if (!p.real) return false
        }
        return text.isBlank() || p.handle.contains(text,true) || "${p.first} ${p.last}".contains(text,true)
    }
}

@Serializable
class DirectoryWatch(val filter:PlayerFilter,var alerts:Boolean=false,
    @ProtoPacked var seen:IntArray=IntArray(0),@ProtoPacked var recent:IntArray=IntArray(0)) {
    class Result(val ids:IntArray,val top:List<Player>,val count:Int)
    data class Update(val watch:DirectoryWatch,val ids:IntArray,val fresh:IntArray)

    companion object {
        fun scan(w:World,filter:PlayerFilter,display:Boolean=true):Result {
            val seen=IntArray((w.players.size+31)/32)
            val rows=ArrayList<Player>()
            var count=0
            for (p in w.players) if (filter.accepts(p,w.day,w.season)) {
                count++
                seen[p.id/32]=seen[p.id/32] or (1 shl (p.id%32))
                if (display) rows.add(p)
            }
            if (display) rows.sortByDescending { it.ca }
            return Result(seen,rows.take(400),count)
        }
        fun changes(w:World):List<Update> = w.directoryWatches.filter { it.alerts }.map { watch ->
            val ids=scan(w,watch.filter,false).ids
            val fresh=IntList()
            for (i in ids.indices) {
                var bits=ids[i] and watch.seen.getOrElse(i){0}.inv()
                while (bits!=0) {
                    fresh.add(i*32+Integer.numberOfTrailingZeros(bits))
                    bits=bits and (bits-1)
                }
            }
            Update(watch,ids,fresh.toIntArray())
        }
        fun apply(w:World,updates:List<Update>) {
            for ((watch,ids,fresh) in updates) {
                val index=w.directoryWatches.indexOf(watch)
                if (index<0 || !watch.alerts) continue
                watch.seen=ids
                if (fresh.isEmpty()) continue
                watch.recent=fresh
                w.inbox.add(Message(w.day,"Scouting","Search ${index+1} · ${dev.uem.em.core.counted(fresh.size, "new match", "new matches")}",
                    "Open Players → Saved searches to review the new matches. Alerts are checked weekly."))
            }
        }
    }
}
