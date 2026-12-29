package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class RotationTest {
    @Test fun compareClashesAndGanks() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"rally",2027)
        fun sample(version:Int):IntArray {
            var gank=0; var grouped=0; var full=0; var kills=0
            repeat(48) { n ->
                val f=Fixture(Sport.TIDE,2027,n%8,n*2,n*2+1)
                val m=Sundertide(w,f,Orders(Plan.entries[n%3]),Orders(Plan.entries[n/3%3]),true,version).play()
                val flags=BooleanArray(2)
                var mass=0
                kills+=m.score.left+m.score.right
                for(s in m.scenes) for(e in s.casts) {
                    if(e.from/6==e.to/6 || e.amount+e.absorbed<=0) continue
                    val frame=s.frames[e.tick]
                    val g=frame.field!!.terrain
                    val centre=g.id(frame.units[e.to])
                    val nearby=frame.units.indices.filter {
                        (it==e.to || frame.units[it].hp>0) && g.d2(g.id(frame.units[it]),centre)<=64
                    }
                    val blue=nearby.count { it<6 }
                    if(s.time*4+e.tick>=88) mass=maxOf(mass,minOf(blue,nearby.size-blue))
                    else if(e.from%6==1 && e.to%6 in listOf(0,2,3,4) &&
                        nearby.any { it/6==e.from/6 && it%6 in listOf(0,2,3) }) flags[e.from/6]=true
                }
                if(mass>=4) grouped++
                if(mass==6) { full++; println("Full $version $n") }
                gank+=flags.count { it }
            }
            println("Revision $version ganks $gank/96, grouped $grouped/48, full $full/48, kills $kills")
            return intArrayOf(gank,grouped,full)
        }
        val then=sample(23)
        val now=sample(25)
        val originalIsland=sample(27)
        val island=sample(29)
        val live=sample(31)
        assertTrue(live[1]>=16)
        assertTrue(live[0]>=originalIsland[0])
        assertTrue(island[1]>=16)
        assertTrue(island[1]>originalIsland[1])
        assertTrue(island[0]>=originalIsland[0])
        assertTrue(now[0]>then[0])
        assertTrue(now[1]>then[1])
        assertTrue(now[1]>=16)
    }
}
