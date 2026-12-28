package dev.uem.v3

import kotlin.math.abs

/** Spectator-only camera cuts. Seeking to the same tick always selects the same shot.
 * Hold each shot for 2.5s. Ease nearby changes, cut between distant parts of the map. */
internal class Director(scene: Scene) {
    data class Shot(val x: Float, val y: Float)
    private val span=10
    private val shots=List(scene.frames.lastIndex/span+1) { i ->
        val start=i*span
        val f=scene.frames[minOf(start+span/2,scene.frames.lastIndex)]
        val d=f.field?.district
        val candidates=scene.casts.filter { it.tick in start until start+span }
        val event=candidates.maxByOrNull { e ->
            val priority=when {
                e.type==Effect.DISARM || e.type==Effect.BOMB -> 16
                e.type==Effect.SURGE || e.type==Effect.PLANT || e.type==Effect.BREACH -> 13
                e.lethal -> 10
                e.ultimate -> 8
                e.type==Effect.RELOAD || e.type==Effect.HEAL -> 1
                else -> 3
            }
            priority*10 + candidates.count { it.to==e.to || it.from==e.to } - abs(start+5-e.tick)
        }
        when {
            f.fuse>=0 && (f.cut>0 || f.fuse<=8 || event==null || event.type==Effect.BOMB) ->
                Shot(f.siteX.toFloat(),f.siteY-12f)
            event!=null -> {
                val frame=scene.frames[event.tick]
                val actor=frame.units[event.from]
                val target=frame.units[event.to]
                Shot((actor.x+target.x)/2f,(actor.y+target.y)/2f-16)
            }
            f.carrier>=0 -> f.units[f.carrier].let { Shot(it.x.toFloat(),it.y-12f) }
            d!=null -> Shot(f.siteX.toFloat(),f.siteY.toFloat())
            else -> {
                val pair=f.units.filter { it.hp>0 && it.focus>=0 }
                    .minByOrNull { abs(it.x-f.units[it.focus].x)+abs(it.y-f.units[it.focus].y) }
                if (pair!=null) Shot(pair.x.toFloat(),pair.y-12f)
                else Shot((f.field?.terrain?.width ?: Battlefield.WIDTH)/2f,(f.field?.terrain?.height ?: Battlefield.HEIGHT)/2f)
            }
        }
    }

    fun at(t: Float): Shot {
        val i=(t/span).toInt().coerceIn(shots.indices)
        val dest=shots[i]
        if (i==0) return dest
        val prev=shots[i-1]
        val deltaX=dest.x-prev.x
        val deltaY=dest.y-prev.y
        if (abs(deltaX)+abs(deltaY)>250) return dest
        val u=((t-i*span)/2.5f).coerceIn(0f,1f)
        val ease=u*u*(3f-2f*u)
        return Shot(prev.x+deltaX*ease,prev.y+deltaY*ease)
    }
}
