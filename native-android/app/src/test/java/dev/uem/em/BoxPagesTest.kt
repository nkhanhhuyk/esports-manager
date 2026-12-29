package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxRetention
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.Replay
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.DataInputStream
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * The pages old box scores are kept in: written in parts side by side (one file, as before), changed record by record, and at a
 * season's end only those opened that can hold an old 2D replay. (Going through all of a season's pages for replays that were
 * not there held a phone's screen for nine seconds.)
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class BoxPagesTest {
    private fun record(id: Int, day: Int, replay: Boolean = false) = MatchRecord(id, day, List(2) { g ->
        GameRecord(0, 1500 + g + id % 7, "", lines = List(10) { Line(it, it / 5, "duelist", s = DoubleArray(12) { k -> ((id * 31 + it * 7 + k) % 40).toDouble() }) },
            replay = if (replay) Replay(ev = IntArray(60) { it * id }) else null)
    })
    private fun bytes(r: MatchRecord) = ProtoBuf.encodeToByteArray(MatchRecord.serializer(), r)
    private fun folder(name: String) = File("build/$name").apply { deleteRecursively(); mkdirs() }

    @Test
    fun aPageInPartsReadsBackTheSame() {
        val store = SaveStore(folder("box-pages-a")); val pages = store.pages()
        for ((page, n) in listOf(1, 47, 48, 49, 96, 97, 400, 1100).withIndex()) {
            val list = List(n) { record(it, 9000 + page) }
            pages.write("p", page, list)
            val back = pages.read("p", page)!!
            assertEquals(n, back.size)
            for (i in 0 until n) assertArrayEquals("record $i of $n", bytes(list[i]), bytes(back[i]))
            // One stream for a reader that knows nothing of parts (an older version of the app).
            DataInputStream(GZIPInputStream(File(store.pagesDir("p"), "$page.bin").inputStream())).use { inp ->
                val head = ByteArray(8).also { inp.readFully(it) }
                assertEquals("UEMPAGE2", String(head)); assertEquals(n, inp.readInt())
                for (i in 0 until n) { val b = ByteArray(inp.readInt()); inp.readFully(b); assertArrayEquals(bytes(list[i]), b) }
                assertEquals("nothing after the last record", -1, inp.read())
            }
        }
        assertTrue("no temporary files left", store.pagesDir("p").listFiles()!!.none { it.name.endsWith(".tmp") })
    }

    @Test fun reportsSkipOtherSeriesAcrossCompressedParts() {
        val pages = SaveStore(folder("box-report-select")).pages()
        val rows = List(151) { record(16300 + it, 9000, it % 3 == 0) }
        pages.write("test", 8, rows)
        val wanted = setOf(16300, 16348, 16384, 16450, 17000)
        val seen = ArrayList<MatchRecord>()
        pages.visit("test", 8, wanted) { seen.add(it) }
        assertEquals(wanted.minus(17000).toList(), seen.map { it.fixtureId })
        for (r in seen) assertArrayEquals(bytes(rows[r.fixtureId - 16300]), bytes(r))
        assertEquals(151, pages.read("test", 8)!!.size)
    }

    @Test
    fun editingAPageMatchesReadingAndWritingIt() {
        val store = SaveStore(folder("box-pages-b")); val files = store.pages()
        // The same through the interface's own way: the whole page read, changed and written.
        val memory = HashMap<Int, List<ByteArray>>()
        val plain = object : BoxStore.PageStore {
            override fun write(saveName: String, page: Int, records: List<MatchRecord>) { if (records.isEmpty()) memory.remove(page) else memory[page] = records.map(::bytes) }
            override fun read(saveName: String, page: Int) = memory[page]?.map { ProtoBuf.decodeFromByteArray(MatchRecord.serializer(), it) }
        }
        for (s in listOf(files, plain)) {
            for (p in 1..4) s.write("p", p, List(130) { record(it, 9000, replay = p != 1 && it % 13 == p) })
            fun e(p: Int, keep: (MatchRecord) -> Boolean, change: (MatchRecord) -> Int) = s.edit("p", p, keep, change)!!.let { listOf(it.left, it.removed, it.games) }
            assertEquals("no replays, nothing to do", listOf(130, 0, 0), e(1, { true }, BoxStore::bare))
            assertEquals("ten series of two games had one", listOf(130, 0, 20), e(2, { true }, BoxStore::bare))
            assertEquals(listOf(65, 65, 10), e(3, { it.fixtureId % 2 == 0 }, BoxStore::bare))
            assertEquals(listOf(0, 130, 0), e(4, { false }, BoxStore::bare))
            assertEquals(null, s.edit("p", 9, { true }, BoxStore::bare))
        }
        for (p in 1..4) {
            val a = files.read("p", p); val b = plain.read("p", p)
            assertEquals("page $p", b?.size, a?.size)
            if (a != null && b != null) for (i in a.indices) assertArrayEquals(bytes(b[i]), bytes(a[i]))
        }
        assertTrue(files.read("p", 2)!!.all { r -> r.games.all { it.replay == null } })
    }

    /** Pages as a career has them: 1 and 2 from a version that noted no replays (2 holds one), 3 to 5 from this one (4 holds one). */
    private fun career(name: String, store: SaveStore): World {
        TestData.init()
        BoxStore.clear(); BoxStore.store = store.pages()
        val w = WorldGen.create(TestData.source, name, "Pages", Dates.day(2026, 11, 21), titles = listOf("valorant"))
        val c = w.comps.first { it.tier == CompTier.LEAGUE && it.season == w.season && w.leagues[it.leagueId].tier == 1 && !w.leagues[it.leagueId].academy }
        val teams = w.leagues[c.leagueId].teamIds
        for (week in 1..5) {
            repeat(60) { k ->
                val f = Fixture(w.fixtures.size, c.id, 0, "valorant", w.day, teams[0], teams[1], 3, done = true, winner = teams[0], scoreA = 2)
                w.fixtures.add(f)
                BoxStore.put(w, record(f.id, w.day, replay = (week == 2 || week == 4) && k == 7))
            }
            w.day += 7
            BoxStore.pageOut(w)
            if (week == 2) { w.replaySince = 0; w.replayPages.clear() }
        }
        assertEquals(5, w.boxPage)
        assertEquals("this version's first page", 3, w.replaySince)
        assertEquals(listOf(4), w.replayPages.toList())
        return w
    }

    @Test
    fun aSeasonsEndOpensOnlyPagesThatCanHoldAReplay() {
        val store = SaveStore(folder("box-pages-c"))
        try {
            val w = career("box-pages-c", store)
            val files = store.pages(); val opened = ArrayList<Int>(); val deleted = ArrayList<Int>()
            BoxStore.store = object : BoxStore.PageStore by files {
                override fun read(saveName: String, page: Int): List<MatchRecord>? { opened.add(page); return files.read(saveName, page) }
                override fun edit(saveName: String, page: Int, keep: (MatchRecord) -> Boolean, change: (MatchRecord) -> Int): BoxStore.Edited? { opened.add(page); return files.edit(saveName, page, keep, change) }
                override fun delete(saveName: String, page: Int) { deleted.add(page); files.delete(saveName, page) }
            }
            // The save keeps what is known about the pages.
            store.save("c", w); store.load("c").let { assertEquals(3, it.replaySince); assertEquals(listOf(4), it.replayPages.toList()) }
            w.season++
            val r = BoxRetention.apply(w)
            assertEquals("old pages are looked through, of the new ones only the one with a replay", listOf(1, 2, 4), opened)
            assertEquals(listOf(0, 2, 0, 4), listOf(r.deleted, r.pagesRewritten, r.pagesRemoved, r.replaysCleared))
            assertEquals(5, w.replayPrunedPage); assertTrue(w.replayPages.isEmpty())
            for (f in w.fixtures) if (f.done) { val x = BoxStore.get(w, f.id); assertNotNull("box score of ${f.id}", x); assertTrue(x!!.games.size == 2 && x.games.all { it.replay == null && it.lines.size == 10 }) }
            opened.clear()
            BoxRetention.apply(w)
            assertEquals("nothing is opened twice", emptyList<Int>(), opened)
            // A setting that drops the league's games: whole pages go without being read.
            w.boxKeep["league"] = 0
            val gone = BoxRetention.apply(w)
            assertEquals(300, gone.deleted); assertEquals(5, gone.pagesRemoved)
            assertEquals(emptyList<Int>(), opened); assertEquals(listOf(1, 2, 3, 4, 5), deleted)
            assertTrue(w.fixtures.filter { it.done }.all { it.page == BoxRetention.DELETED && it.scoreA == 2 })
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    @Test
    fun aDamagedPageStaysAsItIsAndTheOthersAreDone() {
        val store = SaveStore(folder("box-pages-d"))
        try {
            val w = career("box-pages-d", store)
            val bad = File(store.pagesDir(w.pagesName()), "2.bin").apply { writeBytes(readBytes().copyOf(300)) }
            val before = bad.readBytes()
            w.season++
            try { BoxRetention.apply(w); fail("the damage is reported") } catch (_: java.io.IOException) {}
            assertArrayEquals(before, bad.readBytes())
            assertEquals("looked at again next time", 1, w.replayPrunedPage)
            assertEquals(listOf(4), w.replayPages.toList())
            assertTrue(store.pages().read(w.pagesName(), 4)!!.all { r -> r.games.all { it.replay == null } })
            // The season's end goes on without it.
            val plan = BoxRetention.plan(w); BoxRetention.edit(w, plan); BoxRetention.settle(w, plan)
            assertEquals(setOf(2), plan.failed.keys)
            assertTrue(w.fixtures.filter { it.done }.all { it.page > 0 })
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    @Test
    fun removingEveryReplayFindsThemAll() {
        val store = SaveStore(folder("box-pages-e"))
        try {
            val w = career("box-pages-e", store)
            val fresh = Fixture(w.fixtures.size, w.fixtures.last().compId, 0, "valorant", w.day, w.fixtures.last().a, w.fixtures.last().b, 3, done = true, winner = w.fixtures.last().a, scoreA = 2)
            w.fixtures.add(fresh); BoxStore.put(w, record(fresh.id, w.day, replay = true))
            assertEquals("two games in memory, two on each of two pages", 6, BoxStore.stripAllReplays(w))
            assertEquals(0, BoxStore.stripAllReplays(w))
            for (p in 1..5) assertTrue(store.pages().read(w.pagesName(), p)!!.all { r -> r.games.all { it.replay == null } })
        } finally { BoxStore.store = null; BoxStore.clear() }
    }
}
