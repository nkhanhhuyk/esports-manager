package dev.uem.v3

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.min
import kotlin.math.roundToInt

/** HUD only. Interpolate between two confirmed ticks of the same interaction.
 * A seek, pause, dropped bomb or interrupted defuse never starts a local timer. */
internal class BombMeter {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface=Typeface.DEFAULT_BOLD
        textSize=12f
    }

    fun draw(c:Canvas,w:Float,h:Float,scene:Scene,time:Float,vision:Int,pov:Boolean=false) {
        val k=time.toInt().coerceIn(scene.frames.indices)
        val f=scene.frames[k]
        val field=f.field ?: return
        if (field.district==null) return
        val task=scene.bombStatus(f)
        val progress=scene.bombProgress(time,vision)
        if (progress<=0f) return
        val id=task.actor(f,vision)
        val tint=if (task==BombStatus.PLANTING) 0xffffd16b.toInt() else 0xff80edbe.toInt()
        // POV has two fixed HUD labels in the first 27 logical pixels.
        val top=if (pov) 30f else min(w/70,h/36)
        val scale=if (pov) min(1f,(h/2-top-2)/36f) else min(w/350,h/175)
        if (scale<=0f) return
        c.save()
        c.translate(w/2,top)
        c.scale(scale,scale)
        paint.color=0xf20c1724.toInt()
        c.drawRoundRect(-119f,0f,119f,36f,5f,5f,paint)
        paint.color=tint
        val label=task.label.uppercase()+"  "+('A'+field.pad)
        c.drawText(label,-110f,15f,paint)
        paint.color=0xfff5f6ef.toInt()
        c.drawText(field.alias(Sport.WIRE,id),-10f,15f,paint)
        val percent="${(progress*100).roundToInt().coerceAtMost(99)}%"
        c.drawText(percent,110f-paint.measureText(percent),15f,paint)
        paint.color=0xff445365.toInt()
        c.drawRect(-110f,21f,110f,30f,paint)
        val end=-110f+220f*progress
        paint.color=tint
        c.drawRect(-110f,21f,end,30f,paint)
        paint.color=0xbc0c1724.toInt()
        c.drawRect(-1f,21f,1f,30f,paint)
        paint.color=0xffffffff.toInt()
        c.drawRect(end-1f,20f,end+1f,31f,paint)
        c.restore()
    }
}
