package dev.uem.em

import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.titles.Catalogue
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/**
 * The game's own files, read when the app starts. None of them needs another, so several are read at a time: one after the other they took
 * five times as long as the longest on a phone that had not compiled the app yet (30 Dec 2026).
 */
object StartUp {
    /** Everything the title screen and the first page of a career need. Throws what went wrong with the first file that could not be read. */
    fun load(src: DataSource) {
        val jobs = listOf<() -> Unit>(
            { dev.uem.em.sim.Abilities.init(src) },
            { Catalogue.read(src) },
            { GameData.init(src) },
            { dev.uem.em.ui.Maps.init(src) },
            { runCatching { dev.uem.em.mgmt.HistoryBook.init(src) } },
            { dev.uem.em.titles.Runes.init(src) },
            { dev.uem.em.ui.Pics.init(src) },
            { dev.uem.em.faces.FaceParts.init(src) },
            { dev.uem.em.sim.MobaMap.init(src) },
            { dev.uem.em.titles.Items.init(src) },
            { dev.uem.em.titles.Spells.init(src) },
            { dev.uem.em.ui.GameInfo.init(src) },
            { dev.uem.em.ui.ArtPool.init(src) },
        )
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceIn(2, 6)) { r -> Thread(r, "start-up").apply { isDaemon = true } }
        try {
            val running = jobs.map { j -> pool.submit(Callable { j() }) }
            for (r in running) r.get()
            // (Puts together what has just been read.)
            Catalogue.init(src)
        } catch (e: ExecutionException) { throw e.cause ?: e } finally { pool.shutdown() }
    }
}
