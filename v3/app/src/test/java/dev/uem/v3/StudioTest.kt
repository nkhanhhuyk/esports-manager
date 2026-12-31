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
            if(f.field!!.district!=null) {
                val field=f.field!!
                assertEquals(s.bombStatus(f).name,frame.getValue("bomb").jsonPrimitive.content)
                val values=listOf(f.carrier,field.dropped,field.pad,f.fuse,field.ready,field.cutting,f.cut)
                assertEquals(values,frame.getValue("relay").jsonArray.map { it.jsonPrimitive.int })
            }
            assertEquals(f.units.map { it.hp },frame.getValue("u").jsonArray.map { it.jsonArray[2].jsonPrimitive.int })
        }
        assertEquals(m,Engine.replay(w,m.score))
        File("build/studio").apply { mkdirs() }.resolve(file).writeText(text)
    }
    @Test fun currentIslandFullFight() {
        val m=Engine.play(w,Fixture(Sport.TIDE,2027,5,822,823),Orders(Plan.CONTROL),Orders(Plan.BALANCED),true)
        val s=m.scenes.single { it.index==4 }
        val field=s.frames.first().field!!
        val g=field.terrain
        val hits=s.casts.filter { it.from/6!=it.to/6 && it.amount+it.absorbed>0 && it.tick in 7..31 }
        assertTrue(field.pieces.filter { it.kind==Piece.LEVIATHAN }.any { p ->
            s.frames.slice(4..31).any { f -> f.units.all { it.hp>0 && g.d2(g.id(it),p.cell)<=100 } } &&
                hits.filter { g.d2(it.origin,p.cell)<=100 && g.d2(it.impact,p.cell)<=100 }
                    .flatMap { listOf(it.from,it.to) }.distinct().size==12
        })
        checkFeed(m,s,"clash.json")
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
        val m=Engine.play(w,Fixture(Sport.TIDE,2027,5,170,171),Orders(Plan.RUSH),Orders(Plan.CONTROL),true)
        val lane=m.scenes.first()
        assertTrue(lane.frames.sumOf { it.field!!.attacks.count { shot -> shot.member>=0 && shot.attacker>=0 } }>=20)
        checkFeed(m,lane,"lane.json")
        for((chapter,name) in listOf(1 to "opening",3 to "return")) {
            // The outer pits have different arrival times. Use actual v33
            // contests at the same game stages while preserving both thresholds.
            val home=if(chapter==1) 4 else 34
            val game=Engine.play(w,Fixture(Sport.TIDE,2027,5,home,home+1),Orders(Plan.RUSH),Orders(Plan.CONTROL),true)
            val s=game.scenes[chapter]
            val field=s.frames.first().field!!
            val g=field.terrain
            val hits=s.casts.filter { it.from/6!=it.to/6 && it.amount+it.absorbed>0 }
            // Each camera chapter includes a fight around a real objective.
            assertTrue(field.pieces.filter { it.kind==Piece.LEVIATHAN }.any { p ->
                hits.filter { g.d2(it.origin,p.cell)<=100 && g.d2(it.impact,p.cell)<=100 }
                    .flatMap { listOf(it.from,it.to) }.distinct().size>=if(chapter==1) 9 else 11
            })
            checkFeed(game,s,"$name.json")
        }
    }
    @Test fun mixedFinishesAndARetake() {
        val m=Engine.play(w,Fixture(Sport.WIRE,2027,1,12,13,District.KEELWATER.name),Orders(),Orders(Plan.CONTROL),true)
        val s=m.scenes.single { it.index==9 }
        val kills=s.casts.filter { it.lethal && it.type==Effect.FIRE }
        assertTrue(kills.any { it.volley?.oneTap==true && it.amount==100 })
        assertTrue(kills.map { it.volley?.lastZone }.distinct().size>=4)
        assertTrue(s.casts.any { it.type==Effect.DISARM })
        assertTrue(s.frames.any { f -> f.units.any { it.reload>0 } })
        checkFeed(m,s,"firefight.json")
    }

    // Keep the two v32 camera benchmarks reproducible alongside current rounds.
    @Test fun bombObjectiveUsesTheRecordedDefender() {
        val m=Breachwire(w,Fixture(Sport.WIRE,2027,1,12,13,District.CINNABAR.name),Orders(),Orders(Plan.CONTROL),true,32).play()
        val round=m.scenes.filter { it.casts.any { e -> e.type==Effect.DISARM } }.maxBy { it.casts.size }
        val finish=round.casts.single { it.type==Effect.DISARM }
        val plant=round.casts.single { it.type==Effect.PLANT }
        assertTrue(plant.tick<finish.tick)
        assertEquals(plant.from,round.frames[plant.tick].carrier)
        assertEquals(4,round.frames[plant.tick].field!!.ready)
        val cut=round.frames.takeLast(6)
        assertEquals((1..6).toList(),cut.map { it.cut })
        assertTrue(cut.all { it.field!!.cutting==finish.from && it.units[finish.from].hp>0 && it.fuse>0 })
        assertNotEquals(finish.from/6,plant.from/6)
        assertEquals(BombStatus.CARRIED,round.bombStatus(round.frames.first()))
        assertEquals(BombStatus.PLANTING,round.bombStatus(round.frames[plant.tick-1]))
        assertEquals(BombStatus.PLANTED,round.bombStatus(round.frames[plant.tick]))
        assertEquals(-1,BombStatus.PLANTED.actor(round.frames[plant.tick],-1))
        for(frame in cut.dropLast(1)) {
            val state=round.bombStatus(frame)
            assertEquals(BombStatus.DEFUSING,state)
            assertEquals(finish.from,state.actor(frame,-1))
            val dark=frame.copy(field=frame.field!!.copy(vision=listOf(0,0)))
            assertEquals(-1,state.actor(dark,0))
        }
        assertEquals(BombStatus.DEFUSED,round.bombStatus(cut.last()))
        checkFeed(m,round,"defuse.json")
    }

    @Test fun alternativeDistricts() {
        for(d in listOf(District.CINNABAR,District.LANTERN_ROW)) {
            val m=Engine.play(w,Fixture(Sport.WIRE,2027,1,12,13,d.name),Orders(),Orders(Plan.CONTROL),true)
            val s=m.scenes.filter { round -> round.frames.any { it.fuse>0 } }.maxBy { it.casts.size }
            checkFeed(m,s,d.name.lowercase()+".json")
        }
    }

    @Test fun roundFromSpawnThroughResolution() {
        val m=Breachwire(w,Fixture(Sport.WIRE,2027,1,12,13,District.KEELWATER.name),Orders(),Orders(Plan.CONTROL),true,32).play()
        // This replay contains a full-health rifle tap, return fire, a
        // reload and an objective finish, all from the same played round.
        val s=m.scenes.single { it.index==15 }
        assertTrue(s.casts.any { it.volley?.oneTap==true && it.amount==100 })
        assertTrue(s.frames.any { it.fuse>0 })
        assertTrue(s.casts.any { it.type==Effect.FIRE })
        assertTrue(s.frames.any { f -> f.units.any { it.reload>0 } })
        println("Round ${s.index} · ${s.frames.size} frames · ${s.casts.map { it.type }.distinct()}")
        checkFeed(m,s,"wire.json")
    }
}
