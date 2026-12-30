package dev.uem.em.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.MainActivity
import dev.uem.em.R
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import dev.uem.em.widget.CareerWidget
import dev.uem.em.widget.WidgetFacts
import dev.uem.em.widget.WidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** The widget on the phone's home screen (feature 15 of the owner's list of 30 Dec 2026): next match, last result, waiting messages; a tap leads there. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class WidgetTest {
    private val app: Context get() = ApplicationProvider.getApplicationContext()

    companion object {
        /** A League of Legends career in the middle of February: results behind it, matches ahead. */
        private var made: World? = null
        private fun world(src: dev.uem.em.data.DataSource): World = made ?: WorldGen.create(src, "widget", "W", Dates.day(2027, 1, 4), titles = listOf("lol")).also { w ->
            w.simDetail = "fast"
            w.userOrg = w.teams.first { it.name == "T1" }.orgId
            Advance.run(w, Dates.day(2027, 2, 12) - w.day)
            made = w
        }
    }

    private fun game(run: (ActivityScenario<MainActivity>, GameVm) -> Unit) {
        val sc = ActivityScenario.launch(MainActivity::class.java)
        lateinit var vm: GameVm
        settle { var r = false; sc.onActivity { a -> vm = MainActivity.gameVm(a.application); r = vm.ready }; r }
        run(sc, vm)
        sc.close()
    }

    private fun settle(what: String = "ready", until: () -> Boolean) {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < 120_000) { ShadowLooper.idleMainLooper(); if (until()) { repeat(5) { ShadowLooper.idleMainLooper(); Thread.sleep(10) }; return }; Thread.sleep(15) }
        throw AssertionError("not $what")
    }

    private fun texts(v: View): Map<Int, String> {
        val out = LinkedHashMap<Int, String>()
        fun go(x: View) { if (x.visibility != View.VISIBLE) return; if (x is TextView) out[x.id] = x.text.toString(); if (x is android.view.ViewGroup) for (i in 0 until x.childCount) go(x.getChildAt(i)) }
        go(v); return out
    }

    private fun shot(v: View, name: String, wDp: Int, hDp: Int) {
        val d = app.resources.displayMetrics.density; val w = (wDp * d).toInt(); val h = (hDp * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h)
        // Every line has its whole height and its whole text in the size it is made for.
        fun check(x: View) {
            if (x.visibility != View.VISIBLE) return
            if (x is TextView && x.text.isNotEmpty()) { assertTrue("$name: \"${x.text}\" is ${x.layout.height} high in ${x.height}", x.layout.height <= x.height); assertEquals("$name: \"${x.text}\" is cut", 0, x.layout.getEllipsisCount(0)); assertTrue("$name: \"${x.text}\" ends early", x.layout.getLineEnd(0) == x.text.length) }
            if (x is android.view.ViewGroup) for (i in 0 until x.childCount) check(x.getChildAt(i))
        }
        check(v)
        if (System.getenv("UEM_SHOTS") != "1") return
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("widget-$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun whatItSays() = game { _, vm ->
        val w = world(vm.src); val t1 = w.teams.first { it.name == "T1" }
        val s = WidgetFacts.of(w, "slot1", t1)
        val next = w.fixtures.filter { !it.done && (it.a == t1.id || it.b == t1.id) }.minBy { it.day }
        val last = w.fixtures.filter { it.done && (it.a == t1.id || it.b == t1.id) }.maxWith(compareBy({ it.day }, { it.id }))
        fun other(f: dev.uem.em.model.Fixture) = w.teams[if (f.a == t1.id) f.b else f.a].name
        assertEquals("T1", s.club); assertEquals("vs ${other(next)}", s.next); assertEquals(next.id, s.nextId)
        assertTrue(s.nextInfo, s.nextInfo.endsWith("Bo${next.bestOf}") && w.comps[next.compId].short in s.nextInfo)
        assertEquals("Tomorrow", WidgetFacts.of(w, "slot1", t1).let { val d = w.day; w.day = next.day - 1; try { WidgetFacts.of(w, "slot1", t1).nextInfo.substringBefore(" ·") } finally { w.day = d } })
        val mine = if (last.a == t1.id) last.scoreA else last.scoreB; val theirs = if (last.a == t1.id) last.scoreB else last.scoreA
        assertEquals("${if (last.winner == t1.id) "Won" else "Lost"} $mine–$theirs vs ${other(last)}", s.last); assertEquals(if (last.winner == t1.id) 1 else -1, s.lastWon)
        assertEquals(w.inbox.count { !it.read }, s.unread)
        // A result somebody wants to see for themselves is not given away on the home screen.
        w.covered.add(last.id)
        try { val c = WidgetFacts.of(w, "slot1", t1); assertTrue(c.last, c.last.startsWith("Result covered") && c.lastWon == 0 && "$mine–$theirs" !in c.last) } finally { w.covered.remove(last.id) }
        // Without a club of your own or one you follow.
        WidgetFacts.of(w, "slot1", null).let { assertEquals("", it.next); assertEquals("", it.last); assertEquals(w.name, it.club) }
    }

    @Test fun howItLooks() = game { _, vm ->
        val w = world(vm.src); val t1 = w.teams.first { it.name == "T1" }
        val s = WidgetFacts.of(w, "slot1", t1)
        for (night in listOf("notnight", "night")) {
            RuntimeEnvironment.setQualifiers("+$night"); val ctx = RuntimeEnvironment.getApplication()
            WidgetFacts.store(ctx, s, null)
            val read = WidgetState.read(ctx)!!; val crest = WidgetState.picture(ctx)
            assertEquals(s.next, read.next); assertTrue("the crest is drawn", crest != null && crest.width == 144)
            val large = CareerWidget.large(ctx, read, crest).apply(ctx, FrameLayout(ctx)); val seen = texts(large)
            assertEquals(listOf(s.club, s.date, s.next, s.nextInfo, s.last, s.lastInfo), listOf(R.id.w_club, R.id.w_date, R.id.w_next, R.id.w_next_info, R.id.w_last, R.id.w_last_info).map { seen[it] })
            assertEquals(if (s.unread > 0) (if (s.unread > 99) "99+" else "${s.unread}") else null, seen[R.id.w_unread])
            shot(large, "large-$night", 280, CareerWidget.FULL)
            val middle = CareerWidget.large(ctx, read, crest, false).apply(ctx, FrameLayout(ctx)); assertTrue(R.id.w_last_info !in texts(middle)); shot(middle, "middle-$night", 280, CareerWidget.TWO)
            val small = CareerWidget.small(ctx, read, crest).apply(ctx, FrameLayout(ctx))
            assertEquals(s.next, texts(small)[R.id.w_next]); shot(small, "small-$night", 180, 50)
            val empty = CareerWidget.large(ctx, null, null).apply(ctx, FrameLayout(ctx))
            assertEquals(listOf(ctx.getString(R.string.widget_none)), texts(empty).values.toList()); shot(empty, "empty-$night", 280, 110)
            shot(android.view.LayoutInflater.from(ctx).inflate(R.layout.widget_preview, FrameLayout(ctx), false), "preview-$night", 280, 110)
        }
    }

    /** Saved with a widget on the home screen: it says so at once; and a tap on its match, with the game closed, opens the career there. */
    @Test fun savedAndTapped() {
        val m = AppWidgetManager.getInstance(app); val id = shadowOf(m).createWidget(CareerWidget::class.java, R.layout.widget_large)
        lateinit var s: WidgetState
        game { sc, vm ->
            val w = world(vm.src)
            assertTrue(CareerWidget.placed(app))
            sc.onActivity { vm.setWorldForTest(w); vm.tab(Screen.Home); vm.save(silent = true) }
            settle("saved") { WidgetState.read(app)?.club == "T1" }
            s = WidgetState.read(app)!!
            assertEquals(vm.slot, s.slot)
            assertTrue(texts(shadowOf(m).getViewFor(id)).values.toString(), s.next in texts(shadowOf(m).getViewFor(id)).values)
            // The open career: straight to the page.
            sc.onActivity { vm.fromWidget(s.slot, "match:${s.lastId}") }
            assertEquals(Screen.Match(s.lastId), vm.screen)
            sc.onActivity { vm.fromWidget(s.slot, "inbox") }; assertEquals(Screen.Inbox, vm.screen)
            sc.onActivity { vm.fromWidget("another", "match:${s.lastId}") }; assertEquals("another career is not opened over this one", Screen.Inbox, vm.screen)
        }
        // The game is closed.
        (app as dev.uem.em.App).viewModelStore.clear()
        val sc = ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).putExtra(CareerWidget.SLOT, s.slot).putExtra(CareerWidget.PAGE, "match:${s.nextId}"))
        lateinit var vm: GameVm
        settle("opened") { var r = false; sc.onActivity { a -> vm = MainActivity.gameVm(a.application); r = vm.world != null && vm.busy == null }; r }
        assertEquals(Screen.Match(s.nextId), vm.screen); assertEquals(s.slot, vm.slot)
        sc.close()
    }
}
