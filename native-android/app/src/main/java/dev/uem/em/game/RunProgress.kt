package dev.uem.em.game

import dev.uem.em.model.Fixture
import dev.uem.em.model.World

/** Project elapsed wall time (including cooling and saves). No countdown for open-ended runs. */
internal fun remainingTime(elapsedNs:Long,done:Int,total:Int):String {
    if (done<3 || done>=total || elapsedNs<=0) return ""
    val seconds=(elapsedNs/1e9*(total-done)/done).toLong().coerceAtLeast(1)
    return when {
        seconds>=3600 -> "~${seconds/3600}h ${seconds/60%60}m"
        seconds>=60 -> "~${seconds/60}m ${seconds%60}s"
        else -> "~${seconds}s"
    }
}

/** Per-division personal bests. Scan old seasons only once, and only for this watch. */
internal class StreakWatch(private val w:World) {
    private val current=HashMap<Int,Int>()
    private val best=HashMap<Int,Int>()
    private var checked=w.day
    private fun result(f:Fixture):Boolean {
        if (!f.done || f.winner<0) return false
        val loser=if (f.winner==f.a) f.b else f.a
        if (w.isUserTeam(loser)) current[loser]=0
        if (!w.isUserTeam(f.winner)) return false
        val n=(current[f.winner] ?: 0)+1
        current[f.winner]=n
        val high=best[f.winner] ?: 0
        if (n<=high) return false
        best[f.winner]=n
        return n>=3
    }
    fun prepare() {
        w.fixtures.asSequence().filter { it.done && it.day<=checked && (w.isUserTeam(it.a)||w.isUserTeam(it.b)) }
            .sortedBy { it.day }.forEach { result(it) }
    }
    fun broken():Boolean {
        if (w.day<=checked) return false
        checked=w.day
        var changed=false
        for (id in w.schedule[w.day].orEmpty()) if (result(w.fixtures[id])) changed=true
        return changed
    }
}
