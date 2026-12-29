package dev.uem.v3

import java.io.File
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.Assert.*

class StudioTest {
    private val w=Universe(Geography { File("src/main/assets",it).readText() },"rally",2027)
    private fun checkFeed(m:Match,s:Scene,file:String) {
        val text=StudioFeed.scene(s,m.lineup(w))
        val json=Json.parseToJsonElement(text).jsonObject
        assertEquals(12,json.getValue("cast").jsonArray.size)
        assertEquals(s.casts.size,json.getValue("events").jsonArray.size)
        val frames=json.getValue("frames").jsonArray
        assertEquals(s.frames.size,frames.size)
        for((i,f) in s.frames.withIndex()) {
            val frame=frames[i].jsonObject
            assertEquals(f.field!!.vision,frame.getValue("vision").jsonArray.map { it.jsonPrimitive.int })
            assertEquals(f.units.map { it.hp },frame.getValue("u").jsonArray.map { it.jsonArray[2].jsonPrimitive.int })
        }
        assertEquals(m,Engine.replay(w,m.score))
        File("build/studio").apply { mkdirs() }.resolve(file).writeText(text)
    }
    // Preserve the original full-cast encounter for a like-for-like visual comparison.
    @Test fun bothTeamsFightAtTheSamePit() {
        val m=Sundertide(w,Fixture(Sport.TIDE,2027,2,212,213),Orders(Plan.RUSH),Orders(Plan.CONTROL),true,27).play()
        val s=m.scenes[2]
        val field=s.frames[0].field!!
        val g=field.terrain
        // Each player dealt or took enemy damage in one six-second contest.
        val actions=s.casts.filter { it.from/6!=it.to/6 && it.amount+it.absorbed>0 && it.tick in 26..50 }
        assertTrue(field.pieces.filter { it.kind==Piece.LEVIATHAN }.any { p ->
            actions.filter { g.d2(it.origin,p.cell)<=100 && g.d2(it.impact,p.cell)<=100 }
                .flatMap { listOf(it.from,it.to) }.distinct().size==12
        })
        checkFeed(m,s,"river.json")
    }
    @Test fun earlyAndLateRalliesOnTheCurrentIsland() {
        val m=Engine.play(w,Fixture(Sport.TIDE,2027,5,234,235),Orders(Plan.RUSH),Orders(Plan.CONTROL),true)
        val lane=m.scenes.first()
        assertTrue(lane.frames.sumOf { it.field!!.attacks.count { shot -> shot.member>=0 && shot.attacker>=0 } }>=20)
        checkFeed(m,lane,"lane.json")
        for((chapter,name) in listOf(1 to "opening",3 to "return")) {
            val s=m.scenes[chapter]
            val field=s.frames.first().field!!
            val g=field.terrain
            val hits=s.casts.filter { it.from/6!=it.to/6 && it.amount+it.absorbed>0 }
            // Each camera chapter includes a fight around a real objective.
            assertTrue(field.pieces.filter { it.kind==Piece.LEVIATHAN }.any { p ->
                hits.filter { g.d2(it.origin,p.cell)<=100 && g.d2(it.impact,p.cell)<=100 }
                    .flatMap { listOf(it.from,it.to) }.distinct().size>=if(chapter==1) 9 else 11
            })
            checkFeed(m,s,"$name.json")
        }
    }
    @Test fun alternativeDistricts() {
        for(d in listOf(District.CINNABAR,District.LANTERN_ROW)) {
            val m=Engine.play(w,Fixture(Sport.WIRE,2027,1,12,13,d.name),Orders(),Orders(Plan.CONTROL),true)
            val s=m.scenes.filter { round -> round.frames.any { it.fuse>0 } }.maxBy { it.casts.size }
            checkFeed(m,s,d.name.lowercase()+".json")
        }
    }

    @Test fun roundFromSpawnThroughResolution() {
        val m=Engine.play(w,Fixture(Sport.WIRE,2027,1,12,13,District.KEELWATER.name),Orders(),Orders(Plan.CONTROL),true)
        val s=m.scenes.maxBy { round ->
            round.casts.map { it.type }.distinct().size*3+
                (if(round.frames.any { it.fuse>0 }) 14 else 0)+
                (if(round.frames.any { f -> f.units.any { it.reload>0 } }) 6 else 0)
        }
        assertTrue(s.frames.any { it.fuse>0 })
        assertTrue(s.casts.any { it.type==Effect.FIRE })
        assertTrue(s.frames.any { f -> f.units.any { it.reload>0 } })
        println("Round ${s.index} · ${s.frames.size} frames · ${s.casts.map { it.type }.distinct()}")
        checkFeed(m,s,"wire.json")
    }
}
