package dev.uem.v3

import android.graphics.*
import android.util.LruCache
import kotlin.math.*

/** A little orthographic mesh. Model space is right, forward, up. Rasterise only
 * the visible faces at pixel resolution, then nearest-neighbour sample in either camera. */
internal object Diorama {
    private val tiles=object:LruCache<Int,Bitmap>(384) {}
    private val skin=intArrayOf(0xb66946,0x714037,0xffbd81,0xffdfac,0x864729,0xde884d)
    private val palette=intArrayOf(0x856af9,0xd96622,0x32aecb,0xc04d80,0x6c82a1,0x4ba870,0xeabd39,0x5771da)
    private const val shadow=0x12192e
    private data class Block(val x:Int,val y:Int,val z:Int,val w:Int,val d:Int,val h:Int,val color:Int)
    fun image(tide:Boolean,id:Int,side:Int,sector:Int,pose:Int,gun:Gun,high:Boolean):Bitmap {
        val angle=Math.floorMod(sector,8)
        val character=(if (tide) id else id+128)*3+side
        val rig=((character*8+angle)*6+pose)*5+gun.ordinal
        val key=rig*2+if (high) 1 else 0
        tiles.get(key)?.let { return it }
        val bmp=Bitmap.createBitmap(80,64,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        val p=Paint()
        val path=Path()
        val boxes=ArrayList<Block>(40)
        fun block(x:Int,y:Int,z:Int,w:Int,d:Int,h:Int,color:Int) {
            boxes.add(Block(x,y,z,w,d,h,color))
        }
        val index=id/6
        val tint=palette[(id+index*3)%8]
        val hat=(id+index)%4
        val team=when(side){0->0x32ead7;1->0xff6171;else->0xffd574}
        val face=skin[(id+index*5)%6]
        val suit=if (tide) tint else 0x344767
        val crest=if (tide) palette[(id/6+1)%8] else tint
        val step=if (pose==1) 3 else if (pose==3) -3 else 0
        val up=if (pose==5) -3 else if (step==0) 0 else 1
        val raised=pose==4
        for (a in intArrayOf(-1,1)) {
            block(a*4,a*step,6,6,6,11,0x273452)
            block(a*4,a*step+1,2,7,8,4,shadow)
            block(a*4,a*step,8,7,7,2,suit)
        }
        block(0,0,18+up,14,10,14,suit)
        block(0,0,13+up,16,11,3,shadow)
        block(0,5,19+up,11,2,9,0x192844)
        block(0,7,20+up,5,1,3,team)
        block(0,-6,20+up,12,4,13,crest)
        block(0,-9,21+up,7,2,3,team)
        for (a in intArrayOf(-1,1)) {
            block(a*9,0,23+up,6,10,7,crest)
            block(a*9,1,25+up,6,10,2,team)
            block(a*9,3,18+up,5,6,6,shadow)
            block(a*8,7,18+up,5,7,5,if (tide) face else suit)
        }
        block(0,0,33+up,17,15,15,face)
        block(0,-2,39+up,19,16,6,crest)
        block(0,-8,34+up,18,4,10,crest)
        block(0,1,42+up,15,12,3,tint)
        block(0,8,34+up,17,2,5,shadow)
        for (a in intArrayOf(-1,1)) {
            block(a*4,10,34+up,4,1,2,if(tide) 0xfff3d9 else team)
            block(a*9,0,34+up,3,7,7,suit)
            if (hat==0) block(a*7,0,44+up,3,4,6,0xf9ce7d)
        }
        if (hat==1) block(0,0,44+up,4,14,5,team)
        if (hat==2) block(0,7,39+up,20,6,2,shadow)
        if (hat==3) {
            block(0,-1,43+up,22,10,2,team)
            block(-7,-6,44+up,5,5,5,crest)
        }
        if (!tide) {
            when(Cast.operatives[id].corps) {
                Corps.ASSAULT -> for (a in -1..1 step 2) block(5*a,7,15+up,3,3,6,tint)
                Corps.RECON -> { block(-9,-2,41+up,2,2,14,shadow);block(-9,-2,48+up,3,3,3,team) }
                Corps.CONTROL -> for (a in -1..1 step 2) block(8*a,-7,22+up,5,6,16,0x7594bb)
                Corps.SENTINEL -> { block(-12,1,25+up,7,13,13,shadow);block(-12,6,26+up,7,4,8,tint) }
                Corps.BREACH -> { block(0,9,32+up,16,2,8,0x26384b);block(0,11,34+up,14,2,2,team) }
                Corps.UTILITY -> { block(-11,3,20+up,6,5,8,0xe0e6ff);block(-11,6,20+up,4,2,4,tint) }
            }
            block(0,7,29+up,12,4,6,0x20263a)
            val len=intArrayOf(10,17,22,27,19)[gun.ordinal]
            val y=if (raised) 9 else 11
            block(5,y,20+up,6,11,6,shadow)
            block(5,y+len/2,21+up,4,len,4,0x53667f)
            block(5,y+5,22+up,6,4,3,tint)
            block(5,y+len,21+up,4,3,4,shadow)
            if (gun==Gun.SURVEY) block(5,y+5,25+up,4,8,4,0x172339)
            if (raised) {
                block(5,y+len+2,21+up,7,4,7,0xff942a)
                block(5,y+len+4,21+up,4,5,4,0xffff9c)
            }
        } else {
            val school=Cast.heroes[id].school
            when(school) {
                School.TANK -> {
                    block(-12,9,17+up,14,5,22,0x23314f)
                    block(-12,12,17+up,10,2,17,crest)
                    block(-12,14,17+up,4,1,12,team)
                }
                School.BRUISER -> for (sidearm in -1..1 step 2) {
                    block(sidearm*10,0,26+up,8,12,8,tint)
                    block(sidearm*12,0,31+up,3,3,6,0xf6dfa4)
                }
                School.FIGHTER -> block(0,-8,16+up,18,3,21,tint)
                School.ASSASSIN -> {
                    block(-9,13,17+up,3,12,3,0xbfdeea)
                    block(0,8,29+up,14,4,6,shadow)
                }
                School.MAGE -> {
                    block(0,-2,40+up,25,19,3,crest)
                    block(0,-2,45+up,12,12,6,tint)
                    block(1,-4,49+up,6,6,4,team)
                }
                School.MARKSMAN -> for (n in 0..2) {
                    block(-9+n*2,-7,30+up,1,2,20,0xceac67)
                    block(-9+n*2,-7,40+up,2,3,4,team)
                }
                School.ENCHANTER -> for (wing in -1..1 step 2) {
                    block(wing*13,-8,25+up,7,3,17,0xbcd5ff)
                    block(wing*17,-8,33+up,3,3,12,team)
                }
            }
            val melee=Cast.heroes[id].reach==2
            val h=if (raised) 8 else 23
            block(9,11,18+up,3,4,14,0x694033)
            block(9,11,h+up,8,4,3,0xffc653)
            if (raised) block(9,21,19+up,4,20,4,0xffffb1)
            else if (melee) block(9,11,32+up,4,4,16,0xd2fdff)
            else if (school==School.MARKSMAN) {
                block(9,11,21+up,3,3,26,0xb77948)
                block(9,14,21+up,2,2,18,team)
            } else block(9,11,29+up,7,7,8,team)
        }
        val a=angle*PI.toFloat()/4f
        val cs=cos(a)
        val sn=sin(a)
        val tilt=if(high) .44f else .14f
        fun depth(b:Block)=cs*b.y-sn*b.x+tilt*b.z
        boxes.sortBy { depth(it) }
        for (b in boxes) {
            fun face(i:Int,j:Int,k:Int,l:Int,light:Int) {
                path.rewind()
                fun vertex(code:Int,first:Boolean) {
                    val x=b.x+(if (code and 1!=0) .5f else -.5f)*b.w
                    val y=b.y+(if (code and 2!=0) .5f else -.5f)*b.d
                    val z=b.z+(if (code and 4!=0) .5f else -.5f)*b.h
                    val u=round(40+cs*x+sn*y)
                    val v=round(58-z+tilt*(cs*y-sn*x))
                    if (first) path.moveTo(u,v) else path.lineTo(u,v)
                }
                vertex(i,true);vertex(j,false);vertex(k,false);vertex(l,false)
                path.close()
                fun tone(shift:Int)=min(255,(b.color shr shift and 255)*light/100)
                p.color=Color.rgb(tone(16),tone(8),tone(0))
                c.drawPath(path,p)
            }
            if (sn>0) face(0,2,6,4,72) else face(1,3,7,5,83)
            if (cs>0) face(2,3,7,6,100) else face(0,1,5,4,86)
            face(4,5,7,6,121)
        }
        tiles.put(key,bmp)
        return bmp
    }
}
