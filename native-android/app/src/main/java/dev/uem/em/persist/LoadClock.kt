package dev.uem.em.persist

/**
 * How long each step of opening a career takes, for the performance log and the tests: opening one was the slowest thing left in the
 * app (the owner, 30 Dec 2026), and nothing said where the time went on a phone.
 */
object LoadClock {
    private var from = 0L
    private var last = 0L
    private val marks = ArrayList<Pair<String, Long>>()
    /** The last career opened: "total 2140 ms: read 1200; names 310; …". */
    @Volatile var text = ""; private set
    @Volatile var total = 0L; private set

    @Synchronized fun start() { from = System.nanoTime(); last = from; marks.clear() }
    /** The step that ends now. */
    @Synchronized fun mark(step: String) {
        if (from == 0L) return
        val now = System.nanoTime(); marks.add(step to (now - last) / 1_000_000); last = now
    }
    /** The career is on the screen (or could not be opened). */
    @Synchronized fun stop(): Boolean {
        if (from == 0L) return false
        total = (System.nanoTime() - from) / 1_000_000; from = 0L
        text = "total $total ms: " + marks.joinToString("; ") { "${it.first} ${it.second}" }
        return true
    }
}
