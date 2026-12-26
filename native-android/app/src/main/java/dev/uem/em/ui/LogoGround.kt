package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import java.util.concurrent.ConcurrentHashMap

/**
 * What a club's or a league's logo stands on. Logos are drawn for light paper as often as for dark: a black or navy one on a transparent
 * ground was lost on the game's dark screens, so it gets a light plate, and one that brings its own ground (a white rectangle) keeps
 * that ground up to the edges of its box. Read from the picture itself, once for each link. (24 Dec 2026, with the past clubs' real
 * logos: a quarter of them are dark.)
 */
internal object LogoGround {
    val PLATE = Color(0xFFE8ECF4)
    // These badges use a transparent cutout in a red square. Sampling its red corners as
    // the backing colour fills the cutout too, especially when Coil downsamples to ticker size.
    private val cutouts = setOf(
        "https://static.lolesports.com/teams/1767769784669_Sentinels_2020_Icon.png",
        "https://owcdn.net/img/62875027c8e06.png"
    )
    private const val N = 24
    /** [Color.Unspecified]: looked at, nothing needed. */
    private val known = ConcurrentHashMap<String, Color>()

    fun of(url: String?): Color? = if (url in cutouts) PLATE else url?.let { known[it] }?.takeIf { it != Color.Unspecified }

    fun learn(url: String, d: Drawable): Color? { if (url in cutouts) return PLATE; known.getOrPut(url) { read(d) ?: Color.Unspecified }; return of(url) }

    fun read(d: Drawable): Color? {
        val b = (d as? BitmapDrawable)?.bitmap ?: return null
        // (A picture that lives in the graphics memory cannot be read: its copy can.)
        val soft = (if (b.config == Bitmap.Config.HARDWARE) runCatching { b.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() else b) ?: return null
        val w = soft.width; val h = soft.height
        if (w < 4 || h < 4) return null
        // Its own ground: the four corners are solid and of one colour.
        val corners = intArrayOf(soft.getPixel(1, 1), soft.getPixel(w - 2, 1), soft.getPixel(1, h - 2), soft.getPixel(w - 2, h - 2))
        if (corners.all { (it ushr 24) > 240 }) return if (corners.all { near(it, corners[0]) }) Color(corners[0]) else null
        var clear = 0; var solid = 0; var bright = 0
        for (y in 0 until N) for (x in 0 until N) {
            val c = soft.getPixel((2 * x + 1) * w / (2 * N), (2 * y + 1) * h / (2 * N))
            val a = c ushr 24
            if (a < 40) clear++ else if (a > 128) { solid++; if (light(c) > 95) bright++ }
        }
        return if (solid > 0 && clear > N * N / 9 && bright < solid * 0.14) PLATE else null
    }

    private fun light(c: Int) = 0.2126 * ((c shr 16) and 255) + 0.7152 * ((c shr 8) and 255) + 0.0722 * (c and 255)
    private fun near(a: Int, b: Int) = (0..16 step 8).all { kotlin.math.abs(((a shr it) and 255) - ((b shr it) and 255)) < 26 }
}
