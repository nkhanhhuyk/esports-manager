package dev.uem.v3

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FootprintTest {
    private val world=Universe(Geography { File("src/main/assets",it).readText() },"rally",2027)
    @Test fun coastsAndOuterRoutes() {
        for(b in Basin.entries) {
            val banks=b.island
            assertTrue(banks.grid.cells.size>b.island27.grid.cells.size*1.35)
            for(g in listOf(banks.grid,banks.broken)) {
                for(n in b.nests+b.pit) assertTrue(g.open(Island.lift(n)) && g.open(Island.mirror(Island.lift(n))))
                for(road in Island.roads) {
                    assertEquals(Island.homes.first(),road.first())
                    assertEquals(Island.homes.last(),road.last())
                    for(i in 1..road.lastIndex) assertTrue(g.clear(road[i-1],road[i]))
                }
            }
        }
        for(d in District.venues) {
            val a=d.annex
            assertTrue(a.grid.cells.size>d.annex26.grid.cells.size*1.25)
            for(n in a.sites+a.main+a.split+a.flank.filter { it>=0 }.toIntArray()) assertTrue(a.grid.open(n))
            for(i in 0..5) for(s in listOf(true,false)) assertTrue(a.grid.open(a.spawn(s,i)))
        }
    }

    @Test fun hostileHitsAndSupportAreDifferent() {
        var hits=0; var support=0; var outside=0
        for((n,d) in District.venues.withIndex()) for(sport in Sport.entries) {
            val f=Fixture(sport,2027,n%8,n*2,n*2+1,if(sport==Sport.WIRE) d.name else "")
            val m=Engine.play(world,f,Orders(),Orders(Plan.CONTROL),true)
            assertEquals(m.score,Engine.play(world,f,Orders(),Orders(Plan.CONTROL),false).score)
            val g=m.scenes.first().frames.first().field!!.terrain
            if(sport==Sport.WIRE && m.scenes.any { scene->scene.frames.any { frame -> frame.units.any {
                val x=g.id(it)%g.cols
                x !in d.annex.lift(0)..d.annex.lift(d.cols-1)
            } } }) outside++
            for(scene in m.scenes) for(e in scene.casts) {
                if(e.type==Effect.HEAL || e.type==Effect.SHIELD) {
                    assertEquals(e.from/6,e.to/6); support++
                } else if(e.from==e.to && e.type==Effect.ARC && e.absorbed>0) {
                    // Removing the user’s own expired ward is logged as shield absorption.
                    assertEquals("Aegis ends",e.name)
                    assertEquals(0,e.amount)
                } else if(e.amount+e.absorbed>0 || e.type==Effect.FIRE) {
                    assertNotEquals(e.from/6,e.to/6); hits++
                }
            }
        }
        println("Hostile hits or shots $hits, support $support, districts with wing movement $outside")
        assertTrue(hits>0 && support>0 && outside>0)
    }
}
