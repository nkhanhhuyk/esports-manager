package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ContactTest {
    private val world=Universe(Geography { File("src/main/assets",it).readText() },"crosscheck",2027)

    @Test fun wavesUseOnlyTheirLaneAndBackdoorProtectionTracksEscort() {
        for ((l,route) in LaneRoad.routes.withIndex()) {
            assertEquals(Battlefield.hearts.toList(),listOf(route.first(),route.last()))
            for ((i,x) in route.withIndex()) {
                if (i==0) continue
                val prev=route[i-1]
                assertTrue(Battlefield.d2(prev,x)<=2 && Battlefield.tide.clear(prev,x))
                assertEquals(x,LaneRoad.next(l,0,prev))
                assertEquals(prev,LaneRoad.next(l,1,x))
                if (l==1) assertTrue(kotlin.math.abs(x/Battlefield.W-20+(x%Battlefield.W-2)*18/26f)<=.51f)
            }
        }
        val mid=LaneRoad.routes[1]
        val heights=mid.map { LaneRoad.midY(Battlefield.x(it).toFloat()) }
        assertEquals(Battlefield.y(mid.first()).toFloat(),heights.first(),.001f)
        assertEquals(Battlefield.y(mid.last()).toFloat(),heights.last(),.001f)
        for ((a,b) in heights.zipWithNext()) assertEquals(32*18f/26f,a-b,.001f)
        assertEquals(20,LaneRoad.impact(100,false,false,true))
        assertEquals(100,LaneRoad.impact(100,true,false,true))
        assertTrue(LaneRoad.impact(100,true,true,true)<100)
        val ft=ArrayList<Double>()
        val fb=ArrayList<Double>()
        var kills=0
        var early=0
        repeat(120) { n ->
            val f=Fixture(Sport.TIDE,2027,n%8,2*n,2*n+1)
            val m=Engine.play(world,f,Orders(Plan.entries[n/8%3]),Orders(Plan.entries[n/24%3]),true)
            val total=m.beats.last().time.toDouble()
            val tower=m.beats.first { it.action==Action.TOWER }.time
            ft.add(tower/total)
            if (tower<22) early++
            fb.add(m.beats.first { it.action==Action.KILL }.time/total)
            kills+=m.beats.count { it.action==Action.KILL }
            for (s in m.scenes) for ((k,frame) in s.frames.withIndex()) {
                val tick=(s.index-1)*64+k
                val pieces=frame.field!!.pieces
                if (tick<88) assertFalse(pieces.any { it.kind==Piece.LEVIATHAN && it.hp>0 })
                if (tick<24) assertFalse(pieces.any { it.kind==Piece.CAMP && it.hp>0 })
                for (i in 0..5) {
                    val wave=pieces[i]
                    val prev=s.frames[maxOf(0,k-1)].field!!.pieces[i]
                    if (wave.hp>0 && prev.hp>0 && wave.cell!=prev.cell)
                        assertEquals(Island.next(i%3,i/3,prev.cell),wave.cell)
                }
            }
        }
        println("120 games · median first tower ${ft.sorted()[60]}, first kill ${fb.sorted()[60]}, pre-pit towers $early, kills $kills")
        assertTrue(ft.sorted()[60] in .27.. .45 && fb.sorted()[60] in .075.. .27 && early<24)
    }

    @Test fun clearCloseTargetsComeFirstEvenAfterDistantFire() {
        var shots=0
        var hits=0
        var ignored=0
        val maps=mutableSetOf<District>()
        repeat(120) { n ->
            val f=Fixture(Sport.WIRE,2027+n/64,n%8,n*2,n*2+1)
            val game=Engine.play(world,f,Orders(Plan.entries[n/8%3]),Orders(Plan.entries[n/24%3]),true)
            for (scene in game.scenes) {
                val d=scene.frames.first().field!!.district!!
                maps.add(d)
                val grid=scene.frames.first().field!!.terrain
                for (e in scene.casts) if (e.type==Effect.FIRE) {
                    val frame=scene.frames[e.tick]
                    val shooter=frame.units[e.from]
                    val target=frame.units[e.to]
                    val from=grid.id(shooter)
                    assertEquals(e.to,shooter.focus)
                    if (shooter.x!=target.x || shooter.y!=target.y) {
                        val bearing=kotlin.math.atan2((target.y-shooter.y).toFloat(),(target.x-shooter.x).toFloat())
                        assertEquals(0,Bearing.sector(Bearing.yaw(scene,e.tick,e.from),bearing))
                    }
                    if (grid.d2(from,grid.id(target))<=2) {
                        shots++
                        if (e.amount+e.absorbed+e.intercepted>0) hits++
                    } else for (i in 0..11) {
                        val q=frame.units[i]
                        if (q.hp==0 || i/6==e.from/6) continue
                        val b=grid.id(q)
                        if (grid.d2(from,b)<=2 && grid.clear(from,b) && frame.field!!.clouds.none { grid.obscured(from,b,it) }) ignored++
                    }
                }
            }
        }
        println("16 maps · adjacent hits $hits / $shots, ignored $ignored")
        assertEquals(District.venues.toSet(),maps)
        assertEquals(0,ignored)
        assertTrue(shots>500 && hits>shots*.94 && shots>hits)
    }
}
