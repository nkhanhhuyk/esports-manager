package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Outside the timing sample. Count actual purchases, casts and map outcomes,
 * without allocating historical timelines for a career or changing the rules. */
class ContentSurveyTest {
    @Test fun watchBothPools() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"southbank",2027)
        val rows=sortedMapOf<String,IntArray>()
        fun add(group:String,title:String,won:Boolean) {
            val stat=rows.getOrPut("$group,$title") { IntArray(2) }
            stat[0]++
            if (won) stat[1]++
        }
        val sample=System.getenv("V3_SURVEY")?.toIntOrNull()?.coerceIn(32,2000) ?: 96
        for (n in 0 until sample) for (sport in Sport.entries) {
            val f=Fixture(sport,2027+n/8%2,n%8,n*2%1000,n*2%1000+1)
            val a=Orders(Plan.entries[n/7%3])
            val b=Orders(Plan.entries[n/17%3])
            val m=Engine.play(w,f,a,b,true)
            val start=m.scenes.first().frames.first().field!!
            val end=m.scenes.last().frames.last().field!!
            fun win(i:Int)=m.score.winner==f.club(i/6)
            for ((i,id) in start.draft.withIndex()) {
                val name=start.alias(sport,i)
                val success=win(i)
                add(sport.name,name,success)
                add("Position",sport.roles[i%6]+" "+name,success)
                if(sport==Sport.TIDE) {
                    val h=Cast.heroes[id]
                    add("Class",h.school.name,success)
                    if (start.draft.indexOf(h.partner).let { it>=0 && it/6==i/6 })
                        add("Together",name+"+"+Cast.heroes[h.partner].kit.name,success)
                    if (start.draft.indexOf(h.counter).let { it>=0 && it/6!=i/6 })
                        add("Opponent",name+" vs "+Cast.heroes[h.counter].kit.name,success)
                    val k=end.builds[i]
                    for (r in k.items) add("Final build",r.title,success)
                    for (line in k.history) {
                        val item=line.substringAfter(" · ")
                        if (!item.startsWith("Sold ")) add("Purchased",item,success)
                    }
                    for (s in k.page) add("Sigil",s.name,success)
                    for (j in 0..1) if (k.casts[j]>0) add("Spell",k.spells[j].title,success)
                    if (i%6==1) add("Subjugate",k.stage.toString(),success)
                } else add("Corps",Cast.operatives[id].corps.name,success)
            }
            if (sport==Sport.TIDE) {
                val length=m.beats.last().time
                add("Basin",start.basin.title,win(0))
                add("Duration",((length/10)*10).toString()+"s",win(0))
                for (e in m.beats) if (e.action==Action.SURGE) add("Pit",start.basin.title,win(e.actor))
            } else for(scene in m.scenes) {
                val first=scene.frames.first()
                val last=scene.frames.last()
                val side=if (first.left<last.left) 0 else 1
                val map=first.field!!.district!!
                add("Attack",map.title,side==scene.attack)
                // Count each side only once, at its first last-player frame.
                val entered=BooleanArray(2)
                val close=BooleanArray(2)
                val grid=first.field!!.terrain
                for ((frameIndex,frame) in scene.frames.withIndex()) {
                    val alive=IntArray(2)
                    for (id in 0..11) if (frame.units[id].hp>0) alive[id/6]++
                    for (s in 0..1) if (!entered[s] && alive[s]==1 && alive[1-s]>0) {
                        add("Last standing","1v"+alive[1-s],side==s)
                        entered[s]=true
                        if (alive[1-s]==2) add("1v2 outcome",scene.outcome,side==s)
                    }
                    for (s in 0..1) if (alive[s]==1 && alive[1-s]==2) {
                        // Weight all live frames equally for a snapshot comparison.
                        // The final frozen state already knows the round result.
                        if (frameIndex<scene.frames.lastIndex) {
                            val job=if (scene.attack==s) "Attack" else "Defence"
                            val state=if (frame.fuse<0) "before" else "after"
                            add("1v2 snapshots","$job $state plant",side==s)
                        }
                        if (close[s]) continue
                        val lone=(s*6 until s*6+6).first { frame.units[it].hp>0 }
                        val at=grid.id(frame.units[lone])
                        val pair=((1-s)*6 until (1-s)*6+6).filter { frame.units[it].hp>0 }
                        fun exposed(id:Int):Boolean {
                            val b=grid.id(frame.units[id])
                            return grid.d2(at,b)<=9 && grid.clear(at,b) &&
                                frame.field!!.clouds.none { grid.obscured(at,b,it) }
                        }
                        if (pair.all { exposed(it) }) {
                            add("Two exposed within 3 tiles",scene.outcome,side==s)
                            close[s]=true
                        }
                    }
                }
                add("Round time",((scene.frames.size-1)/4).toString()+"s",side==scene.attack)
                for ((i,load) in first.field!!.loads.withIndex()) {
                    val won=i/6==side
                    add("Firearm",load.model.name,won)
                    add("Spend",((load.cost/500)*500).toString(),won)
                    load.guard?.let { add("Shield",it.title,won) }
                    load.gadget?.let { add("Gadget",it.title,won) }
                    load.grenade?.let { add("Grenade",it.name,won) }
                }
                for (e in scene.casts) {
                    if (e.name.endsWith(" grenade")) add("Thrown",e.name,e.from/6==side)
                    if (e.intercepted>0) add("Cover hit",e.type.name,e.from/6==side)
                }
            }
        }
        val output=File("build/v3-survey.csv")
        output.printWriter().use { writer ->
            writer.println("group,entry,count,wins")
            for ((key,v) in rows) writer.println("$key,${v[0]},${v[1]}")
        }
        val counts=rows.keys.groupingBy { it.substringBefore(',') }.eachCount()
        println("$sample pairs · $counts")
        println(rows.filterKeys { it.startsWith("Attack,") }.mapValues { it.value.toList() })
        assertEquals(16,counts["Attack"])
        assertEquals(3,counts["Basin"])
        assertEquals(12,counts["Grenade"])
    }
}
