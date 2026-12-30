package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class RiverAndAimTest {
    private val world=Universe(Geography { File("src/main/assets",it).readText() },"field-check",2027)

    @Test fun bothBanksArePlayableAndSymmetric() {
        for(b in Basin.entries) for(g in listOf(b.riverlands.grid,b.riverlands.broken)) {
            val river=Riverlands.northPit
            assertEquals('~',g.tile(river))
            assertTrue(Island.roads[1].minOf { g.d2(it,river) }>=144)
            for(p in g.cells) assertEquals(g.tile(p),g.tile(Island.mirror(p)))
            for(road in Island.roads) {
                for(n in road) assertTrue(g.open(n))
                for(i in 1..road.lastIndex) assertTrue(g.clear(road[i-1],road[i]))
            }
            for((i,p) in Riverlands.nests.withIndex()){
                assertEquals('.',g.tile(p))
                val x=p%g.cols
                val y=p/g.cols
                assertTrue(10*y>9*x)
                assertEquals(i<4,x+y<57)
                assertTrue(Island.roads.all { path->path.minOf { g.d2(it,p) }>=9 })
            }
            for((x,y) in listOf(14 to 15,17 to 12,24 to 24,27 to 21)) assertEquals('*',g.tile(g.cell(x,y)))
        }
    }

    @Test fun wardsSeeThroughBrushAndCampsMatch() {
        var scouts=0
        var brush=0
        var covered=0
        for(i in 0..5) {
            val f=Fixture(Sport.TIDE,2027,i,2*i,2*i+1)
            val m=Engine.play(world,f,Orders(),Orders(),true)
            assertEquals(33,m.score.version)
            assertEquals(m.score,Engine.play(world,f,Orders(),Orders(),false).score)
            val field=m.scenes.first().frames.first().field!!
            val camps=field.pieces.filter { it.kind==Piece.CAMP }
            assertEquals(16,camps.size)
            for(j in 0..7) {
                assertEquals(Island.mirror(camps[j].cell),camps[j+8].cell)
                assertEquals(camps[j].creature,camps[j+8].creature)
                assertEquals(j%4==0,camps[j].creature!!.buff)
            }
            for(scene in m.scenes) for(frame in scene.frames) {
                val board=frame.field!!
                val state=board.tideState!!
                for((slot,n) in state.wards.withIndex()){
                    if(n<0)continue
                    scouts++
                    assertTrue(state.expiresIn[slot] in 1..72)
                    if(board.terrain.tile(n)=='*') brush++
                    if(state.spotted and (1 shl slot)!=0) continue
                    val side=slot/2
                    if(frame.units.indices.none { it/6==side && frame.units[it].hp>0 })continue
                    for((id,u) in frame.units.withIndex()) if(id/6!=side && u.hp>0 &&
                        board.terrain.clearDistance2(board.terrain.id(u),n)<=state.wardRange) {
                        covered++
                        assertTrue(board.vision[side] and (1 shl id)!=0)
                    }
                }
            }
        }
        println("Active ward samples $scouts, brush $brush, contacts $covered")
        assertTrue(scouts>0 && brush>0 && covered>0)
    }

    @Test fun firstRoundsAndSprays() {
        assertTrue(Placement.headDamage(Pattern.ASSAULT,18)>130)
        assertTrue(Placement.headDamage(Pattern.SMG,12)<100)
        assertTrue(Placement.headChance(Pattern.BATTLE,85,9,false,true,true,0,0,.4)>
            Placement.headChance(Pattern.BATTLE,55,4,true,false,false,7,2,.4))
        var taps=0; var kills=0; var heads=0; var missed=0; var bursts=0; var full=0
        for((i,map) in District.venues.withIndex()){
            val f=Fixture(Sport.WIRE,2027,i%8,2*i,2*i+1,map.name)
            val m=Engine.play(world,f,Orders(Plan.CONTROL),Orders(Plan.RUSH),true)
            assertEquals(34,m.score.version)
            assertEquals(m.score,Engine.play(world,f,Orders(Plan.CONTROL),Orders(Plan.RUSH),false).score)
            for(s in m.scenes) for(e in s.casts) {
                if(e.type!=Effect.FIRE) continue
                val v=requireNotNull(e.volley)
                val gun=s.frames[e.tick].units[e.from].gun
                assertTrue(v.heads<=v.hits && v.rounds in 1..gun.burst)
                if(gun!=Gun.KNELL)assertTrue(v.hits<=v.rounds)
                if(v.rounds>1) bursts++
                if(v.hits==0 && e.intercepted==0) missed++
                if(e.lethal) kills++
                if(e.lethal && v.lastHead)heads++
                if(v.oneTap) {
                    taps++
                    if(e.amount==100) full++
                    assertTrue(e.lethal && v.lastHead && v.rounds==1 && gun!=Gun.KNELL)
                    assertEquals("ONE TAP",e.shotLabel)
                }
            }
        }
        println("Firearm kills $kills, finishing heads $heads, taps $taps, full $full, misses $missed, bursts $bursts")
        assertTrue(taps>0 && full>0 && missed>0 && bursts>0)
        assertTrue(heads*100/kills in 25..65)
    }
}
