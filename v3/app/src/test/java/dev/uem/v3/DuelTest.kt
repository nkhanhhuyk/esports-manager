package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class DuelTest {
    @Test fun eitherSideCanTurnAndAnswerIncomingFire() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"duels",2027)
        val rate=Array(2) { DoubleArray(2) }
        for ((index,revision) in listOf(10,12).withIndex()) {
            val faced=IntArray(2)
            val answered=IntArray(2)
            repeat(32) { n ->
                val game=Breachwire(w,Fixture(Sport.WIRE,2027,n%8,n*2,n*2+1),
                    Orders(),Orders(),true,revision).play()
                for (s in game.scenes) {
                    val shots=s.casts.filter { it.type==Effect.FIRE }
                    for (e in shots) {
                        val f=s.frames[e.tick]
                        val a=f.units[e.from]
                        val b=f.units[e.to]
                        assertEquals(e.to,a.focus)
                        if (a.x!=b.x || a.y!=b.y) {
                            val lens=kotlin.math.atan2((b.y-a.y).toFloat(),(b.x-a.x).toFloat())
                            assertEquals(0,Bearing.sector(Bearing.yaw(s,e.tick,e.from),lens))
                        }
                        if (b.hp<=0 || b.reload>0 || b.stun>0 || e.to==f.field!!.cutting ||
                            e.to==f.carrier && f.field.ready>0) continue
                        if ((a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y)>b.gun.range*b.gun.range) continue
                        val side=if (e.to/6==s.attack) 0 else 1
                        faced[side]++
                        if (shots.any { it.from==e.to && it.to==e.from && it.tick in e.tick..e.tick+4 }) answered[side]++
                    }
                }
            }
            for (side in 0..1) {
                rate[index][side]=answered[side].toDouble()/faced[side]
                println("revision $revision side $side: ${answered[side]} / ${faced[side]}")
                assertTrue(faced[side]>500)
            }
        }
        for (side in 0..1) assertTrue(rate[1][side]>rate[0][side])
    }
}
