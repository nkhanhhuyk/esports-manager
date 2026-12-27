package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SpatialTest {
    private val w=Universe(Geography { File("src/main/assets",it).readText() },"spatial",2027)

    @Test fun navigationCannotCrossCornersOrSolidObjects() {
        for (grid in listOf(Battlefield.tide,Battlefield.wire)) {
            for (a in grid.cells) for (b in grid.cells) {
                assertEquals(grid.clear(a,b),grid.clear(b,a))
                val n=grid.step(a,b)
                assertTrue(grid.open(n) && grid.clear(a,n) && Battlefield.d2(a,n)<=2)
                assertEquals(a==b,n==a)
            }
        }
        fun c(x:Int,y:Int)=Battlefield.cell(x,y)
        assertFalse(Battlefield.wire.clear(c(3,7),c(3,10)))
        assertFalse(Battlefield.wire.clear(c(2,8),c(3,7)))
        assertFalse(Battlefield.wire.clear(c(6,5),c(8,5)))
        assertTrue(Battlefield.obscured(c(1,3),c(9,3),c(6,3)))
        assertFalse(Battlefield.obscured(c(1,3),c(9,3),c(6,5)))
    }

    @Test fun gunsNeedOpenSightAndObjectivesNeedBodies() {
        var shots=0
        val planted=IntArray(2)
        var cuts=0
        var detonations=0
        var rotations=0
        var drops=0
        var smokes=0
        repeat(24) { n ->
            val f=Fixture(Sport.WIRE,2027,n,2*n,2*n+1)
            val m=Breachwire(w,f,Orders(Plan.RUSH),Orders(Plan.CONTROL),true).play()
            for (scene in m.scenes) {
                val start=scene.frames.first()
                assertTrue(start.field!!.vision[0] and 0xfc0 == 0)
                if (scene.frames.any { it.carrier<0 }) drops++
                if (start.siteX!=scene.frames.last().siteX) rotations++
                for (frame in scene.frames) {
                    if (frame.field!!.clouds.isNotEmpty()) smokes++
                    for (u in frame.units) assertTrue(Battlefield.wire.open(Battlefield.id(u)))
                }
                for (e in scene.casts) {
                    val frame=scene.frames[e.tick]
                    val p=frame.units[e.from]
                    val q=frame.units[e.to]
                    val a=Battlefield.id(p)
                    val b=Battlefield.id(q)
                    when (e.type) {
                        Effect.FIRE -> {
                            shots++
                            assertTrue(Battlefield.wire.clear(a,b))
                            assertTrue(frame.field!!.clouds.none { Battlefield.obscured(a,b,it) })
                            assertTrue(Battlefield.d2(a,b)*1024<=p.gun.range*p.gun.range)
                        }
                        Effect.PLANT, Effect.DISARM -> {
                            if (e.type==Effect.PLANT) planted[scene.zone]++ else cuts++
                            assertTrue(Battlefield.d2(a,Battlefield.sites[scene.zone])<=2)
                            assertTrue(p.hp>0)
                        }
                        Effect.BOMB -> detonations++
                        else -> Unit
                    }
                }
            }
        }
        println("shots=$shots plants=${planted.toList()} cuts=$cuts blasts=$detonations rotations=$rotations drops=$drops smoke ticks=$smokes")
        assertTrue(listOf(shots,cuts,detonations,rotations,drops,smokes).all { it>0 } && planted.all { it>0 })
    }
}
