package dev.uem.v3

import android.graphics.*
import kotlin.math.*

/** Flat-floor first-person spectator. Casts rays through the same tiles that decide gunfire.
 * No physics, shooting or enemy selection is run here. Tick samples are seekable in any order. */
internal class Visor(private val art:ArtBook,private val players:List<Player>) {
    private val map=requireNotNull(art.district)
    private lateinit var grid:Battlefield.Grid
    private val theme=map.theme.coerceAtLeast(0)
    private val width=400
    private val buffer=Bitmap.createBitmap(width,320,Bitmap.Config.ARGB_8888)
    private val screen=IntArray(width*320)
    private val walls=IntArray(256*512).also { art.facades!!.getPixels(it,0,256,0,0,256,512) }
    private lateinit var terrain:IntArray
    private val angles=FloatArray(width) { atan((it-200)*.005f) }
    private val depth=FloatArray(width)
    private val bombMeter=BombMeter()
    private val paint=Paint().apply { isFilterBitmap=false; typeface=Typeface.DEFAULT_BOLD }
    private val src=Rect()
    private val dst=RectF()
    private val px=FloatArray(12)
    private val py=FloatArray(12)
    private val distance=FloatArray(12)
    private val order=IntArray(12)
    private val sky=intArrayOf(0xff6692aa.toInt(),0xff6f508a.toInt(),0xff35557c.toInt(),0xffefab77.toInt(),
        0xff4d9db3.toInt(),0xfff49786.toInt(),0xff98bcce.toInt(),0xff262839.toInt())[theme]
    private val black=0xe5152031.toInt()
    private val mint=0xff4df5cd.toInt()
    private val coral=0xffff7764.toInt()
    private val amber=0xffffcb64.toInt()
    private fun shade(rgb:Int,brightness:Int):Int {
        val rb=(((rgb and 0xff00ff)*brightness) ushr 8) and 0xff00ff
        val g=(((rgb and 0xff00)*brightness) ushr 8) and 0xff00
        return (0xff000000.toInt() or rb or g)
    }
    private fun environment(x:Float,y:Float,dx:Float,dy:Float,h:Int,horizon:Int) {
        for (j in 0..horizon) {
            screen.fill(shade(sky,130+j*120/horizon),j*width,(j+1)*width)
        }
        val facing=atan2(dy,dx)
        // Distant silhouettes turn with the camera, behind the collision walls.
        for (i in 0 until width) {
            val angle=facing+angles[i]
            val sector=floor(angle*25.46f).toInt()
            val high=(horizon*(.21f+.11f*sin(sector*31.4f+theme)+.044f*cos(sector*3.1f))).toInt()
            for (j in horizon-high..horizon)
                screen[j*width+i]=shade(sky,if ((sector+theme)%2==0) 184 else 170)
        }
        for (j in horizon+1 until h) {
            val z=136f/(j-horizon)
            val light=(260-6*z).toInt().coerceIn(65,245)
            var tx=(x+(dx+dy)*z)*16
            var ty=(y+(dy-dx)*z)*16
            val sx=-dy*z*.08f
            val sy=dx*z*.08f
            for (i in 0 until width) {
                val tile=if (tx>=0 && ty>=0 && tx<grid.cols*16 && ty<grid.rows*16)
                    terrain[ty.toInt()*grid.cols*16+tx.toInt()] else sky
                screen[j*width+i]=shade(tile,light)
                tx+=sx
                ty+=sy
            }
        }
        for (i in 0 until width) {
            val camera=(i-200)*.005f
            val rx=dx-dy*camera
            val ry=dy+dx*camera
            val ix=if (rx<0) -1 else 1
            val iy=if (ry<0) -1 else 1
            var mx=x.toInt()
            var my=y.toInt()
            val tx=1f/max(abs(rx),.000001f)
            val ty=1f/max(abs(ry),.000001f)
            var sx=tx*(if (ix==1) mx+1-x else x-mx)
            var sy=ty*(if (iy==1) my+1-y else y-my)
            var vertical:Boolean
            var z:Float
            do {
                vertical=sx<sy
                if (vertical) { z=sx; mx+=ix; sx+=tx }
                else { z=sy; my+=iy; sy+=ty }
            } while (grid.open(grid.cell(mx,my)))
            z=max(.04f,z)
            depth[i]=z
            val crate=grid.tile(grid.cell(mx,my))=='+'
            val style=if (crate) 3 else (mx*7+my*13+theme)%3
            val coord=if (vertical) y+z*ry else x+z*rx
            val column=64*style+((coord-floor(coord))*64).toInt().coerceIn(0,63)
            val foot=horizon+136f/z
            val length=(if (crate) 238f else 410f)/z
            val top=foot-length
            val light=((if (vertical) 244 else 201)-z*6).toInt().coerceAtLeast(65)
            for (r in max(0,top.toInt())..min(h-1,foot.toInt())) {
                val row=((r-top)*64/length).toInt().coerceIn(0,63)
                screen[r*width+i]=shade(walls[(theme*64+row)*256+column],light)
            }
        }
        buffer.setPixels(screen,0,width,0,0,width,h)
    }

    fun render(c:Canvas,w:Float,h:Float,scene:Scene,time:Float,id:Int) {
        if (w<1 || h<1) return
        paint.strokeWidth=1f
        val k=time.toInt().coerceIn(scene.frames.indices)
        val f=scene.frames[k]
        val field=requireNotNull(f.field)
        if(!::grid.isInitialized || grid!==field.terrain) {
            grid=field.terrain
            val bitmap=art.ground(field)
            terrain=IntArray(bitmap.width*bitmap.height)
            bitmap.getPixels(terrain,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        }
        val next=min(k+1,scene.frames.lastIndex)
        val u=f.units[id]
        val blend=(time-k).coerceIn(0f,1f)
        val yaw=Bearing.yaw(scene,k,id)
        val turn=Bearing.yaw(scene,next,id)-yaw
        val angle=yaw+atan2(sin(turn),cos(turn))*blend*blend
        val dx=cos(angle); val dy=sin(angle)
        for (i in 0..11) {
            val a=f.units[i]
            val b=scene.frames[next].units[i]
            px[i]=(a.x+(b.x-a.x)*blend)/32f
            py[i]=(a.y+(b.y-a.y)*blend)/32f
        }
        val x=px[id];val y=py[id]
        val j=(h*width/w).roundToInt().coerceIn(100,320)
        val mid=j/2
        environment(x,y,dx,dy,j,mid)
        c.save()
        // Native drawing can extend beyond the Compose canvas. Keep hands,
        // effects and overlays out of the timeline and the second camera.
        c.clipRect(0f,0f,w,h)
        c.scale(w/width,h/j)
        src.set(0,0,width,j)
        dst.set(0f,0f,width.toFloat(),j.toFloat())
        paint.alpha=255
        c.drawBitmap(buffer,src,dst,paint)
        fun box(x:Float,y:Float,a:Float,b:Float,color:Int) {
            paint.color=color
            c.drawRect(x,y,x+a,y+b,paint)
        }
        fun text(label:String,x:Float,y:Float,size:Float,color:Int) {
            paint.textSize=size
            paint.color=color
            c.drawText(label,x,y,paint)
        }
        fun project(a:Float,b:Float,z:Float)=200+200*((b-y)*dx-(a-x)*dy)/z
        fun blocked(n:Int)=field.clouds.any { grid.obscured(grid.id(u),n,it) }
        // A site marker is visible only if its centre is in the field of view and unoccluded.
        for ((pad,n) in field.sites!!.withIndex()) {
            val a=grid.x(n)/32f;val b=grid.y(n)/32f
            val z=(a-x)*dx+(b-y)*dy
            if (z<.4f || !grid.clear(grid.id(u),n) || blocked(n)) continue
            val i=project(a,b,z)
            if (i in 10f..390f && z<=depth[i.toInt()]+.1f) {
                val y0=mid-70/z
                box(i-10,y0-12,20f,18f,black)
                text(('A'+pad).toString(),i-5,y0+1,13f,amber)
                if (f.fuse>=0 && field.pad==pad) box(i-8,mid+99/z,16f,9f,coral)
            }
        }
        var count=0
        for (i in 0..11) {
            val a=f.units[i]
            if (i==id || a.hp<=0 || !grid.clear(grid.id(u),grid.id(a)) || blocked(grid.id(a))) continue
            if (grid.d2(grid.id(u),grid.id(a))>(if (u.gun==Gun.SURVEY) 289 else 121)) continue
            val z=(px[i]-x)*dx+(py[i]-y)*dy
            if (z<.45f) continue
            distance[i]=z
            var idx=count++
            while (idx>0 && distance[order[idx-1]]<z) { order[idx]=order[idx-1];idx-- }
            order[idx]=i
        }
        for (idx in 0 until count) {
            val i=order[idx]
            val z=distance[i]
            val center=project(px[i],py[i],z)
            if (center !in 0f..399f || z>depth[center.toInt()]+.1f) continue
            val size=min(245f,224/z)
            val feet=mid+136/z
            val pose=f.units[i]
            val burst=scene.casts.lastOrNull { it.from==i && it.type==Effect.FIRE && it.tick==k }
            val shooting=burst!=null && blend<.65f
            val view=Bearing.sector(Bearing.yaw(scene,k,i),atan2(y-py[i],x-px[i]))
            val face=abs(view)
            val following=scene.frames[next].units[i]
            val step=when {
                shooting -> 4
                pose.stun>0 -> 5
                pose.x==following.x && pose.y==following.y -> 0
                else -> k%4
            }
            val color=if (i/6==id/6) mint else coral
            var low=center.toInt();var high=low
            while (low>0 && depth[low-1]>=z) low--
            while (high<399 && depth[high+1]>=z) high++
            c.save()
            c.clipRect(low.toFloat(),0f,high+1f,j.toFloat())
            c.save()
            c.translate(center,feet)
            val axis=if (view<0) -1f else 1f
            val profileId=field.draft.getOrNull(i)
            if (profileId!=null) {
                val body=Diorama.image(false,profileId,i/6,view,step,pose.gun,false)
                dst.set(-size*.9f,-size*1.29f,size*.9f,size*.13f)
                paint.alpha=255
                val hit=scene.casts.lastOrNull { it.to==i && time-it.tick in 0f..Impact.LIFE && Impact.hurt(it) }
                paint.colorFilter=Impact.flash(hit,time-(hit?.tick ?: -4))
                c.drawBitmap(body,null,dst,paint)
                paint.colorFilter=null
                if(hit!=null) Impact.sparks(c,paint,0f,-size*.5f,size.coerceIn(26f,82f),hit,time-hit.tick)
                c.restore()
                if (shooting && burst?.to==id) {
                    paint.color=amber
                    c.drawLine(center,feet-size*.46f,195f,mid+10f,paint)
                }
            } else {
            c.scale(axis*size/52,size/52)
            val row=5*i+face
            val arm=if (face==2) 34f else 23f
            val offset=if (shooting) -2f else 0f
            fun profile() {
                src.set(0,32*pose.gun.ordinal,52,32*(1+pose.gun.ordinal))
                dst.set(-7f+offset,-31f,arm-7+offset,-11f)
                paint.alpha=255
                c.drawBitmap(art.gear,src,dst,paint)
            }
            if (face==3) profile()
            src.set(52*step,52*row,52*(step+1),52*(row+1))
            dst.set(-26f,-52f,26f,0f)
            paint.alpha=255
            c.drawBitmap(art.facings!!,src,dst,paint)
            if (face==0) {
                // Barrel viewed end-on, with an optic for the long rifle.
                box(-7f,-25f,13f,9f,black)
                box(-5f,-24f,8f,6f,0xff485479.toInt())
                box(-4f,-23f,6f,5f,black)
                box(-3f,-22f,4f,3f,0xff080e18.toInt())
                box(-4f,-25f,6f,1f,color)
                if (pose.gun==Gun.SURVEY) box(-3f,-29f,5f,4f,Color.CYAN)
            } else if (face<=2) profile()
            val length=when (pose.gun) {
                Gun.FLICK->23; Gun.GALE->32; Gun.TRESTLE->41; Gun.SURVEY->49; Gun.KNELL->36
            }
            val barrel=if (face==0) -1f else arm*length/52-7+offset
            if (shooting && face!=4) {
                paint.color=amber
                c.drawCircle(barrel,-21f,5f,paint)
                paint.color=Color.WHITE
                c.drawCircle(barrel,-21f,2.5f,paint)
            }
            c.restore()
            if (shooting && burst?.to==id && face<=1) {
                paint.color=amber
                c.drawLine(center+axis*barrel*size/52,feet-size*21/52,195f,mid+10f,paint)
            }
            }
            c.restore()
            val above=max(20f,feet-size-3)
            box(center-13,above-4,26f,4f,black)
            box(center-12,above-3,24f*pose.hp/100,2f,color)
            if (pose.shield>0) box(center-12,above,24f,2f,Color.CYAN)
            // Pair colour with a shape. Only label the focused, visible opponent.
            if(i/6==id/6) {
                paint.color=mint
                c.drawCircle(center-17,above-2,3f,paint)
            } else {
                box(center-18,above-6,2f,9f,coral)
                box(center+16,above-6,2f,9f,coral)
            }
            if(i==u.focus && above>66 && field.draft.isNotEmpty()) {
                val tag=field.alias(Sport.WIRE,i)
                paint.textSize=10f
                val span=paint.measureText(tag)
                val tx=(center-span/2).coerceIn(5f,395f-span)
                box(tx-4,above-21,span+8,14f,black)
                text(tag,tx,above-10,10f,color)
            }
        }
        // Only the top of low cover is opaque. Project each post onto the
        // depth buffer so adjacent rooms and smoke hide the panel too.
        for (panel in field.cover) {
            if (panel.cell==panel.facing || panel.carried && panel.owner==id ||
                !grid.clear(grid.id(u),panel.cell) || blocked(panel.cell)) continue
            val vx=(grid.x(panel.facing)-grid.x(panel.cell)).toFloat()
            val vy=(grid.y(panel.facing)-grid.y(panel.cell)).toFloat()
            val len=hypot(vx,vy)
            val ax=(if(panel.carried) px[panel.owner] else grid.x(panel.cell)/32f)-x
            val ay=(if(panel.carried) py[panel.owner] else grid.y(panel.cell)/32f)-y
            val color=when {
                panel.owner<0 -> 0xffe1b982.toInt()
                panel.owner/6==id/6 -> mint
                else -> coral
            }
            for (i in -panel.width..panel.width step 2) {
                val sx=ax+(vx*12+vy*i)/(32*len)
                val sy=ay+(vy*12-vx*i)/(32*len)
                val z=sx*dx+sy*dy
                if (z<.65f) continue
                val column=200+200*(sy*dx-sx*dy)/z
                val ix=column.toInt()
                if (ix !in depth.indices || z>depth[ix]) continue
                val top=mid+45/z
                val w=1+13/z
                box(column,top,w,91/z,0x98203043.toInt())
                box(column,top,w,7/z,if (abs(i)*panel.max<=panel.width*panel.life) color else black)
                if ((i+panel.width)%14==0) box(column,top,w,91/z,black)
            }
        }
        for (hazard in field.zones) {
            val hx=grid.x(hazard.cell)/32f
            val hy=grid.y(hazard.cell)/32f
            val z=(hx-x)*dx+(hy-y)*dy
            if (grid.d2(grid.id(u),hazard.cell)<=2) {
                box(0f,j-37f,400f,3f,if(hazard.fire) coral else mint)
            } else if (z>.6f && !blocked(hazard.cell) && grid.clear(grid.id(u),hazard.cell)) {
                val spot=project(hx,hy,z)
                val color=if (hazard.fire) amber else mint
                for (s in -6..6) {
                    val column=spot+s*20/z
                    if (column.toInt() !in depth.indices || depth[column.toInt()]<z) continue
                    val height=(if(hazard.fire) 38+18*sin(time*4+s) else 9f)/z
                    box(column,mid+136/z-height,21/z,height,color)
                }
            }
        }
        for (n in field.clouds) {
            val a=grid.x(n)/32f;val b=grid.y(n)/32f
            val z=(a-x)*dx+(b-y)*dy
            if (grid.d2(grid.id(u),n)<=3) c.drawColor(0xf180859f.toInt())
            else if (z>.5f) {
                val center=project(a,b,z)
                if (center in -130f..530f && z<depth[center.toInt().coerceIn(0,399)]+1) {
                    for (l in 0..16) {
                        paint.color=if (l%2==0) 0xcd797794.toInt() else 0xd99c9bb2.toInt()
                        c.drawCircle(center+sin(l*2.7f+time*.15f)*210/z,mid+cos(l*1.8f)*95/z,170/z,paint)
                    }
                }
            }
        }

        val shot=scene.casts.lastOrNull { it.from==id && it.type==Effect.FIRE && it.tick==k }
        val damage=scene.casts.lastOrNull { it.to==id && time-it.tick in 0f..Impact.LIFE && Impact.hurt(it) }
        val confirmed=scene.casts.lastOrNull { it.from==id && it.type==Effect.FIRE && time-it.tick in 0f..Impact.LIFE && Impact.hurt(it) }
        val tool=scene.casts.lastOrNull { it.from==id && it.type!=Effect.FIRE && it.tick in k-2..k }
        val gun=u.gun
        val flash=shot!=null && blend<when(gun) {
            Gun.SURVEY,Gun.KNELL->.46f
            Gun.GALE,Gun.TRESTLE->.32f
            Gun.FLICK->.26f
        }
        val working=scene.bombProgress(time,id/6)>0f
        val lowered=u.reload>0 || working && (if (f.fuse<0) f.carrier else field.cutting)==id
        val sway=if (f.units[id].x!=scene.frames[next].units[id].x ||
            f.units[id].y!=scene.frames[next].units[id].y) sin(time*3)*3 else 0f
        val gx=201f+sway+(if (flash) 6 else 0)
        val gy=mid+6f+abs(sway)-(if (flash) 5 else 0)+(if (lowered) 43 else 0)
        if (u.hp>0) {
            c.save()
            if (lowered) c.rotate(-19f,gx+115,gy+40)
            src.set(0,gun.ordinal*100,160,(gun.ordinal+1)*100)
            dst.set(gx,gy,gx+204,gy+max(j-gy+3,124f))
            paint.alpha=255
            c.drawBitmap(art.hands!!,src,dst,paint)
            c.restore()
            if (flash) {
                val muzzleX=gx+if (gun==Gun.FLICK) 18f else 7f
                val muzzleY=gy+if (gun==Gun.FLICK) 36f else 17f
                val flare=when(gun) {
                    Gun.FLICK -> 6f
                    Gun.GALE -> 8f
                    Gun.TRESTLE -> 9f
                    Gun.SURVEY -> 13f
                    Gun.KNELL -> 15f
                }
                paint.color=0xc5ff9a32.toInt()
                c.drawCircle(muzzleX,muzzleY,flare,paint)
                val spread=if (gun==Gun.KNELL) 3 else 0
                for (pellet in -spread..spread)
                    c.drawLine(muzzleX,muzzleY,200+pellet*4f,mid+(pellet%3)*4f,paint)
                paint.color=Color.WHITE
                c.drawCircle(muzzleX,muzzleY,flare*.51f,paint)
                c.drawLine(muzzleX,muzzleY,muzzleX-5,mid+4f,paint)
            }
            val cross=if (shot!=null && shot.amount>0) coral else Color.WHITE
            for (offset in listOf(-10f,4f)) {
                box(200+offset,mid-1f,6f,2f,cross)
                box(199f,mid+offset,2f,6f,cross)
            }
            if (confirmed!=null) {
                val age=time-confirmed.tick
                Impact.sparks(c,paint,200f,mid.toFloat(),32f,confirmed,age)
                val label=when {
                    confirmed.lethal -> "OUT"
                    confirmed.amount>0 -> "−${confirmed.amount}"
                    else -> "SH −${confirmed.absorbed}"
                }
                box(219f,mid-17f,48f,15f,black)
                text(label,222f,mid-6f,10f,Impact.tone(confirmed))
            }
            if (damage!=null) {
                val impact=Impact.tone(damage)
                val age=time-damage.tick
                val opacity=((1-age/Impact.LIFE)*220).toInt()
                val tone=(impact and 0xffffff) or (opacity shl 24)
                for (b in 0..5) {
                    val band=(tone and 0xffffff) or ((opacity/(1+b*2)) shl 24)
                    box(b*4f,0f,4f,j.toFloat(),band)
                    box(396-b*4f,0f,4f,j.toFloat(),band)
                }
                // Refer to the impact frame, even when the target has since turned.
                val origin=damage.origin
                if(origin>=0 && damage.impact>=0) {
                    val bearing=atan2((grid.y(origin)-grid.y(damage.impact)).toFloat(),
                        (grid.x(origin)-grid.x(damage.impact)).toFloat())-angle
                    c.save()
                    c.rotate(bearing*57.29578f,200f,mid.toFloat())
                    paint.color=tone
                    paint.style=Paint.Style.STROKE
                    paint.strokeWidth=5f
                    c.drawArc(159f,mid-41f,241f,mid+41f,-29f,58f,false,paint)
                    paint.style=Paint.Style.FILL
                    paint.strokeWidth=1f
                    c.restore()
                }
                val label=if(damage.amount>0) "HP −${damage.amount}" else "SH −${damage.absorbed}"
                box(12f,j-65f,65f,16f,black)
                text(label,15f,j-53f,11f,impact)
            }
            if (u.stun>0) c.drawColor(0xeaeeeeeb.toInt())
        } else c.drawColor(0x98111a29.toInt())
        box(8f,8f,135f,19f,black)
        text(players[id].handle.take(9)+"  /  "+field.alias(Sport.WIRE,id),13f,21f,10f,if (id<6) mint else coral)
        box(264f,8f,128f,19f,black)
        text(map.title+"   /   "+(if (id/6==scene.attack) "ATK" else "DEF"),270f,21f,10f,Color.WHITE)
        box(8f,j-31f,119f,24f,black)
        text("HP "+u.hp,15f,j-15f,12f,mint)
        text("SH "+u.shield,71f,j-15f,12f,0xff82caff.toInt())
        box(247f,j-31f,145f,24f,black)
        text(f.weaponLabel(id),254f,j-15f,12f,Color.WHITE)
        text("${u.resource} / ${field.reserve[id]}",337f,j-15f,12f,amber)
        val ability=field.tool(id)
        val spent=field.spent[id]
        box(132f,j-27f,110f,20f,black)
        text(ability.kind.name+"   "+if (spent) "USED" else "READY",139f,j-14f,10f,if (spent) Color.LTGRAY else mint)
        field.cover.firstOrNull { it.owner==id }?.let { panel ->
            val tone=if (panel.carried && panel.cell==panel.facing) Color.LTGRAY else mint
            box(12f,j-47f,87f,14f,black)
            text("${panel.label}  ${panel.life}",16f,j-37f,9f,tone)
            box(12f,j-34f,87f*panel.life/panel.max,2f,tone)
        }
        val call=field.moves.getOrNull(id)
        if((call==Entry.STEP || call==Entry.SHOT) && u.hp>0 && u.stun==0 && field.angles[id]>=0) {
            val direction=field.angles[id]
            val bearing=atan2(grid.y(direction)-u.y.toFloat(),grid.x(direction)-u.x.toFloat())-angle
            c.save()
            c.rotate(bearing*57.29578f,200f,mid.toFloat())
            paint.color=amber
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=2f
            for(r in 49..55 step 6) c.drawArc(200f-r,mid-r.toFloat(),200f+r,mid+r.toFloat(),-14f,28f,false,paint)
            paint.style=Paint.Style.FILL
            paint.strokeWidth=1f
            c.restore()
        }
        val notice=when {
            u.hp<=0 -> "OUT  ·  Tap for next POV"
            u.stun>0 -> "FLASHED"
            u.reload>0 -> "RELOADING"
            shot?.lethal==true -> "ELIMINATION"
            shot!=null && shot.intercepted>0 -> "COVER  −${shot.intercepted}"
            shot!=null && shot.absorbed>0 -> "SHIELD  −${shot.absorbed}"
            else -> tool?.name ?: field.moves.getOrNull(id)?.takeUnless { it==Entry.MOVE }?.title
        }
        if (working) {
            bombMeter.draw(c,400f,j.toFloat(),scene,time,id/6,pov=true)
        } else if (notice!=null) {
            box(130f,29f,140f,17f,black)
            text(notice,137f,41f,10f,amber)
        }
        c.restore()
    }
}
