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
class MotionTest {
    @Test fun bothRenderersAnimateAndSeekExactly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val geo = Geography { context.assets.open(it).bufferedReader().use { it.readText() } }
        val w = Universe(geo,"moonrise",2027)
        for (g in Sport.entries) {
            val game = Engine.play(w,Fixture(g,2027,0,80,83),Orders(),Orders(),true)
            val book = ArtBook(context.resources,g,district=game.scenes.first().frames.first().field?.district)
            val renderer = PixelStage(book,g==Sport.TIDE,game.lineup(w))
            val scene = if (g==Sport.TIDE) game.scenes.first { it.zone==3 && it.frames.size>24 }
                else game.scenes.firstOrNull { it.index>2 && it.casts.any { e -> e.type==Effect.BOMB } }
                    ?: game.scenes.first { it.casts.any { e -> e.type==Effect.PLANT } }
            val bitmap = Bitmap.createBitmap(744,552,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val buffer = IntArray(744*552)
            fun draw(t: Float, zoom: Float=1f, vision: Int = -1): Int {
                renderer.render(canvas,744f,552f,scene,t,-1,zoom,true,false,vision=vision)
                bitmap.getPixels(buffer,0,744,0,0,744,552)
                return buffer.contentHashCode()
            }
            // A shield expiry has a recorded absorbed value but deals no damage.
            // Neither it nor a future support cast should look like a projectile.
            fun withEvent(time:Float,event:Strike?):Int {
                val clip=scene.copy(casts=listOfNotNull(event))
                renderer.render(canvas,744f,552f,clip,time,-1,1f,true,false)
                bitmap.getPixels(buffer,0,744,0,0,744,552)
                return buffer.contentHashCode()
            }
            val shield=Strike(6,6,7,Effect.SHIELD,"Guard",20,0,false)
            val expiry=Strike(6,7,7,Effect.ARC,"Aegis ends",0,20,false)
            assertEquals(withEvent(5f,null),withEvent(5f,shield))
            assertEquals(withEvent(6f,null),withEvent(6f,expiry))
            assertNotEquals(withEvent(6f,null),withEvent(6f,shield))
            val auto=Director(scene)
            val shot=auto.at(5.6f)
            assertTrue(scene.frames.indices.any { auto.at(it.toFloat())!=shot })
            assertEquals(shot,auto.at(5.6f))
            val initial = draw(5.6f)
            assertNotEquals(initial,draw(5.9f))
            assertEquals(initial,draw(5.6f))
            assertNotEquals(initial,draw(17.4f))
            assertNotEquals(initial,draw(5.6f,2.45f))
            assertNotEquals(initial,draw(5.6f,vision=0))
            assertNotEquals(initial,draw(5.6f,vision=1))
            assertEquals(initial,draw(5.6f))
            val old=Battle(w,game.score.fixture,Orders(),Orders(),true,3).play()
            val legacy=PixelStage(ArtBook(context.resources,g,false),g==Sport.TIDE,old.lineup(w))
            legacy.render(canvas,744f,552f,old.scenes.first(),6f,-1,1f,true,false)
            if (System.getenv("V3_FRAMES") == "1") {
                val out=File("build/worldFilm/${g.name}").apply { mkdirs() }
                var n=0
                val segments=if (g==Sport.TIDE) game.scenes.take(2) else listOf(scene)
                for (segment in segments) {
                    for (i in 0 until segment.frames.lastIndex*3) {
                        renderer.render(canvas,744f,552f,segment,i/3f,-1,1f,true,false)
                        File(out,"${n++}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                    }
                }
                val focus=(0..11).maxBy { i ->
                    val fight=scene.casts.count { it.from==i && it.amount>0 }
                    val alive=scene.frames.count { it.units[i].hp>0 }
                    val melee=if (g==Sport.TIDE && i%6 !in 2..4) 15 else 0
                    fight*3+alive+melee
                }
                for (i in 0..(scene.frames.lastIndex+3)*3) {
                    renderer.render(canvas,744f,552f,scene,i/3f,focus,2.25f,true,false)
                    File(out,"follow$i.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                }
            }
            bitmap.recycle()
        }
    }

    @Test fun tacticalMapsFitTheCameraAndShowLivePlay() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val w=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"moonrise",2027)
        for (week in -1..7) {
            val g=if (week<0) Sport.TIDE else Sport.WIRE
            val game=Engine.play(w,Fixture(g,2027,maxOf(0,week),80,83),Orders(Plan.CONTROL),Orders(),true)
            val d=game.scenes.first().frames.first().field!!.district
            val book=ArtBook(context.resources,g,district=d)
            val grid=game.scenes.first().frames.first().field!!.terrain
            val texture=d?.grid ?: Battlefield.tide
            assertEquals(texture.width,2*book.world!!.width)
            assertEquals(texture.height,2*book.world.height)
            val live=book.ground(game.scenes.first().frames.first().field!!)
            assertEquals(grid.width,2*live.width)
            assertEquals(grid.height,2*live.height)
            if(d==null) assertEquals(Island.W,grid.cols) else {
                val preview=boardTexture(d.annex.grid,false,d.annex)
                for(n in d.annex.sites) {
                    val pixel=preview.getPixel(grid.x(n)/2+17,grid.y(n)/2)
                    assertTrue(android.graphics.Color.red(pixel)>170 && android.graphics.Color.blue(pixel)<115)
                }
                preview.recycle()
            }
            val renderer=PixelStage(book,g==Sport.TIDE,game.lineup(w))
            val name=d?.title ?: "Estuary"
            val out=File("build/maps").apply { mkdirs() }
            val bitmap=Bitmap.createBitmap(grid.width,grid.height,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(bitmap)
            val scene=if (d==null) game.scenes.first { it.frames.size>25 && it.frames.any { f ->
                f.field!!.pieces.any { p -> p.kind==Piece.LEVIATHAN && p.hp>0 }
            } } else game.scenes.filter { it.casts.any { e-> e.type==Effect.PLANT } }.maxBy { it.casts.size }
            fun draw(segment: Scene, tick: Float, file: File) {
                renderer.render(canvas,grid.width.toFloat(),grid.height.toFloat(),segment,tick,-1,1f,true,false)
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            }
            val peak=(9 until scene.frames.lastIndex).maxBy { i ->
                scene.casts.count { it.tick in i-2..i } + scene.frames[i].units.count { it.hp>0 }
            }
            draw(scene,peak+.6f,File(out,"$name.png"))
            if (System.getenv("V3_FRAMES")=="1") {
                val folder=File(out,name).apply { mkdirs() }
                var n=0
                for (segment in if (d==null) game.scenes.take(5) else listOf(scene)) {
                    for (i in 0 until segment.frames.lastIndex*3) draw(segment,i/3f,File(folder,"${n++}.png"))
                }
            }
            bitmap.recycle()
        }
    }

    @Test fun openingFromBaseToFirstRiverContest() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val world=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"waves",2027)
        val game=Engine.play(world,Fixture(Sport.TIDE,2027,1,2,3),Orders(Plan.RUSH),Orders(),true)
        val renderer=PixelStage(ArtBook(context.resources,Sport.TIDE,basin=game.scenes.first().frames.first().field!!.basin),true,game.lineup(world))
        val bitmap=Bitmap.createBitmap(992,736,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val dir=File("build/lanes").apply { mkdirs() }
        val film=System.getenv("V3_FRAMES")=="1" || System.getenv("V3_CLIPS")=="1"
        for ((index,segment) in game.scenes.withIndex()) {
            val k=minOf(32,segment.frames.lastIndex)
            renderer.render(canvas,992f,736f,segment,k.toFloat(),-1,1f,true,false)
            File(dir,"phase$index.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        for (i in 0 until 64*12) {
            if (!film && i !in listOf(0,108,264,408,576,720)) continue
            val scene=game.scenes.getOrNull(i/192) ?: break
            if(i%192>scene.frames.lastIndex*3) break
            renderer.render(canvas,992f,736f,scene,(i%192)/3f,-1,1f,true,false)
            File(dir,"$i.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        bitmap.recycle()
    }
}
