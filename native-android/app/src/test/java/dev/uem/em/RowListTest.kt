package dev.uem.em

import dev.uem.em.model.*
import dev.uem.em.persist.ChunkedSave
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.Random

/** A player's contracts and club moves packed (model/RowList.kt), and the attributes of somebody who has stopped in the history file: nothing about them may change. */
@OptIn(ExperimentalSerializationApi::class)
class RowListTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun contract(i: Int) = ContractRec(400 + i * 97, 2026 + i, i % 9 - 1, i * 1250.0, 2028 + i, listOf("signed", "contract ended", "loan", "renewed")[i % 4],
        if (i % 3 == 0) i + 0.125 else 0.0, if (i % 5 == 0) -0.0 else i * 1e6, if (i % 7 == 0) Double.NaN else 0.0)
    private fun move(i: Int) = CareerEntry(2026 + i % 60, 400 + i * 83, i % 400 - 1, "kind ${i % 11}", if (i % 6 == 0) 70 + i % 20 else 0)

    private fun contracts(x: List<ContractRec>) = ProtoBuf.encodeToByteArray(ListSerializer(ContractRec.serializer()), x)
    private fun moves(x: List<CareerEntry>) = ProtoBuf.encodeToByteArray(ListSerializer(CareerEntry.serializer()), x)

    /** The same changes to a packed list and an ordinary one leave the same rows (compared as the bytes a save would hold). */
    @Test fun behavesLikeAList() {
        val rnd = Random(7)
        val a = ContractLog(); val b = ArrayList<ContractRec>()
        val c = CareerLog(); val d = ArrayList<CareerEntry>()
        repeat(3000) { i ->
            when (if (b.isEmpty()) 0 else rnd.nextInt(8)) {
                0, 1, 2 -> { a.add(contract(i)); b.add(contract(i)); c.add(move(i)); d.add(move(i)) }
                3 -> { val at = rnd.nextInt(b.size + 1); a.add(at, contract(i)); b.add(at, contract(i)); c.add(at, move(i)); d.add(at, move(i)) }
                4 -> { val at = rnd.nextInt(b.size); a[at] = contract(i); b[at] = contract(i); c[at] = move(i); d[at] = move(i) }
                5 -> { val at = rnd.nextInt(b.size); a.removeAt(at); b.removeAt(at); c.removeAt(at); d.removeAt(at) }
                6 -> { val more = List(rnd.nextInt(4)) { contract(i + it) }; a.addAll(more); b.addAll(more); val m2 = more.indices.map { move(i + it) }; c.addAll(m2); d.addAll(m2) }
                else -> { val cut = rnd.nextInt(2100); a.removeAll { it.day % 2100 < cut / 8 }; b.removeAll { it.day % 2100 < cut / 8 }; while (d.size > b.size) { c.removeAt(0); d.removeAt(0) }; while (d.size < b.size) { c.add(move(i)); d.add(move(i)) } }
            }
            assertEquals(b.size, a.size); assertEquals(d.size, c.size)
            if (i % 10 == 0) { assertArrayEquals(contracts(b), contracts(a)); assertArrayEquals(moves(d), moves(c)) }
            if (b.isNotEmpty()) { val at = rnd.nextInt(b.size); assertEquals(b[at].type, a[at].type); assertEquals(b[at].buyout.toRawBits(), a[at].buyout.toRawBits()); assertEquals(d[at].teamId, c[at].teamId) }
        }
        assertArrayEquals(contracts(b), contracts(a)); assertArrayEquals(moves(d), moves(c))
        assertEquals(b.lastOrNull()?.day, a.lastOrNull()?.day)
        assertEquals(b.asReversed().map { it.day }, a.asReversed().map { it.day })
        a.clear(); c.clear()
        assertTrue(a.isEmpty() && c.isEmpty() && a.bytes == 0)
        try { a[0]; fail("an empty list has no first row") } catch (e: IndexOutOfBoundsException) { }
    }

    /** Smaller than objects by far: that is what they are for. */
    @Test fun small() {
        val a = ContractLog().apply { addAll(List(10) { ContractRec(700 + it * 365, 2027 + it, 300 + it, 50_000.0 + it, 2028 + it, "renewed") }) }
        val c = CareerLog().apply { addAll(List(10) { CareerEntry(2027 + it, 700 + it * 365, 300 + it, "signed") }) }
        println("ten contracts ${a.bytes} bytes, ten moves ${c.bytes} bytes")
        assertTrue(a.bytes <= 160 && c.bytes <= 100)
    }

    /** A save holds them as the ordinary lists it always held, whichever list the player carried, and they come back packed. */
    @Test fun savedAsBefore() {
        fun world(packed: Boolean): World {
            val w = World("x", "test", 100, 2039, listOf("lol"))
            repeat(40) { id ->
                val p = Player(id, "A", "B", "P$id", 0, "KR", "lol", listOf("mid"), Skills(DoubleArray(86) { it + 0.25 }), DoubleArray(3))
                p.contracts = if (packed) ContractLog() else ArrayList(); p.career = if (packed) CareerLog() else ArrayList()
                repeat(id % 7) { p.contracts.add(contract(id + it)); p.career.add(move(id + it)) }
                w.players.add(p)
            }
            return w
        }
        val old = ProtoBuf.encodeToByteArray(World.serializer(), world(false))
        assertArrayEquals(old, ProtoBuf.encodeToByteArray(World.serializer(), world(true)))
        for (w in listOf(world(false), world(true))) {
            val out = ByteArrayOutputStream()
            ChunkedSave.write(w, emptyList(), out, 1)
            val copy = ChunkedSave.read(out.toByteArray().inputStream()).first
            assertTrue(copy.players.all { it.contracts is ContractLog && it.career is CareerLog })
            assertArrayEquals(old, ProtoBuf.encodeToByteArray(World.serializer(), copy))
        }
    }

    /** The attributes of a player who has stopped move to the history file; a comeback brings them back; an active player's stay in memory. */
    @Test fun attributesOfTheRetired() {
        val w = World("x", "test", 100, 2039, listOf("lol"))
        repeat(3) { id -> w.players.add(Player(id, "A", "B", "P$id", 0, "KR", "lol", listOf("mid"), Skills(DoubleArray(86) { it * 1.1 + id }), DoubleArray(3), retiredSeason = if (id == 0) 0 else 2035)
            .apply { profChar = StrDoubleMap().also { m -> repeat(40) { m["hero-$it"] = it * 2.25 + id } } }) }
        val before = ProtoBuf.encodeToByteArray(World.serializer(), w)
        val was = w.players.map { it.attrs.toDoubles() }
        val pool = w.players.map { it.profChar.toMap() }
        val batch = HistoryBatch(tmp.root, 0)
        batch.world(w)
        assertNull(batch.unavailable)
        assertFalse(w.players[0].attrs.mapped)
        assertTrue(w.players[1].attrs.mapped && w.players[2].attrs.mapped)
        assertArrayEquals(before, ProtoBuf.encodeToByteArray(World.serializer(), w))
        val back = w.players[1]
        assertEquals(86, back.attrs.size)
        assertArrayEquals(was[1], back.attrs.toDoubles(), 0.0)
        assertEquals(was[1].average(), back.attrs.average(), 1e-9)
        assertTrue(back.attrs.contentEquals(back.attrs.copyOf()))
        // Plays again: one attribute grows, the others are as they were.
        back.attrs[5] = 99.0
        assertFalse(back.attrs.mapped)
        assertEquals(99.0, back.attrs[5], 0.0)
        for (i in 0 until 86) if (i != 5) assertEquals(was[1][i], back.attrs[i], 0.0)
        assertArrayEquals(was[2], w.players[2].attrs.toDoubles(), 0.0)
        // The hero pool the same way: read from the file, back in memory with the first change, in the same order.
        fun map(i: Int) = w.players[i].profChar as StrDoubleMap
        assertTrue(!map(0).mapped && map(1).mapped && map(2).mapped)
        assertEquals(pool[1], map(1).toMap()); assertEquals(pool[1].keys.toList(), map(1).keys.toList())
        map(1)["hero-3"] = 77.0; map(1)["hero-new"] = 5.0; map(1).remove("hero-9")
        assertFalse(map(1).mapped)
        assertEquals(pool[1] - "hero-9" + ("hero-3" to 77.0) + ("hero-new" to 5.0), map(1).toMap())
        map(2).clear(); assertTrue(map(2).isEmpty()); map(2)["a"] = 1.0; assertEquals(mapOf("a" to 1.0), map(2).toMap())
    }
}
