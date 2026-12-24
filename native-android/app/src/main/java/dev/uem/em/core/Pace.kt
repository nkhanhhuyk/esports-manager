package dev.uem.em.core

/**
 * Paces a long piece of work on the app's main thread that is written as a sequence of parts: [due] once the running part has
 * taken its share (half a frame at 60 a second). The work pauses there, so frames and taps get in between.
 */
class Pace(private val ns: Long = PART_NS) {
    private var from = System.nanoTime()

    fun due() = System.nanoTime() - from > ns

    /** The next part begins. */
    fun go() { from = System.nanoTime() }

    companion object { const val PART_NS = 8_000_000L }
}

/** All the parts in a row (whoever needs no pauses: tests, tools, saves being brought up to date). */
fun Sequence<Unit>.runAll() { for (part in this) Unit }
