package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.CoachBook
import dev.uem.em.persist.SaveStore
import dev.uem.em.persist.ChunkedSave
import java.io.File
import org.junit.Assume
import org.junit.Test

/** Opt-in. Only point at a spare copy of a harness career. Records load and coach style without simulating days. */
class RecoveryProfileTest {
    @Test fun reopenAndInspect() {
        val root = System.getenv("UEM_REOPEN")
        Assume.assumeTrue(root != null)
        TestData.init()
        val store = SaveStore(File(root!!))
        BoxStore.store = store.pages()
        val rt = Runtime.getRuntime()
        fun used(): Long { System.gc(); Thread.sleep(200); return (rt.totalMemory() - rt.freeMemory()) / 1024 }
        fun measure() {
            BoxStore.clear()
            val start = System.nanoTime()
            val w = store.load(System.getenv("UEM_REOPEN_SLOT") ?: "slot1")
            val load = (System.nanoTime() - start) / 1_000_000
            val main = used()
            val coach = w.staff.filter { it.role == "head-coach" && it.teamId >= 0 }.maxBy { s -> w.fixtures.count { it.done && (it.a == s.teamId || it.b == s.teamId) } }
            val book = CoachBook.read(w, coach)
            val before = used()
            val at = System.nanoTime()
            val details = book.seasons().map { book.detail(w, it) }
            val elapsed = (System.nanoTime() - at) / 1_000_000
            val after = used()
            println("PROFILE ${w.season} ${w.players.size} players load=$load ms (${ChunkedSave.lastTimings}) heap=$main KiB, style=$elapsed ms ${details.sumOf { it.read }} series in ${details.size} seasons, delta=${after-before} KiB")
        }
        repeat(3) { used(); measure() }
        BoxStore.clear()
        BoxStore.store = null
    }
}
