package dev.uem.em.ui

import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ActivityScenario
import dev.uem.em.MainActivity
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.security.MessageDigest

/**
 * The real app's saves while it simulates:
 * - a run across the end of a season saves once at the season's end and once when it stops, nothing in between
 *   (a save writes the whole career, so long runs no longer save every few weeks);
 * - a run stays bound to the career it started on: opening another career while it runs stops it, saves it to its
 *   own file, then opens the other one, whose file is left exactly as it was (the run once saved into it).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SaveBindingTest {
    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun savesAtSeasonEndAndIntoItsOwnFile() {
        val sc = ActivityScenario.launch(MainActivity::class.java)
        try { run(sc) } finally { sc.close() }
    }

    private fun run(sc: ActivityScenario<MainActivity>) {
        lateinit var vm: GameVm
        var guard = 0
        while (guard++ < 600) { ShadowLooper.idleMainLooper(); Thread.sleep(20); var r = false; sc.onActivity { a -> vm = MainActivity.gameVm(a.application); r = vm.ready }; if (r) break }
        fun runUntil(limitMs: Long, done: () -> Boolean) {
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < limitMs) {
                ShadowLooper.idleMainLooper(); Thread.sleep(15)
                var ok = false; sc.onActivity { ok = done() }
                if (ok) return
            }
        }
        // Career B, on disk only (written before career A has any box scores in memory). One game each, to keep the
        // test short.
        val b = WorldGen.create(vm.src, "binding-b", "B", Dates.day(2026, 11, 20), titles = listOf("lol"))
        b.pagesKey = vm.store.newPagesKey("careerB", b)
        vm.store.save("careerB", b)
        BoxStore.clear()
        var savesDir: java.io.File? = null
        sc.onActivity { savesDir = java.io.File(vm.getApplication<android.app.Application>().filesDir, "saves") }
        val fileB = java.io.File(savesDir!!, "careerB.uem")
        assertTrue("career B was written", fileB.exists())
        fun digest(f: java.io.File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val bBefore = digest(fileB)
        val bDay = b.day

        // Career A, open in the app (its file is the default "career"), played up to two days before its season's end
        // first (a career started in November is already in the next season).
        val a = WorldGen.create(vm.src, "binding-a", "A", Dates.day(2026, 11, 20), titles = listOf("lol"))
        Advance.run(a, Season.endDay(a.season) - 2 - a.day)
        a.userOrg = a.teams.first { it.titleId == "lol" && it.leagueId >= 0 && it.parentId < 0 }.orgId
        BoxStore.clear()
        val start = a.day
        sc.onActivity { vm.setWorldForTest(a); vm.tab(Screen.Home) }
        repeat(10) { ShadowLooper.idleMainLooper(); Thread.sleep(20) }
        val saves = java.util.Collections.synchronizedList(ArrayList<Triple<String, Int, Int>>())
        vm.savedForTest = { slot, season, day -> saves.add(Triple(slot, season, day)) }

        // A month from two days before the season's end: saved at the season's end and when it stops, only.
        val season0 = a.season
        sc.onActivity { vm.advance(GameVm.Span.MONTH) }
        runUntil(600_000) { vm.sim == null && vm.busy == null }
        assertEquals("a month later", start + 30, a.day)
        assertTrue("the run crossed into the next season (${a.season})", a.season == season0 + 1)
        println("saves during the month: $saves")
        assertEquals("two saves: the season's end and the run's end ($saves)", 2, saves.size)
        assertTrue("every save went into career A's file", saves.all { it.first == "career" })
        assertEquals("the first save as the new season began", season0 + 1, saves[0].second)
        assertTrue("the first save at the season's change (day ${Dates.format(saves[0].third)})", saves[0].third < start + 30)
        assertEquals("the last save at the run's end", start + 30, saves[1].third)

        // Opening career B while A simulates: A stops and is saved to its own file, then B opens; B's file is untouched.
        saves.clear()
        val d1 = a.day
        val opener = Thread {
            val t0 = System.currentTimeMillis()
            while (a.day < d1 + 3 && System.currentTimeMillis() - t0 < 300_000) Thread.sleep(5)
            Handler(Looper.getMainLooper()).post { vm.load("careerB") }
        }
        opener.start()
        sc.onActivity { vm.advance(GameVm.Span.MONTH) }
        var opened: World? = null
        runUntil(600_000) { val w = vm.world; if (w != null && w !== a && vm.busy == null && vm.sim == null) { opened = w; true } else false }
        opener.join()
        val stoppedAt = a.day
        println("saves while opening B: $saves (A stopped on ${Dates.format(stoppedAt)})")
        assertTrue("A stopped before the month was over", stoppedAt in d1 + 3 until d1 + 30)
        assertTrue("career B is open", opened != null)
        assertNotSame(a, opened)
        assertEquals("B opened as it was saved", bDay, opened!!.day)
        assertEquals("the app now saves into B's file", "careerB", vm.slot)
        assertTrue("A's run saved once, into A's file ($saves)", saves.size == 1 && saves[0].first == "career" && saves[0].third == stoppedAt)
        assertEquals("B's file is exactly as it was", bBefore, digest(fileB))
        val metaA = vm.store.list().first { it.slot == "career" }
        assertEquals("A's file holds the day A stopped on", stoppedAt, metaA.day)
        vm.savedForTest = null

        // A failed final write must not be replaced by the success message from advanceTo.
        val blocked = java.io.File(savesDir, "careerB.tmp")
        assertTrue(blocked.mkdir())
        sc.onActivity { vm.advanceTo(bDay + 1) }
        runUntil(120_000) { vm.sim == null }
        sc.onActivity {
            assertTrue("Save failure visible: ${vm.toast}", vm.toast?.startsWith("Save failed") == true)
            assertTrue(vm.unsaved)
        }
        assertEquals(bBefore, digest(fileB))
        if (blocked.exists()) assertTrue(blocked.delete())

        // Fail inside nextBatch after the date advances. Neither the run nor background save may write.
        sc.onActivity {
            vm.tab(Screen.Start)
            opened!!.schedule[opened!!.day + 1] = mutableListOf(Int.MAX_VALUE)
            vm.advanceTo(opened!!.day + 1)
        }
        runUntil(120_000) { vm.sim == null }
        sc.onActivity {
            assertTrue("Simulation failure visible: ${vm.toast}", vm.toast?.contains("Reload the last save") == true)
            vm.save(silent = true)
        }
        assertEquals(bBefore, digest(fileB))
        sc.onActivity { vm.load("careerB") }
        runUntil(120_000) { vm.busy == null }
        sc.onActivity { assertEquals(bDay, vm.world?.day) }
    }
}
