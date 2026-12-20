package dev.uem.em.sim

/** CS2 only. Three counters per line in StatBook order. Damage is in tenths of HP. */
object UtilityLedger {
    const val SIZE=3
    fun add(current:IntArray,game:IntArray,line:Int,used:Int):IntArray {
        if (line<0 || line>=game.size/SIZE) return current
        val totals=if (current.isEmpty()) IntArray(SIZE+1) else current
        for (j in 0 until SIZE) totals[j]+=game[line*SIZE+j]
        totals[SIZE]+=used
        return totals
    }
    fun veto(choice:String?,own:List<Double>,enemy:List<Double>):Double = when(choice) {
        "Target opponents" -> -(enemy.average().takeIf { enemy.isNotEmpty() } ?: 40.0)*3
        "Protect weak links" -> (own.minOrNull() ?: 40.0)*3
        "Back specialists" -> (own.maxOrNull() ?: 40.0)*3
        else -> 0.0
    }
}
