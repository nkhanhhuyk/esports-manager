package dev.uem.em.game

import dev.uem.em.model.MatchRecord
import dev.uem.em.model.World
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-game box scores live outside the world save: recent ones in memory, older ones in weekly
 * compressed pages on disk (written by the app's [PageStore]), loaded when a match report opens.
 */
object BoxStore {
    interface PageStore {
        fun write(saveName: String, page: Int, records: List<MatchRecord>)
        fun read(saveName: String, page: Int): List<MatchRecord>?
        /** Remove a page that no longer holds any box score. */
        fun delete(saveName: String, page: Int) = write(saveName, page, emptyList())
        /** Bytes of all pages of a save (0 when unknown). */
        fun bytes(saveName: String): Long = 0
    }

    @Volatile var store: PageStore? = null
    private val recent = ConcurrentHashMap<Int, MatchRecord>()
    private class Page(val folder: String, val records: List<MatchRecord>)
    private val pageCache = object : LinkedHashMap<Int, Page>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Page>?) = size > 4
    }
    // A delayed read must not put an old page back after a career switch or a retention change.
    private var revision = 0L

    fun clear() {
        recent.clear()
        trimPages()
    }

    /** Reclaim decoded disk pages only. Recent records may have no other copy. */
    internal fun trimPages() {
        synchronized(pageCache) { revision++; pageCache.clear() }
    }

    fun put(w: World, r: MatchRecord) {
        recent[r.fixtureId] = r
    }

    /** Weekly: records older than two days go to a new page (when a page store is attached). */
    fun pageOut(w: World) {
        val s = store ?: return
        val old = recent.values.filter { it.day <= w.day - 2 }.sortedBy { it.fixtureId }
        if (old.isEmpty()) return
        val page = ++w.boxPage
        s.write(w.pagesName(), page, old)
        for (r in old) {
            w.fixtures[r.fixtureId].page = page
            recent.remove(r.fixtureId)
        }
    }

    /** Records not yet paged (saved with the world so nothing is lost). */
    fun unpaged(): List<MatchRecord> = recent.values.sortedBy { it.fixtureId }
    fun restore(records: List<MatchRecord>) { for (r in records) recent[r.fixtureId] = r }

    /** Strip 2D replays from pages whose matches are all older than `beforeDay` (box scores stay). */
    fun pruneReplays(w: World, beforeDay: Int) {
        val s = store ?: return
        var page = w.replayPrunedPage + 1
        while (page <= w.boxPage) {
            val list = s.read(w.pagesName(), page)
            if (list != null) {
                if (list.any { it.day >= beforeDay }) return
                if (list.any { r -> r.games.any { it.replay != null } }) {
                    for (r in list) for (g in r.games) g.replay = null
                    s.write(w.pagesName(), page, list)
                    forget(page)
                }
            }
            w.replayPrunedPage = page
            page++
        }
    }

    /** Remove the 2D replays of one series (its box score stays), wherever its record is: in memory or in a page. */
    fun stripReplays(w: World, fixtureId: Int) {
        recent[fixtureId]?.let { r -> for (g in r.games) g.replay = null; return }
        val page = w.fixtures.getOrNull(fixtureId)?.page ?: return
        if (page < 0) return
        val s = store ?: return
        val list = s.read(w.pagesName(), page) ?: return
        val r = list.firstOrNull { it.fixtureId == fixtureId } ?: return
        if (r.games.none { it.replay != null }) return
        for (g in r.games) g.replay = null
        s.write(w.pagesName(), page, list)
        forget(page)
    }

    /**
     * Remove every stored 2D replay of this career now (box scores stay): pages rewritten only where a replay was
     * found. Returns the number of games whose replay went.
     */
    fun stripAllReplays(w: World, progress: (Int, Int) -> Unit = { _, _ -> }): Int {
        var n = 0
        for (r in recent.values) for (g in r.games) if (g.replay != null) { g.replay = null; n++ }
        val s = store ?: return n
        for (page in 1..w.boxPage) {
            if (page % 20 == 0) progress(page, w.boxPage)
            val list = s.read(w.pagesName(), page) ?: continue
            var changed = 0
            for (r in list) for (g in r.games) if (g.replay != null) { g.replay = null; changed++ }
            if (changed == 0) continue
            s.write(w.pagesName(), page, list)
            forget(page)
            n += changed
        }
        w.replayPrunedPage = maxOf(w.replayPrunedPage, w.boxPage)
        return n
    }

    /** Drop cached copies of a page (after it was rewritten). */
    fun forget(page: Int) { synchronized(pageCache) { revision++; pageCache.remove(page) } }

    /** Composition may read memory. A cache miss must be resolved on a worker. */
    fun cached(w: World, fixtureId: Int): MatchRecord? = lookup(w, fixtureId, false)

    fun get(w: World, fixtureId: Int): MatchRecord? = lookup(w, fixtureId, true)

    private fun lookup(w: World, fixtureId: Int, allowRead: Boolean): MatchRecord? {
        val f = w.fixtures.getOrNull(fixtureId)
        if (f == null || f.page < 0) return recent[fixtureId]
        val page = f.page
        val folder = w.pagesName()
        val stamp: Long
        val cached = synchronized(pageCache) {
            stamp = revision
            pageCache[page]?.takeIf { it.folder == folder }?.records
        }
        val list = cached ?: run {
            if (!allowRead) return null
            val rows = store?.read(folder, page) ?: return null
            synchronized(pageCache) {
                if (stamp == revision) pageCache[page] = Page(folder, rows)
            }
            rows
        }
        return list.firstOrNull { it.fixtureId == fixtureId }?.takeIf { belongs(f, it) }
    }

    /**
     * Whether a paged record really is this fixture's: played on its day, and no side won more games than its series
     * score. Older versions let two careers of the same name share one pages folder, so a page could hold the other
     * career's record for the same fixture number; it is not shown as this one's.
     */
    fun belongs(f: dev.uem.em.model.Fixture, r: MatchRecord): Boolean {
        if (r.day != f.day) return false
        if (!f.done || r.games.isEmpty()) return true
        val a = r.games.count { it.winner == 0 }
        val b = r.games.count { it.winner == 1 }
        // A forfeit (a side without players) gives its winner the series without playing the remaining games.
        val forfeit = r.games.any { it.lines.isEmpty() }
        if (if (forfeit) a > f.scoreA || b > f.scoreB else a != f.scoreA || b != f.scoreB) return false
        // The series MVP played in it.
        return f.mvp < 0 || r.games.any { g -> g.lines.any { it.playerId == f.mvp } }
    }
}
