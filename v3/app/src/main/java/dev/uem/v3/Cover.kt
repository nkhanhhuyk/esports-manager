package dev.uem.v3

import kotlin.math.*

/**
 * Low directional cover. A player can see and shoot over their own lip.
 * A shot coming from beyond the front edge can break the lip and continue
 * into the player. Walkable half height panels never change a grid's paths.
 * Values are immutable because a recorded frame can outlive the round.
 */
data class Cover(val owner:Int,val cell:Int,val facing:Int,val life:Int,val max:Int,
                 val guard:Guard?=null,val until:Int=Int.MAX_VALUE) {
    val carried get()=guard!=null && !guard.placed
    val width get()=when(guard) {
        Guard.WALL -> 43
        Guard.DEPLOY,Guard.EXTEND -> 30
        Guard.HAND -> 10
        null -> if (owner<0) 19 else 25
        else -> 15
    }
    val label get()=guard?.title ?: if (owner<0) "Gate panel" else "Barrier"
    fun intercepts(grid:Battlefield.Grid,from:Int,to:Int,victim:Int):Boolean {
        if (carried && guard!=Guard.EXTEND && owner!=victim) return false
        if ((!carried || guard==Guard.EXTEND) && grid.d2(to,cell)>9) return false
        val nx=grid.x(facing)-grid.x(cell)
        val ny=grid.y(facing)-grid.y(cell)
        val dx=grid.x(from)-grid.x(to)
        val dy=grid.y(from)-grid.y(to)
        val dot=dx*nx+dy*ny
        if (dot<=0) return false
        if (carried && guard!=Guard.EXTEND) {
            val cross=abs(dx*ny-dy*nx)
            return when(guard) {
                Guard.HAND -> cross<=dot
                Guard.CLEAR -> cross<=dot*2
                else -> cross<=dot*3
            }
        }
        // Intersect the shot with the segment 12 pixels in front of its anchor.
        val cx=grid.x(cell)-grid.x(to)
        val cy=grid.y(cell)-grid.y(to)
        val distance=hypot(nx.toFloat(),ny.toFloat())
        val t=(cx*nx+cy*ny+12*distance)/dot
        if (t !in 0f..1f) return false
        return abs((dx*t-cx)*ny-(dy*t-cy)*nx)<=width*distance &&
            (cell==to || grid.clear(cell,to))
    }
}

val Guard.placed get()=this==Guard.WALL || this==Guard.DEPLOY
val Guard.description get()=when(this) {
    Guard.HAND -> "Light handheld · narrow front arc · no drag"
    Guard.BALLISTIC -> "Heavy ballistic · wide front arc · sidearms only"
    Guard.EXTEND -> "Extendable · unfolds across the lane while stationary"
    Guard.DEPLOY -> "Fixed tripod · stays at first contact and covers nearby allies"
    Guard.CLEAR -> "Transparent · track targets across a wider angle than Palm"
    Guard.WALL -> "Reinforced wall · widest fixed panel · slow to carry"
}

internal class CoverLine(private val grid:Battlefield.Grid) {
    private val panels=ArrayList<Cover>(12)
    private val used=BooleanArray(12)
    fun snapshot()=panels.toList()
    fun reset(d:District,annex:Annex?=null) {
        panels.clear()
        used.fill(false)
        for ((i,gate) in (annex?.main ?: d.main).withIndex()) {
            // A replaceable firing lip on each primary entrance faces the approach.
            val front=annex?.spawn(true,i) ?: d.spawn(true,i)
            if (front!=gate) panels.add(Cover(-1,gate,front,18,18))
        }
    }
    fun drag(id:Int,load:Load):Int {
        val g=load.guard ?: return load.drag
        return if (used[id] && (g.placed || panels.none { it.owner==id })) load.drag-g.drag else load.drag
    }
    fun expire(tick:Int) { panels.removeAll { it.until<=tick } }
    fun barrier(id:Int,cell:Int,facing:Int,tick:Int) {
        if (cell!=facing) panels.add(Cover(id,cell,facing,32,32,until=tick+12))
    }
    fun ready(id:Int,guard:Guard,cell:Int,face:Int,stationary:Boolean) {
        if (used[id] && guard.placed) return
        val i=panels.indexOfFirst { it.owner==id && it.carried }
        if (i<0 && used[id]) return // broken, never refill within a round
        val facing=if (face<0 || face==cell) cell else face
        if (i<0 && facing==cell) return
        // The folding leaves retract while moving. The centre plate remains.
        val mode=if (guard==Guard.EXTEND && !stationary) Guard.HAND else guard
        if (i<0) {
            used[id]=true
            panels.add(Cover(id,cell,facing,guard.life,guard.life,mode))
        } else {
            val old=panels[i]
            if (cell!=old.cell || facing!=old.facing || mode!=old.guard)
                panels[i]=old.copy(cell=cell,facing=facing,guard=mode)
        }
    }
    fun fallen(id:Int) { panels.removeAll { it.owner==id && it.carried } }
    fun block(from:Int,to:Int,victim:Int,damage:Int):Int {
        if (damage<=0) return 0
        var best=Int.MAX_VALUE
        var chosen=-1
        for (i in panels.indices) {
            val c=panels[i]
            if (!c.intercepts(grid,from,to,victim)) continue
            val d=grid.d2(from,c.cell)
            if (d<best) { chosen=i; best=d }
        }
        if (chosen<0) return 0
        val c=panels[chosen]
        val hit=min(c.life,damage)
        if (hit==c.life) panels.removeAt(chosen) else panels[chosen]=c.copy(life=c.life-hit)
        return hit
    }
    // The breaching charge can also strip a nearby firing lip from behind.
    fun breach(cell:Int):Int {
        var absorbed=0
        for (i in panels.lastIndex downTo 0) {
            val panel=panels[i]
            if (grid.d2(cell,panel.cell)>4 || !grid.clear(cell,panel.cell)) continue
            absorbed+=panel.life
            panels.removeAt(i)
        }
        return absorbed
    }
}
