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
            val id=(0..11).maxBy { i-> shots.count { it.from==i } }
            val hit=shots.filter { it.from==id }.minBy { e ->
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
            if (System.getenv("V3_FRAMES")=="1" && d in listOf(District.KEELWATER,District.CINNABAR,District.HELIX,District.NIGHT_ARCADE)) {
                val dir=File(out,"film").apply { mkdirs() }
                val start=maxOf(0,shots.first { it.from==id }.tick-13)
                val end=minOf(scene.frames.lastIndex,shots.last { it.from==id }.tick+4)
                for (i in start*4..end*4) {
                    lens.render(canvas,800f,450f,scene,i/4f,id)
                    File(dir,"${n++}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                }
            }
        }
        bitmap.recycle()
    }
}
