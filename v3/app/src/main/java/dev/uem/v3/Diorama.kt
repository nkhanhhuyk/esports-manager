package dev.uem.v3

import android.graphics.*
import android.util.LruCache
import kotlin.math.*

/** A little orthographic mesh. Model space is right, forward, up. Rasterise only
 * the visible faces at pixel resolution, then nearest-neighbour sample in either camera. */
internal object Diorama {
    private val tiles=object:LruCache<Int,Bitmap>(384) {}
    private val skin=intArrayOf(0xb66946,0x714037,0xffbd81,0xffdfac,0x864729,0xde884d)
    private val palette=intArrayOf(0x7752ce,0xe15b22,0x129fab,0xcc406b,0x44628d,0x3a9852,0xe6a128,0x455ed1,
        0x85413b,0x236766,0xb051c4,0xd99462,0x4e426e,0x9e2939,0x477799,0x8da140,0x337dba,0xb37b32,0x528579,0x82578c)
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
        // Each row of the draft has six roles. Stagger outlines across roles
        // so adjacent picks never just inherit the same helmet and uniform.
        val role=id%6
        val shape=(index+role*7)%(if(tide) 20 else 12)
        val tint=palette[(index*7+role*4+if(tide)0 else 5)%20]
        val team=when(side){0->0x32ead7;1->0xff6171;else->0xffd574}
        val face=skin[(role+index*5)%6]
        val suit=if(tide || shape%3!=0) tint else 0x283448
        val crest=intArrayOf(0xffc763,0x82e1ef,0xf8edcf,0xb99aff,0x8cd57c,0xff8366)[(role+index*5)%6]
        val trim=if(tide) crest else tint
        val bulk=if(tide) when(Cast.heroes[id].school) {
            School.TANK->4; School.BRUISER->3; School.ASSASSIN,School.ENCHANTER-> -1;else->0
        } else when(Cast.operatives[id].corps) {
            Corps.SENTINEL,Corps.BREACH->3; Corps.RECON-> -1; else->0
        }
        val step=if (pose==1) 3 else if (pose==3) -3 else 0
        val up=if (pose==5) -3 else if (step==0) 0 else 1
        val raised=pose==4
        for (a in intArrayOf(-1,1)) {
            block(a*4,a*step,6,6,6,11,0x273452)
            block(a*4,a*step+1,2,7,8,4,shadow)
            block(a*4,a*step,8,7,7,2,suit)
        }
        block(0,0,18+up,14+bulk*2,10+bulk,14,suit)
        block(0,0,13+up,16,11,3,shadow)
        block(0,5,19+up,11,2,9,0x192844)
        block(0,7,20+up,5,1,3,team)
        block(0,-6,20+up,12,4,13,trim)
        block(0,-9,21+up,7,2,3,team)
        for (a in intArrayOf(-1,1)) {
            block(a*(9+bulk),0,23+up,6+bulk,10,7+bulk,trim)
            block(a*(9+bulk),1,25+up+bulk/2,6+bulk,10,2,team)
            block(a*9,3,18+up,5,6,6,shadow)
            block(a*8,7,18+up,5,7,5,if (tide) face else suit)
        }
        val hair=if(tide) tint else intArrayOf(0x311e32,0xe1ac64,0x8a3628,0xe8d9cb,0x374158,0x452331)[(role+index*3)%6]
        val masked=if(tide) shape in 4..8 || shape==14 else shape%3!=1
        val head=if(masked) shadow else face
        block(0,0,33+up,17,15,15,head)
        block(0,-2,39+up,19,16,6,hair)
        block(0,-8,34+up,18,4,10,hair)
        block(0,1,42+up,15,12,3,hair)
        if(masked) block(0,7,30+up,13,4,6,suit)
        for (a in -1..1 step 2) {
            block(a*4,8,34+up,5,2,4,shadow)
            block(a*4,10,34+up,3,1,2,if(masked) crest else 0xfff3d9)
            block(a*9,0,34+up,3,7,7,trim)
        }
        // These are solid accessories. The same silhouette turns with the
        // combatant in the draft, high camera and sight line of another player.
        fun part(x:Int,y:Int,z:Int,w:Int,d:Int,h:Int,col:Int)=block(x,y,z+up,w,d,h,col)
        fun pair(x:Int,y:Int,z:Int,w:Int,d:Int,h:Int,col:Int) {
            part(x,y,z,w,d,h,col); part(-x,y,z,w,d,h,col)
        }
        // Role badges are readable from behind, where hats can overlap.
        when(role) {
            0 -> { part(-14,-4,24,10,10,9,trim); part(-17,-5,25,5,12,4,team) }
            1 -> { part(-10,-9,22,5,6,25,shadow); part(-10,-9,36,5,6,5,crest) }
            2 -> pair(8,-10,19,5,8,16,trim)
            3 -> { part(7,-10,21,5,7,28,tint); part(7,-10,35,6,8,4,team) }
            4 -> { part(-11,-6,13,9,8,10,trim); part(-11,-6,10,10,9,3,team) }
            5 -> { part(0,-11,17,16,5,17,shadow); part(0,-14,19,8,3,9,team) }
        }
        if(tide) {
            when(shape) {
                0 -> { pair(10,0,41,7,7,6,crest); pair(14,0,46,4,5,10,0xffeac2) } // horns
                1 -> { part(0,-3,45,5,20,6,crest); part(0,-13,38,5,7,15,crest) }
                2 -> { pair(8,1,44,7,7,8,hair); pair(10,0,49,3,4,4,crest); part(0,9,30,8,5,5,0x452839) }
                3 -> { part(0,-2,42,36,25,3,0xaf6138); part(0,-2,45,24,18,4,crest); part(0,-2,48,11,8,3,0xf2c881) }
                4 -> { pair(10,1,39,4,6,18,crest); pair(14,-1,44,6,4,4,crest); part(0,8,40,6,5,9,crest) }
                5 -> { part(0,0,42,23,20,5,shadow); part(0,0,46,16,14,4,tint); part(0,10,34,14,3,3,crest); pair(11,0,32,4,11,16,tint) }
                6 -> { pair(11,-6,36,5,6,20,crest); pair(16,-9,42,6,5,12,tint); pair(20,-11,47,3,4,8,crest) }
                7 -> { part(0,9,35,19,4,9,shadow); part(0,12,35,8,2,5,crest); part(0,0,46,8,9,8,tint) }
                8 -> { part(0,0,43,21,17,4,crest); part(0,0,47,13,14,6,shadow); part(0,9,33,4,5,17,crest) }
                9 -> { pair(12,-6,35,9,10,16,hair); pair(14,-9,23,6,7,12,crest); pair(12,0,45,6,6,6,crest) }
                10 -> { part(0,-10,44,32,3,3,crest); pair(14,-10,36,3,3,16,crest); part(0,-10,29,30,3,3,crest); part(0,2,49,6,6,5,0xffefad) }
                11 -> { part(0,0,43,22,18,5,hair); part(-8,0,47,13,14,5,hair); part(-15,0,50,7,8,4,crest) }
                12 -> { pair(8,-4,42,5,5,14,0xae7244); pair(13,-4,43,6,5,4,crest); pair(15,-4,47,3,4,8,crest) }
                13 -> { part(0,-6,41,34,5,5,crest); part(0,-6,46,26,5,6,tint); part(0,-6,50,11,5,4,crest); pair(12,-2,34,4,5,11,crest) }
                14 -> { part(0,8,33,13,7,6,crest); part(0,12,30,5,6,5,0xffcb56); pair(10,2,40,9,6,4,crest) }
                15 -> { part(0,-11,37,12,10,24,hair); part(0,-15,21,10,8,14,hair); part(0,-12,41,14,11,4,crest) }
                16 -> { part(0,0,43,24,22,7,tint); pair(11,0,47,8,8,8,0xfff2dc); part(0,10,39,19,5,4,crest) }
                17 -> { part(0,0,43,28,12,4,crest); pair(13,0,33,5,8,15,hair); part(0,0,50,21,8,2,crest) }
                18 -> { pair(12,-4,35,6,11,14,crest); pair(16,-6,34,5,8,8,tint); part(0,10,29,9,6,8,hair) }
                19 -> { part(0,-3,44,7,12,9,crest); pair(8,-5,42,5,8,8,crest); part(0,8,40,18,4,4,0xfff5d7) }
            }
            if(role==2 || role==4) {
                part(0,-3,12,18,10,9,tint); part(0,-3,7,21,11,3,crest)
            }
        } else {
            when(shape) {
                0 -> { part(0,0,41,22,19,7,tint); part(0,9,35,20,4,6,shadow); part(0,12,35,16,2,3,crest) }
                1 -> { part(0,1,42,20,16,5,tint); part(0,10,39,21,10,3,tint); pair(11,0,33,5,10,12,shadow) }
                2 -> { pair(6,9,35,9,5,8,0x68889b); pair(6,12,35,6,3,5,crest); pair(7,10,28,7,7,7,shadow) }
                3 -> { part(0,0,43,5,19,9,tint); part(0,8,29,15,4,6,shadow); pair(10,-4,33,4,6,9,crest) }
                4 -> { part(-3,0,43,23,17,5,tint); part(-7,-2,46,11,14,3,tint); part(5,8,41,4,2,5,crest); part(0,6,29,18,8,7,tint) }
                5 -> { part(0,0,42,21,18,6,tint); pair(11,-3,34,5,13,16,tint); part(0,10,40,20,4,4,shadow); part(0,10,28,17,6,6,tint) }
                6 -> { pair(9,0,40,6,7,13,tint); pair(12,0,47,3,4,6,crest); part(0,10,34,12,3,3,team) }
                7 -> { part(0,-9,43,12,12,12,hair); part(0,-14,34,9,8,11,hair); part(0,6,39,20,7,4,tint); part(-6,10,34,7,5,5,shadow) }
                8 -> { part(0,0,44,13,12,6,shadow); for(i in -1..1) part(i*6,10,38,4,7,5,crest); pair(12,0,29,6,8,12,tint) }
                9 -> { part(0,0,41,30,23,3,shadow); part(0,-1,44,17,16,6,tint); part(0,9,29,19,5,7,tint) }
                10 -> { part(0,0,43,20,18,7,hair); part(0,1,48,8,9,5,hair); pair(12,0,34,6,9,10,tint); part(8,9,30,4,7,3,shadow) }
                11 -> { part(0,1,42,25,19,6,tint); part(0,10,35,21,4,9,0x364555); part(0,13,36,18,2,2,crest); pair(12,2,31,5,8,15,shadow) }
            }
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
            else if (melee) {
                part(10,11,32,4,4,17,0xe1f4fc)
                when((index+role)%4) {
                    0 -> part(10,11,37,15,8,10,crest)
                    1 -> { part(14,11,35,7,4,10,crest); part(17,11,35,3,4,15,0xe1f4fc) }
                    2 -> { part(10,11,40,9,4,4,crest); part(10,11,45,3,4,9,0xe1f4fc) }
                    else -> part(12,11,30,2,4,12,crest)
                }
            }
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
