package dev.uem.em.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.Spoilers
import dev.uem.em.model.Fixture
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.ui.Follow
import dev.uem.em.ui.Pics
import dev.uem.em.ui.PictureStore
import dev.uem.em.ui.TeamColors

/** The widget's lines, read off an open career. */
object WidgetFacts {
    /** What the widget says about [team] (the club chosen in the schedule strip). A result somebody has covered stays covered. */
    fun of(w: World, slot: String, team: Team?): WidgetState {
        val club = team ?: return WidgetState(slot = slot, club = w.name, date = Dates.format(w.day), unread = w.inbox.count { !it.read })
        // (The strip under the top bar reads the same, and leaves out a next opponent that gives a covered result away.)
        val line = Follow.lines(w, listOf(club.id), 1)[club.id]
        val next: Fixture? = line?.next?.takeIf { it.day <= w.day + 200 }
        val last: Fixture? = line?.results?.firstOrNull()?.takeIf { it.day > w.day - 200 }
        fun other(f: Fixture) = w.teams.getOrNull(if (f.a == club.id) f.b else f.a)?.name ?: "an opponent to be decided"
        fun event(f: Fixture) = w.comps[f.compId].let { c -> c.short.ifEmpty { c.name } }
        val covered = last != null && Spoilers.hidden(w, last.id)
        return WidgetState(
            slot = slot, club = club.name, short = club.short, color = TeamColors.of(w.orgs.getOrNull(club.orgId)).firstOrNull() ?: "#3a86ff", date = Dates.format(w.day),
            next = next?.let { "vs ${other(it)}" }.orEmpty(), nextInfo = next?.let { "${if (it.day == w.day) "Today" else if (it.day == w.day + 1) "Tomorrow" else Dates.short(it.day)} · ${event(it)} · Bo${it.bestOf}" }.orEmpty(), nextId = next?.id ?: -1,
            last = last?.let { f -> if (covered) "Result covered, vs ${other(f)}" else { val a = f.a == club.id; "${if (f.winner == club.id) "Won" else "Lost"} ${if (a) f.scoreA else f.scoreB}–${if (a) f.scoreB else f.scoreA} vs ${other(f)}" } }.orEmpty(),
            lastInfo = last?.let { "${Dates.short(it.day)} · ${event(it)}" }.orEmpty(), lastId = last?.id ?: -1,
            lastWon = if (last == null || covered) 0 else if (last.winner == club.id) 1 else -1,
            unread = w.inbox.count { !it.read },
        )
    }

    /** The club's logo, when it is on the phone, else its letters on its colour. */
    private fun crest(ctx: Context, state: WidgetState, url: String?): Bitmap {
        val px = 144
        val stored = PictureStore.local(url)?.let { decode(it.path) } ?: url?.let { cached(ctx, it) }
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(out); val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val ground = runCatching { android.graphics.Color.parseColor(state.color) }.getOrDefault(0xFF3A86FF.toInt())
        if (stored != null) {
            // (Many logos are white or black: on a plate of a middle grey both can be seen.)
            p.color = 0xFF39435A.toInt(); c.drawRoundRect(RectF(0f, 0f, px.toFloat(), px.toFloat()), 32f, 32f, p)
            val room = px * 0.8f; val k = minOf(room / stored.width, room / stored.height); val ww = stored.width * k; val hh = stored.height * k
            c.drawBitmap(stored, null, RectF((px - ww) / 2, (px - hh) / 2, (px + ww) / 2, (px + hh) / 2), p)
        } else {
            p.color = ground; c.drawRoundRect(RectF(0f, 0f, px.toFloat(), px.toFloat()), 32f, 32f, p)
            val light = android.graphics.Color.luminance(ground) > 0.45f
            p.color = if (light) 0xFF11151E.toInt() else 0xFFFFFFFF.toInt(); p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER
            val word = state.short.ifEmpty { "EM" }.take(4); p.textSize = 62f; while (p.measureText(word) > px * 0.8f && p.textSize > 20f) p.textSize -= 2f
            c.drawText(word, px / 2f, px / 2f - (p.descent() + p.ascent()) / 2, p)
        }
        return out
    }

    /** A picture file at about the size it is needed in (some logos are thousands of pixels wide). */
    private fun decode(path: String): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(path, o)
        var n = 1; while (maxOf(o.outWidth, o.outHeight) / (n * 2) >= 144) n *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = n })
    }.getOrNull()

    /** A picture the app has shown before, from the image loader's own store; nothing is downloaded. */
    private fun cached(ctx: Context, url: String): Bitmap? = runCatching {
        val disk = coil.Coil.imageLoader(ctx).diskCache ?: return null
        for (u in listOf(Pics.display(url), Pics.other(url))) {
            @OptIn(coil.annotation.ExperimentalCoilApi::class)
            disk.openSnapshot(u)?.use { s -> decode(s.data.toString())?.let { return it } }
        }
        null
    }.getOrNull()

    /** Writes the widget's lines and draws it again. Off the main thread; [state] and [url] (the club's logo) are read before, on the thread the career changes on. */
    @Synchronized
    fun store(ctx: Context, state: WidgetState, url: String?) { runCatching { WidgetState.write(ctx, state, crest(ctx, state, url)); CareerWidget.redraw(ctx) } }
}
