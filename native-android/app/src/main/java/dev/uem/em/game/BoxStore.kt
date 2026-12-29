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
        /** A report needs only a few matches from a week. Disk stores can stream those directly. */
        fun visit(saveName: String, page: Int, ids: Set<Int>, take: (MatchRecord) -> Unit) {
            read(saveName, page)?.forEach { if (it.fixtureId in ids) take(it) }
        }
        /** Remove a page that no longer holds any box score. */
        fun delete(saveName: String, page: Int) = write(saveName, page, emptyList())
        /**
         * Go through a page record by record: those [keep] refuses go, [change] may change one in place and says in how
         * many games it did. The page is written again only when something changed. Null: no such page.
         */
        fun edit(saveName: String, page: Int, keep: (MatchRecord) -> Boolean, change: (MatchRecord) -> Int): Edited? {
            val list = read(saveName, page) ?: return null
            val left = list.filter(keep); val n = left.sumOf(change)
            if (n > 0 || left.size < list.size) { if (left.isEmpty()) delete(saveName, page) else write(saveName, page, left) }
            return Edited(left.size, list.size - left.size, n)
        }
        /** Bytes of all pages of a save (0 when unknown). */
        fun bytes(saveName: String): Long = 0
        /** A file of the save beside its pages (an amateur season, see mgmt.Yearbooks), compressed; false: this store keeps none. */
        fun putFile(saveName: String, name: String, bytes: ByteArray): Boolean = false
        fun file(saveName: String, name: String): ByteArray? = null
        fun hasFile(saveName: String, name: String): Boolean = false
    }

    // Files of careers without a store that keeps them (tests, a career that was never saved).
    private val loose = ConcurrentHashMap<String, ByteArray>()

    fun putFile(folder: String, name: String, bytes: ByteArray) { if (store?.putFile(folder, name, bytes) != true) loose["$folder/$name"] = bytes else loose.remove("$folder/$name") }
    fun file(folder: String, name: String): ByteArray? = loose["$folder/$name"] ?: store?.file(folder, name)
    fun hasFile(folder: String, name: String): Boolean = loose.containsKey("$folder/$name") || store?.hasFile(folder, name) == true

    /** What [PageStore.edit] did: records left and removed, games changed. */
    class Edited(val left: Int, val removed: Int, val games: Int)

    /** Take the 2D replays off a series' games: how many had one. */
    fun bare(r: MatchRecord): Int { var n = 0; for (g in r.games) if (g.replay != null) { g.replay = null; n++ }; return n }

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
        loose.clear()
        dev.uem.em.mgmt.Yearbooks.trim(); dev.uem.em.mgmt.AmateurBooks.trim()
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
    fun pageOut(w: World) { writePage(w)?.let { settle(w, it) } }

    /** A page that is written but not yet part of the career. */
    class NewPage(val number: Int, val records: List<MatchRecord>, val replays: Boolean)

    /**
     * The first half of [pageOut], for any thread while the world stands still: encodes, compresses and writes the
     * page (in a busy week over a second on a phone). Nothing refers to the file before [settle].
     */
    fun writePage(w: World): NewPage? {
        val s = store ?: return null
        val old = recent.values.filter { it.day <= w.day - 2 }.sortedBy { it.fixtureId }
        if (old.isEmpty()) return null
        val page = w.boxPage + 1
        s.write(w.pagesName(), page, old)
        return NewPage(page, old, old.any { r -> r.games.any { it.replay != null } })
    }

    /** The second half, on the thread that changes the world: the fixtures point to the page and its records leave the memory. */
    fun settle(w: World, p: NewPage) {
        w.boxPage = p.number
        if (w.replaySince == 0) w.replaySince = p.number
        if (p.replays) w.replayPages.add(p.number)
        for (r in p.records) {
            w.fixtures[r.fixtureId].page = p.number
            recent.remove(r.fixtureId)
        }
    }

    /** Can this page hold a 2D replay? Pages written since 24 Dec 2026 say so; older ones have to be looked through. */
    fun mayHoldReplay(w: World, page: Int) = page > w.replayPrunedPage && (w.replaySince == 0 || page < w.replaySince || page in w.replayPages)

    /** How many records wait in memory for their page, and how many of the pages read lately are kept (for a crash report). */
    internal fun waiting(): Int = recent.size
    internal fun decoded(): Int = synchronized(pageCache) { var n = 0; for (p in pageCache.values) n += p.records.size; n }

    /** Records not yet paged (saved with the world so nothing is lost). */
    fun unpaged(): List<MatchRecord> = recent.values.sortedBy { it.fixtureId }
    fun restore(records: List<MatchRecord>) { for (r in records) recent[r.fixtureId] = r }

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
        for (r in recent.values) n += bare(r)
        val s = store ?: return n
        for (page in 1..w.boxPage) {
            if (page % 20 == 0) progress(page, w.boxPage)
            if (!mayHoldReplay(w, page)) continue
            val games = s.edit(w.pagesName(), page, { true }, ::bare)?.games ?: 0
            if (games == 0) continue
            forget(page)
            n += games
        }
        w.replayPrunedPage = maxOf(w.replayPrunedPage, w.boxPage)
        w.replayPages.clear()
        return n
    }

    /** Drop cached copies of a page (after it was rewritten). */
    fun forget(page: Int) { synchronized(pageCache) { revision++; pageCache.remove(page) } }

    /** Composition may read memory. A cache miss must be resolved on a worker. */
    fun cached(w: World, fixtureId: Int): MatchRecord? = lookup(w, fixtureId, false)

    fun get(w: World, fixtureId: Int): MatchRecord? = lookup(w, fixtureId, true)

    /** Worker only. Visit the requested series once, without filling the interactive page cache. */
    internal fun visit(w: World, ids: Collection<Int>, take: (MatchRecord) -> Unit) {
        val pages = LinkedHashMap<Int, MutableSet<Int>>()
        for (id in ids.distinct()) {
            val f = w.fixtures.getOrNull(id)
            val record = cached(w, id)
            if (record != null) take(record)
            else if (w.book == null && f != null && f.page >= 0) pages.getOrPut(f.page) { HashSet() }.add(id)
        }
        for ((page, wanted) in pages) {
            store?.visit(w.pagesName(), page, wanted) { r ->
                if (r.fixtureId in wanted && belongs(w.fixtures[r.fixtureId], r)) take(r)
            }
        }
    }

    private fun lookup(w: World, fixtureId: Int, allowRead: Boolean): MatchRecord? {
        w.book?.let { return it.records[fixtureId] }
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
            // Little memory left: only the page asked for stays decoded.
            if (Caches.tight()) synchronized(pageCache) { pageCache.clear() }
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
