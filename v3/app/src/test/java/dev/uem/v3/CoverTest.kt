package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CoverTest {
    private val grid=Battlefield.tide
    private val at=grid.cell(15,11)
    private val front=grid.cell(18,11)
    private val rear=grid.cell(12,11)

    @Test fun carriedGearCoversItsOwnerOnlyAndCannotRefill() {
        val line=CoverLine(grid)
        line.ready(1,Guard.HAND,at,front,true)
        val frame=line.snapshot()
        assertEquals(0,line.block(rear,at,1,20))
        assertEquals(0,line.block(front,at,2,20))
        assertEquals(4,line.block(front,at,1,4))
        line.ready(1,Guard.HAND,at,rear,true)
        assertEquals(0,line.block(front,at,1,20))
        assertEquals(6,line.block(rear,at,1,20))
        line.ready(1,Guard.HAND,at,rear,true)
        assertTrue(line.snapshot().isEmpty())
        assertEquals(10,frame.single().life)
        assertEquals(front,frame.single().facing)
    }

    @Test fun fanfoldExtendsToAnAllyOnlyWhileBraced() {
        val line=CoverLine(grid)
        line.ready(1,Guard.EXTEND,at,front,false)
        assertEquals(0,line.block(front,at-1,2,8))
        line.ready(1,Guard.EXTEND,at,front,true)
        assertEquals(8,line.block(front,at-1,2,8))
        line.ready(1,Guard.EXTEND,at,front,false)
        assertEquals(8,line.snapshot().single().life)
        line.fallen(1)
        assertTrue(line.snapshot().isEmpty())
    }

    @Test fun staticCoverStopsCrossingShotsAndCanBeBreached() {
        val line=CoverLine(grid)
        line.ready(5,Guard.WALL,at,front,true)
        line.ready(5,Guard.WALL,at+2,rear,true)
        line.fallen(5)
        assertEquals(at,line.snapshot().single().cell)
        assertEquals(0,line.block(front,at+1,3,20))
        assertEquals(0,line.block(rear,at-1,3,20))
        assertEquals(20,line.block(front,at-1,3,20))
        assertEquals(0,line.breach(rear))
        assertEquals(14,line.breach(at))
        assertTrue(line.snapshot().isEmpty())
        line.barrier(1,at,front,10)
        line.expire(21)
        assertEquals(22,line.block(front,at,3,22))
        line.expire(22)
        assertTrue(line.snapshot().isEmpty())
        for (d in District.venues) {
            val gates=CoverLine(d.grid)
            gates.reset(d)
            assertEquals(d.main.toSet(),gates.snapshot().map { it.cell }.toSet())
            assertTrue(gates.breach(d.main.first())>=18)
        }
    }

    @Test fun actualRoundCoverHasIndependentDurability() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"flanks",2027)
        val guards=mutableSetOf<Guard>()
        var hits=0
        var breaches=0
        var barriers=0
        for ((i,d) in District.venues.withIndex()) {
            val f=Fixture(Sport.WIRE,2027,i%8,i*2,i*2+1,d.name)
            val m=Engine.play(w,f,Orders(),Orders(Plan.CONTROL),true)
            assertEquals(m.score,Engine.play(w,f,Orders(),Orders(Plan.CONTROL),false).score)
            for (scene in m.scenes) {
                val first=scene.frames.first()
                assertEquals(d.exits,first.field!!.cover.size)
                for ((id,kit) in first.field!!.loads.withIndex()) {
                    assertEquals(kit.armour-(kit.guard?.life ?: 0),first.units[id].shield)
                    assertEquals(kit.model.name,first.weaponLabel(id))
                }
                for (frame in scene.frames) for (c in frame.field!!.cover) {
                    assertTrue(c.life in 1..c.max)
                    if (c.carried) assertTrue(frame.units[c.owner].hp>0)
                    if (c.owner>=0 && c.guard==null) barriers++
                    c.guard?.let { guards+=it }
                }
                hits+=scene.casts.count { it.type==Effect.FIRE && it.intercepted>0 }
                breaches+=scene.casts.count { it.type==Effect.BREACH && it.intercepted>0 }
            }
        }
        println("Blocked shots $hits, breaches $breaches, barrier frames $barriers")
        assertEquals(Guard.entries.toSet(),guards)
        assertTrue(hits>0 && breaches>0 && barriers>0)
    }
}
