package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ReachTest {
    private val w=Universe(Geography { File("src/main/assets",it).readText() },"crosscheck",2027)

    @Test fun allRoutesAndBothBanksAreTraversable() {
        for(b in Basin.entries) {
            val banks=b.banks
            println("$b open cells ${banks.grid.cells.size} passages ${banks.cuts.size}")
            assertTrue(banks.grid.cells.size>b.grid.cells.size*1.5)
            assertTrue(banks.cuts.isNotEmpty())
            assertTrue(banks.cuts.all { !banks.grid.open(it) && banks.broken.open(it) })
            for(grid in listOf(banks.grid,banks.broken)) {
                for(road in Reach.roads) {
                    assertEquals(Reach.homes.first(),road.first())
                    assertEquals(Reach.homes.last(),road.last())
                    for(i in 1..road.lastIndex) assertTrue(grid.clear(road[i-1],road[i]))
                }
                for(c in b.nests+b.pit) assertTrue(grid.open(Reach.lift(c)) && grid.open(Reach.mirror(Reach.lift(c))))
            }
        }
    }

    @Test fun longerContestsAndChangingConditions() {
        val weather=mutableSetOf<Weather>()
        val changes=mutableSetOf<River>()
        val lanes=mutableSetOf<WaveOrder>()
        var invasions=0
        var wards=0
        val times=Array(2) { mutableListOf<Int>() }
        repeat(48) { n ->
            val f=Fixture(Sport.TIDE,2027,n%8,n*2,n*2+1)
            val a=Orders(Plan.entries[n/8%3])
            val b=Orders(Plan.entries[n/24%3])
            for((idx,version) in listOf(15,21).withIndex()) {
                val m=Sundertide(w,f,a,b,true,version).play()
                val start=intArrayOf(-1,-1)
                var raided=false
                var tick=0
                for(scene in m.scenes) for(frame in scene.frames.drop(1)) {
                    tick++
                    val field=frame.field!!
                    if(version==21) {
                        val s=field.tideState!!
                        assertEquals(TideState.night(tick),s.night)
                        if(s.wards.any { it>=0 } && s.night) wards++
                        weather.add(s.weather)
                        changes.add(s.river)
                        lanes.addAll(s.lanes)
                        if(s.raids.any { it>=0 }) raided=true
                    } else assertNull(field.tideState)
                    for(k in 0..1) {
                        val pit=field.pieces[field.pieces.size-2+k]
                        if(pit.hp==pit.max) start[k]=-1
                        if(pit.hp in 1 until pit.max && start[k]<0) start[k]=tick
                        if(pit.hp==0 && start[k]>=0) {
                            times[idx].add(tick-start[k])
                            start[k]=-1
                        }
                    }
                }
                if(raided) invasions++
            }
        }
        fun median(values:List<Int>)=values.sorted()[values.size/2]
        println("Pit engagements from first damage in ticks v15/v21 ${times.map { median(it) }}. Captures ${times.map { it.size }}, raids $invasions, wards $wards, $weather, $changes, $lanes")
        assertTrue(median(times[1])>=median(times[0])*2 && median(times[1])>=10)
        assertEquals(Weather.entries.toSet(),weather)
        assertEquals(River.entries.toSet(),changes)
        assertEquals(WaveOrder.entries.toSet(),lanes)
        assertTrue(wards>0 && invasions>0)
    }
}
