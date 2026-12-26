package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a logo stands on (ui.LogoGround): dark ones on a transparent ground get a light plate, one with its own ground keeps it, others stay as they are. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LogoGroundTest {
    /** A logo: a disc of a colour, a bar of another across it. */
    private fun logo(ground: Int, disc: Int, bar: Int = disc, w: Int = 120, h: Int = 80): BitmapDrawable {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(ground); p.color = disc; c.drawCircle(w / 2f, h / 2f, h * 0.4f, p); p.color = bar; c.drawRect(w * 0.2f, h * 0.42f, w * 0.8f, h * 0.58f, p)
        return BitmapDrawable(RuntimeEnvironment.getApplication().resources, b)
    }
    private val none = android.graphics.Color.TRANSPARENT

    @Test fun sentinelsCutoutKeepsContrastEvenWithSolidRedCorners() {
        dev.uem.em.TestData.init()
        Pics.init(dev.uem.em.TestData.source)
        val red = 0xffce0037.toInt()
        for (game in listOf("lol", "valorant", "wildrift")) {
            val url = requireNotNull(Pics.teamLink(game, "Sentinels"))
            assertEquals(LogoGround.PLATE, LogoGround.of(url))
            assertEquals(LogoGround.PLATE, LogoGround.learn(url, logo(red, red)))
        }
        assertEquals(Color(red), LogoGround.learn("custom-red", logo(red, red)))
    }

    @Test fun darkLogosGetAPlate() {
        val black = android.graphics.Color.BLACK; val white = android.graphics.Color.WHITE
        assertEquals("black on nothing", LogoGround.PLATE, LogoGround.read(logo(none, black)))
        assertEquals("navy on nothing", LogoGround.PLATE, LogoGround.read(logo(none, 0xFF0B1E4A.toInt(), 0xFF101010.toInt())))
        assertNull("white on nothing is seen", LogoGround.read(logo(none, white)))
        assertNull("red with a white bar is seen", LogoGround.read(logo(none, 0xFFE4002B.toInt(), white)))
        assertNull("black with a white bar is seen", LogoGround.read(logo(none, black, white)))
        assertEquals("a white ground reaches the edges of the box", Color.White.toArgb(), LogoGround.read(logo(white, black))!!.toArgb())
        assertEquals("so does a black one", Color.Black.toArgb(), LogoGround.read(logo(black, white))!!.toArgb())
        assertNull("nothing to read", LogoGround.read(ColorDrawable(black)))
        // Once for each link.
        val url = "https://example.org/a.png"
        assertNull(LogoGround.of(url)); assertEquals(LogoGround.PLATE, LogoGround.learn(url, logo(none, black)))
        assertEquals("kept", LogoGround.PLATE, LogoGround.learn(url, logo(none, white))); assertEquals(LogoGround.PLATE, LogoGround.of(url))
        assertNull(LogoGround.learn("https://example.org/b.png", logo(none, white))); assertNull(LogoGround.of("https://example.org/b.png")); assertNull(LogoGround.of(null))
    }
}
