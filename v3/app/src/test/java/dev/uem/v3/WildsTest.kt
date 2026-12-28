package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class WildsTest {
    @Test fun wavesLoseIndividualFighters() {
        val pack=Formation()
        assertEquals(listOf(30,30,30,19,19),pack.hp.toList())
        repeat(5) { n ->
            assertEquals(n,pack.front)
            assertTrue(pack.take(99)>0)
            assertEquals(4-n,pack.hp.count { it>0 })
        }
        pack.reset()
        assertEquals(0,pack.front)
        assertEquals(128,pack.hp.sum())
    }

    @Test fun campsWavesAndBothPitsRemainLiveAcrossChapters() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"delta",2027)
        val taken=mutableSetOf<Creature>()
        val effects=mutableSetOf<Int>()
        var both=0
        var newWaves=0
        var repeated=0
        repeat(108) { n ->
            val f=Fixture(Sport.TIDE,2027,n,2*n,2*n+1)
            val a=Orders(Plan.entries[n%3])
            val b=Orders(Plan.entries[n/3%3])
            val m=Engine.play(w,f,a,b,true)
            assertEquals(m.score,Engine.play(w,f,a,b,false).score)
            val fields=m.scenes.flatMap { it.frames }.map { it.field!! }
            val start=fields.first().pieces
            assertEquals(16,start.count { it.kind==Piece.CAMP })
            for (quadrant in start.filter { it.kind==Piece.CAMP }.chunked(4)) {
                assertEquals(1,quadrant.count { it.creature!!.buff })
                assertEquals(3,quadrant.count { it.creature in Creature.packs })
            }
            assertEquals(2,start.count { it.kind==Piece.LEVIATHAN })
            assertTrue(start.all { fields.first().terrain.open(it.cell) })
            assertEquals(18,start.filter { it.creature!=null }.map { it.cell }.distinct().size)
            val waves=start.filter { it.kind==Piece.WAVE }
            assertEquals(6,waves.size)
            assertTrue(waves.all { it.members.size==5 && it.members.all { hp->hp>0 } })
            for ((prev,field) in fields.zipWithNext()) {
                effects.addAll(field.blessings)
                for ((i,obj) in field.pieces.withIndex()) {
                    val before=prev.pieces.getOrNull(i)
                    if(before==null) {
                        // New reserve slots append after the original pieces.
                        assertEquals(Piece.WAVE,obj.kind)
                        assertEquals(5,obj.members.size)
                        assertEquals(obj.hp,obj.members.sum())
                        newWaves++
                        continue
                    }
                    if (obj.kind==Piece.WAVE) {
                        assertEquals(obj.hp,obj.members.sum())
                        if (before.hp==0 && obj.hp>0) {
                            assertEquals(5,obj.members.size)
                            newWaves++
                        }
                    }
                    if (before.creature!=null && before.hp>0 && obj.hp==0) taken.add(before.creature)
                }
            }
            val c=fields.last().captures
            assertEquals(c.sum(),m.beats.count { it.action==Action.SURGE })
            if (c[0]+c[2]>0 && c[1]+c[3]>0) both++
            if (c[0]+c[2]>=3) repeated++
        }
        println("108 fixtures both pits=$both full northwest sequence=$repeated waves=$newWaves creatures=$taken buff states=$effects")
        assertTrue(newWaves>0 && both>0 && repeated>0)
        assertTrue(effects.containsAll(listOf(1,2,3)))
        assertEquals(Creature.entries.toSet(),taken)
    }
}
