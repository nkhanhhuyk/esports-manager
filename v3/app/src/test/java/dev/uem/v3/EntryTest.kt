package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class EntryTest {
    @Test fun callsUseRealSightLinesAndComeFromRecordedPlay() {
        val world=Universe(Geography { File("src/main/assets",it).readText() },"trade",2027)
        val actions=IntArray(Entry.entries.size)
        var pairs=0
        var exposed=0
        var won=0
        repeat(48) { n->
            val f=Fixture(Sport.WIRE,2027+n/8%2,n%8,n*2,n*2+1)
            val a=Orders(Plan.entries[n/8%3])
            val b=Orders(Plan.entries[n/3%3])
            val m=Engine.play(world,f,a,b,true)
            assertEquals(m.score,Engine.play(world,f,a,b,false).score)
            for(scene in m.scenes) {
                val grid=scene.frames.first().field!!.terrain
                val winner=if(scene.frames.last().left>scene.frames.first().left) 0 else 1
                for((k,frame) in scene.frames.withIndex()) {
                    val field=frame.field!!
                    if(field.moves.count { it==Entry.SWING }>=2) pairs++
                    if(k<scene.frames.lastIndex) {
                        val left=frame.units.take(6).count { it.hp>0 }
                        val right=frame.units.drop(6).count { it.hp>0 }
                        if(left+right==3 && minOf(left,right)==1) {
                            exposed++
                            if((if(winner==0) left else right)==1) won++
                        }
                    }
                    for((i,action) in field.moves.withIndex()) {
                        actions[action.ordinal]++
                        val at=grid.id(frame.units[i])
                        if(action==Entry.CLEAR) {
                            assertTrue(grid.clear(at,field.angles[i]))
                            assertTrue(grid.d2(at,field.angles[i])>=9)
                        }
                        if(action==Entry.CROSS) assertTrue(scene.casts.any { it.tick==k && it.from==i && it.type==Effect.FIRE })
                        if(action==Entry.WAIT || action==Entry.SWING) assertEquals(scene.attack,i/6)
                    }
                }
            }
        }
        println("Tactics ${Entry.entries.zip(actions.toList())}, paired frames $pairs, 1v2 frames $won/$exposed")
        assertTrue(actions.all { it>0 })
        assertTrue(pairs>0)
    }
}
