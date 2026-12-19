package dev.uem.em.sim

/** One full-engine MLBB contest records the challenger and any defender in range.
 * The third number packs objective (0 Turtle, 2 Lord) and whether the steal succeeded. */
object River {
    fun read(existing:IntArray,events:IntArray,player:Int):IntArray {
        var totals=existing
        for (i in 0 until events.size-2 step 3) {
            val attack=events[i]==player
            if (!attack && events[i+1]!=player) continue
            if (totals.isEmpty()) totals=IntArray(6)
            val index=if (events[i+2]>=2) 3 else 0
            totals[index]++
            val steal=events[i+2] and 1 == 1
            if (steal==attack) totals[index+1]++
            if (steal && attack) totals[index+2]++
        }
        return totals
    }

    /** Neighbouring cohorts share a regional emphasis for two seasons. */
    fun identity(region:String,year:Int):String {
        val seed=region.hashCode()
        return when(Math.floorMod(seed+(year+ (seed and 1))/2,3)) {
            0 -> "Fast gank"
            1 -> "Invade"
            else -> "Full clear"
        }
    }
}
