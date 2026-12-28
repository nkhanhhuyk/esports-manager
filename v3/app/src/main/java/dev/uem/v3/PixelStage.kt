package dev.uem.v3

import android.content.res.Resources
import android.graphics.*
import kotlin.math.*

internal class ArtBook(private val res: Resources, game: Sport, spatial: Boolean = true, val district: District? = null, val basin:Basin=Basin.ESTUARY) {
    private fun load(id: Int) = requireNotNull(BitmapFactory.decodeResource(res,id,
        BitmapFactory.Options().apply { inScaled = false }))
    val sprites = load(R.drawable.contestants)
    val wilds = if (game==Sport.TIDE && spatial) load(R.drawable.wilds) else null
    val gear = load(R.drawable.armory)
    val world = if (!spatial) null else load(when(district) {
        District.SUNBREAK -> R.drawable.sunbreak
        District.CANOPY -> R.drawable.canopy
        District.FROSTLINE -> R.drawable.frostline
        else -> if (district!=null) district.art else if (game==Sport.TIDE) basin.art else R.drawable.exchange
    })
    // The baked historical textures cannot be stretched over a new walkable
    // mask. Share one active terrain raster between the inset, board and POV.
    private var last:Battlefield.Grid?=null
    private var board:Bitmap?=null
    fun ground(f:Field):Bitmap {
        if(!f.extended) return world!!
        val g=f.terrain
        if(last===g) return board!!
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
                '#' -> if(district==null) 0xff263d32 else 0xff434b50
                '+' -> 0xff9b7852
                '~' -> 0xff477381
                '*' -> 0xff375837
                else -> if(district==null) 0xff52654b else 0xff83847b
            }.toInt()
            canvas.drawRect(x-8,y-8,x+8,y+8,paint)
            if(tile=='#'||tile=='+') {
                paint.color=if(tile=='+') 0xffdeb661.toInt() else 0x44597965
                canvas.drawRect(x-7,y-7,x+7,y-5,paint)
            }
        }
        if(district==null) {
            paint.color=0x998e805e.toInt(); paint.strokeWidth=23f; paint.strokeCap=Paint.Cap.ROUND
            for(road in Island.roads) for(i in 1..road.lastIndex)
                canvas.drawLine(g.x(road[i-1])/2f,g.y(road[i-1])/2f,g.x(road[i])/2f,g.y(road[i])/2f,paint)
        }
        board=bitmap; last=g
        return bitmap
    }
    val hands=if (district!=null && district.theme>=0) load(R.drawable.hands) else null
    val facings=if (hands!=null) load(R.drawable.facings) else null
    val facades=if (hands!=null) load(R.drawable.facades) else null
    val grounds = if (spatial) emptyList() else (if (game == Sport.TIDE) listOf(R.drawable.reef0,R.drawable.reef1,R.drawable.reef2,R.drawable.reef3)
        else listOf(R.drawable.quay0,R.drawable.quay1)).map { load(it) }
}

/** Arena dimensions come from the match grid. Older replays are 600×320. Combat owns all hits, misses and state transitions. */
internal class PixelStage(val art: ArtBook, val tide: Boolean, val players: List<Player>) {
    private var grid=art.district?.grid ?: if (tide) art.basin.grid else Battlefield.wire
    private val worldW get()=grid.width.toFloat()
    private val worldH get()=grid.height.toFloat()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixels = Paint().apply { isFilterBitmap = false }
    // Slightly quieter ground colours leave the full saturation for actors
    // and hits. Reuse one matrix across both map sizes and every seek.
    private val groundPaint=Paint().apply {
        colorFilter=ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(.79f) })
        isFilterBitmap=false
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed",Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val src = Rect()
    private val dst = RectF()
    private lateinit var c: Canvas
    private lateinit var scene: Scene
    private lateinit var frame: Frame
    private var t = 0f
    private val x = FloatArray(12)
    private val y = FloatArray(12)
    private val nameBounds = Array(12) { RectF() }
    private val last = arrayOfNulls<Strike>(12)
    private val hits = arrayOfNulls<Strike>(12)
    private val cyan = 0xff42ffd1.toInt()
    private val red = 0xffff6664.toInt()
    private val gold = 0xffffc743.toInt()
    private val ice = 0xff62e8ff.toInt()
    private val violet = 0xffc794ff.toInt()
    private val green = 0xff71fc6a.toInt()
    private val flame = 0xffff7125.toInt()
    private val white = Color.WHITE
    private val black = 0xff101428.toInt()
    private fun team(id: Int) = if (id < 6) cyan else red
    private fun tint(col: Int, opacity: Float) = (col and 0xffffff) or ((opacity*255).toInt().coerceIn(0,255) shl 24)
    private fun box(left: Float, top: Float, width: Float, height: Float, col: Int) {
        fill.color = col
        c.drawRect(left,top,left+width,top+height,fill)
    }
    private fun dot(px: Float,py: Float,r: Float,col: Int) {
        fill.color = col
        c.drawCircle(px,py,r,fill)
    }
    private fun line(x0: Float,y0: Float,x1: Float,y1: Float,col: Int,weight: Float=1f) {
        fill.color = col; fill.strokeWidth = weight
        c.drawLine(x0,y0,x1,y1,fill)
    }
    private fun ring(px: Float,py: Float,r: Float,col: Int,w: Float=1.5f) {
        fill.color = col; fill.strokeWidth = w; fill.style = Paint.Style.STROKE
        c.drawCircle(px,py,r,fill)
        fill.style = Paint.Style.FILL
    }
    private fun caption(s: String, px: Float, py: Float, size: Float, colour: Int, outline: Boolean = false) {
        text.textSize = size
        if (outline) {
            text.strokeWidth = 3.2f; text.color = black; text.style = Paint.Style.STROKE
            c.drawText(s,px,py,text); text.style = Paint.Style.FILL
        }
        text.color = colour
        c.drawText(s,px,py,text)
    }
    private fun sprite(pic: Bitmap, left: Int,top: Int,w: Int,h: Int,dx: Float,dy: Float,dw: Float,dh: Float) {
        src.set(left,top,left+w,top+h)
        dst.set(dx,dy,dx+dw,dy+dh)
        c.drawBitmap(pic,src,dst,pixels)
    }

    private var scale = 1f
    private var midX = worldW/2
    private var midY = worldH/2
    private var mini = RectF()
    private var teamView = -1
    private fun visible(i: Int) = teamView<0 || frame.field!!.vision[teamView] and (1 shl i)!=0
    fun pan(dx: Float,dy: Float) = Pair(midX-dx/scale,midY-dy/scale)
    fun locate(px: Float,py: Float,width: Int,height: Int): Pair<Float,Float> {
        return if (mini.contains(px,py)) Pair(worldW*(px-mini.left)/mini.width(),worldH*(py-mini.top)/mini.height())
        else pan(width/2f-px,height/2f-py)
    }

    private fun camera(width: Float,height: Float,zoom: Float,fx: Float,fy: Float) {
        scale=min(width/worldW,height/worldH)*zoom
        val wx=min(worldW/2,width/2/scale)
        val wy=min(worldH/2,height/2/scale)
        midX=fx.coerceIn(wx,worldW-wx)
        midY=fy.coerceIn(wy,worldH-wy)
        c.save()
        c.clipRect(0f,0f,width,height)
        c.translate(width/2,height/2)
        c.scale(scale,scale)
        c.translate(-midX,-midY)
        c.clipRect(0f,0f,worldW,worldH)
        dst.set(0f,0f,worldW,worldH)
        c.drawBitmap(art.ground(frame.field!!),null,dst,groundPaint)
    }

    private fun overview(width: Float,height: Float) {
        val w=min(width*.25f,height*.36f)
        mini.set(width-w-6,height-6-w*worldH/worldW,width-6,height-6)
        c.save()
        c.translate(mini.left,mini.top)
        c.scale(w/worldW,w/worldW)
        box(-7f,-7f,worldW+14,worldH+14,black)
        dst.set(0f,0f,worldW,worldH)
        c.drawBitmap(art.ground(frame.field!!),null,dst,groundPaint)
        frame.field!!.sites?.forEachIndexed { i,site ->
            caption(('A'+i).toString(),grid.x(site).toFloat(),grid.y(site)+20f,86f,gold,true)
        }
        for (i in 0..11) if (visible(i) && frame.units[i].hp>0) {
            dot(x[i],y[i],28f,black)
            dot(x[i],y[i],20f,team(i))
        }
        val wx=min(worldW/2,width/2/scale)
        val wy=min(worldH/2,height/2/scale)
        fill.style=Paint.Style.STROKE
        fill.strokeWidth=9f
        fill.color=white
        c.drawRect(midX-wx,midY-wy,midX+wx,midY+wy,fill)
        fill.style=Paint.Style.FILL
        c.restore()
    }

    private fun health(px: Float, py: Float, w: Float, hp: Int, max: Int, color: Int) {
        box(px-w/2-2,py-2,w+4,9f,black)
        box(px-w/2,py,w*hp/max,5f,color)
    }

    private fun monster(obj: Token,px: Float,py: Float) {
        val creature=requireNotNull(obj.creature)
        val hue=creature.color.toInt()
        val pit=obj.kind==Piece.LEVIATHAN
        val radius=if (pit) 40f else 22f
        dot(px,py,radius,tint(black,.72f))
        ring(px,py,radius,if (obj.hp>0) hue else metal,if (pit) 3.5f else 2f)
        if (obj.hp>0) {
            val r=if (pit) 41f else 25f
            sprite(requireNotNull(art.wilds),0,creature.ordinal*48,48,48,px-r,py-r+sin(t*.6f)*2,r*2,r*2)
            health(px,py+r-5,r*1.65f,obj.hp,obj.max,hue)
        } else caption("${(obj.readyIn+3)/4}s",px,py+6,if (pit) 22f else 14f,white,true)
        if (pit) caption(creature.title,px,py-radius-3,17f,hue,true)
    }

    private fun river(field:Field,state:TideState) {
        val banks=field.banks
        if(state.broken) for(cell in banks.cuts) {
            val a=grid.x(cell).toFloat()
            val b=grid.y(cell).toFloat()
            dot(a,b,23f,0xff59474a.toInt())
            dot(a,b,19f,0xff896457.toInt())
            line(a-13,b+9,a+11,b-8,0xffb78459.toInt(),5f)
            line(a-12,b+2,a-3,b-4,0xffbd9667.toInt(),3f)
            dot(a-9,b-8,3f,flame)
            dot(a+13,b+4,2f,gold)
        }
        val clock=scene.time*4+t
        if(state.river!=River.STILL) for(cell in banks.shallows) {
            val a=grid.x(cell).toFloat()
            val b=grid.y(cell).toFloat()
            val v=sin(clock*.36f+cell)*6
            when(state.river) {
                River.FORGE -> {
                    box(a-16,b-16,32f,32f,0x6ac54a28)
                    line(a-9+v,b-5,a+5+v,b+3,flame,3f)
                    dot(a+6,b+7-v,2.5f,gold)
                }
                River.GROVE -> if(banks.reeds[cell]) {
                    dot(a,b,16f,0xff1c5845.toInt())
                    for(q in -2..2) line(a+q*5,b+9,a+q*6+v*.35f,b-10-(q%2)*4,
                        if(q%2==0) 0xffa0c951.toInt() else 0xff46985a.toInt(),4f)
                }
                River.RUSH -> {
                    line(a-8+v,b-10+v,a+6+v,b+v,tint(ice,.8f),3f)
                    line(a-11+v,b+v,a-3+v,b+6+v,tint(white,.6f),2f)
                }
                else -> Unit
            }
        }
        val phase=clock%200
        val dusk=min((phase-106)/12,(200-phase)/10).coerceIn(0f,1f)
        box(0f,0f,worldW,worldH,tint(0xff101944.toInt(),.53f*dusk))
        if(state.weather==Weather.FROST || state.weather==Weather.STARS && dusk>0) {
            val frost=state.weather==Weather.FROST
            for(i in 1..52) {
                val x=(i*257+clock*(if(frost) 1.7f else .4f))%worldW
                val y=(i*173+clock*(if(frost) 4.5f else -.8f)+worldH)%worldH
                val shine=.35f+.22f*sin(clock*.31f+i)
                dot(x,y,if(frost) 2.5f else 2f,tint(if(frost) white else gold,shine))
            }
        }
        if(dusk>0) for(obj in field.pieces) if(obj.kind==Piece.SPIRE && obj.hp>0) {
            val x=grid.x(obj.cell).toFloat()
            val y=grid.y(obj.cell).toFloat()
            for(r in 1..4) dot(x,y,22f*r,tint(gold,dusk*.07f))
        }
        for(warning in state.warnings) {
            val px=grid.x(warning.cell).toFloat()
            val py=grid.y(warning.cell).toFloat()
            val radius=32*sqrt(warning.pattern.radius2.toFloat())
            val urgent=warning.left<=2
            val hue=if(urgent) red else flame
            // Shade only affected cells. Thin circles show the outer limit and the safe eye.
            for(dy in -5..5) for(dx in -5..5) {
                if(!warning.pattern.hits(dx*dx+dy*dy)) continue
                val col=warning.cell%grid.cols+dx
                val row=warning.cell/grid.cols+dy
                if(col !in 0 until grid.cols || row !in 0 until grid.rows ||
                    !grid.clear(warning.cell,grid.cell(col,row))) continue
                box(px+32*dx-15,py+32*dy-15,30f,30f,tint(hue,if(urgent) .54f else .27f))
            }
            ring(px,py,radius,hue,3f)
            if(warning.pattern==SurgePattern.EYE) ring(px,py,64f,cyan,3f)
            caption(warning.pattern.title+" · "+(warning.left*.25f)+"s",px,py-radius-6,19f,white,true)
        }
        for((i,n) in state.wards.withIndex()) if(n>=0 && (teamView<0 || teamView==i/2 || state.spotted and (1 shl i)!=0)) {
            val x=grid.x(n).toFloat()
            val y=grid.y(n).toFloat()
            val hue=team(6*(i/2))
            val off=state.spotted and (1 shl i)!=0
            if(!off) ring(x,y,32*sqrt(state.wardRange.toFloat()),tint(hue,.42f),2f)
            line(x,y,x,y-16,black,6f)
            dot(x,y-16,9f,black);ring(x,y-16,8f,hue,2f);dot(x,y-16,3f,white)
            if(off) line(x-10,y-6,x+10,y-26,flame,5f)
        }
    }

    private fun scenery(field: Field, next: Frame, fraction: Float) {
        field.tideState?.let { river(field,it) }
        for ((index,obj) in field.pieces.withIndex()) {
            var px=grid.x(obj.cell).toFloat()
            var py=grid.y(obj.cell).toFloat()
            val hue=if (obj.side<0) gold else team(obj.side*6)
            if (obj.creature!=null) {
                monster(obj,px,py)
                continue
            }
            if (obj.hp<=0) {
                if (obj.kind==Piece.SPIRE || obj.kind==Piece.HEART) {
                    for (i in -2..2) box(px+i*6-4,py-3-abs(i)*2,9f,7f,metal)
                }
                continue
            }
            when (obj.kind) {
                Piece.HEART,Piece.SPIRE,Piece.GUARD -> {
                    c.save()
                    c.translate(px,py)
                    if (field.builds.isNotEmpty()) {
                        if (obj.kind==Piece.GUARD) { ring(0f,0f,19f,gold,3f); c.scale(.62f,.62f) }
                        else if (obj.kind==Piece.SPIRE) c.scale(.82f,.82f)
                    } else if (obj.kind==Piece.HEART) c.scale(1.45f,1.45f)
                    dot(0f,0f,25f,tint(black,.5f))
                    for (j in 0..2) {
                        val w=21f-j*3
                        box(-w,6f-j*9,2*w,11f,black)
                        box(2-w,6f-j*9,2*w-4,8f,metal)
                        box(2-w,6f-j*9,2*w-4,3f,if (j==1) hue else 0xffd9bd88.toInt())
                    }
                    for (dx in -1..1 step 2) {
                        line(dx*9f,-13f,dx*16f,-29f,black,8f)
                        line(dx*9f,-13f,dx*16f,-29f,gold,3f)
                    }
                    val fy=-28f+sin(t*.7f+index)*2
                    dot(0f,fy,19f,tint(hue,.24f))
                    for (j in 0..9) {
                        line(-j*1f,fy-16+j*1.6f,-j*1f,fy+16-j*1.6f,hue,2f)
                        line(j*1f,fy-16+j*1.6f,j*1f,fy+16-j*1.6f,hue,2f)
                    }
                    line(-3f,fy-8,-4f,fy+1,white,3f)
                    health(0f,-53f,43f,obj.hp,obj.max,hue)
                    if (field.draft.isNotEmpty() && field.pieces.none { wave ->
                            wave.kind==Piece.WAVE && wave.hp>0 && wave.side!=obj.side && (obj.lane<0 || wave.lane==obj.lane) &&
                            grid.d2(wave.cell,obj.cell)<=36 && grid.clear(wave.cell,obj.cell)
                        }) {
                        // Small blue shield beside the bar marks backdoor protection.
                        box(-35f,-55f,10f,9f,black)
                        box(-34f,-54f,8f,6f,ice)
                        box(-32f,-48f,4f,3f,ice)
                    }
                    c.restore()
                }
                Piece.INHIBITOR -> {
                    dot(px,py,16f,black)
                    ring(px,py,14f,hue,3f)
                    for (a in -9..9) line(px-9+abs(a),py+a,px+9-abs(a),py+a,violet,2f)
                    caption("I",px,py+5,16f,white,true)
                    health(px,py+17,28f,obj.hp,obj.max,hue)
                }
                Piece.WAVE -> {
                    val target=next.field!!.pieces[index]
                    if (target.hp>0) {
                        px+=(grid.x(target.cell)-px)*fraction
                        py+=(grid.y(target.cell)-py)*fraction
                    }
                    if (obj.members.isNotEmpty()) {
                        val dir=if (obj.side==0) 1 else -1
                        if (field.draft.isNotEmpty() && obj.lane==1) py=if(field.extended) 720f-(px-784f)*19/21 else if(field.tideState!=null) Reach.midY(px) else LaneRoad.midY(px)
                        // Follow the lane tangent. Keep melee in front and both archers behind.
                        val along=when (obj.lane) {
                            0 -> if (obj.cell/grid.cols>(if(field.tideState!=null) 3 else 2)) 0f else 1f
                            2 -> if (obj.cell%grid.cols<(if(field.tideState!=null) 37 else 28)) 1f else 0f
                            else -> .822f
                        }
                        val rise=if (obj.lane==1) .569f else 1-along
                        val step=target.hp>0 && obj.cell!=target.cell
                        for (j in obj.members.indices) {
                            if (obj.members[j]==0) continue
                            val bow=j>=3
                            val wing=if (bow) (j-3.5f)*18 else (j-1)*17f
                            val depth=if (bow) -16f else 4f
                            val a=px+dir*(depth*along+wing*rise)
                            val b=py+dir*(-depth*rise+wing*along)+(if (step) sin((scene.time*4+t)*1.7f+j)*1.3f else 0f)
                            dot(a,b,10f,black)
                            dot(a,b-1,7.5f,if (bow) gold else hue)
                            box(a-6,b-2,12f,5f,black)
                            box(a-3,b-1,6f,2f,hue)
                            if (bow) {
                                line(a+6*dir,b-7,a+12*dir,b,white,2f)
                                line(a+6*dir,b+6,a+12*dir,b,white,2f)
                            } else line(a+7*dir,b+3,a+10*dir,b-13,white,2f)
                            if (obj.members[j]<(if (bow) 19 else 30))
                                health(a,b-16,14f,obj.members[j],if (bow) 19 else 30,hue)
                        }
                        continue
                    }
                    for (j in 0 until (obj.hp+42)/43) {
                        val a=px+(j-1)*14
                        val b=py+sin(t*2+j)*2+(if (j==1) 6 else -4)
                        dot(a,b,10f,black)
                        dot(a,b-2,7f,hue)
                        box(a-5,b-3,11f,4f,black)
                        box(a-2,b-2,4f,2f,white)
                        line(a+7,b+3,a+10,b-12,white,2f)
                    }
                    health(px,py+19,30f,obj.hp,obj.max,hue)
                }
                else -> {
                    c.save()
                    c.translate(px,py+sin(t*.53f)*2)
                    val large=obj.kind==Piece.LEVIATHAN
                    if (!large) c.scale(.68f,.68f)
                    for (sign in -1..1 step 2) {
                        for (j in -1..1) {
                            val h=j*11f+sin(t+j)*4
                            line(sign*13f,h,sign*32f,h+9,black,9f)
                            line(sign*13f,h,sign*32f,h+9,green,4f)
                        }
                        dot(sign*27f,-19f,12f,black)
                        dot(sign*27f,-21f,9f,flame)
                        dot(sign*24f,-24f,4f,gold)
                    }
                    dot(0f,0f,26f,black)
                    dot(0f,-2f,22f,if (large) 0xff24aa8b.toInt() else metal)
                    ring(0f,-2f,19f,gold,3f)
                    box(-13f,-8f,26f,11f,black)
                    for (j in -1..1 step 2) box(j*7f-3,-5f,6f,4f,white)
                    health(0f,-39f,60f,obj.hp,obj.max,gold)
                    if (large) caption("LEVIATHAN",0f,-46f,14f,gold,true)
                    c.restore()
                }
            }
        }
        for (shot in field.attacks) {
            val ax=grid.x(shot.from).toFloat()
            val ay=grid.y(shot.from)-10f
            val bx=grid.x(shot.to).toFloat()
            val by=grid.y(shot.to)-10f
            val hue=if (shot.side<0) gold else team(shot.side*6)
            if (shot.melee) {
                fill.color=gold; fill.style=Paint.Style.STROKE; fill.strokeWidth=5f
                c.drawArc(bx-21,by-21,bx+21,by+21,atan2(ay-by,ax-bx)*57.3f-70,140f,false,fill)
                fill.style=Paint.Style.FILL
            } else {
                line(ax,ay,bx,by,tint(hue,.55f),3f)
                dot(ax+(bx-ax)*fraction,ay+(by-ay)*fraction,5f,white)
            }
            star(bx,by,13f,hue)
        }
    }

    private fun exchange(field: Field) {
        for (h in field.zones) {
            val a=grid.x(h.cell).toFloat()
            val b=grid.y(h.cell).toFloat()
            val color=if(h.fire) 0xffff8437.toInt() else ice
            dot(a,b,38f,tint(color,.36f))
            ring(a,b,34+sin(t)*3,color)
            for (k in 1..7) dot(a+cos(k*5f)*21,b+sin(k*5f)*19-t%2*4,4f,color)
        }
        for (panel in field.cover) {
            if (panel.cell==panel.facing || panel.carried && !visible(panel.owner)) continue
            val nx=(grid.x(panel.facing)-grid.x(panel.cell)).toFloat()
            val ny=(grid.y(panel.facing)-grid.y(panel.cell)).toFloat()
            val len=hypot(nx,ny)
            val ox=nx/len
            val oy=ny/len
            val a=(if(panel.carried) x[panel.owner] else grid.x(panel.cell).toFloat())+ox*12
            val b=(if(panel.carried) y[panel.owner] else grid.y(panel.cell).toFloat())+oy*12
            val w=panel.width.toFloat()
            val color=if (panel.owner<0) metal else team(panel.owner)
            line(a+oy*w,b-ox*w,a-oy*w,b+ox*w,black,10f)
            line(a+oy*w,b-ox*w,a-oy*w,b+ox*w,color,6f)
            val intact=w*panel.life/panel.max
            line(a+oy*intact+ox*2,b-ox*intact+oy*2,a-oy*intact+ox*2,b+ox*intact+oy*2,white,2f)
        }
        for ((i,cell) in (field.sites ?: Battlefield.sites).withIndex()) {
            val bx=grid.x(cell).toFloat()
            val by=grid.y(cell).toFloat()
            val color=when (i) { 0->gold; 1->violet; 2->ice; else->red }
            val active=frame.fuse>=0 && i==field.pad
            caption(('A'+i).toString(),bx,if (active) by-46 else by+15,if (active) 24f else 47f,color,true)
        }
        for (spot in field.clouds) {
            val a=grid.x(spot).toFloat()
            val b=grid.y(spot).toFloat()
            dot(a,b,57f,tint(metal,.78f))
            smoke(a,b-10,10)
            smoke(a,b+10,10)
        }
        if (frame.fuse<0) {
            val i=frame.carrier
            if (i>=0 && visible(i)) {
                ring(x[i],y[i],23f,gold,3f)
                box(x[i]-9,y[i]-60,18f,14f,black)
                box(x[i]-6,y[i]-57,12f,7f,gold)
                if (field.ready>0) health(x[i],y[i]+14,42f,field.ready,4,gold)
            } else if (field.dropped>=0) {
                val a=grid.x(field.dropped).toFloat()
                val b=grid.y(field.dropped).toFloat()
                box(a-12,b-9,24f,18f,black)
                box(a-8,b-6,16f,12f,gold)
                caption("RELAY",a,b+24,15f,gold,true)
            }
        }
    }

    private fun fog() {
        if (teamView<0) return
        for (n in grid.cells) {
            var seen=false
            for (i in teamView*6 until teamView*6+6) {
                val u=frame.units[i]
                if (u.hp<=0) continue
                val a=grid.id(u)
                val range=frame.field!!.visionRadius.getOrNull(i) ?: if (tide) { val sight=7+frame.field!!.builds.getOrNull(i)?.items.orEmpty().sumOf { if (it.family==5) it.power else 0 }; sight*sight } else if (u.gun==Gun.SURVEY) 289 else 121
                if (grid.d2(a,n)<=range && grid.clear(a,n) && (grid.d2(a,n)<=4 || grid.tile(n)!='*' &&
                        !(frame.field?.tideState?.river==River.GROVE && frame.field!!.banks.reeds[n])) &&
                    frame.field!!.clouds.none { grid.obscured(a,n,it) }) {
                    seen=true
                    break
                }
            }
            val reveal=frame.field!!.scouts.getOrNull(teamView) ?: -1
            if (!seen && reveal>=0 && grid.d2(n,reveal)<=25) seen=true
            val state=frame.field?.tideState
            if(!seen && state!=null) for(index in teamView*2..teamView*2+1) {
                val ward=state.wards[index]
                if(ward>=0 && state.spotted and (1 shl index)==0 && grid.clearDistance2(n,ward)<=state.wardRange) seen=true
            }
            if (!seen) box(grid.x(n)-16f,grid.y(n)-16f,32.5f,32.5f,0x9510182b.toInt())
        }
    }

    fun render(canvas: Canvas, width: Float, height: Float, scene: Scene, time: Float,
               focus: Int, magnify: Float, labels: Boolean, sight: Boolean,
               panX: Float=Float.NaN,panY: Float=Float.NaN, vision: Int = -1, characters:Boolean=false) {
        teamView=vision
        c = canvas
        // A zoom change or seek can expose letterboxed pixels left by a different viewport.
        box(0f,0f,width,height,0xff081121.toInt())
        this.scene = scene
        t = time
        val k = min(time.toInt(),scene.frames.lastIndex)
        frame = scene.frames[k]
        val next = scene.frames.getOrElse(k+1) { frame }
        last.fill(null); hits.fill(null)
        for (rect in nameBounds) rect.setEmpty()
        for (e in scene.casts) if (t-e.tick in 0f..5f) {
            last[e.from] = e
            if (if (tide) e.amount+e.absorbed>0 else Impact.hurt(e)) hits[e.to] = e
        }
        for (i in 0..11) {
            val a = frame.units[i]; val b = next.units[i]
            val blend = if (a.hp==0) 0f else (time-k).coerceIn(0f,1f)
            x[i] = a.x + blend*(b.x-a.x)
            y[i] = a.y + blend*(b.y-a.y)
        }
        val field=frame.field
        mini.setEmpty()
        if (field!=null) {
            if(tide || field.district!=null) grid=field.terrain
            val follow=focus>=0 && visible(focus)
            camera(width,height,magnify,if (follow) x[focus] else if(panX.isNaN()) worldW/2 else panX,if (follow) y[focus]-12 else if(panY.isNaN()) worldH/2 else panY)
            if (tide) scenery(field,next,(time-k).coerceIn(0f,1f)) else exchange(field)
            fog()
        } else {
            val follow = focus >= 0 && frame.units[focus].present
            val mx = if (follow) x[focus] else 300f
            val my = if (follow) y[focus]-10 else 160f
            val zoom = magnify
            val scale = min(width/600f,height/320f)*zoom
            val wx = (300f/zoom); val wy = (160f/zoom)
            c.save()
            c.clipRect(0f,0f,width,height)
            c.translate(width/2,height/2)
            c.scale(scale,scale)
            c.translate(-mx.coerceIn(wx,600-wx),-my.coerceIn(wy,320-wy))
            c.drawBitmap(art.grounds[scene.zone],0f,0f,pixels)
            if (tide) reef() else bomb()
        }
        for (i in 0..11) {
            val u = frame.units[i]
            if (!visible(i) || !u.present || u.hp <= 0) continue
            if (u.smoke > 0) smoke(x[i],y[i]-10,u.smoke)
            if (sight && field!=null && (focus<0 || focus==i)) {
                for (j in max(1,k-6)..k) {
                    val a=scene.frames[j-1]
                    val b=scene.frames[j]
                    if (teamView>=0 && (a.field!!.vision[teamView] and b.field!!.vision[teamView] and (1 shl i))==0) continue
                    val p=a.units[i]
                    val q=b.units[i]
                    if (p.hp>0 && q.hp>0)
                        line(p.x.toFloat(),p.y.toFloat(),q.x.toFloat(),q.y.toFloat(),
                            tint(team(i),.92f-(k-j)*.1f),4f)
                }
            }
            if(sight && u.focus<0 && field!=null && field.angles.isNotEmpty() && (focus<0 || focus==i)) {
                val watch=field.angles[i]
                if(watch>=0) {
                    val a=grid.x(watch).toFloat()
                    val b=grid.y(watch).toFloat()
                    line(x[i],y[i]-10,a,b,tint(team(i),.7f),2f)
                    ring(a,b,7f,team(i))
                    if(field.moves.getOrNull(i)==Entry.STEP || field.moves.getOrNull(i)==Entry.SHOT) {
                        ring(a,b,13f,gold,3f)
                        ring(a,b,21f,tint(gold,.48f),2f)
                    }
                }
            }
            if (sight && u.focus >= 0 && visible(u.focus) && (i == focus || focus == -1)) {
                val q = u.focus
                line(x[i],y[i]-10,x[q],y[q]-10,tint(team(i),.42f))
            }
        }
        for (i in 0..11) {
            val u = frame.units[i]
            if (u.present && visible(i)) {
                if (field!=null && u.hp>0) {
                    dot(x[i],y[i],19f,tint(black,.82f))
                    if(i<6) ring(x[i],y[i],17f,team(i),3.5f)
                    else {
                        // A diamond vs a ring keeps the teams distinct without colour.
                        for(dx in -1..1 step 2) for(dy in -1..1 step 2)
                            line(x[i]+20*dx,y[i],x[i],y[i]+17*dy,team(i),3.5f)
                    }
                }
                actor(i,u,focus==i)
                val marks=field?.blessings?.getOrNull(i) ?: 0
                if (u.hp>0 && marks!=0) {
                    if (marks and 1!=0) dot(x[i]-14,y[i]-39,6f,flame)
                    if (marks and 2!=0) dot(x[i]+14,y[i]-39,6f,ice)
                }
                if (labels && !characters && field!=null && u.hp>0 && magnify<1.65f)
                    health(x[i],y[i]+8,35f,u.hp,u.maxHp,team(i))
            }
        }
        for (e in scene.casts) if (t-e.tick in -3f..5f && visible(e.from) && visible(e.to)) effect(e)
        if (labels && tide && field!=null && field.builds.isNotEmpty() && field.builds[0].cs>=0) {
            for (i in 0..11) if (visible(i) && frame.units[i].hp>0) {
                val total=field.builds[i].cs
                if (total>0 && k>0 && scene.frames[max(0,k-2)].field!!.builds[i].cs<total)
                    caption("+1 CS",x[i],max(18f,y[i]-53-6*(t-k)),15f,gold,true)
            }
        }
        if (field!=null && !tide) bomb()
        val detailed=field==null || magnify>=1.65f
        if (labels) for (i in 0..11) {
            val e = last[i]
            if (visible(i) && e != null && (e.ultimate || e.type == Effect.PLANT || e.type == Effect.DISARM) && t-e.tick < 3.2f)
                caption(e.name,x[i],y[i]-56f,12f,gold,true)
        }
        if (labels) for (i in 0..11) {
            val u = frame.units[i]
            if ((detailed || characters) && visible(i) && u.present && u.hp > 0)
                tag(i,u,if(characters) field?.alias(if(tide) Sport.TIDE else Sport.WIRE,i) else null)
        }
        for (e in scene.casts) if ((tide || !Impact.hurt(e)) && visible(e.to) && (detailed || e.lethal) && t-e.tick in 0f..3.5f && e.amount+e.absorbed > 0) {
            val age = t-e.tick
            val sign = if (e.type == Effect.HEAL || e.type == Effect.SHIELD) "+" else "−"
            val colour = when (e.type) { Effect.HEAL -> green; Effect.SHIELD -> ice; else -> if (e.lethal) red else gold }
            caption(sign+(e.amount+e.absorbed),x[e.to]+if (e.to<6) 20 else -20,
                y[e.to]-44-5*age,if (e.ultimate || e.lethal) 18f else 13f,colour,true)
        }
        c.restore()
        if (field!=null && magnify>1.01f) overview(width,height)
        val state=field?.tideState
        if(state!=null && labels) {
            val size=(width/44).coerceIn(10f,18f)
            val phase=if(state.night) "NIGHT" else "DAY"
            val title="$phase   /   ${state.weather.title}   /   ${state.river.title}"
            text.textSize=size
            val span=text.measureText(title)+size*1.5f
            box((width-span)*.5f,0f,span,size*1.6f,tint(black,.89f))
            caption(title,width/2,size*1.15f,size,if(state.night) ice else gold)
        }
    }

    private fun reef() {
        if (scene.zone != 3) {
            for (s in 0..1) {
                val sign = if (s == 0) 1 else -1
                val flag = team(s*6)
                val px = if (s == 0) 40f else 560f
                val py = 173f
                val fallen = t >= scene.frames.lastIndex && scene.casts.lastOrNull()?.let {
                    it.type == Effect.BREACH && it.from/6 != s && !it.name.startsWith("Lane")
                } == true
                for (j in 0..2) {
                    val w = px-20+j*3; val top = py+14-j*7
                    box(w,top,40f-6*j,9f,black)
                    box(w+1,top+1,38f-6*j,5f,0xffc19d6a.toInt())
                }
                if (!fallen) {
                    box(px-12,py-39,24f,40f,black)
                    box(px-9,py-38,18f,37f,0xff674a45.toInt())
                    for (j in 0..3) box(px-11,py-36+j*10,22f,2f,gold)
                    dot(px,py-43,15f,tint(flag,.32f))
                    for (j in -10..10) {
                        val w = 8-abs(j)*.65f
                        box(px-w,py-43+j,2*w,1f,flag)
                    }
                    line(px-2,py-49,px-3,py-41,white,2f)
                }
                // Lane convoy marches through the engagement.
                repeat(4) { i ->
                    val dx = px+sign*(120+min(t,30f)*3-i*19)
                    val dy = 186f+sin(2*t+i)*2+9*(i%2)
                    dot(dx,dy+5,8f,0x77070b16)
                    box(dx-5,dy-4,11f,13f,black)
                    box(dx-4,dy,9f,5f,flag)
                    dot(dx,dy-6,7f,black)
                    dot(dx,dy-6,5.5f,flag)
                    box(dx-4,dy-6,9f,4f,black)
                    line(dx+6*sign,dy+2,dx+sign*9,dy-9,white,2f)
                }
            }
        } else {
            val py = 157f+sin(t*.55f)*2
            for (j in 0..2) {
                fill.color=tint(ice,.4f); fill.style=Paint.Style.STROKE; fill.strokeWidth=1.2f
                val r = 27+(j*11+t*1.3f)%32
                c.drawOval(300-r,py-r*.45f,300+r,py+r*.45f,fill); fill.style=Paint.Style.FILL
            }
            // The surge guardian is the neutral focus of each river contest.
            for (s in listOf(-1,1)) {
                for (j in 0..2) {
                    val a = 300f+s*20
                    line(a,py-6+j*6,a+s*14,py+1+j*8,black,7f)
                    line(a,py-6+j*6,a+s*14,py+1+j*8,0xff35bc9a.toInt(),4f)
                }
                dot(300f+s*25,py-12,10f,black); dot(300f+s*25,py-13,8f,gold)
            }
            dot(300f,py,24f,black); dot(300f,py,22f,0xff145e63.toInt())
            ring(300f,py,18f,gold,3f); dot(300f,py-10,13f,0xffd46f39.toInt())
            dot(300f,py-15,9f,gold); dot(297f,py-18,4f,white)
            box(289f,py+3,22f,9f,black); box(292f,py+5,5f,3f,ice);box(304f,py+5,5f,3f,ice)
            caption("SURGE",300f,py-33,10f,gold,true)
        }
    }

    private fun bomb() {
        val bx = frame.siteX.toFloat(); val by = frame.siteY.toFloat()
        if (frame.field==null) caption(if (scene.zone == 0) "A" else "B",bx,by+17,55f,0x99fff5db.toInt())
        if (frame.fuse < 0) return
        val active = frame.cut < 6
        val color = if (active) red else cyan
        ring(bx,by,25f+((t*4)%15),tint(color,.55f))
        box(bx-12,by-9,24f,20f,black)
        box(bx-8,by-7,16f,4f,color)
        if (active && t%2f < 1f) dot(bx+8,by+6,3f,red)
        caption(if (active) "${(frame.fuse+3)/4}s" else "CUT",bx,by+8,11f,white)
        if (frame.cut > 0) {
            box(bx-25,by+16,50f,5f,black)
            box(bx-24,by+17,8f*frame.cut,3f,cyan)
            val i = frame.field?.cutting ?: frame.units.indices.firstOrNull { it/6 != scene.attack && frame.units[it].hp > 0 }
            if (i != null && i>=0 && visible(i)) line(x[i],y[i]-10,bx,by,cyan,1.7f)
        }
    }

    private fun actor(i: Int,u: Pose,selected: Boolean) {
        val px=x[i]; val py=y[i]
        val state = hits[i]
        val age = t-(state?.tick ?: -10)
        val event = last[i]
        val recoil = t-(event?.tick ?: -10)
        if (u.hp <= 0 && age > 2.4f) {
            box(px-6,py,12f,2f,tint(white,.7f));box(px-1,py-5,2f,12f,tint(white,.7f))
            return
        }
        c.save()
        c.translate(px,py)
        fill.color = 0x66061123
        c.drawOval(-20f,-6f,20f,6f,fill)
        if (selected) ring(0f,-13f,29f,white)
        if (u.shield > 0) {
            dot(0f,-17f,26f,tint(ice,.23f))
            ring(0f,-17f,26f,ice,1.8f)
            c.drawArc(-22f,-39f,22f,5f,210f,43f,false,fill.apply { color = tint(white,.7f) })
        }
        val model=frame.field?.draft?.getOrNull(i)
        val yaw=if (model!=null || art.facings!=null) Bearing.yaw(scene,min(t.toInt(),scene.frames.lastIndex),i) else null
        val view=if (yaw!=null) Bearing.sector(yaw,1.5707964f) else 0
        val dir = if (yaw!=null) (if (view<0) -1 else 1) else if (u.focus >= 0) (if (x[u.focus] < px) -1 else 1) else if (i<6) 1 else -1
        if (model==null) c.scale(dir.toFloat(),1f)
        if (u.hp == 0) { c.rotate(-min(90f,age*65)); pixels.alpha = (255-age*98).toInt().coerceIn(0,255) }
        val following=scene.frames[min(t.toInt()+1,scene.frames.lastIndex)].units[i]
        val n = when {
            u.stun > 0 || (age < .65 && state?.type != Effect.SHIELD && state?.type != Effect.HEAL) -> 5
            recoil < 1.2f -> 4
            u.x==following.x && u.y==following.y -> 0
            else -> ((t*1.8f).toInt()+i)%4
        }
        if (model!=null) {
            val body=Diorama.image(tide,model,i/6,view,n,u.gun,true)
            if (!tide) pixels.colorFilter=Impact.flash(state,age)
            // Give isolated silhouettes room at overview scale. Keep bodies compact in scrums.
            val room=u.hp>0 && (0..11).none { j ->
                j!=i && visible(j) && frame.units[j].hp>0 && abs(x[j]-px)<58 && abs(y[j]-py)<54
            }
            if(room) sprite(body,0,0,80,64,-44f,-63f,88f,70f)
            else sprite(body,0,0,80,64,-37f,-53f,74f,59f)
            pixels.colorFilter=null
            if (!tide && state!=null && age<=Impact.LIFE) {
                Impact.sparks(c,fill,0f,-22f,40f,state,age)
                val amount=if(state.amount>0) "−${state.amount}" else "SH ${state.absorbed}"
                caption(amount,10f,-54-age*7,17f,Impact.tone(state),true)
            }
            if (u.stun>0) for (j in 0..2) dot(cos(t+j*2)*13,-48+sin(t+j*2)*3,2.4f,gold)
            pixels.alpha=255
            c.restore()
            return
        }
        if (art.facings!=null) sprite(art.facings,n*52,(i*5+abs(view))*52,52,52,-23f,-46f,46f,46f)
        else sprite(art.sprites,n*52,(i+if(tide)0 else 12)*52,52,52,-23f,-46f,46f,46f)
        if (u.hp > 0) {
            val q = u.focus
            val slope = if (yaw!=null) atan2(sin(yaw),abs(cos(yaw)))*57.29578f else if (q < 0) 0f else atan2(y[q]-py,abs(x[q]-px))*57.29578f
            c.save()
            c.translate(4f-(if (!tide && recoil < .45f) 4 else 0),-16f)
            var angle = slope
            if (u.reload > 0) angle = 50f+12f*sin(t*1.8f)
            else if (tide) angle += if (recoil < 1.5) -55+recoil*50 else -21+sin(t)*4
            c.rotate(angle)
            val row = if (tide) i+5 else u.gun.ordinal
            sprite(art.gear,0,row*32,52,32,-6f,-13f,42f,26f)
            c.restore()
            if (u.stun > 0) {
                for (j in 0..2) dot(cos(t+j*2)*13,-48+sin(t+j*2)*3,2.4f,gold)
            }
            if (u.scan > 0 && i%6 == 2) {
                val h = -51+3*sin(t)
                box(-16f,h,32f,3f,black);box(-7f,h-3,15f,9f,metal);dot(2f,h+1,2f,ice)
                ring(0f,h,8+t%4*4,tint(ice,.6f))
            }
        }
        pixels.alpha=255
        c.restore()
    }
    private val metal = 0xff566a8c.toInt()
    private fun tag(i: Int, u: Pose,character:String?) {
        var px=x[i]
        var py=y[i]+4
        val label = if (u.reload > 0) "RELOAD" else if (u.stun > 0) (if (tide) "BOUND" else "FLASH") else character ?: players[i].handle
        val size=if(character==null) 11.7f else 14f
        text.textSize=size
        val width = max(43f,text.measureText(label)+7)
        if (frame.field!=null) {
            // Avoid covering a nearby fighter's face when two squads meet in a narrow alley.
            var best=Int.MAX_VALUE
            for (k in 0..5) {
                val cx=x[i]+when(k) { 2,4 -> -24f-width/2; 3,5 -> 24f+width/2; else -> 0f }
                val cy=y[i]+when (k) { 0 -> 4f; 1 -> -68f; 2,3 -> -27f; else -> 3f }
                val left=cx-width/2
                val right=cx+width/2
                if (left<0 || right>worldW || cy<0 || cy>worldH-20) continue
                var cost=k
                for (j in 0..11) {
                    if (i==j || !visible(j) || frame.units[j].hp==0) continue
                    if (nameBounds[j].intersects(left,cy,right,cy+20)) cost+=24
                    if (x[j]+16>left && x[j]-16<right && y[j]-39<cy+20 && y[j]>cy) cost+=10
                }
                if (cost<best) { best=cost; px=cx; py=cy }
                if (best==0) break
            }
            nameBounds[i].set(px-width/2,py,px+width/2,py+20)
            if (px!=x[i]) line(x[i],y[i]-6,px,py+10,tint(team(i),.8f),1.4f)
        }
        box(px-width/2,py,width,20f,tint(black,.94f))
        box(px-width/2+2,py+1,(width-4)*u.hp/u.maxHp,3f,team(i))
        val pct = u.resource / if (tide) (if (i%6 == 2) 120f else 100f) else u.gun.capacity.toFloat()
        box(px-width/2+2,py+5,(width-4)*pct,1.6f,if (tide) ice else gold)
        caption(label,px,py+18,size,if (u.reload > 0 || u.stun > 0) gold else white)
    }

    private fun smoke(px: Float,py: Float,timer: Int) {
        for (j in 0..9) {
            val xx = px+cos(j*3.7f+t*.07f)*30
            val yy = py+sin(j*2.3f+t*.13f)*19
            val r = 15+5*sin(j+t*.8f)
            dot(xx,yy,r,tint(0xff816e97.toInt(),.7f*min(1f,timer/3f)))
            dot(xx-3,yy-5,r*.78f,tint(0xffc9bbd8.toInt(),.55f*min(1f,timer/3f)))
        }
    }

    private fun effect(e: Strike) {
        val age = t-e.tick
        if (e.type == Effect.FRAG && scene.casts.first { it.from==e.from && it.tick==e.tick && it.type==Effect.FRAG } !== e) return
        val source = e.from; val target = e.to
        val bomb = e.type == Effect.BOMB || e.type == Effect.PLANT || e.type == Effect.DISARM
        val ex = if (bomb) frame.siteX.toFloat() else if (e.impact>=0) grid.x(e.impact).toFloat() else x[target]
        val ey = if (bomb) frame.siteY.toFloat() else if (e.impact>=0) grid.y(e.impact)-14f else y[target]-17f
        val ox = if (e.origin>=0) grid.x(e.origin).toFloat() else x[source]
        val oy = if (e.origin>=0) grid.y(e.origin)-14f else y[source]-16
        val dx = ex-ox; val dy = ey-oy
        val angle = atan2(dy,dx)
        val scale = if (e.ultimate) 1.45f else 1f
        val shade = when(e.type) {
            Effect.HEAL -> green
            Effect.SHIELD,Effect.ICE,Effect.HOOK,Effect.DISARM -> ice
            Effect.FLAME,Effect.FRAG,Effect.BOMB -> flame
            Effect.ROOT,Effect.STORM,Effect.DASH -> violet
            Effect.ARC,Effect.SURGE -> cyan
            else -> gold
        }
        if (e.type == Effect.FIRE) {
            val gun = frame.units[source].gun
            val pellet = gun == Gun.KNELL
            val width = if (gun == Gun.SURVEY) 2.8f else 1.1f
            val tracer = when(gun) {
                Gun.SURVEY -> ice
                Gun.TRESTLE -> Color.WHITE
                Gun.KNELL -> flame
                Gun.FLICK -> gold
                Gun.GALE -> 0xffffab45.toInt()
            }
            val miss = if (e.amount + e.absorbed + e.intercepted == 0) 25f else 0f
            val sx = ox+cos(angle)*22; val sy = oy+sin(angle)*22
            for (j in 0 until gun.burst) {
                val f = age + (if (pellet) 0f else j*.26f)
                if (f !in -.53f..0.45f) continue
                val end = ey + miss + if (pellet) (j-3)*6 else j*2
                val progress = (.88f+f*1.6f).coerceIn(0f,1f)
                val tx = sx+(ex-sx)*progress; val ty=sy+(end-sy)*progress
                val ax = sx+(tx-sx)*.25f; val ay=sy+(ty-sy)*.25f
                line(ax,ay,tx,ty,tint(flame,.45f),width*3)
                line(ax,ay,tx,ty,tracer,width)
                dot(sx,sy,7f,tint(flame,.55f)); star(sx,sy,if (gun==Gun.SURVEY) 16f else 9f,gold)
            }
            if (age in 0f..1f && miss == 0f) star(ex,ey,11f*(1f-age),if(e.absorbed+e.intercepted>0) ice else red)
            return
        }
        if (e.type == Effect.SMOKE || e.type == Effect.DRONE || e.type == Effect.RELOAD) return
        if (age < 0) {
            val s = 1f+age/3f
            when(e.type) {
                Effect.FRAG,Effect.FLASH,Effect.PLANT -> {
                    val gx = ox+dx*s; val gy = oy+dy*s-sin(s*3.14159f)*62
                    dot(gx,gy,6f,black); box(gx-3,gy-3,6f,5f,shade); dot(gx+2,gy-5,2f,white)
                }
                Effect.ARROW -> {
                    val tx = ox+dx*s; val ty = oy+dy*s
                    c.save(); c.translate(tx,ty); c.rotate(angle*57.29578f)
                    for (i in -1..1) {
                        if (i!=0 && !e.ultimate) continue
                        val h=i*12f
                        line(-55f,h,0f,h,tint(gold,.35f),4f)
                        line(-33f,h,0f,h,white,2f)
                        line(-10f,h-5f,1f,h,gold,2f);line(-10f,h+5f,1f,h,gold,2f)
                    }
                    c.restore()
                }
                Effect.FLAME -> {
                    for (j in 14 downTo 0) {
                        val u = max(0f,s-j*.019f)
                        val tx=ox+dx*u; val ty=oy+dy*u-25*sin(u*3.14159f)+sin(j*2.1f+t)*4
                        dot(tx,ty,13-j*.65f,tint(red,.6f))
                        dot(tx,ty,10-j*.6f,flame)
                        dot(tx,ty,6-j*.33f,gold)
                        dot(tx,ty-7-j%5*3,1.8f,flame)
                    }
                }
                Effect.ICE -> {
                    c.save(); c.translate(ox+dx*s,oy+dy*s); c.rotate(angle*57.29578f)
                    for (j in -1..1) {
                        val a = j*10f
                        line(-42f,a,0f,a,ice,3f)
                        line(-29f,a-4,0f,a,white,2f)
                        line(-29f,a+4,0f,a,ice,2f)
                    }
                    c.restore()
                }
                Effect.SLASH,Effect.DASH -> {
                    val tx=ox+dx*s;val ty=oy+dy*s
                    fill.style=Paint.Style.STROKE
                    fill.color=shade;fill.strokeWidth=6f
                    c.drawArc(tx-20,ty-25,tx+20,ty+25,angle*57.3f-75,150f,false,fill)
                    fill.strokeWidth=2f;fill.color=white
                    c.drawArc(tx-22,ty-26,tx+22,ty+26,angle*57.3f-65,130f,false,fill)
                    fill.style=Paint.Style.FILL
                    if(e.type==Effect.DASH) line(ox,oy,tx,ty,tint(violet,.6f),7f)
                }
                Effect.ARC,Effect.HOOK -> {
                    var ax=ox; var ay=oy
                    for (j in 1..12) {
                        val tx=ox+dx*s*j/12; val ty=oy+dy*s*j/12
                        if(e.type == Effect.ARC) {
                            val z=ty+sin(j*4+t*7)*10
                            line(ax,ay,tx,z,shade,4f);line(ax,ay,tx,z,white,1.5f)
                            ax=tx;ay=z
                        } else { line(ax,ay,tx,ty,ice,2f);ring(tx,ty,3.5f,white);ax=tx;ay=ty }
                    }
                }
                Effect.BOMB,Effect.DISARM -> Unit
                Effect.STORM,Effect.NOVA,Effect.ROOT -> {
                    ring(ex,ey,scale*(12+26*s),shade,2f)
                    dot(ex,ey,scale*(12+26*s),tint(shade,.18f))
                    for (j in 0..5) dot(ex+cos(j*1.05f+t)*32*s,ey+sin(j*1.05f+t)*32*s,2.5f,white)
                }
                Effect.BREACH,Effect.SURGE -> Unit
                else -> {
                    for (j in 0..9) {
                        val u = max(0f,s-j*.027f)
                        val curve = sin(u*3.14159f)*(if(e.type == Effect.ARROW) -5f else -24f)
                        val tx=ox+dx*u; val ty=oy+dy*u+curve
                        dot(tx,ty,(10-j)*scale,tint(shade,.26f))
                        dot(tx,ty,(10-j)*.5f*scale,shade)
                        if (j<6) dot(tx,ty,2.6f,white)
                    }
                }
            }
            return
        }
        if (age > 3f) return
        val fade = (1-age/3f).coerceIn(0f,1f)
        when (e.type) {
            Effect.HEAL -> repeat(4) { j ->
                val tx=ex+cos(j*2f)*20; val ty=ey+sin(j*2f)*21-age*10
                line(tx-5,ty,tx+5,ty,green,3f);line(tx,ty-5,tx,ty+5,green,3f)
            }
            Effect.BOMB,Effect.FRAG,Effect.NOVA,Effect.STORM,Effect.FLASH -> {
                val r = scale*(if(e.type==Effect.BOMB) 100f else 38f)
                dot(ex,ey,r*(.55f+age*.15f),tint(shade,fade*.55f))
                ring(ex,ey,r*(.4f+age*.32f),tint(white,fade),4f*fade+.1f)
                for(j in 0..11) {
                    val tx=ex+cos(j*.53f)*r*age*.38f
                    val ty=ey+sin(j*.53f)*r*age*.38f
                    dot(tx,ty,13*fade,tint(shade,fade));dot(tx,ty,7*fade,tint(white,fade))
                }
                star(ex,ey,r*fade,if(e.type==Effect.FLASH) white else gold)
            }
            Effect.SLASH,Effect.DASH -> {
                fill.style=Paint.Style.STROKE;fill.strokeWidth=5*fade+.1f;fill.color=shade
                c.drawArc(ex-32,ey-32,ex+32,ey+32,angle*57.3f-80+age*48,119f,false,fill)
                fill.style=Paint.Style.FILL
                star(ex,ey,17*fade,white)
            }
            Effect.ROOT -> for (j in -2..2) line(ex+j*10,ey+18,ex+j*6,ey-19*fade,violet,3f)
            else -> { ring(ex,ey,(8+age*10)*scale,tint(shade,fade),3f);star(ex,ey,19*fade,shade) }
        }
    }
    private fun star(px: Float,py: Float,r: Float,col: Int) {
        for (i in 0..7) {
            val a = .7854f*i
            val v = if (i%2==0) r else r*.54f
            line(px,py,px+v*cos(a),py+v*sin(a),col,2f)
        }
        dot(px,py,r*.31f,white)
    }
}
