package dev.uem.em

import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.titles.Catalogue
import java.io.File

/** Test data source: the repository's real-data snapshot and the native assets. */
object TestData {
    private val roots = listOf(File("../../src/data/real"), File("src/main/assets"))
    val source = DataSource { name -> roots.map { File(it, name) }.first { it.exists() }.readText() }

    /**
     * A test world's seed: the test's own, plus `UEM_SEED_SALT` when set (run a statistics test on other worlds to tell
     * a result of the engine from one of the particular world it was measured on).
     */
    fun seed(base: String) = base + (System.getenv("UEM_SEED_SALT")?.let { "|$it" } ?: "")

    /** The test class that called [init] last. */
    private var running = ""

    fun init() {
        // Classes run one after another in one process: the box scores and the save folder of an earlier class's career
        // belong to that career (the app clears them when it opens another one).
        val now = Throwable().stackTrace.lastOrNull { it.className.startsWith("dev.uem.em.") }?.className?.substringBefore('$').orEmpty()
        // (And the sheet of a hero or weapon it left open.)
        if (now != running) { running = now; dev.uem.em.game.BoxStore.clear(); dev.uem.em.game.BoxStore.store = null; dev.uem.em.ui.Sheets.open = null }
        // Tests measure simulation time on every core (the app defaults to half of them).
        dev.uem.em.game.Advance.speedMode = "full"
        GameData.init(source)
        Catalogue.init(source)
    }
}
