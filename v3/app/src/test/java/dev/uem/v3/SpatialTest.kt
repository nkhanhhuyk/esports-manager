package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SpatialTest {
    private val w=Universe(Geography { File("src/main/assets",it).readText() },"spatial",2027)

    @Test fun navigationCannotCrossCornersOrSolidObjects() {
        for (grid in listOf(Battlefield.tide,Battlefield.caldera,Battlefield.shoals,Battlefield.wire)+District.entries.map { it.grid }) {
            for (a in grid.cells) for (b in grid.cells) {
                assertEquals(grid.clear(a,b),grid.clear(b,a))
                val n=grid.step(a,b)
                assertTrue(grid.open(n) && grid.clear(a,n) && grid.d2(a,n)<=2)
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
        val planted=IntArray(District.active.sumOf { it.exits })
        var cuts=0
        var detonations=0
        var rotations=0
        var drops=0
        var smokes=0
        repeat(24) { n ->
            val f=Fixture(Sport.WIRE,2027,n,2*n,2*n+1)
            val d=District.calendar(f.year,f.week)
            val grid=d.annex.grid
            val offset=District.active.take(d.ordinal-3).sumOf { it.exits }
            val m=Breachwire(w,f,Orders(Plan.RUSH),Orders(Plan.CONTROL),true).play()
            for (scene in m.scenes) {
                val start=scene.frames.first()
                assertEquals(d,start.field!!.district)
                assertTrue(start.field!!.vision[0] and 0xfc0 == 0)
                if (scene.frames.any { it.carrier<0 }) drops++
                if (start.siteX!=scene.frames.last().siteX) rotations++
                for (frame in scene.frames) {
                    if (frame.field!!.clouds.isNotEmpty()) smokes++
                    for (u in frame.units) assertTrue(grid.open(grid.id(u)))
                }
                for (e in scene.casts) {
                    val frame=scene.frames[e.tick]
                    val p=frame.units[e.from]
                    val q=frame.units[e.to]
                    val a=grid.id(p)
                    val b=grid.id(q)
                    when (e.type) {
                        Effect.FIRE -> {
                            shots++
                            assertTrue(grid.clear(a,b))
                            assertTrue(frame.field!!.clouds.none { grid.obscured(a,b,it) })
                            assertTrue(grid.d2(a,b)*1024<=p.gun.range*p.gun.range)
                        }
                        Effect.PLANT, Effect.DISARM -> {
                            if (e.type==Effect.PLANT) planted[offset+scene.zone]++ else cuts++
                            assertTrue(grid.d2(a,d.annex.sites[scene.zone])<=2)
                            assertTrue(grid.clear(a,d.annex.sites[scene.zone]))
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
    @Test fun lanesPersistAndMeleeNeedsContact() {
        val melee=mutableSetOf<Int>()
        var bosses=0
        var revivals=0
        var towers=0
        var swings=0
        var length=0
        var worst=0
        repeat(40) { n ->
            val m=Engine.play(w,Fixture(Sport.TIDE,2027,n,2*n,2*n+1),
                Orders(Plan.entries[n%3]),Orders(Plan.entries[n/3%3]),true)
            val ticks=m.scenes.sumOf { it.frames.lastIndex }
            length+=ticks
            worst=maxOf(worst,ticks)
            val end=m.scenes.last().frames.last().field!!
            assertEquals(1,end.pieces.count { it.kind==Piece.HEART && it.hp==0 })
            assertTrue(m.beats.count { it.action==Action.TOWER && it.actor/6==m.beats.last().actor/6 }>=2)
            bosses+=m.beats.count { it.action==Action.SURGE }
            towers+=m.beats.count { it.action==Action.TOWER }
            m.scenes.zipWithNext().forEach { (a,b) ->
                val tail=a.frames.last()
                val head=b.frames.first()
                assertEquals(tail.units,head.units)
                assertEquals(tail.field!!.pieces,head.field!!.pieces)
            }
            for (s in m.scenes) {
                val grid=s.frames.first().field!!.terrain
                for (e in s.casts) {
                    if (e.name=="Strike" && e.type==Effect.SLASH) {
                        assertTrue(grid.d2(e.origin,e.impact)<=2)
                        assertEquals(Effect.SLASH,e.type)
                        melee.add(e.from)
                        swings++
                    }
                }
                for ((i,frame) in s.frames.withIndex()) {
                    for ((j,p) in frame.units.withIndex()) {
                        assertTrue(frame.field!!.terrain.open(grid.id(p)))
                        if (i>0 && s.frames[i-1].units[j].hp==0 && p.hp>0) {
                            assertTrue(grid.d2(grid.id(p),Island.homes[j/6])<=4)
                            revivals++
                        }
                    }
                    for (shot in frame.field!!.attacks) if (shot.melee)
                        assertTrue(grid.d2(shot.from,shot.to)<=2)
                }
            }
        }
        println("ticks avg=${length/40} worst=$worst melee swings=$swings towers=$towers swells=$bosses revivals=$revivals")
        assertEquals((0..11).toSet(),melee)
        assertTrue(revivals>0 && bosses>0)
    }

    @Test fun prioritiesPersistAndChangeActualMovement() {
        assertEquals(Orders(),kotlinx.serialization.json.Json.decodeFromString<Orders>("{}"))
        for (sport in Sport.entries) {
            var changes=0
            repeat(12) { week ->
                val f=Fixture(sport,2027,week,week*2,week*2+1)
                fun match(i: Int)=Engine.play(w,f,Orders(focus=i),Orders(),true)
                val a=match(0)
                val b=match(if (sport==Sport.TIDE) 2 else District.calendar(2027,week).exits-1)
                assertEquals(b,Engine.replay(w,b.score))
                if (a.scenes.first().frames.map { it.units }!=b.scenes.first().frames.map { it.units }) changes++
                if (sport==Sport.WIRE && District.calendar(2027,week).exits<4) assertEquals(match(-1).scenes,match(3).scenes)
            }
            println("$sport changes in opening movement=$changes/12")
            assertTrue(changes>0)
        }
    }

    @Test fun mapsAndGearAffectLivePlay() {
        val f=Fixture(Sport.WIRE,2027,0,12,13)
        assertEquals(District.active[5],District.choose(f,Orders(preference=5),Orders()))
        assertEquals(District.active[2],District.choose(f,Orders(veto=0),Orders(veto=1)))
        assertEquals(District.active[0],District.choose(f,Orders(preference=5),Orders(veto=5)))
        assertEquals(16,District.venues.size)
        assertEquals(8,District.active.size)
        val guns=mutableSetOf<Gun>()
        var reloads=0
        var blocked=0
        val tools=mutableSetOf<Effect>()
        for (d in District.venues) {
            val test=f.copy(practice=d.name)
            val game=Engine.play(w,test,Orders(preference=6),Orders(veto=6),true)
            assertEquals(game.score,Engine.play(w,test,Orders(preference=6),Orders(veto=6),false).score)
            assertEquals(game,Engine.replay(w,game.score))
            for (s in game.scenes) {
                assertEquals(d,s.frames.first().field!!.district)
                for (event in s.casts) {
                    tools+=event.type
                    if (event.type!=Effect.FIRE) continue
                    val now=s.frames[event.tick]
                    val prior=s.frames[event.tick-1].units[event.to]
                    val after=now.units[event.to]
                    guns+=now.units[event.from].gun
                    if (prior.shield>after.shield) blocked++
                }
                for (i in 1..s.frames.lastIndex) for (who in 0..11) {
                    val a=s.frames[i-1]
                    val b=s.frames[i]
                    val p=a.units[who]
                    val q=b.units[who]
                    val remaining=b.field!!.reserve[who]
                    assertTrue(q.resource in 0..q.gun.capacity && remaining>=0)
                    if (p.gun==q.gun) {
                        val spent=p.resource+a.field!!.reserve[who]-q.resource-remaining
                        val shots=if (p.gun==Gun.KNELL) 1 else p.gun.burst
                        assertTrue(spent in 0..shots)
                        if (remaining<a.field!!.reserve[who]) reloads++
                    }
                }
            }
        }
        println("Firearms=$guns reloads=$reloads shield impacts=$blocked effects=$tools")
        assertTrue(guns.size>=5 && reloads>0 && blocked>0)
        assertTrue(tools.containsAll(listOf(Effect.SMOKE,Effect.SHIELD,Effect.FRAG,Effect.FLASH,Effect.DRONE)))
    }

    @Test fun bothSidesCanWinTheExchange() {
        for (seed in listOf("crosscheck","outsideSample")) {
            val world=Universe(w.geo,seed,2027)
            var home=0
            var attack=0
            var rounds=0
            var cuts=0
            var blasts=0
            val planWins=IntArray(3)
            val attacks=IntArray(8)
            val played=IntArray(8)
            var pivots=0
            repeat(360) { n ->
                val f=Fixture(Sport.WIRE,2027,n%8,n*2,n*2+1)
                val a=Orders(Plan.entries[n/8%3])
                val b=Orders(Plan.entries[n/24%3])
                val game=Engine.play(world,f,a,b,true)
                if (game.score.winner==f.home) { home++; planWins[a.plan.ordinal]++ }
                else planWins[b.plan.ordinal]++
                for (scene in game.scenes) {
                    val left=scene.frames.last().left>scene.frames.first().left
                    val venue=scene.frames.first().field!!.district!!.ordinal-3
                    if (left==(scene.attack==0)) { attack++; attacks[venue]++ }
                    if (scene.frames.any { it.field!!.call.startsWith("Stack spotted") }) pivots++
                    played[venue]++
                    rounds++
                }
                cuts+=game.beats.count { it.action==Action.CUT }
                blasts+=game.beats.count { it.action==Action.BLAST }
            }
            println("$seed home=$home of 360   attack=$attack of $rounds   cuts=$cuts blasts=$blasts plans=${planWins.toList()}")
            println("By venue: attacks=${attacks.toList()} total=${played.toList()} pivots=$pivots")
            for (i in played.indices) assertTrue(attacks[i]*100/played[i] in 40..60)
            assertTrue(pivots>0)
            // Broad regression bounds, independent of either specific seed's exact score.
            assertTrue(home in 144..216)
            assertTrue(attack*100/rounds in 40..60)
            assertTrue(cuts>0 && blasts>0)
        }
    }
}
