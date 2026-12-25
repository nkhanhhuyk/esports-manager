package dev.uem.em

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.uem.em.ui.CrashLog

/**
 * The way in when the app closes while it starts. The title screen shows the last crash with a Copy button, which is no help when the title
 * screen is never reached (25 Dec 2026: every start of two builds). After two such starts in a row the next one shows the error on a page made
 * of Android's own views, with nothing of the game on it: copy the error, or try again.
 */
object StartGuard {
    private const val KEY = "failedStarts"
    /** Starts in a row that may fail before the plain page comes. */
    const val LIMIT = 2

    /** The first page stood for a moment: a crash from now on is no failed start. */
    @Volatile internal var stood = false

    private fun prefs(c: Context) = c.getSharedPreferences("uem-start", Context.MODE_PRIVATE)

    /** The app is closing on an error (its last act: written at once). */
    fun crashed(app: Application) {
        if (stood) return
        val p = prefs(app)
        @Suppress("ApplySharedPref") p.edit().putInt(KEY, p.getInt(KEY, 0) + 1).commit()
    }

    /** The app is up. */
    fun stands(app: Application) {
        stood = true
        if (prefs(app).getInt(KEY, 0) != 0) prefs(app).edit().remove(KEY).apply()
    }

    fun stuck(c: Context): Boolean = prefs(c).getInt(KEY, 0) >= LIMIT

    /** The plain page: what happened, the error, and the two ways on. */
    fun page(a: Activity, again: () -> Unit): View {
        val dp = a.resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        val error = CrashLog.read() ?: "No error text was kept."
        fun text(s: String, size: Float, color: Int) = TextView(a).apply { text = s; textSize = size; setTextColor(color); setPadding(0, 0, 0, px(10)) }
        val column = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(56), px(20), px(40)) }
        column.addView(text("The game closes while it starts", 22f, Color.WHITE))
        column.addView(text("Your careers are safe on this phone. Copy the error and send it, so it can be fixed; then try again, or install a newer version over this one.", 15f, 0xFFB8C4DA.toInt()))
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.START }
        row.addView(Button(a).apply {
            text = "Copy the error"
            setOnClickListener { a.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("error", error)); text = "Copied" }
        })
        row.addView(Button(a).apply { text = "Try again"; setOnClickListener { prefs(a).edit().putInt(KEY, LIMIT - 1).apply(); again() } })
        column.addView(row)
        column.addView(text(error.take(6000), 11f, 0xFF8FA0BC.toInt()).apply { setPadding(0, px(14), 0, 0); setTextIsSelectable(true) })
        return ScrollView(a).apply {
            setBackgroundColor(0xFF0B1220.toInt())
            addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }
}
