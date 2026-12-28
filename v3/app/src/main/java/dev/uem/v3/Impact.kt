package dev.uem.v3

import android.graphics.*

/** Both cameras derive hit feedback from recorded damage, never from a muzzle flash. */
internal object Impact {
    const val LIFE=2.2f
    val health=0xffff6548.toInt()
    val guard=0xff52e6ff.toInt()
    private val flesh=PorterDuffColorFilter(0xbaff7950.toInt(),PorterDuff.Mode.SRC_ATOP)
    private val plate=PorterDuffColorFilter(0xc254ddff.toInt(),PorterDuff.Mode.SRC_ATOP)
    fun hurt(e:Strike)=e.from/6!=e.to/6 && (e.amount>0 || e.absorbed>0)
    fun tone(e:Strike)=if(e.amount>0) health else guard
    fun flash(hit:Strike?,age:Float)=if(hit==null || age !in 0f..0.8f) null
        else if(hit.amount>0) flesh else plate

    fun sparks(c:Canvas,paint:Paint,x:Float,y:Float,size:Float,e:Strike,age:Float) {
        val f=age/LIFE
        if(f !in 0f..1f) return
        val width=paint.strokeWidth
        val color=paint.color
        c.save()
        c.translate(x,y)
        c.rotate(if(e.amount>0) 45f else 0f)
        val r=size*(.18f+f*.45f)
        val tip=r+size*(1-f)*.32f
        repeat(4) {
            paint.strokeWidth=1+size*.11f
            paint.color=tone(e)
            paint.alpha=(255*(1-f)).toInt()
            c.drawLine(r,0f,tip,0f,paint)
            paint.strokeWidth=1+size*.04f
            paint.color=Color.WHITE
            paint.alpha=(255*(1-f)).toInt()
            c.drawLine(r,0f,tip,0f,paint)
            c.rotate(90f)
        }
        c.restore()
        paint.color=color
        paint.strokeWidth=width
    }
}
