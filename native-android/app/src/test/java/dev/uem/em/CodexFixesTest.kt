package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Market
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.Message
import dev.uem.em.model.Offer
import dev.uem.em.persist.SaveStore
import dev.uem.em.ui.LiveMatch
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

/**
 * The problems a code review found in saves and transfers: careers sharing a box-score folder, offers addressed by
 * their place in a list that is trimmed, "Sim rest" replacing a draft under way, and backups read into memory whole.
 */
@OptIn(ExperimentalSerializationApi::class)
class CodexFixesTest {
    private val start = Dates.day(2026, 11, 21)

    @Test
    fun careersWithOneNameKeepTheirOwnBoxScores() {
        TestData.init()
        val dir = File("build/test-pages-owner").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        BoxStore.clear(); BoxStore.store = store.pages()
        try {
            // New careers get a folder of their own, whatever they are called.
            val a = WorldGen.create(TestData.source, "ownerA", "Career", start)
            val b = WorldGen.create(TestData.source, "ownerB", "Career", start)
            val ka = store.newPagesKey("Career", a)
            val kb = store.newPagesKey("Career", b)
            assertNotEquals(ka, kb)
            assertEquals("ownerA", File(store.pagesDir(ka), SaveStore.OWNER).readText())

            // Saves of older versions: two careers called "Shared" wrote into one folder named after them.
            BoxStore.clear()
            val c = WorldGen.create(TestData.source, "legacyC", "Shared", start)
            Advance.run(c, 62)
            store.save("Shared", c)
            val cPaged = c.fixtures.filter { it.done && it.page >= 0 }
            assertTrue("pages written", cPaged.isNotEmpty())
            val cOwn = cPaged.associate { f -> f.id to BoxStore.get(c, f.id)!!.games.map { it.duration } }
            BoxStore.clear()
            val d = WorldGen.create(TestData.source, "legacyD", "Shared", start)
            Advance.run(d, 62)
            store.save("Shared_2", d)
            assertEquals(c.pagesName(), d.pagesName())

            // The first career opened keeps the folder; the other gets one of its own (its pages linked in).
            val c2 = store.load("Shared")
            assertEquals("Shared", c2.pagesName())
            var own = 0; var refused = 0; var sameResult = 0
            for ((fid, durations) in cOwn) {
                val r = BoxStore.get(c2, fid)
                if (r == null) { refused++; continue }
                if (durations == r.games.map { it.duration }) { own++; continue }
                // The other career's record is only ever shown where it cannot be told apart: the same series score
                // and the same MVP (nothing else about the match is kept outside the box score).
                val f = c2.fixtures[fid]
                assertEquals(f.scoreA, r.games.count { it.winner == 0 }); assertEquals(f.scoreB, r.games.count { it.winner == 1 })
                assertTrue(r.games.any { g -> g.lines.any { it.playerId == f.mvp } })
                sameResult++
            }
            println("legacy shared folder: $own own box scores, $refused overwritten by the other career and hidden, $sameResult overwritten with the same score and MVP (shown)")
            assertTrue("the other career's records were recognised", refused > 0)
            val d2 = store.load("Shared_2")
            assertNotEquals("Shared", d2.pagesName())
            assertTrue(store.pagesDir(d2.pagesName()).listFiles { f -> f.name.endsWith(".bin") }!!.isNotEmpty())
            // The second career's own box scores (it wrote last) are all there, from its own folder now.
            val dPaged = d2.fixtures.filter { it.done && it.page >= 0 }
            assertTrue(dPaged.all { BoxStore.get(d2, it.id) != null })
            // Its pages written from now on go to its own folder only: the first career's folder is not touched.
            val shared = store.pagesDir("Shared")
            fun files() = shared.listFiles()!!.filter { it.name.endsWith(".bin") }.associate { it.name to (it.length() to it.lastModified()) }
            val before = files()
            Thread.sleep(1100)
            Advance.run(d2, 10)
            store.save("Shared_2", d2)
            assertEquals(before, files())
            assertTrue(d2.boxPage > 0 && File(store.pagesDir(d2.pagesName()), "${d2.boxPage}.bin").exists())
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    @Test
    fun pagesFromOlderVersionsStillRead() {
        TestData.init()
        val dir = File("build/test-pages-format").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        BoxStore.clear(); BoxStore.store = store.pages()
        try {
            val w = WorldGen.create(TestData.source, "pagefmt", "Pages", start)
            Advance.run(w, 62)
            store.save("Pages", w)
            val f = w.fixtures.first { it.done && it.page >= 0 }
            val recs = store.pages().read(w.pagesName(), f.page)!!
            // The same page as an older version wrote it: one protobuf list, gzip-compressed.
            val old = File(store.pagesDir(w.pagesName()), "${f.page}.bin")
            old.outputStream().use { o -> GZIPOutputStream(o).use { it.write(ProtoBuf.encodeToByteArray(ListSerializer(MatchRecord.serializer()), recs)) } }
            val back = store.pages().read(w.pagesName(), f.page)!!
            assertEquals(recs.map { it.fixtureId }, back.map { it.fixtureId })
            assertEquals(recs.flatMap { r -> r.games.map { it.duration } }, back.flatMap { r -> r.games.map { it.duration } })
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    @Test
    fun backupsStreamAndCarryEveryFile() {
        TestData.init()
        val dir = File("build/test-export-stream").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        BoxStore.clear(); BoxStore.store = store.pages()
        try {
            val w = WorldGen.create(TestData.source, "stream", "Streamed", start)
            w.pagesKey = store.newPagesKey("Streamed", w)
            Advance.run(w, 62)
            store.save("Streamed", w, "Streamed")
            // A season archive in a sub-folder travels with the box scores.
            val arch = File(store.pagesDir(w.pagesName()), "arch/season-2026.bin").also { it.parentFile.mkdirs(); it.writeBytes(ByteArray(5000) { k -> (k * 7).toByte() }) }
            val bytes = ByteArrayOutputStream().also { store.export("Streamed", it) }.toByteArray()
            val r = store.import(ByteArrayInputStream(bytes))
            assertTrue(r.renamed)
            val back = store.load(r.slot)
            assertEquals(r.name, back.name)
            assertEquals(w.day, back.day)
            assertEquals(w.players.size, back.players.size)
            assertEquals(w.fixtures.count { it.done }, back.fixtures.count { it.done })
            assertNotEquals(w.pagesName(), back.pagesName())
            assertTrue(arch.readBytes().contentEquals(File(store.pagesDir(back.pagesName()), "arch/season-2026.bin").readBytes()))
            val paged = back.fixtures.first { it.done && it.page >= 0 }
            assertNotNull(BoxStore.get(back, paged.id))
            // A damaged archive is refused and leaves nothing behind.
            val before = dir.list()!!.sorted()
            val bad = bytes.copyOf().also { it[it.size / 3] = (it[it.size / 3] + 1).toByte() }
            assertTrue(runCatching { store.import(ByteArrayInputStream(bad)) }.isFailure)
            assertEquals(before, dir.list()!!.sorted())
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    @Test
    fun offersAreFoundByIdNotByPlace() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "offers", "Offers", start)
        // An older save: ids were places in the list, so after a trim two offers could share one.
        w.offers.add(Offer(0, 10, 1, 2, 3, "bid", 100.0, 0.0, 2, "done"))
        w.offers.add(Offer(1, 20, 4, 5, 6, "bid", 200.0, 0.0, 2, "pending", 25))
        w.offers.add(Offer(1, 30, 7, 8, 9, "bid", 300.0, 0.0, 2, "pending", 35))
        val older = Message(20, "Club", "Offer", "", offerId = 1)
        val newer = Message(30, "Club", "Offer", "", offerId = 1)
        assertEquals(200.0, Market.offerOf(w, older)!!.fee, 0.0)
        assertEquals(300.0, Market.offerOf(w, newer)!!.fee, 0.0)
        // New offers continue after the highest id in the offers and the inbox, one apart.
        w.inbox.add(Message(31, "Club", "Offer", "", offerId = 40))
        val id = Market.newOfferId(w)
        assertEquals(41, id)
        assertEquals(42, Market.newOfferId(w))
        // An offer no longer in the list cannot be answered.
        val gone = w.offers[1]
        w.offers.remove(gone)
        assertFalse(Market.answerBid(w, gone, true).ok)
        // A month of a real career: every offer's id is its own.
        w.offers.clear(); w.nextBidId = 0
        Advance.run(w, 40)
        assertEquals(w.offers.size, w.offers.map { it.id }.distinct().size)
        for (m in w.inbox) if (m.offerId >= 0) Market.offerOf(w, m)?.let { assertEquals(m.offerId, it.id) }
    }

    @Test
    fun simRestKeepsTheDraftSoFar() {
        TestData.init()
        BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("simrest"), "Sim rest", start)
        // To the first days of the leagues (the season's fixtures are drawn when it starts).
        fun next() = w.fixtures.filter { !it.done && it.day > w.day && w.teams[it.a].titleId == "lol" && w.teams[it.a].leagueId >= 0 && w.teams[it.a].parentId < 0 }.minByOrNull { it.day }
        var guard = 0
        while (next() == null && guard++ < 90) Advance.run(w, 1)
        val f = next()!!
        w.userOrg = w.teams[f.a].orgId
        val lm = LiveMatch(w, f.id, false)
        assertEquals("draft", lm.stage)
        val d = lm.draft!!
        var myPick: String? = null
        guard = 0
        while (myPick == null && guard++ < 40) {
            val cur = d.current() ?: break
            assertEquals("the other side drafts on its own", lm.me, cur.first)
            val id = d.t.characters.first { d.legal(lm.me, cur.second, it.id) }.id
            lm.draftAct(id)
            if (!cur.second) myPick = id
        }
        assertNotNull("a pick was made", myPick)
        lm.simRest()
        assertTrue(f.done)
        val g1 = BoxStore.get(w, f.id)!!.games.first()
        assertTrue("game 1 keeps the pick $myPick", g1.lines.any { it.team == lm.me && it.charId == myPick })
    }
}
