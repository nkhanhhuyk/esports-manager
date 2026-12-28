package dev.uem.v3

/** Coordinates relative to a fitted viewport, independent of pixel density.
 * Anchor the point between the fingers as the magnification changes.
 * The renderer additionally clamps to the projected coastline after rotation. */
internal data class StudioPan(val x:Float=0f,val y:Float=0f) {
    fun at(old:Float,next:Float,fx:Float,fy:Float,dx:Float,dy:Float):StudioPan {
        if(next<=1f)return StudioPan()
        val range=(1f-1f/next)*.5f
        fun axis(p:Float,f:Float,d:Float)=
            (p+(f-.5f)*(1f/old-1f/next)-d/next).coerceIn(-range,range)
        return StudioPan(axis(x,fx,dx),axis(y,fy,dy))
    }
}
