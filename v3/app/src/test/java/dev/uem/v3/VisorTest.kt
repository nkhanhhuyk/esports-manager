package dev.uem.v3

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisorTest {
    @Test fun recordedPlantAndDefuseUseTheSameMeterOnBothCameras() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val w=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"rally",2027)
        val d=District.CINNABAR
        val m=Engine.play(w,Fixture(Sport.WIRE,2027,1,12,13,d.name),Orders(),Orders(Plan.CONTROL),true)
        // Shot placement can change the winning round and its timing. Locate the
        // same recorded Cinnabar retake as the 3D studio via its terminal events.
        val scene=m.scenes.filter { it.casts.any { e->e.type==Effect.DISARM } }.maxBy { it.casts.size }
        val planted=scene.casts.single { it.type==Effect.PLANT }.tick
        val defused=scene.casts.single { it.type==Effect.DISARM }.tick
        val field=ArtBook(context.resources,Sport.WIRE,true,d)
        val pov=Visor(field,m.lineup(w))
        val tactical=PixelStage(field,false,m.lineup(w))
        val image=Bitmap.createBitmap(800,450,Bitmap.Config.ARGB_8888)
        val out=File("build/screens").apply { mkdirs() }
        for ((tick,task,color) in listOf(Triple(planted-2,BombStatus.PLANTING,0xffffd16b.toInt()),
            Triple(defused-3,BombStatus.DEFUSING,0xff80edbe.toInt()))) {
            val f=scene.frames[tick]
            val id=task.actor(f,-1)
            assertEquals(task,scene.bombStatus(f))
            assertEquals(.5f,scene.bombProgress(tick.toFloat(),id/6),.0001f)
            assertEquals(if (task==BombStatus.PLANTING) .625f else 3.5f/6,scene.bombProgress(tick+.5f,-1),.0001f)
            val hidden=f.copy(field=f.field!!.copy(vision=listOf(0,0)))
            assertEquals(0f,scene.copy(frames=listOf(hidden)).bombProgress(0f,0),0f)
            for (first in listOf(true,false)) {
                if(first) pov.render(Canvas(image),800f,450f,scene,tick.toFloat(),id)
                else tactical.render(Canvas(image),800f,450f,scene,tick.toFloat(),-1,1f,true,false)
                // Sample both sides of the centre pip in the top-centred track.
                val y=if (first) 111 else 70
                assertEquals(color,image.getPixel(335,y))
                assertEquals(0xff445365.toInt(),image.getPixel(465,y))
                val mode=if(first) "pov" else "map"
                File(out,"$mode-${task.name}.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
            }
        }
        for (k in listOf(0,planted,defused-6,defused)) assertEquals(0f,scene.bombProgress(k.toFloat(),-1),0f)
        val interrupted=m.scenes.first { s->
            s.frames.zipWithNext().any { (a,b)->a.cut>0 && b.cut==0 }
        }
        val k=interrupted.frames.indices.first { it>0 && interrupted.frames[it-1].cut>0 && interrupted.frames[it].cut==0 }
        assertEquals(interrupted.frames[k-1].cut/6f,interrupted.bombProgress(k-.5f,-1),.0001f)
        assertEquals(0f,interrupted.bombProgress(k.toFloat(),-1),0f)
        image.recycle()
    }

    @Test fun profilesHaveDistinctShapesAndImpactsNeedActualDamage() {
        val miss=Strike(1,0,6,Effect.FIRE,"",0,0,false)
        assertFalse(Impact.hurt(miss.copy(intercepted=20)))
        assertFalse(Impact.hurt(miss.copy(type=Effect.SHIELD,to=2,amount=20)))
        assertTrue(Impact.hurt(miss.copy(absorbed=14)))
        assertNotEquals(Impact.tone(miss.copy(amount=12)),Impact.tone(miss.copy(absorbed=12)))
        for(tide in listOf(true,false)) {
            val count=if(tide) 120 else 72
            val sheet=Bitmap.createBitmap(1200,104*(count/12),Bitmap.Config.ARGB_8888)
            val canvas=Canvas(sheet)
            val pen=android.graphics.Paint().apply {
                textAlign=android.graphics.Paint.Align.CENTER
                isAntiAlias=true
                textSize=14f
                typeface=android.graphics.Typeface.DEFAULT_BOLD
            }
            val pictures=mutableSetOf<Int>()
            val shapes=mutableSetOf<Int>()
            val data=IntArray(80*64)
            for(i in 0 until count) {
                val x=100f*(i%12)
                val y=104f*(i/12)
                val model=Diorama.image(tide,i,0,1,0,Gun.TRESTLE,false)
                model.getPixels(data,0,80,0,0,80,64)
                assertTrue("Duplicate rendering, tide=$tide id=$i",pictures.add(data.contentHashCode()))
                for(n in data.indices) data[n]=data[n] ushr 24
                shapes.add(data.contentHashCode())
                pen.color=if((i+i/12)%2==0) 0xff182539.toInt() else 0xff213149.toInt()
                canvas.drawRect(x,y,x+100,y+104,pen)
                canvas.drawBitmap(model,null,android.graphics.RectF(x,y,x+100,y+80),null)
                pen.color=0xffe5eef7.toInt()
                canvas.drawText(if(tide) Cast.heroes[i].kit.name else Cast.operatives[i].name,x+50,y+93,pen)
            }
            println("Distinct outline masks ${shapes.size}/$count")
            assertTrue(shapes.size>=count*3/4)
            File("build",if(tide) "heroes.png" else "agents.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG,100,it) }
            sheet.recycle()
        }
    }

    @Test fun smokeAndWallsHideTargetsEvenWhenTheCameraIsAimedAtThem() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val world=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"moonrise",2027)
        val d=District.KEELWATER
        val map=d.annex.grid
        val game=Engine.play(world,Fixture(Sport.WIRE,2027,0,80,83,d.name),Orders(),Orders(),true)
        val lens=Visor(ArtBook(context.resources,Sport.WIRE,true,d),game.lineup(world))
        val scene=game.scenes.first()
        val start=scene.frames.first()
        val bitmap=Bitmap.createBitmap(400,225,Bitmap.Config.ARGB_8888)
        val pixels=IntArray(400*225)
        fun sample(origin:Int,target:Int,alive:Boolean,smoke:Boolean,aim:Int=6):Int {
            val frame=start.copy(units=start.units.mapIndexed { id,u ->
                val tile=when(id) { 0->origin; 1->target+1; else->target }
                u.copy(x=map.x(tile),y=map.y(tile),hp=if (id==0 || id==6 && alive) 100 else 0,focus=if (id==6) aim else 6)
            },field=start.field!!.copy(clouds=if (smoke) listOf(origin+3) else emptyList()))
            lens.render(Canvas(bitmap),400f,225f,scene.copy(casts=emptyList(),frames=listOf(frame)),0f,0)
            bitmap.getPixels(pixels,0,400,0,0,400,225)
            return pixels.contentHashCode()
        }
        val a=map.cells.first { it%map.cols<map.cols-6 && map.clear(it,it+6) }
        assertNotEquals(sample(a,a+6,true,false,0),sample(a,a+6,true,false,1))
        assertNotEquals(sample(a,a+6,true,false),sample(a,a+6,false,false))
        assertEquals(sample(a,a+6,true,true),sample(a,a+6,false,true))
        val b=map.cells.first { it%map.cols<map.cols-6 && map.open(it+6) && !map.clear(it,it+6) }
        assertEquals(sample(b,b+6,true,false),sample(b,b+6,false,false))
        bitmap.recycle()
    }

    @Test fun cameraLeavesControlsAndSplitViewUntouched() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val world=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"moonrise",2027)
        val d=District.CINNABAR
        val m=Engine.play(world,Fixture(Sport.WIRE,2027,0,80,83,d.name),Orders(),Orders(),true)
        val lens=Visor(ArtBook(context.resources,Sport.WIRE,true,d),m.lineup(world))
        val surround=android.graphics.Color.MAGENTA
        val bitmap=Bitmap.createBitmap(448,408,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        canvas.translate(24f,20f)
        val pixels=IntArray(bitmap.width*bitmap.height)
        for (h in listOf(140,196,320)) {
            bitmap.eraseColor(surround)
            lens.render(canvas,400f,h.toFloat(),m.scenes.first(),1f,0)
            bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            assertNotEquals(surround,bitmap.getPixel(224,20+h/2))
            val stray=pixels.indices.firstOrNull {
                pixels[it]!=surround && (it%bitmap.width !in 24 until 424 || it/bitmap.width !in 20 until 20+h)
            }
            assertNull("POV overflow at height $h",stray)
        }
        bitmap.recycle()
    }

    @Test fun spectatorSeesRecordedShotsAndCanSeek() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val world=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"moonrise",2027)
        val out=File("build/visor").apply { mkdirs() }
        val bitmap=Bitmap.createBitmap(800,450,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val pixels=IntArray(800*450)
        var n=0
        for (d in District.venues) {
            val f=Fixture(Sport.WIRE,2027,0,80,83,d.name)
            val game=Engine.play(world,f,Orders(Plan.CONTROL),Orders(),true)
            val lens=Visor(ArtBook(context.resources,Sport.WIRE,true,d),game.lineup(world))
            val scene=game.scenes.maxBy { r -> r.casts.count { e-> e.type==Effect.FIRE } }
            assertEquals(d,scene.frames.first().field!!.district)
            val shots=scene.casts.filter { it.type==Effect.FIRE }
            val replies=shots.filter { e-> shots.any { it.from==e.to && it.to==e.from && it.tick in e.tick..e.tick+4 } }
            val volley=replies.ifEmpty { shots }
            val id=(0..11).maxBy { i-> volley.count { it.from==i } }
            val hit=volley.filter { it.from==id }.minBy { e ->
                val units=scene.frames[e.tick].units
                val a=units[e.from]
                val b=units[e.to]
                kotlin.math.abs(160.0-kotlin.math.hypot((a.x-b.x).toDouble(),(a.y-b.y).toDouble()))+
                    if (b.hp<=0) 400 else 0
            }
            fun draw(time:Float):Int {
                lens.render(canvas,800f,450f,scene,time,id)
                bitmap.getPixels(pixels,0,800,0,0,800,450)
                return pixels.contentHashCode()
            }
            val first=draw(hit.tick+.09f)
            assertNotEquals(first,draw(1f))
            assertEquals(first,draw(hit.tick+.09f))
            File(out,d.name+".png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            if ((System.getenv("V3_FRAMES")=="1" || System.getenv("V3_CLIPS")=="1") && d in listOf(District.KEELWATER,District.CINNABAR,District.HELIX,District.NIGHT_ARCADE)) {
                val dir=File(out,"film").apply { mkdirs() }
                val start=maxOf(0,hit.tick-8)
                val end=minOf(scene.frames.lastIndex,hit.tick+12)
                for (i in start*4..end*4) {
                    lens.render(canvas,800f,450f,scene,i/4f,id)
                    File(dir,"${n++}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                }
            }
        }
        bitmap.recycle()
    }
}
