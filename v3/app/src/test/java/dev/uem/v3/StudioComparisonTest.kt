package dev.uem.v3

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** CPU reference. Android native Canvas via Robolectric. The WebGL side is run
 * separately by tools/studio-review.py as Robolectric does not run a real WebView. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudioComparisonTest {
    @Test fun compareSameReplays() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val w=Universe(Geography { context.assets.open(it).bufferedReader().use { it.readText() } },"rally",2027)
        for(tide in listOf(true,false)) {
            val m=if(tide) Sundertide(w,Fixture(Sport.TIDE,2027,2,212,213),Orders(Plan.RUSH),Orders(Plan.CONTROL),true,27).play()
                else Engine.play(w,Fixture(Sport.WIRE,2027,1,12,13,District.KEELWATER.name),Orders(),Orders(Plan.CONTROL),true)
            val scene=m.scenes[if(tide) 2 else 1]
            val f=scene.frames.first().field!!
            val img=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(img)
            val start=System.nanoTime()
            val stage=PixelStage(ArtBook(context.resources,m.score.fixture.game,true,f.district,f.basin),tide,m.lineup(w))
            val load=(System.nanoTime()-start)/1e6
            val times=scene.frames.indices.map { index ->
                val before=System.nanoTime()
                stage.render(canvas,640f,360f,scene,index.toFloat(),-1,1f,true,false,characters=true)
                (System.nanoTime()-before)/1e6
            }.sorted()
            println("Canvas ${m.score.fixture.game} ${times.size} frames, load ${load}ms, p50 ${times[times.size/2]}ms, p95 ${times[times.size*95/100]}ms")
            img.recycle()
        }
    }
}
