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
            val book = ArtBook(context.resources,g)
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
}
