package dev.uem.em

import dev.uem.em.model.CompStats
import dev.uem.em.model.IntList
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
}
