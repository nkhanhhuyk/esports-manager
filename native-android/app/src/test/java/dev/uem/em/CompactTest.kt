package dev.uem.em

import dev.uem.em.model.CompPacking
import dev.uem.em.model.CompStats
import dev.uem.em.model.IntList
import dev.uem.em.model.PackedView
import dev.uem.em.model.IntListSerializer
import dev.uem.em.model.StatMap
import dev.uem.em.model.StatMapSerializer
import dev.uem.em.model.StrDoubleMap
import dev.uem.em.model.StrDoubleMapSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The compact containers that keep a long career inside the phone's memory: they behave like the maps and lists they
 * replace, and they write exactly the same save bytes (old saves load, new saves load in older builds' format).
 */
@OptIn(ExperimentalSerializationApi::class)
class CompactTest {
    @Test
    fun strDoubleMapActsLikeAMap() {
        val m = StrDoubleMap()
        val ref = LinkedHashMap<String, Double>()
        val keys = (0 until 40).map { "lol-char-$it" }
        for ((i, k) in keys.withIndex()) { m[k] = i * 1.5; ref[k] = i * 1.5 }
        m["lol-char-3"] = 99.0; ref["lol-char-3"] = 99.0
        m.remove("lol-char-7"); ref.remove("lol-char-7")
        assertEquals(ref, m)
        assertEquals(ref.size, m.size)
        assertNull(m["missing"])
        // Iteration with removal and setValue.
        val it = m.entries.iterator()
        while (it.hasNext()) { val e = it.next(); if (e.key.endsWith("1")) it.remove() else e.setValue(e.value + 1) }
        ref.entries.removeIf { it.key.endsWith("1") }; ref.replaceAll { _, v -> v + 1 }
        assertEquals(ref, m)
        assertEquals(ref.keys.toList(), m.keys.toList())
    }

    @Test
    fun intListActsLikeAList() {
        val l = IntList(); val ref = ArrayList<Int>()
        for (i in 0 until 50) { l.add(i * 3); ref.add(i * 3) }
        l.add(5, -1); ref.add(5, -1)
        l.removeAt(10); ref.removeAt(10)
        l.remove(Integer.valueOf(42)); ref.remove(Integer.valueOf(42))
        l[0] = 7; ref[0] = 7
        assertEquals(ref, l)
        assertEquals(ref.indexOf(9), l.indexOf(9))
        l.sortDescending(); ref.sortDescending()
        assertEquals(ref, l)
        l.removeAll { it % 2 == 0 }; ref.removeAll { it % 2 == 0 }
        assertEquals(ref, l)
    }

    @Test
    fun statMapPacksAndUnpacksWithoutLosingAnything() {
        val m = StatMap()
        for (pid in listOf(5, 900, 12, 77_000)) m[pid] = CompStats(pid % 7, gp = pid % 11 + 1, w = 1, r = pid * 0.37, m = pid % 2, v = doubleArrayOf(pid.toDouble(), 2.5, 0.1 * pid, 1e9 + 0.5))
        val before = m.entries.associate { it.key to snapshot(it.value) }
        m.freeze()
        assertTrue(m.packed)
        assertEquals(before.keys, m.keys)
        for ((k, v) in before) assertEquals(v, snapshot(m[k]!!))
        assertEquals(before, m.entries.associate { it.key to snapshot(it.value) })
        // A change unpacks it: nothing lost, the change kept.
        m[3] = CompStats(1, 1, 1, 7.0, 0, DoubleArray(4))
        assertTrue(!m.packed)
        for ((k, v) in before) assertEquals(v, snapshot(m[k]!!))
        m[3]!!.gp++
        assertEquals(2, m[3]!!.gp)
    }

    @Test
    fun sameBytesAsTheOrdinaryCollections() {
        val pb = ProtoBuf
        val plain = linkedMapOf("lol:top" to 71.0, "lol:mid" to 44.0, "lol-ahri" to 90.5)
        val compact = StrDoubleMap.of(plain)
        assertArrayEquals(pb.encodeToByteArray(MapSerializer(String.serializer(), Double.serializer()), plain), pb.encodeToByteArray(StrDoubleMapSerializer, compact))
        assertEquals(plain, pb.decodeFromByteArray(StrDoubleMapSerializer, pb.encodeToByteArray(MapSerializer(String.serializer(), Double.serializer()), plain)))

        val ints = arrayListOf(3, 1, 4, 1, 5, 9, 2, 6)
        assertArrayEquals(pb.encodeToByteArray(ListSerializer(Int.serializer()), ints), pb.encodeToByteArray(IntListSerializer, IntList.of(ints)))
        assertEquals(ints, pb.decodeFromByteArray(IntListSerializer, pb.encodeToByteArray(ListSerializer(Int.serializer()), ints)))

        val rows = linkedMapOf(4 to CompStats(2, 3, 2, 21.5, 1, doubleArrayOf(10.0, 3.0, 12.0)), 1 to CompStats(2, 3, 2, 19.0, 0, doubleArrayOf(2.0, 5.0, 9.0)))
        val sm = StatMap().also { it.putAll(rows) }
        val plainBytes = pb.encodeToByteArray(MapSerializer(Int.serializer(), CompStats.serializer()), rows)
        val back = pb.decodeFromByteArray(StatMapSerializer, plainBytes)
        assertEquals(rows.mapValues { snapshot(it.value) }, back.mapValues { snapshot(it.value) })
        // Packed, it still writes every row (in key order; a map's order is not part of its meaning).
        sm.freeze()
        val again = pb.decodeFromByteArray(MapSerializer(Int.serializer(), CompStats.serializer()), pb.encodeToByteArray(StatMapSerializer, sm))
        assertEquals(rows.mapValues { snapshot(it.value) }, again.mapValues { snapshot(it.value) })
    }

    private fun snapshot(s: CompStats) = listOf(s.teamId, s.gp, s.w, s.r, s.m) + s.v.toList()

    @kotlinx.serialization.Serializable
    class OldLists(@kotlinx.serialization.protobuf.ProtoPacked val ca: MutableList<Float> = ArrayList(), val solo: MutableList<String> = ArrayList())

    @kotlinx.serialization.Serializable
    class NewLists(
        @kotlinx.serialization.protobuf.ProtoPacked @kotlinx.serialization.Serializable(with = dev.uem.em.model.FloatListSerializer::class) val ca: MutableList<Float> = dev.uem.em.model.FloatList(),
        @kotlinx.serialization.Serializable(with = dev.uem.em.model.SoloHistorySerializer::class) val solo: MutableList<String> = dev.uem.em.model.SoloHistory(),
    )

    /** Ratings by season and solo queue seasons: compact in memory, the same save bytes as the lists they replace. */
    @Test
    fun historyListsKeepTheirBytes() {
        val ca = arrayListOf(61.5f, 63.25f, 70f, 68.125f)
        val solo = arrayListOf("2031|1840|212|119|1902|6|3|7", "2032|2011|240|141|2044|7|3|8")
        val old = ProtoBuf.encodeToByteArray(OldLists.serializer(), OldLists(ca, solo))
        val now = NewLists(dev.uem.em.model.FloatList.of(ca), dev.uem.em.model.SoloHistory.of(solo))
        assertArrayEquals("the same bytes as before", old, ProtoBuf.encodeToByteArray(NewLists.serializer(), now))
        val back = ProtoBuf.decodeFromByteArray(NewLists.serializer(), old)
        assertTrue(back.ca is dev.uem.em.model.FloatList && back.solo is dev.uem.em.model.SoloHistory)
        assertEquals(ca, back.ca.toList()); assertEquals(solo, back.solo.toList())
        assertEquals(0, ProtoBuf.encodeToByteArray(NewLists.serializer(), NewLists()).size)

        // The solo list behaves like a list (the game adds one season a year and keeps the last twelve).
        val h = dev.uem.em.model.SoloHistory()
        val ref = ArrayList<String>()
        for (s in 2030..2045) {
            val e = "$s|${1500 + s % 7 * 31}|${s % 300}|${s % 150}|${1600 + s % 5}|-1|0|${s % 9}"
            h.add(e); ref.add(e)
            if (h.size > 12) { h.removeAt(0); ref.removeAt(0) }
            assertEquals(ref, h.toList())
        }
        h[3] = "2033|1|2|3|4|5|6|7"; ref[3] = "2033|1|2|3|4|5|6|7"
        assertEquals(ref, h.toList())
        // Anything not shaped like the game's entries is kept as written.
        h.add("2046|1500.5|10|5|1600"); ref.add("2046|1500.5|10|5|1600")
        h.add(0, "007|1|2|3|4|5|6|7"); ref.add(0, "007|1|2|3|4|5|6|7")
        assertEquals(ref, h.toList())
        assertEquals(ref.takeLast(5), h.takeLast(5))

        val f = dev.uem.em.model.FloatList()
        val fr = ArrayList<Float>()
        for (i in 0 until 30) { f.add(i * 1.5f); fr.add(i * 1.5f) }
        f.removeAt(4); fr.removeAt(4); f.add(2, -3f); fr.add(2, -3f); f[0] = 9f; fr[0] = 9f
        assertEquals(fr, f.toList()); assertEquals(fr.maxOrNull(), f.maxOrNull()); assertEquals(fr.last(), f.last())
    }

    private val json = kotlinx.serialization.json.Json { allowSpecialFloatingPointValues = true }

    /** Everything a competition keeps in its packed bytes, as text. */
    private fun detail(c: dev.uem.em.model.Competition) =
        json.encodeToString(ListSerializer(dev.uem.em.model.Stage.serializer()), c.stages.toList()) + "|" +
            json.encodeToString(MapSerializer(Int.serializer(), dev.uem.em.model.Registration.serializer()), c.registrations.toMap()) + "|" +
            json.encodeToString(ListSerializer(dev.uem.em.model.QualEntry.serializer()), c.entries.toList())

    private fun saveAndRead(w: dev.uem.em.model.World): dev.uem.em.model.World {
        val out = java.io.ByteArrayOutputStream()
        dev.uem.em.persist.ChunkedSave.write(w, emptyList(), out)
        return dev.uem.em.persist.ChunkedSave.read(java.io.ByteArrayInputStream(out.toByteArray())).first
    }

    /**
     * Finished events from two seasons ago keep their stages, registrations and ledger packed: they read the same
     * through the views, save and load the same, and changes made to them (directly or to a stage inside) survive the
     * cache, saving and loading.
     */
    @Test
    fun oldCompetitionsPackWithoutLosingAnything() {
        TestData.init(); dev.uem.em.game.BoxStore.clear(); CompPacking.clear()
        val w = dev.uem.em.gen.WorldGen.create(TestData.source, "pack", "P", dev.uem.em.core.Dates.day(2026, 11, 21))
        // Registrations to carry (a new world registers its squads when each event starts).
        w.comps.take(60).forEachIndexed { i, c -> for (k in 0..2) c.registrations[1000 + 10 * i + k] = dev.uem.em.model.Registration(IntList.of(listOf(i, k, i + k)), k) }
        assertTrue("events with stages to pack", w.comps.count { it.stages.isNotEmpty() } > 100)
        // Every event over, two seasons ago.
        for (c in w.comps) c.status = 2
        w.season += 2
        val before = w.comps.map { detail(it) }
        val rawSize = w.comps.sumOf { ProtoBuf.encodeToByteArray(dev.uem.em.model.Competition.serializer(), it).size }

        assertEquals(w.comps.size, CompPacking.packOld(w))
        assertTrue(w.comps.all { CompPacking.isPacked(it) && it.stages is PackedView && it.registrations is PackedView && it.entries is PackedView })
        assertTrue("every packed event keeps its end day", w.comps.all { it.endDay >= it.startDay && it.endDay > 0 })
        assertEquals("read through the views: the same details", before, w.comps.map { detail(it) })
        val packedSize = w.comps.sumOf { ProtoBuf.encodeToByteArray(dev.uem.em.model.Competition.serializer(), it).size }
        // A new world's events hold little (no standings, brackets or results yet), so the packed bytes are about the
        // size of their protobuf; the memory saved is the objects (an old event's details: ~8 KB of protobuf, ~1/4 packed).
        println("competitions: $rawSize bytes unpacked, $packedSize packed")
        assertTrue("packed events stay about as small on the wire ($packedSize vs $rawSize)", packedSize < rawSize * 3 / 2)
        assertEquals("packing again does nothing", 0, CompPacking.packOld(w))

        // Saved and read back: still packed, the same details.
        val w2 = saveAndRead(w)
        assertTrue(w2.comps.all { CompPacking.isPacked(it) && it.stages is PackedView })
        assertEquals("a save keeps every packed detail", before, w2.comps.map { detail(it) })

        // Changes: a registration, an entry, and a field of a stage inside (an object handed out by the view).
        val c0 = w2.comps.first { it.stages.isNotEmpty() }
        c0.registrations[99_999] = dev.uem.em.model.Registration(IntList.of(listOf(7, 8, 9)), 2)
        c0.entries.add(dev.uem.em.model.QualEntry(5, "invite"))
        c0.stages[0].swissRound = 7
        // Sixty other events read: c0's details leave the cache (and are written back into its bytes).
        for (c in w2.comps.filter { it !== c0 }.take(60)) c.stages.size
        assertEquals(7, c0.stages[0].swissRound)
        assertEquals(listOf(7, 8, 9), c0.registrations[99_999]!!.players.toList())
        assertEquals(5, c0.entries.last().teamId)
        // A change still in the cache when the game saves.
        val c1 = w2.comps.last { it.stages.isNotEmpty() && it !== c0 }
        c1.stages[0].swissRound = 5
        val w3 = saveAndRead(w2)
        val d0 = w3.comps[c0.id]; val d1 = w3.comps[c1.id]
        assertEquals(7, d0.stages[0].swissRound)
        assertEquals(listOf(7, 8, 9), d0.registrations[99_999]!!.players.toList())
        assertEquals("invite", d0.entries.last().route)
        assertEquals(5, d1.stages[0].swissRound)
        // The other events are untouched.
        assertEquals(before.filterIndexed { i, _ -> i != c0.id && i != c1.id }, w3.comps.filter { it.id != c0.id && it.id != c1.id }.map { detail(it) })

        // Unpacked for good: its own collections again, the same details.
        val keep = detail(d0)
        CompPacking.unpack(d0)
        assertTrue(!CompPacking.isPacked(d0) && d0.stages !is PackedView && d0.registrations !is PackedView)
        assertEquals(keep, detail(d0))
        assertEquals(keep, detail(saveAndRead(w3).comps[d0.id]))
    }

    /**
     * News and solo queue weeks from two or more seasons ago are packed: every news item keeps its number and reads
     * the same, every season's weeks read the same (seasons before the last: each week's top 30), through a save too.
     */
    @Test
    fun oldNewsAndSoloWeeksPack() {
        TestData.init(); dev.uem.em.game.BoxStore.clear()
        dev.uem.em.model.NewsArchive.clear(); dev.uem.em.model.SoloArchive.clear()
        val w = dev.uem.em.gen.WorldGen.create(TestData.source, "arch", "A", dev.uem.em.core.Dates.day(2026, 11, 21))
        w.news.clear(); w.soloWeeks.clear()
        val s0 = w.season
        // Six seasons of news (1,300 a season) and of weekly ladders (two games, 52 weeks, 80 on each ladder).
        for (s in s0 until s0 + 6) {
            val d0 = dev.uem.em.comp.Season.endDay(s - 1) + 1
            for (k in 0 until 1300) w.news.add(dev.uem.em.model.News(d0 + k * 360 / 1300, "Story $s-$k", "Body of $s-$k: " + "x".repeat(k % 200), listOf(k % 7, k % 11)))
            for (t in listOf("lol", "valorant")) for (wk in 1..52) {
                val n = 80
                w.soloWeeks.add(dev.uem.em.model.SoloWeek(t, s, wk, d0 + wk * 7, IntArray(n) { it + wk }, IntArray(n) { 3000 - it * 7 }, IntArray(n) { 100 + it }, IntArray(n) { 50 + it },
                    IntArray(n) { it % 9 - 4 }, IntArray(n) { -1 }, emptyList(), listOf("KR", "EUW", "NA"), IntArray(n) { it % 3 }))
            }
        }
        w.season = s0 + 5
        val news = w.news.map { Triple(it.day, it.title, it.body + it.teamIds) }
        fun weekKey(x: dev.uem.em.model.SoloWeek) = listOf(x.titleId, x.season, x.week, x.day, x.ids.toList(), x.mmr.toList(), x.games.toList(), x.wins.toList(), x.delta.toList(), x.teams.toList(), (x.ids.indices).map { x.server(it) })
        val all = ArrayList(w.soloWeeks)
        // What each season's weeks read as: seasons two or more back keep each week's top 30.
        fun expected(season: Int) = all.groupBy { it.titleId to it.season }.mapValues { (k, v) -> v.map { if (k.second <= season - 2) weekKey(dev.uem.em.model.SoloArchive.top(it, 30)) else weekKey(it) } }

        assertEquals(1300 * 4, dev.uem.em.model.NewsArchive.packOld(w))
        assertEquals("two seasons of news stay in the live list", 1300 * 2, w.news.size)
        assertEquals(2 * 52 * 4, dev.uem.em.model.SoloArchive.packOld(w))
        assertEquals(2 * 52 * 2, w.soloWeeks.size)
        fun check(x: dev.uem.em.model.World) {
            assertEquals(news.size, dev.uem.em.model.NewsArchive.count(x))
            for (i in news.indices) { val n = dev.uem.em.model.NewsArchive.at(x, i)!!; assertEquals("news $i", news[i], Triple(n.day, n.title, n.body + n.teamIds)) }
            assertNull(dev.uem.em.model.NewsArchive.at(x, news.size))
            for ((k, v) in expected(x.season)) assertEquals("weeks $k", v, dev.uem.em.model.SoloArchive.weeks(x, k.first, k.second).map { weekKey(it) })
            assertEquals((s0 until s0 + 6).toSet(), dev.uem.em.model.SoloArchive.seasons(x, "lol"))
        }
        check(w)
        assertEquals("packing again does nothing", 0, dev.uem.em.model.NewsArchive.packOld(w) + dev.uem.em.model.SoloArchive.packOld(w))
        dev.uem.em.model.NewsArchive.clear(); dev.uem.em.model.SoloArchive.clear()
        check(saveAndRead(w))
        // The next season: one more season of each packed, every number unchanged.
        w.season++
        assertEquals(1300, dev.uem.em.model.NewsArchive.packOld(w))
        dev.uem.em.model.SoloArchive.packOld(w)
        check(w)
    }

    /** An older save (nothing packed) is packed when it loads, and the save it writes next loads the same. */
    @Test
    fun olderSavesPackOnLoad() {
        TestData.init(); dev.uem.em.game.BoxStore.clear(); CompPacking.clear()
        val w = dev.uem.em.gen.WorldGen.create(TestData.source, "pack2", "P", dev.uem.em.core.Dates.day(2026, 11, 21))
        for (c in w.comps) c.status = 2
        w.season += 2
        val before = w.comps.map { detail(it) }
        val dir = java.io.File("build/packsave").apply { deleteRecursively(); mkdirs() }
        val store = dev.uem.em.persist.SaveStore(dir)
        dev.uem.em.game.BoxStore.store = store.pages()
        store.save("slot1", w)
        val a = store.load("slot1")
        assertTrue("loading packs the old events", a.comps.all { CompPacking.isPacked(it) })
        assertEquals(before, a.comps.map { detail(it) })
        store.save("slot1", a)
        val b = store.load("slot1")
        assertEquals(before, b.comps.map { detail(it) })
        dev.uem.em.game.BoxStore.store = null
    }
}
