package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CurrentTest {
    @Test fun frontsAttacksAndVisionSurviveRecording() {
        val world=Universe(Geography { File("src/main/assets",it).readText() },"crosscheck",2027)
        val patterns=mutableSetOf<SurgePattern>()
        var stacked=0
        var crashes=0
        var rebounds=0
        var swept=0
        var denied=0
        var steals=0
        var ambushes=0
        var strikes=0
        var dodged=0
        var captures=0
        val elapsed=mutableListOf<Int>()
        repeat(48) { n->
            val f=Fixture(Sport.TIDE,2027,n%8,2*n,2*n+1)
            val a=Orders(Plan.entries[n/8%3])
            val b=Orders(Plan.entries[n/24%3])
            val m=Engine.play(world,f,a,b,true)
            assertEquals(m.score,Engine.play(world,f,a,b,false).score)
            var previous=m.scenes.first().frames.first().field!!
            val start=IntArray(2) { -1 }
            val hit=IntArray(6) { -1 }
            var tick=0
            for(scene in m.scenes) for(frame in scene.frames.drop(1)) {
                tick++
                val field=frame.field!!
                val state=field.tideState!!
                val grid=field.terrain
                if(state.spotted!=0) swept++
                for(w in state.warnings) {
                    patterns.add(w.pattern)
                    assertTrue(w.left in 1..6)
                    if(w.left<4) assertTrue(previous.tideState!!.warnings.any {
                        it.source==w.source && it.cell==w.cell && it.left==w.left+1 })
                }
                for(w in previous.tideState!!.warnings) if(w.left==1) {
                    val blows=field.attacks.filter { it.from==w.source && it.target>=0 && w.pattern.hits(grid.clearDistance2(w.cell,it.to)) }
                    if(blows.isEmpty()) dodged++ else strikes++
                }
                val pits=field.pieces.filter { it.kind==Piece.LEVIATHAN }
                for((idx,pit) in pits.withIndex()) {
                    if(pit.hp==pit.max) start[idx]=-1
                    if(pit.hp in 1 until pit.max && start[idx]<0) start[idx]=tick
                    if(pit.hp==0 && start[idx]>=0) {
                        elapsed.add(tick-start[idx])
                        start[idx]=-1
                    }
                }
                val packs=field.pieces.filter { it.kind==Piece.WAVE && it.hp>0 }
                for(i in 0..5) {
                    val line=packs.filter { it.side==i/3 && it.lane==i%3 }
                    assertEquals(line.size,line.map { it.cell }.distinct().size)
                    if(tick%28==0) assertTrue(line.any { grid.d2(it.cell,Island.homes[i/3])<=2 && it.members.size==5 })
                    if(line.size>1 && line.any { p->line.any { q-> q!=p && grid.d2(p.cell,q.cell)<=4 } }) stacked++
                    val tower=field.pieces.firstOrNull { it.kind==Piece.SPIRE && it.lane==i%3 && it.side!=i/3 && it.hp>0 } ?: continue
                    if(line.any { grid.d2(it.cell,tower.cell)<=9 }) {
                        if(hit[i]<0) crashes++
                        hit[i]=tick
                    }
                    if(hit[i]>=0 && tick-hit[i] in 4..44 && line.none { grid.d2(it.cell,tower.cell)<=36 } &&
                        packs.any { it.side==tower.side && it.lane==tower.lane && grid.d2(it.cell,tower.cell) in 37..100 &&
                            grid.d2(it.cell,Island.homes[tower.side])>grid.d2(tower.cell,Island.homes[tower.side]) }) {
                        rebounds++
                        hit[i]=-1
                    }
                }
                previous=field
            }
            val end=previous.tideState!!
            denied+=end.denied
            steals+=end.steals
            ambushes+=end.ambushes
            captures+=previous.captures.sum()
        }
        println("48 matches stacked frames $stacked, crashes $crashes, rebounds $rebounds, warnings with hits $strikes, empty $dodged, denied $denied, suppressed $swept, ambushes $ambushes, steals $steals/$captures, median pit ticks ${elapsed.sorted()[elapsed.size/2]}")
        assertEquals(SurgePattern.entries.toSet(),patterns)
        assertTrue(stacked>0 && crashes>0 && rebounds>0 && strikes>0 && dodged>0)
        assertTrue(swept>0 && denied>0 && ambushes>0 && steals in 1 until captures)
        assertTrue(elapsed.sorted()[elapsed.size/2]>=10)
    }
}
