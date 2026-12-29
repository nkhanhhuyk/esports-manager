package dev.uem.v3

/** Spectator state, computed from the current frame only. A planted bomb keeps
 * its planter's slot for score attribution. It is no longer being carried. */
internal enum class BombStatus(val label:String) {
    CARRIED("Bomb"), DROPPED("Bomb dropped"), PLANTING("Planting"), PLANTED("Bomb planted"),
    DEFUSING("Defusing"), DEFUSED("Bomb defused"), EXPLODED("Bomb exploded"), ENDED("Round over");

    fun actor(frame:Frame, vision:Int):Int {
        val id=when(this) {
            CARRIED, PLANTING -> frame.carrier
            DEFUSING, DEFUSED -> frame.field?.cutting ?: -1
            else -> -1
        }
        if(id<0 || frame.units[id].hp<=0) return -1
        return if(vision<0 || ((frame.field?.vision?.getOrNull(vision) ?: 0) and (1 shl id))!=0) id else -1
    }
}

internal fun Scene.bombStatus(f:Frame):BombStatus = when {
    f.cut>=6 && f.fuse>=0 -> BombStatus.DEFUSED
    f.fuse==0 -> BombStatus.EXPLODED
    f.left!=frames.first().left || f.right!=frames.first().right -> BombStatus.ENDED
    f.fuse>0 && f.cut>0 && (f.field?.cutting ?: -1)>=0 -> BombStatus.DEFUSING
    f.fuse>0 -> BombStatus.PLANTED
    (f.field?.dropped ?: -1)>=0 -> BombStatus.DROPPED
    (f.field?.ready ?: 0)>0 -> BombStatus.PLANTING
    else -> BombStatus.CARRIED
}

/** Fraction of the visible plant or defuse. Zero means no active bar. */
internal fun Scene.bombProgress(time:Float,vision:Int):Float {
    val k=time.toInt().coerceIn(frames.indices)
    val f=frames[k]
    val task=bombStatus(f)
    val planting=task==BombStatus.PLANTING
    if (!planting && task!=BombStatus.DEFUSING) return 0f
    val id=task.actor(f,vision)
    if (id<0) return 0f
    val field=f.field ?: return 0f
    val ticks=if (planting) field.ready else f.cut
    val total=if (planting) 4 else 6
    val n=frames.getOrNull(k+1)
    val continuing=n!=null && n.field?.pad==field.pad &&
        (if (planting) n.carrier==id && n.field.ready==ticks+1 else n.field.cutting==id && n.cut==ticks+1)
    return (ticks+if (continuing) time-k else 0f)/total
}
