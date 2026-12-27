package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class LaningTest {
    private val w=Universe(Geography { File("src/main/assets",it).readText() },"waves",2027)

    @Test fun revision11FirstSpawnsAreStaggeredAndFarmingPrecedesRiverFights() {
        val farm=IntArray(6)
        var before=0
        var after=0
        var trades=0
        var clears=0
        val routes=mutableSetOf<Int>()
        repeat(48) { n->
            val f=Fixture(Sport.TIDE,2027,n%8,n*2,n*2+1)
            val a=Orders(Plan.entries[n%3])
            val b=Orders(Plan.entries[n/3%3])
            val old=Sundertide(w,f,a,b,true,9).play()
            val game=Sundertide(w,f,a,b,true,11).play()
            assertEquals(game.score,Sundertide(w,f,a,b,false,11).play().score)
            assertEquals(16,old.scenes.first().frames.first().field!!.pieces.count { it.kind==Piece.CAMP && it.hp>0 })
            fun frame(k:Int)=game.scenes[k/64].frames[k%64]
            val initial=frame(0).field!!
            val mobs=initial.pieces.withIndex().filter { it.value.creature!=null }
            assertEquals(18,mobs.size)
            assertTrue(mobs.all { it.value.hp==0 })
            assertEquals(mapOf(24 to 4,32 to 12,112 to 1,132 to 1),mobs.groupingBy { it.value.readyIn }.eachCount())
            for ((id,mob) in mobs) {
                if (mob.kind==Piece.CAMP) for ((_,pit) in mobs) if (pit.kind==Piece.LEVIATHAN)
                    assertTrue(Battlefield.d2(mob.cell,pit.cell)>=9)
                for (k in 0 until mob.readyIn) {
                    val token=frame(k).field!!.pieces[id]
                    assertEquals(0,token.hp)
                    assertEquals(mob.readyIn-k,token.readyIn)
                }
                assertTrue(frame(mob.readyIn).field!!.pieces[id].hp>0)
            }
            for (k in 0 until 112) {
                val field=frame(k).field!!
                for (s in listOf(0,6)) {
                    assertEquals(0,field.jobs[s])
                    assertEquals(1,field.jobs[s+2])
                    assertEquals(2,field.jobs[s+3])
                    assertEquals(2,field.jobs[s+4])
                }
                if (k==0) continue
                val prev=frame(k-1).field!!
                for (id in field.builds.indices) {
                    val gain=field.builds[id].cs-prev.builds[id].cs
                    assertTrue(gain in 0..1)
                    if (gain>0) {
                        val l=field.jobs[id]
                        assertTrue(l in 0..2)
                        val wave=(1-id/6)*3+l
                        assertTrue(field.pieces[wave].members.count { it>0 }<prev.pieces[wave].members.count { it>0 })
                    }
                }
            }
            before+=old.scenes[1].frames[47].units.sumOf { it.kills }
            after+=frame(111).units.sumOf { it.kills }
            trades+=game.scenes.take(2).sumOf { s-> s.casts.count { e->
                e.tick+64*(s.index-1)<112 && e.from/6!=e.to/6 } }
            for ((id,build) in frame(111).field!!.builds.withIndex()) {
                farm[id%6]+=build.cs
                clears+=build.clears
                if (id%6==1) routes+=frame(76).field!!.builds[id].clears
            }
        }
        println("48 openings: early kills $before -> $after, attacks $trades, CS ${farm.toList()}, clears $clears, early routes $routes")
        assertTrue(after in 1 until before/2 && trades>480)
        assertTrue(farm[0]>384 && farm[2]>384 && farm[3]>384)
        assertTrue(farm[4]+farm[5]<farm[3]/4)
        assertTrue(routes.size>1 && clears>192)
    }
}
