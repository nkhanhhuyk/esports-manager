package dev.uem.em.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import dev.uem.em.MainActivity
import dev.uem.em.R
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * What the widget on the home screen says (the owner chose it, 30 Dec 2026): the club, its next match, its last result and how many messages wait. Written when a
 * career is saved or opened ([WidgetFacts]); the widget reads this small file and never opens a career, which takes seconds and half the memory of a phone.
 */
@Serializable
class WidgetState(
    val slot: String = "", val club: String = "", val short: String = "", val color: String = "#3a86ff", val date: String = "",
    val next: String = "", val nextInfo: String = "", val nextId: Int = -1,
    val last: String = "", val lastInfo: String = "", val lastId: Int = -1, /** 1 won, −1 lost, 0 covered or none. */ val lastWon: Int = 0,
    val unread: Int = 0,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private fun file(ctx: Context) = File(ctx.filesDir, "widget.json")
        private fun crest(ctx: Context) = File(ctx.filesDir, "widget.png")

        fun read(ctx: Context): WidgetState? = runCatching { json.decodeFromString(serializer(), file(ctx).readText()) }.getOrNull()
        fun picture(ctx: Context): Bitmap? = runCatching { crest(ctx).takeIf { it.length() > 0 }?.let { BitmapFactory.decodeFile(it.path) } }.getOrNull()

        fun write(ctx: Context, s: WidgetState, picture: Bitmap?) {
            fun put(to: File, bytes: (java.io.OutputStream) -> Unit) { val t = File(to.path + ".new"); t.outputStream().use(bytes); if (!t.renameTo(to)) { to.delete(); t.renameTo(to) } }
            if (picture != null) put(crest(ctx)) { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } else crest(ctx).delete()
            put(file(ctx)) { it.write(json.encodeToString(serializer(), s).toByteArray()) }
        }
    }
}

/** The widget: a card that is as wide and high as the player makes it. One row of the home screen has room for the next match, two for the result as well, three for everything. */
class CareerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) draw(context, manager, id)
        // Just placed, with the game open behind the home screen: what its career says now.
        open?.invoke()
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = draw(context, manager, id)

    companion object {
        /** What a tap asks the game for ([MainActivity]): the career, and its page ("match:<id>", "inbox" or none). */
        const val SLOT = "uem.widget.slot"
        const val PAGE = "uem.widget.page"

        /** The open career writes its lines again; null: no game in memory. */
        @Volatile var open: (() -> Unit)? = null

        /** From this height (dp) on there is room for every line. */
        internal const val FULL = 120
        /** And from this one for the last result without its day. */
        internal const val TWO = 106

        private fun ids(ctx: Context): IntArray = runCatching { AppWidgetManager.getInstance(ctx)?.getAppWidgetIds(ComponentName(ctx, CareerWidget::class.java)) }.getOrNull() ?: IntArray(0)
        fun placed(ctx: Context): Boolean = ids(ctx).isNotEmpty()
        fun canAdd(ctx: Context): Boolean = runCatching { AppWidgetManager.getInstance(ctx)?.isRequestPinAppWidgetSupported }.getOrNull() == true
        /** The phone asks where to put it. */
        fun add(ctx: Context): Boolean = runCatching { AppWidgetManager.getInstance(ctx).requestPinAppWidget(ComponentName(ctx, CareerWidget::class.java), null, null) }.getOrDefault(false)

        fun redraw(ctx: Context) { runCatching { val m = AppWidgetManager.getInstance(ctx) ?: return; for (id in ids(ctx)) draw(ctx, m, id) } }

        private fun draw(ctx: Context, m: AppWidgetManager, id: Int) {
            val s = WidgetState.read(ctx); val crest = WidgetState.picture(ctx)
            val views = if (Build.VERSION.SDK_INT >= 31) RemoteViews(mapOf(
                SizeF(100f, 40f) to small(ctx, s, crest), SizeF(180f, TWO.toFloat()) to large(ctx, s, crest, false), SizeF(180f, FULL.toFloat()) to large(ctx, s, crest)))
            else {
                val o = m.getAppWidgetOptions(id)
                val high = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110)
                if (high >= TWO && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) >= 180) large(ctx, s, crest, high >= FULL) else small(ctx, s, crest)
            }
            m.updateAppWidget(id, views)
        }

        private fun tap(ctx: Context, s: WidgetState?, page: String, code: Int): PendingIntent = PendingIntent.getActivity(ctx, 100 + code,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(SLOT, s?.slot.orEmpty()).putExtra(PAGE, page),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        private fun RemoteViews.words(id: Int, text: String) { setTextViewText(id, text); setViewVisibility(id, if (text.isEmpty()) View.GONE else View.VISIBLE) }
        private fun RemoteViews.crest(picture: Bitmap?) { if (picture != null) setImageViewBitmap(R.id.w_crest, picture) else setImageViewResource(R.id.w_crest, R.drawable.widget_ball) }

        internal fun small(ctx: Context, s: WidgetState?, crest: Bitmap?) = RemoteViews(ctx.packageName, R.layout.widget_small).apply {
            crest(crest)
            words(R.id.w_next, s?.next?.ifEmpty { s.club } ?: ctx.getString(R.string.widget_none))
            words(R.id.w_next_info, s?.nextInfo?.ifEmpty { s.date } ?: "")
            words(R.id.w_unread, s?.unread?.takeIf { it > 0 }?.let { if (it > 99) "99+" else "$it" }.orEmpty())
            setOnClickPendingIntent(R.id.w_card, tap(ctx, s, s?.nextId?.takeIf { it >= 0 }?.let { "match:$it" }.orEmpty(), 0))
        }

        /** [full]: with the day and the competition of the last result. */
        internal fun large(ctx: Context, s: WidgetState?, crest: Bitmap?, full: Boolean = true) = RemoteViews(ctx.packageName, R.layout.widget_large).apply {
            crest(crest)
            words(R.id.w_club, s?.club ?: ctx.getString(R.string.widget_none))
            words(R.id.w_date, s?.date.orEmpty())
            words(R.id.w_unread, s?.unread?.takeIf { it > 0 }?.let { if (it > 99) "99+" else "$it" }.orEmpty())
            words(R.id.w_next, s?.next.orEmpty()); words(R.id.w_next_info, s?.nextInfo.orEmpty())
            setViewVisibility(R.id.w_next_row, if (s?.next.isNullOrEmpty()) View.GONE else View.VISIBLE)
            words(R.id.w_last, s?.last.orEmpty()); words(R.id.w_last_info, if (full) s?.lastInfo.orEmpty() else "")
            setViewVisibility(R.id.w_last_row, if (s?.last.isNullOrEmpty()) View.GONE else View.VISIBLE)
            val tone = when (s?.lastWon) { 1 -> R.color.widget_win; -1 -> R.color.widget_loss; else -> R.color.widget_text }
            // (By name where the phone can: the colour then follows day and night without the game.)
            if (Build.VERSION.SDK_INT >= 31) setColor(R.id.w_last, "setTextColor", tone) else setTextColor(R.id.w_last, ctx.getColor(tone))
            setOnClickPendingIntent(R.id.w_card, tap(ctx, s, "", 1))
            if (s != null) {
                setOnClickPendingIntent(R.id.w_next_row, tap(ctx, s, if (s.nextId >= 0) "match:${s.nextId}" else "", 2))
                setOnClickPendingIntent(R.id.w_last_row, tap(ctx, s, if (s.lastId >= 0) "match:${s.lastId}" else "", 3))
                setOnClickPendingIntent(R.id.w_unread, tap(ctx, s, "inbox", 4))
            }
        }
    }
}
