package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import java.io.File

/** With UEM_SHOTS=1: a picture of the page as it is (build/owner-shots/NAME.png), to look at; otherwise nothing. */
internal object PageShots {
    val on = System.getenv("UEM_SHOTS") == "1"

    fun of(view: View, name: String) {
        if (!on) return
        val v = view.rootView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
