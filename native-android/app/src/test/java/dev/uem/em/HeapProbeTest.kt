package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.persist.SaveStore
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_HEAP=<save dir>`, `UEM_HEAP_SLOT`): what a loaded career keeps in memory. Prints the live heap, the
 * largest classes, then the memory each part of the world holds, found by emptying the parts one after the other
 * (nested lists of players, fixtures, competitions and teams first, then the world's own lists) and measuring the
 * heap after a full collection each time.
 */
class HeapProbeTest {
    private fun live(): Long {
        repeat(4) { System.gc(); Thread.sleep(150) }
        val rt = Runtime.getRuntime()
        return rt.totalMemory() - rt.freeMemory()
    }

    /** The JVM's class histogram (through reflection: the Android test classpath has no java.lang.management). */
    private fun histogram(top: Int): String = runCatching {
        val mf = Class.forName("java.lang.management.ManagementFactory")
        val server = mf.getMethod("getPlatformMBeanServer").invoke(null)
        val on = Class.forName("javax.management.ObjectName").getConstructor(String::class.java).newInstance("com.sun.management:type=DiagnosticCommand")
        val invoke = Class.forName("javax.management.MBeanServer").getMethod("invoke", Class.forName("javax.management.ObjectName"), String::class.java, Array<Any>::class.java, Array<String>::class.java)
        val text = invoke.invoke(server, on, "gcClassHistogram", arrayOf<Any?>(null), arrayOf(Array<String>::class.java.name)) as String
        text.lines().take(top + 3).joinToString("\n")
    }.getOrElse { "histogram unavailable: $it" }

    /** Empty every collection field of the objects (one field at a time across all of them), measuring each. */
    private fun clearFields(label: String, items: List<Any>, sb: StringBuilder) {
        if (items.isEmpty()) return
        val fields = generateSequence(items[0].javaClass as Class<*>?) { it.superclass }.flatMap { it.declaredFields.asSequence() }
            .filter { java.util.Collection::class.java.isAssignableFrom(it.type) || java.util.Map::class.java.isAssignableFrom(it.type) || it.type.isArray }
            .toList()
        var before = live()
        val rows = ArrayList<Pair<String, Long>>()
        for (f in fields) {
            f.isAccessible = true
            for (o in items) {
                val v = f.get(o) ?: continue
                when (v) {
                    is MutableCollection<*> -> runCatching { v.clear() }
                    is MutableMap<*, *> -> runCatching { v.clear() }
                    else -> if (f.type.isArray && !java.lang.reflect.Modifier.isFinal(f.modifiers)) runCatching { f.set(o, java.lang.reflect.Array.newInstance(f.type.componentType, 0)) }
                        else if (f.type.isArray) runCatching { f.set(o, java.lang.reflect.Array.newInstance(f.type.componentType, 0)) }
                }
            }
            val after = live()
            rows.add(f.name to (before - after))
            before = after
        }
        sb.appendLine("$label (${items.size}):")
        for ((n, b) in rows.sortedByDescending { it.second }.take(14)) if (b > 512 * 1024) sb.appendLine("  %-28s %7.1f MB".format(n, b / 1048576.0))
    }

    @Test
    fun heap() {
        val dir = System.getenv("UEM_HEAP"); Assume.assumeTrue(dir != null)
        TestData.init()
        val store = SaveStore(File(dir!!)); BoxStore.clear(); BoxStore.store = store.pages()
        val base = live()
        val w = store.load(System.getenv("UEM_HEAP_SLOT") ?: "slot1")
        val loaded = live()
        val sb = StringBuilder("world ${dev.uem.em.core.Dates.format(w.day)}: ${w.titles.size} games, ${w.players.size} players, ${w.teams.size} teams, ${w.fixtures.size} fixtures, ${w.comps.size} events, ${w.news.size} news, ${w.transfers.size} transfers\n")
        sb.appendLine("heap before load %.0f MB, after load %.0f MB → the world holds about %.0f MB".format(base / 1048576.0, loaded / 1048576.0, (loaded - base) / 1048576.0))
        sb.appendLine(histogram(30))
        if (System.getenv("UEM_HEAP_FIELDS") == "0") { println(sb); File("build/heap-probe.txt").writeText(sb.toString()); return }
        // Retired players first (what a career's retired players hold), then everyone else.
        sb.appendLine("retired players: ${w.players.count { it.retired }}, season lines ${w.players.sumOf { it.stats.size }} (retired ${w.players.filter { it.retired }.sumOf { it.stats.size }}), event stat rows ${w.comps.sumOf { it.pstats.size }}, stage stat rows ${w.comps.sumOf { it.stageStats.size }}")
        clearFields("retired player fields", w.players.filter { it.retired }, sb)
        clearFields("player fields", w.players, sb)
        clearFields("fixture fields", w.fixtures, sb)
        clearFields("competition fields", w.comps, sb)
        clearFields("team fields", w.teams, sb)
        clearFields("org fields", w.orgs, sb)
        clearFields("staff fields", w.staff, sb)
        clearFields("world fields", listOf(w), sb)
        sb.appendLine("left after emptying everything: %.0f MB".format((live() - base) / 1048576.0))
        println(sb); File("build/heap-probe.txt").writeText(sb.toString())
    }
}
