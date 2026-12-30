package dev.uem.v3

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class WaveCombatTest {
    @Test fun everyPointOfLaneDamageHasASourceAndOnlyHeroLastHitsPay() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"rally",2027)
        var hits=0; var finishes=0; var oldFarm=0
        val lanes=IntArray(3)
        var melee=0; var ranged=0; var assists=0
        repeat(16) { n ->
            val f=Fixture(Sport.TIDE,2027,n%8,2*n,2*n+1)
            val a=Orders(Plan.entries[n%3])
            val b=Orders(Plan.entries[n/3%3])
            val m=Engine.play(w,f,a,b,true)
            val end=Sundertide(w,f,a,b,true,29).play().scenes[0].frames.last()
            oldFarm+=end.field!!.builds.sumOf { it.cs }
            val frames=m.scenes.first().frames
            val start=frames.first().field!!.pieces.filter { it.kind==Piece.WAVE }
            assertEquals(6,start.size)
            for(pack in start) assertEquals(listOf(48,48,48,32,32),pack.members)
            for(k in 1..frames.lastIndex) {
                val before=frames[k-1].field!!
                val after=frames[k].field!!
                val blows=after.attacks.filter { it.member>=0 }
                for((id,wave) in after.pieces.withIndex()) {
                    if(wave.kind!=Piece.WAVE) continue
                    assertEquals(wave.members.sum(),wave.hp)
                    val prev=before.pieces.getOrNull(id) ?: continue
                    if(prev.hp==0) continue
                    for(i in 0..4) assertEquals(prev.members[i]-wave.members[i],
                        blows.sumOf { if(it.wave==id && it.member==i) it.damage else 0 })
                }
                for(shot in blows) {
                    val wave=after.pieces[shot.wave]
                    assertNotEquals(wave.side,shot.side)
                    assertTrue(shot.damage>0)
                    assertEquals(shot.lastHit,wave.members[shot.member]==0 &&
                        shot===blows.last { it.wave==shot.wave && it.member==shot.member })
                    if(shot.attacker<0) { assists++; continue }
                    hits++
                    lanes[wave.lane]++
                    assertEquals(shot.side,shot.attacker/6)
                    // A later actor in the same tick can pull the shooter.
                    // Reconstruct the exact displacement from the firing cell.
                    val g=after.terrain
                    var landing=shot.from
                    for(e in m.scenes.first().casts) if(e.tick==k && e.type==Effect.HOOK &&
                        e.to==shot.attacker && e.impact!=landing) {
                        repeat(4) {
                            if(g.d2(landing,e.origin)>2) landing=g.step(landing,e.origin)
                        }
                        assertEquals(e.impact,landing)
                    }
                    assertEquals(landing,g.id(frames[k].units[shot.attacker]))
                    assertTrue(after.terrain.clear(shot.from,shot.to))
                    if(shot.lastHit) finishes++
                    if(shot.melee) melee++ else ranged++
                }
                for(i in 0..11) assertEquals(blows.count { it.attacker==i && it.lastHit },
                    after.builds[i].cs-before.builds[i].cs)
            }
        }
        println("Opening 16 matches · hero strikes $hits · lane hits ${lanes.toList()} · melee $melee · ranged $ranged · last hits $oldFarm to $finishes · other hits $assists")
        assertTrue(lanes.all { it>0 } && melee>0 && ranged>0)
        assertTrue(hits>finishes && finishes>0 && assists>0)
    }
}
