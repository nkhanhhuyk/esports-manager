package dev.uem.em.game

import dev.uem.em.model.World

/**
 * Speed caches that fill again by themselves when used: the maps' walking distances, the counter tables, and each
 * player's rating parts and draft preferences. Nothing depends on them but speed, so they are dropped when memory is
 * short: before a save that finds little room (a long career at a season's end), and when Android says memory is low.
 */
object Caches {
    /** The career open in the app, for [trim] on Android's memory warnings (not kept alive by this). */
    @Volatile var open: java.lang.ref.WeakReference<World>? = null

    fun trim(w: World? = open?.get()) {
        dev.uem.em.sim.MobaMap.trimAll()
        dev.uem.em.sim.Counters.trim()
        if (w == null) return
        // By index, not with an iterator: the simulation may be adding players meanwhile.
        val ps = w.players
        var i = 0
        while (i < ps.size) {
            runCatching { ps[i] }.getOrNull()?.let { it.ratingCache = null; it.prefCache = null }
            i++
        }
    }
}
