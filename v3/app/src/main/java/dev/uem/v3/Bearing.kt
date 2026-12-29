package dev.uem.v3

import kotlin.math.*

/** Replay heading, in radians clockwise from east. A stationary guard holds
 * their last angle even when the spectator seeks directly to a later frame. */
internal object Bearing {
    fun yaw(scene:Scene,k:Int,id:Int):Float {
        for (i in k downTo 0) {
            val units=scene.frames[i].units
            val u=units[id]
            val field=scene.frames[i].field
            // A lane swing has no player focus. Face the actual target cell.
            field?.attacks?.firstOrNull { it.attacker==id }?.let { shot ->
                val grid=field.terrain
                if(grid.id(u)!=shot.to) return atan2((grid.y(shot.to)-u.y).toFloat(),(grid.x(shot.to)-u.x).toFloat())
            }
            // Combat records the actual target in focus, including misses.
            if (u.focus>=0) {
                val q=units[u.focus]
                if (q.x!=u.x || q.y!=u.y) return atan2((q.y-u.y).toFloat(),(q.x-u.x).toFloat())
            }
            val watch=field?.angles?.getOrNull(id) ?: -1
            if(watch>=0) {
                val grid=field!!.terrain
                if(grid.id(u)!=watch) return atan2((grid.y(watch)-u.y).toFloat(),(grid.x(watch)-u.x).toFloat())
            }
            if (i>0) {
                val prev=scene.frames[i-1].units[id]
                if (prev.x!=u.x || prev.y!=u.y) return atan2((u.y-prev.y).toFloat(),(u.x-prev.x).toFloat())
            }
        }
        return if (id/6==scene.attack) -1.57f else 1.57f
    }

    // Front = 0, right = 2, back = ±4. Mirror the three left-facing poses.
    fun sector(yaw:Float,toLens:Float):Int {
        val a=toLens-yaw
        return (atan2(sin(a),cos(a))*4/PI).roundToInt()
    }
}
