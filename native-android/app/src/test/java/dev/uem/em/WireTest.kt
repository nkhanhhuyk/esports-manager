package dev.uem.em

import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompStats
import dev.uem.em.model.Competition
import dev.uem.em.model.Player
import dev.uem.em.model.StatMap
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.persist.ChunkedSave
import dev.uem.em.persist.Wire
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoPacked
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The game's own reader for saves (persist.Wire) gives what the protobuf library gives, for every part of a world and every kind of field. */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class WireTest {
    private fun world(): World { TestData.init(); return WorldGen.create(TestData.source, "wire", "A", dev.uem.em.core.Dates.day(2026, 11, 21), titles = listOf("lol", "valorant")) }

    private fun <T> same(name: String, ser: KSerializer<T>, value: T): T {
        val bytes = ProtoBuf.encodeToByteArray(ser, value)
        val mine = Wire.decode(ser, bytes)
        // Written again, what both read is the same: nothing was lost, moved or rounded.
        val lib = ProtoBuf.decodeFromByteArray(ser, bytes)
        // (Statistics are a hash map on one side and in order on the other: in order on both.)
        for (x in listOf<Any?>(lib, mine)) for (c in (if (x is World) x.comps else x as? List<*> ?: emptyList<Any?>())) (c as? Competition)?.packStats()
        val theirs = ProtoBuf.encodeToByteArray(ser, lib); val again = ProtoBuf.encodeToByteArray(ser, mine)
        if (!theirs.contentEquals(again)) throw AssertionError("$name: ${field(ser, theirs, again)}")
        return mine
    }

    /** The first field of a record that two ways of reading it disagree about. */
    private fun field(ser: KSerializer<*>, a: ByteArray, b: ByteArray): String {
        fun fields(x: ByteArray): List<Pair<Int, List<Byte>>> {
            val out = ArrayList<Pair<Int, List<Byte>>>(); var p = 0
            fun num(): Long { var r = 0L; var s = 0; while (true) { val c = x[p++].toInt(); r = r or ((c and 0x7F).toLong() shl s); if (c >= 0) return r; s += 7 } }
            while (p < x.size) { val at = p; val t = num().toInt(); when (t and 7) { 0 -> num(); 1 -> p += 8; 5 -> p += 4; else -> { val l = num().toInt(); p += l } }; out.add((t ushr 3) to x.slice(at until p)) }
            return out
        }
        val d = ser.descriptor
        if (d.kind != kotlinx.serialization.descriptors.StructureKind.CLASS) return "differs"
        val fa = fields(a); val fb = fields(b)
        val i = fa.indices.firstOrNull { it >= fb.size || fa[it] != fb[it] } ?: return "more fields: ${d.getElementName(fb[fa.size].first - 1)}"
        return "${d.getElementName(fa[i].first - 1)}: ${fa[i].second.take(60)} but ${fb.getOrNull(i)?.let { d.getElementName(it.first - 1) + " " + it.second.take(60) }}"
    }

    @Test fun `every part of a world is read as the library reads it`() {
        val w = world()
        for (d in 0 until 60) dev.uem.em.game.Advance.day(w)
        // Numbers and names of every kind: negative ones, fractions, letters that take two bytes, long texts, nothing at all.
        w.players[0].profChar["été-ö"] = 12.5; w.players[0].profChar["x".repeat(200)] = 0.1; w.players[1].profTitle.clear(); w.players[2].profChar.clear()
        w.players[3].attrs[0] = -3.25
        for ((i, c) in w.comps.withIndex()) if (i % 3 == 0) {
            c.pstats[7 + i] = CompStats(-1, 300, 2, 1234.567, 1, doubleArrayOf(1.0, -2.0, 0.5, 1e12, 0.0)); c.pstats[-4] = CompStats(3); c.stageStats[20_000_007] = CompStats(5, 1, 1, -0.25, 0, doubleArrayOf(3.0, 4.0))
            if (i % 2 == 0) c.status = 2
        }
        val (core, parts) = ChunkedSave.parts(w)
        val before = Wire.failures.get()
        same("the world without its large collections", World.serializer(), ProtoBuf.decodeFromByteArray(World.serializer(), core))
        for (p in parts) same(p.name, p.serializer, p.value)
        println("compared ${parts.joinToString { "${it.name} ${it.size}" }}")
        assertTrue(parts.map { it.name }.containsAll(listOf("players", "teams", "fixtures", "staff")))
        val recs = dev.uem.em.game.BoxStore.unpaged()
        assertTrue(recs.size > 20)
        for (r in recs) same("box score", dev.uem.em.model.MatchRecord.serializer(), r)
        // One by one: what a screen reads is the same as well.
        val ps = same("players", ListSerializer(Player.serializer()), w.players)
        for ((a, b) in w.players.zip(ps)) { assertEquals(a.attrs.toList(), b.attrs.toList()); assertEquals(a.profChar.toMap(), b.profChar.toMap()); assertEquals(a.nats(), b.nats()) }
        val ts = same("teams", ListSerializer(Team.serializer()), w.teams)
        for ((a, b) in w.teams.zip(ts)) { assertEquals(a.scrimStats, b.scrimStats); assertEquals(a.shown, b.shown) }
        same("comps", ListSerializer(Competition.serializer()), w.comps)
        val cs = Wire.decode(ListSerializer(Competition.serializer()), ProtoBuf.encodeToByteArray(ListSerializer(Competition.serializer()), w.comps))
        for ((a, b) in w.comps.zip(cs)) {
            b.settleStats()
            assertEquals(a.pstats.keys.sorted(), b.pstats.keys.sorted())
            // A running event's rows are the event's own, to be added to; a finished one's are packed.
            if (b.pstats.isNotEmpty()) assertEquals(b.status == 2, (b.pstats as StatMap).packed)
            for ((k, s) in a.pstats) b.pstats[k]!!.let { assertEquals(s.teamId, it.teamId); assertEquals(s.r, it.r, 0.0); assertArrayEquals(s.v, it.v, 0.0) }
        }
        assertEquals(before, Wire.failures.get())
    }

    enum class Colour { RED, GREEN, BLUE }
    @Serializable class Small(val a: Int = 0, val b: String = "")
    @Serializable class Every(
        val i: Int, val l: Long, val b: Boolean, val f: Float, val d: Double, val s: String, val c: Colour, val y: Byte, val h: Short, val ch: Char,
        val none: String?, val some: String?, val list: List<Int>, @ProtoPacked val packed: List<Int>, @ProtoPacked val floats: List<Float>, @ProtoPacked val colours: List<Colour>, val names: List<String>,
        val small: Small, val maybe: Small?, val smalls: List<Small>, val map: Map<String, Int>, val byId: Map<Int, Small>, val lists: Map<String, List<Int>>, val maps: Map<Int, Map<String, Long>>,
        val ints: IntArray, @ProtoPacked val packedInts: IntArray, val doubles: DoubleArray, @ProtoPacked val packedDoubles: DoubleArray, val bytes: ByteArray, val noList: List<Int>?, val later: String = "later", var more: MutableList<String> = ArrayList(), val flag: Boolean? = null,
    )
    private fun every(full: Boolean) = if (full) Every(-5, Long.MIN_VALUE, true, 1.5f, -0.1, "Zoë 選手", Colour.BLUE, -7, 300, 'ß', null, "", listOf(1, -2, 300), listOf(0, -1, 1 shl 30), listOf(0.25f, -8f), listOf(Colour.GREEN, Colour.RED), listOf("a", "", "a"),
        Small(1, "x"), Small(), listOf(Small(), Small(3), Small(0, "z")), mapOf("k" to 0, "" to -9), mapOf(0 to Small(), 5 to Small(5, "five")), mapOf("none" to emptyList(), "two" to listOf(1, 2)), mapOf(1 to emptyMap(), 2 to mapOf("m" to 1L, "n" to -1L)),
        intArrayOf(7, 8, -9), intArrayOf(1, 128, -1), doubleArrayOf(1.0, 2.5), doubleArrayOf(3.0), byteArrayOf(1, -1, 0), listOf(4), "now", arrayListOf("p", "q"), false)
    else Every(0, 0, false, 0f, 0.0, "", Colour.RED, 0, 0, 'a', null, null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), Small(), null, emptyList(), emptyMap(), emptyMap(), emptyMap(), emptyMap(),
        IntArray(0), IntArray(0), DoubleArray(0), DoubleArray(0), ByteArray(0), emptyList())

    @Test fun `every kind of field, full and empty`() {
        for (full in listOf(true, false)) {
            val e = every(full)
            val r = same("every", Every.serializer(), e)
            assertEquals(e.s, r.s); assertEquals(e.list, r.list); assertEquals(e.packed, r.packed); assertEquals(e.lists, r.lists); assertEquals(e.maps, r.maps); assertNull(r.none); assertEquals(e.some, r.some)
            assertEquals(e.smalls.map { it.a to it.b }, r.smalls.map { it.a to it.b }); assertArrayEquals(e.ints, r.ints); assertArrayEquals(e.packedDoubles, r.packedDoubles, 0.0); assertEquals(e.flag, r.flag); assertEquals(e.more, r.more)
        }
        same("list", ListSerializer(Every.serializer()), listOf(every(false), every(true), every(false)))
        same("numbers", ListSerializer(Int.serializer()), listOf(1, 2, -3)); same("texts", ListSerializer(String.serializer()), listOf("", "a", "é")); same("nothing", ListSerializer(String.serializer()), emptyList())
        same("map", MapSerializer(String.serializer(), Int.serializer()), mapOf("a" to 1, "b" to 0)); same("map of records", MapSerializer(Int.serializer(), Small.serializer()), mapOf(1 to Small(), 2 to Small(2, "two")))
    }

    @Serializable class Newer(val a: Int = 0, val b: String = "", val c: List<Int> = emptyList(), val d: Double = 0.0, val e: Small = Small(), val f: Float = 0f)

    @Test fun `fields of a newer version are passed over, and damage is noticed`() {
        val bytes = ProtoBuf.encodeToByteArray(ListSerializer(Newer.serializer()), listOf(Newer(1, "one", listOf(1, 2), 2.0, Small(9, "nine"), 3f), Newer(2, "two")))
        assertEquals(listOf("one", "two"), Wire.decode(ListSerializer(Small.serializer()), bytes).map { it.b })
        for (cut in 1 until bytes.size) assertThrows(Exception::class.java) { Wire.decode(ListSerializer(Newer.serializer()), bytes.copyOf(bytes.size - cut)) }
    }
}
