package dev.uem.v3

import dev.uem.v3.Battlefield as Map
import kotlin.math.*

/** The two formations share the very same centreline in opposite directions.
 * Advancing a tier can never select a different branch of a shortest-path tree. */
internal object LaneRoad {
    val routes=Array(3) { l ->
        val road=if (l==1) IntArray(27) { Map.cell(it+2,20-(it*18+13)/26) }
        else IntArray(45) { k ->
            if (l==0) Map.cell(2+max(0,k-18),20-min(18,k))
            else Map.cell(2+min(26,k),20-max(0,k-26))
        }
        require(road.all { Map.tide.open(it) })
        road
    }
    private val index=Array(3) { l -> IntArray(Map.W*Map.H) { routes[l].indexOf(it) } }
    fun next(l:Int,s:Int,cell:Int):Int {
        val road=routes[l]
        val k=index[l][cell]
        check(k>=0)
        return road[(k+1-2*s).coerceIn(0,road.lastIndex)]
    }
    // Project the centre of the discretised cell onto the lane. One pixel of
    // progress along X always changes Y by the same fraction in either direction.
    fun midY(x:Float)=Map.y(Map.hearts[0])-(x-Map.x(Map.hearts[0]))*18f/26f

    // Backdoor protection applies on every hit, including after a wave dies.
    fun impact(damage:Int,escort:Boolean,early:Boolean,tower:Boolean):Int {
        val scaled=if (escort) damage else damage/5
        return max(1,if (early && tower) scaled*2/3 else scaled)
    }
}
