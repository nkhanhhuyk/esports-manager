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
            val scene = if (g==Sport.TIDE) game.scenes.first { it.zone==3 }
                else game.scenes.first { it.index>2 && it.casts.any { e -> e.type==Effect.BOMB } }
            val bitmap = Bitmap.createBitmap(600,320,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val buffer = IntArray(600*320)
            fun draw(t: Float): Int {
                renderer.render(canvas,600f,320f,scene,t,-1,1f,true,false)
                bitmap.getPixels(buffer,0,600,0,0,600,320)
                return buffer.contentHashCode()
            }
            val initial = draw(5.6f)
            assertNotEquals(initial,draw(5.9f))
            assertEquals(initial,draw(5.6f))
            assertNotEquals(initial,draw(17.4f))
            if (System.getenv("V3_FRAMES") == "1") {
                val out = File("build/film/${g.name}").apply { mkdirs() }
                for (i in 0..(scene.frames.lastIndex+3)*5) {
                    draw(i/5f)
                    File(out,"$i.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                }
            }
            bitmap.recycle()
        }
    }
}
