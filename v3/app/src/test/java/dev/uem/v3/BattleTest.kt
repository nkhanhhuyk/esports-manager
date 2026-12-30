package dev.uem.v3

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class BattleTest {
    private val w = Universe(Geography { File("src/main/assets",it).readText() },"combat",2027)
    @Test fun legacyJsonAndNewScoresReplayTheirOwnRules() {
        for (game in Sport.entries) {
            val f = Fixture(game,2027,0,5,6)
            val old = Engine.legacy(w,f,Orders(),Orders(),true)
            val payload = Json.encodeToString(old.score)
            assertFalse(payload.contains("version"))
            assertEquals(old,Engine.replay(w, Json.decodeFromString<Score>(payload)))
            val now = Engine.play(w,f,Orders(),Orders(),true)
            assertEquals(if (game==Sport.TIDE) 33 else 36,now.score.version)
            if (game==Sport.WIRE) {
                for (version in listOf(4,5,7,10,12,14,16,18,20,22,24,26,28,32,34)) {
                    val previous=Breachwire(w,f,Orders(),Orders(),true,version).play()
                    assertEquals(previous,Engine.replay(w,previous.score))
                }
            } else {
                for (version in listOf(4,6,8,9,11,13,15,21,23,25,27,29,31)) {
                    val previous=Sundertide(w,f,Orders(),Orders(),true,version).play()
                    assertEquals(previous,Engine.replay(w,previous.score))
                }
            }
            val last = Battle(w,f,Orders(),Orders(),true,3).play()
            assertEquals(last,Engine.replay(w,last.score))
            val interim = Battle(w,f,Orders(),Orders(),true,2).play()
            assertEquals(interim,Engine.replay(w,interim.score))
            assertEquals(now,Engine.replay(w,Json.decodeFromString<Score>(Json.encodeToString(now.score))))
        }
    }
    @Test fun combatIsAccountedForAndAllToolsReachPlay() {
        val effects = mutableSetOf<Effect>()
        val guns = mutableSetOf<Gun>()
        val casts = mutableSetOf<String>()
        var absorbs = 0
        var defused = 0
        var blasts = 0
        for (game in Sport.entries) repeat(14) { n ->
            val f = Fixture(game,2027,n,4*n,4*n+1)
            val m = Engine.play(w,f,Orders(Plan.RUSH),Orders(Plan.CONTROL),true)
            if (game==Sport.TIDE) {
                val founding=Sundertide(w,f,Orders(Plan.RUSH),Orders(Plan.CONTROL),true,13).play()
                for (scene in founding.scenes) casts.addAll(scene.casts.map { it.name })
            }
            assertEquals(m.score,Engine.play(w,f,Orders(Plan.RUSH),Orders(Plan.CONTROL),false).score)
            val last = m.scenes.last().frames.last()
            assertEquals(m.score.left to m.score.right,last.left to last.right)
            assertEquals(m.beats.count { it.action == Action.KILL },last.units.sumOf { it.kills })
            assertEquals(last.units.sumOf { it.deaths },last.units.sumOf { it.kills })
            for (scene in m.scenes) {
                val head = scene.frames.first()
                val tail = scene.frames.last()
                assertTrue(scene.frames.size > 4 || (game==Sport.TIDE && scene===m.scenes.last() && scene.frames.size>1))
                scene.casts.forEach { cast ->
                    effects.add(cast.type)
                    casts.add(cast.name)
                    val actor = scene.frames[cast.tick - 1].units[cast.from]
                    if (cast.name=="Incendiary") {
                        // A persistent hazard can outlive its thrower.
                        assertTrue(scene.frames[cast.tick].field!!.zones.any { it.fire && it.owner==cast.from })
                    } else if (cast.type != Effect.BOMB) assertTrue("Invalid actor for "+cast.name,actor.hp > 0 && actor.present)
                    if (cast.type == Effect.FIRE) guns.add(actor.gun)
                    if (cast.absorbed > 0) absorbs++
                    if (cast.type == Effect.DISARM) { assertTrue(tail.cut == 6 && tail.fuse > 0); defused++ }
                    if (cast.type == Effect.BOMB) { assertEquals(0,tail.fuse); blasts++ }
                }
                for (i in 0..11) {
                    val actions = scene.casts.filter { it.to == i }
                    val env = scene.frames.flatMap { it.field!!.attacks }.filter { it.target==i }
                    val spawns = scene.frames.zipWithNext().filter { (a,b) -> a.units[i].hp==0 && b.units[i].hp>0 }.map { it.second.units[i] }
                    val hp = head.units[i].hp + spawns.sumOf { it.maxHp } - env.sumOf { it.damage } + actions.sumOf { when(it.type) {
                        Effect.HEAL -> it.amount
                        Effect.SHIELD -> 0
                        else -> -it.amount
                    } }
                    assertEquals(hp,tail.units[i].hp)
                    assertEquals(head.units[i].shield + actions.filter { it.type == Effect.SHIELD }.sumOf { it.amount }
                        - actions.sumOf { it.absorbed } + spawns.sumOf { it.shield } - env.sumOf { it.absorbed },tail.units[i].shield)
                }
                if (game == Sport.WIRE) scene.frames.forEach { frame ->
                    assertTrue(frame.units.all { it.resource in 0..it.gun.capacity })
                }
            }
        }
        assertTrue(absorbs > 0 && blasts > 0 && defused > 0)
        assertEquals(Effect.entries.toSet(),effects)
        assertEquals(Gun.entries.toSet(),guns)
        assertTrue(casts.containsAll(Arsenal.heroes.flatMap { it.skills }.map { it.title }))
    }
}
