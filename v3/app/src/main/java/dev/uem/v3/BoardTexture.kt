package dev.uem.v3

import android.graphics.*

/** One source of geometry for the tactical board and squad practice preview. */
internal fun boardTexture(g:Battlefield.Grid,tide:Boolean,preview:Annex?=null):Bitmap {
    val bitmap=Bitmap.createBitmap(g.cols*16,g.rows*16,Bitmap.Config.RGB_565)
    val canvas=Canvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val sea=0xff18272d.toInt()
    canvas.drawColor(sea)
    for(n in 0 until g.cols*g.rows) {
        val x=g.x(n)/2f; val y=g.y(n)/2f
        val tile=g.tile(n)
        if(tile=='#' && g.steps.none { n+it in 0 until g.cols*g.rows && g.open(n+it) }) continue
        paint.color=when(tile) {
            '#' -> if(tide) 0xff263d32 else 0xff434b50
            '+' -> 0xff9b7852
            '~' -> 0xff477381
            '*' -> 0xff375837
            else -> if(tide) 0xff52654b else 0xff83847b
        }.toInt()
        canvas.drawRect(x-8,y-8,x+8,y+8,paint)
        if(tile=='#'||tile=='+') {
            paint.color=if(tile=='+') 0xffdeb661.toInt() else 0x44597965
            canvas.drawRect(x-7,y-7,x+7,y-5,paint)
        }
    }
    if(tide) {
        paint.color=0x998e805e.toInt(); paint.strokeWidth=23f; paint.strokeCap=Paint.Cap.ROUND
        for(road in if(g.cols==Island.W) Island.roads else Island27.roads) for(i in 1..road.lastIndex)
            canvas.drawLine(g.x(road[i-1])/2f,g.y(road[i-1])/2f,g.x(road[i])/2f,g.y(road[i])/2f,paint)
        // Keep cover legible above the path layer at tactical-board scale.
        for (layer in 0..1) for (n in g.cells) if (g.tile(n)=='*') {
            val x=g.x(n)/2f
            val y=g.y(n)/2f
            if (layer==0) {
                paint.color=0xff173e30.toInt()
                canvas.drawCircle(x,y+1,11f,paint)
            } else {
                paint.color=0xff638f30.toInt()
                canvas.drawCircle(x,y,8f,paint)
                paint.strokeWidth=3f
                for (i in -2..2) {
                    paint.color=if (i%2==0) 0xffc3da51.toInt() else 0xff98bc39.toInt()
                    canvas.drawLine(x+i,y+4,x+i*3,y-7+i*i,paint)
                }
            }
        }
    }
    if(preview!=null) {
        paint.textAlign=Paint.Align.CENTER
        paint.typeface=Typeface.DEFAULT_BOLD
        paint.textSize=33f
        for((i,n) in preview.sites.withIndex()) {
            val x=g.x(n)/2f; val y=g.y(n)/2f
            paint.color=0xffd6b454.toInt()
            canvas.drawCircle(x,y,23f,paint)
            paint.color=0xff192331.toInt()
            canvas.drawText(('A'+i).toString(),x,y+12f,paint)
        }
        for(attacking in listOf(false,true)) {
            paint.color=if(attacking) 0xffd95050.toInt() else 0xff459ce5.toInt()
            for(j in 0..5) {
                val n=preview.spawn(attacking,j)
                canvas.drawCircle(g.x(n)/2f,g.y(n)/2f,6f,paint)
            }
        }
    }
    return bitmap
}
