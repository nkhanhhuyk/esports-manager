package dev.uem.v3

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VaultTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    @Test fun slotsAndHistorySurviveRestart() {
        val vault = Vault(context)
        val w = Universe(vault.geography(), "season", 2030)
        val a = vault.create(w, 4)
        val b = vault.create(w, 16)
        var s = vault.edit(a, Sport.WIRE, Orders(Plan.CONTROL).swap(5, 7))
        assertThrows(IllegalStateException::class.java) { vault.edit(a, Sport.TIDE, Orders()) }
        repeat(15) { s = vault.continueCareer(s) }
        assertEquals(2031, s.state.year)
        vault.close()
        Vault(context).use { db ->
            assertEquals(2, db.slots().size)
            assertEquals(b.state, db.open(b.id).state)
            val resumed = db.open(a.id)
            assertEquals(s.state, resumed.state)
            assertEquals(s.last, resumed.last)
            for (g in Sport.entries) {
                val scores = db.history(s.id, g, 2030, 4)
                assertTrue(scores.size >= 6)
                assertTrue(db.history(s.id, g, 2031, 4).isEmpty())
                scores.forEach { Engine.replay(resumed.world, it) }
            }
            println("Database bytes after one season and a second fresh slot: " +
                context.getDatabasePath(db.databaseName).length())
            db.readableDatabase.rawQuery("SELECT count(*) FROM games", null).use {
                it.moveToFirst(); assertEquals(6498, it.getInt(0))
            }
        }
    }

    @Test fun anAbortedWeekRollsBackAllWrites() {
        Vault(context).use { db ->
            val s = db.create(Universe(db.geography(), "rollback", 2026), 0)
            db.writableDatabase.execSQL("""CREATE TRIGGER fail BEFORE INSERT ON games WHEN NEW.sport=1
                BEGIN SELECT RAISE(ABORT, 'simulated interruption'); END""")
            assertThrows(SQLiteException::class.java) { db.continueCareer(s) }
            assertEquals(s.state, db.open(s.id).state)
            assertTrue(db.history(s.id, Sport.TIDE, 2026, 0).isEmpty())
            assertTrue(db.readableDatabase.isDatabaseIntegrityOk)
        }
    }

    @Test fun watchWeekCommitsExactlyOnceAndStartsTheRequestedGame() {
        val vm = Manager(ApplicationProvider.getApplicationContext())
        fun idle() {
            val deadline = System.nanoTime() + 20_000_000_000L
            while (vm.busy && System.nanoTime() < deadline) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(5)
            }
            assertFalse(vm.busy)
            assertNull(vm.error)
        }
        idle()
        vm.generate("broadcast",2027)
        idle()
        vm.create(vm.preview!!,0)
        idle()
        val original=vm.session!!
        vm.watchWeek(original,Sport.WIRE)
        vm.watchWeek(original,Sport.WIRE)
        idle()
        assertEquals(1,vm.session!!.state.week)
        assertEquals(Sport.WIRE,vm.match!!.score.fixture.game)
        assertTrue(vm.autoplay)
        assertEquals(vm.session!!.last[1],vm.match!!.score)
        vm.closeShow()
        assertNull(vm.book)
        assertNull(vm.match)
        vm.open(original.id)
        idle()
        assertEquals(1,vm.session!!.state.week)
    }
}
