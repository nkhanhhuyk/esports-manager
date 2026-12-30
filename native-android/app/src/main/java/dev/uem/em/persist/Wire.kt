package dev.uem.em.persist

import dev.uem.em.model.CompStats
import dev.uem.em.model.Tallies
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.builtins.ByteArraySerializer
import kotlinx.serialization.builtins.DoubleArraySerializer
import kotlinx.serialization.builtins.IntArraySerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.internal.AbstractCollectionSerializer
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.protobuf.ProtoBuf
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads what the game wrote with the protobuf library, several times as fast: saves, box score pages, packed seasons. The library takes a
 * record apart through a dozen small calls and objects for every number, and a long career has tens of millions of them; that is what a phone
 * waited for when a career opened (30 Dec 2026). This reader is one object going through the bytes once, it finds the few thousand names that
 * come again and again without making a new one each time, and it knows the plain tables (attributes, knowledge of characters, statistics) as
 * a whole. The files are the same as ever. It covers what the game's records use (no field numbers of their own, no lists in lists); whatever
 * it cannot read goes to the library ([read]).
 */
@OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
class Wire private constructor(private val a: ByteArray, private val names: Names) : Decoder, CompositeDecoder {
    class Unreadable(what: String) : RuntimeException(what)

    override val serializersModule: SerializersModule get() = EmptySerializersModule()

    // ------------------------------------------------------------------ where we are

    private var p = 0
    /** Wire type of the value that comes next (-1: none, as in a list that is a whole file). */
    private var type = -1
    /** Tag of the field that comes next. */
    private var tag = 0
    /** The field that comes next is not in the file: an empty list or map, or nothing. */
    private var absent = false
    private var share = true

    private var depth = -1
    private var kind = IntArray(16)
    /** End of the message, of the map's entry or of the packed list. */
    private var end = IntArray(16)
    /** End of what the list or map lies in (for a whole file: entries left). */
    private var outer = IntArray(16)
    private var field = IntArray(16)
    private var index = IntArray(16)
    private var shape = arrayOfNulls<Shape>(16)
    private var known = arrayOfNulls<SerialDescriptor>(16)
    private var seen = LongArray(16)

    /** What a kind of record needs beyond its bytes: how many fields, and the lists, maps and nullable ones that are left out when empty. */
    private class Shape(d: SerialDescriptor) {
        val count = d.elementsCount
        val left: IntArray = (0 until d.elementsCount).filter { i -> !d.isElementOptional(i) && d.getElementDescriptor(i).let { it.isNullable || it.kind == StructureKind.LIST || it.kind == StructureKind.MAP } }.toIntArray()
        /** The place of each field in [left], plus one. */
        val bit = IntArray(count).also { for ((k, i) in left.withIndex()) it[i] = k + 1 }
        init { if (left.size > 64) throw Unreadable("too many required lists") }
    }

    private fun push(k: Int, e: Int, o: Int, f: Int) {
        if (++depth == kind.size) {
            kind = kind.copyOf(depth * 2); end = end.copyOf(depth * 2); outer = outer.copyOf(depth * 2); field = field.copyOf(depth * 2)
            index = index.copyOf(depth * 2); shape = shape.copyOf(depth * 2); known = known.copyOf(depth * 2); seen = seen.copyOf(depth * 2)
        }
        kind[depth] = k; end[depth] = e; outer[depth] = o; field[depth] = f; index[depth] = 0; seen[depth] = 0
    }

    override fun beginStructure(descriptor: SerialDescriptor): CompositeDecoder {
        when (descriptor.kind) {
            StructureKind.LIST -> when {
                absent -> { absent = false; push(EMPTY, p, p, 0) }
                depth < 0 -> { val n = varint(); push(ROOT, a.size, n, 0) }
                type == 2 && packs(descriptor.getElementDescriptor(0).kind) -> { val n = varint(); val e = to(n); push(PACKED, e, e, 0) }
                else -> { val e = end[depth]; push(LIST, e, e, tag) }
            }
            StructureKind.MAP -> when {
                absent -> { absent = false; push(EMPTY, p, p, 0) }
                depth < 0 -> { val n = varint(); push(ROOT_MAP, a.size, n, 0) }
                else -> { val e = end[depth]; push(MAP, e, e, tag) }
            }
            else -> {
                val e = if (depth < 0) a.size else { if (type != 2 && type != -1) throw Unreadable("no message"); val n = varint(); to(n) }
                push(MESSAGE, e, e, 0)
                // (Mostly one more of the same kind as the record read at this depth before.)
                if (known[depth] !== descriptor) { shape[depth] = shapes[descriptor] ?: Shape(descriptor).also { shapes[descriptor] = it }; known[depth] = descriptor }
            }
        }
        return this
    }

    override fun endStructure(descriptor: SerialDescriptor) {
        when (kind[depth]) { MESSAGE, PACKED -> p = end[depth] }
        depth--
    }

    override fun decodeSequentially(): Boolean = false

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int {
        val d = depth
        when (kind[d]) {
            MESSAGE -> {
                val s = shape[d]!!
                while (p < end[d]) {
                    val t = varint()
                    val i = (t ushr 3) - 1
                    type = t and 7
                    if (i >= s.count) { skip(); continue }
                    tag = t
                    val b = s.bit[i]
                    if (b != 0) seen[d] = seen[d] or (1L shl (b - 1))
                    return i
                }
                if (p != end[d]) throw Unreadable("past the end of a record")
                val left = s.left
                for (k in left.indices) if (seen[d] and (1L shl k) == 0L) { seen[d] = seen[d] or (1L shl k); absent = true; return left[k] }
                return CompositeDecoder.DECODE_DONE
            }
            LIST -> {
                // (The first one's tag has been read by the record it lies in.)
                val i = index[d]
                if (i > 0) { if (p >= outer[d]) return CompositeDecoder.DECODE_DONE; val at = p; if (varint() != field[d]) { p = at; return CompositeDecoder.DECODE_DONE }; tag = field[d]; type = tag and 7 }
                index[d] = i + 1
                return i
            }
            PACKED -> { if (p >= end[d]) return CompositeDecoder.DECODE_DONE; type = -1; return index[d]++ }
            ROOT -> { val i = index[d]; if (i >= outer[d]) return CompositeDecoder.DECODE_DONE; index[d] = i + 1; type = -1; return i }
            MAP, ROOT_MAP -> {
                val i = index[d]
                if (i and 1 == 0) {
                    if (kind[d] == ROOT_MAP) { if (i / 2 >= outer[d]) return CompositeDecoder.DECODE_DONE }
                    else if (i > 0) { if (p >= outer[d]) return CompositeDecoder.DECODE_DONE; val at = p; if (varint() != field[d]) { p = at; return CompositeDecoder.DECODE_DONE } }
                    val n = varint(); end[d] = to(n)
                    if (p >= end[d]) throw Unreadable("an entry without a name")
                    tag = varint(); type = tag and 7
                    if (tag ushr 3 != 1) throw Unreadable("an entry without a name")
                } else if (p < end[d]) {
                    tag = varint(); type = tag and 7
                    if (tag ushr 3 != 2) throw Unreadable("an entry without a value")
                } else {
                    val v = descriptor.getElementDescriptor(1)
                    if (v.isNullable || v.kind == StructureKind.LIST || v.kind == StructureKind.MAP) absent = true else throw Unreadable("an entry without a value")
                }
                index[d] = i + 1
                return i
            }
            else -> return CompositeDecoder.DECODE_DONE
        }
    }

    // ------------------------------------------------------------------ values

    /** Where something of [n] bytes ends that starts here. */
    private fun to(n: Int): Int { val e = p + n; if (n < 0 || e > a.size) throw Unreadable("past the end of the file"); return e }

    private fun varint(): Int {
        val b = a[p++].toInt()
        if (b >= 0) return b
        var r = b and 0x7F; var s = 7
        // (A negative one takes ten bytes: the last five hold nothing an Int has room for.)
        while (true) { val c = a[p++].toInt(); if (s < 32) r = r or ((c and 0x7F) shl s); if (c >= 0) return r; s += 7; if (s > 63) throw Unreadable("a number without an end") }
    }
    private fun long(): Long {
        var r = 0L; var s = 0
        while (true) { val c = a[p++].toInt(); r = r or ((c and 0x7F).toLong() shl s); if (c >= 0) return r; s += 7; if (s > 63) throw Unreadable("a number without an end") }
    }
    private fun skip() {
        when (type) { 0 -> while (a[p++] < 0) { }; 1 -> p += 8; 5 -> p += 4; 2 -> { val n = varint(); p = to(n) }; else -> throw Unreadable("wire type $type") }
    }
    private fun number(t: Int) { if (type != t && type != -1) throw Unreadable("wire type $type for $t") }
    private fun fixed4(q: Int) = (a[q].toInt() and 255) or ((a[q + 1].toInt() and 255) shl 8) or ((a[q + 2].toInt() and 255) shl 16) or (a[q + 3].toInt() shl 24)
    private fun fixed8(q: Int) = (fixed4(q).toLong() and 0xFFFFFFFFL) or (fixed4(q + 4).toLong() shl 32)

    override fun decodeInt(): Int { number(0); return varint() }
    override fun decodeLong(): Long { number(0); return long() }
    override fun decodeBoolean(): Boolean { number(0); return varint() != 0 }
    override fun decodeByte(): Byte { number(0); return varint().toByte() }
    override fun decodeShort(): Short { number(0); return varint().toShort() }
    override fun decodeChar(): Char { number(0); return varint().toChar() }
    override fun decodeFloat(): Float { number(5); val v = Float.fromBits(fixed4(p)); p += 4; return v }
    override fun decodeDouble(): Double { number(1); val v = Double.fromBits(fixed8(p)); p += 8; return v }
    override fun decodeString(): String { number(2); val n = varint(); val e = to(n); val s = if (share) names.at(a, p, e) else String(a, p, n, Charsets.UTF_8); p = e; return s }
    override fun decodeEnum(enumDescriptor: SerialDescriptor): Int { number(0); return varint() }
    override fun decodeInline(descriptor: SerialDescriptor): Decoder = this
    override fun decodeNotNullMark(): Boolean = !absent
    override fun decodeNull(): Nothing? { absent = false; return null }

    override fun decodeIntElement(descriptor: SerialDescriptor, index: Int): Int = decodeInt()
    override fun decodeLongElement(descriptor: SerialDescriptor, index: Int): Long = decodeLong()
    override fun decodeBooleanElement(descriptor: SerialDescriptor, index: Int): Boolean = decodeBoolean()
    override fun decodeByteElement(descriptor: SerialDescriptor, index: Int): Byte = decodeByte()
    override fun decodeShortElement(descriptor: SerialDescriptor, index: Int): Short = decodeShort()
    override fun decodeCharElement(descriptor: SerialDescriptor, index: Int): Char = decodeChar()
    override fun decodeFloatElement(descriptor: SerialDescriptor, index: Int): Float = decodeFloat()
    override fun decodeDoubleElement(descriptor: SerialDescriptor, index: Int): Double = decodeDouble()
    override fun decodeStringElement(descriptor: SerialDescriptor, index: Int): String = decodeString()
    override fun decodeInlineElement(descriptor: SerialDescriptor, index: Int): Decoder = this

    @Suppress("UNCHECKED_CAST")
    override fun <T> decodeSerializableValue(deserializer: DeserializationStrategy<T>): T = when {
        deserializer === INTS -> ints() as T
        deserializer === DOUBLES -> doubles() as T
        deserializer === BYTES -> bytes() as T
        deserializer is dev.uem.em.model.UniqueStrings && share -> { share = false; try { deserializer.deserialize(this) } finally { share = true } }
        else -> deserializer.deserialize(this)
    }
    override fun <T : Any> decodeNullableSerializableValue(deserializer: DeserializationStrategy<T?>): T? = if (absent) { absent = false; null } else decodeSerializableValue(deserializer)

    @Suppress("UNCHECKED_CAST")
    override fun <T> decodeSerializableElement(descriptor: SerialDescriptor, index: Int, deserializer: DeserializationStrategy<T>, previousValue: T?): T {
        // (Part of a list met again: the writer never splits one.)
        if (previousValue != null && deserializer is AbstractCollectionSerializer<*, *, *>) return (deserializer as AbstractCollectionSerializer<*, T, *>).merge(this, previousValue)
        return decodeSerializableValue(deserializer)
    }
    override fun <T : Any> decodeNullableSerializableElement(descriptor: SerialDescriptor, index: Int, deserializer: DeserializationStrategy<T?>, previousValue: T?): T? {
        // (A list or a map that was left out is an empty one, also where there could be none: as the library reads it.)
        if (absent && deserializer.descriptor.kind.let { it != StructureKind.LIST && it != StructureKind.MAP }) { absent = false; return null }
        return decodeSerializableValue(deserializer)
    }

    // ------------------------------------------------------------------ tables as a whole

    private fun bytes(): ByteArray { if (absent) { absent = false; return EMPTY_BYTES }; number(2); val n = varint(); val e = to(n); return a.copyOfRange(p, e).also { p = e } }

    /** Whole numbers: packed, or one field after the other. */
    private fun ints(): IntArray {
        if (absent) { absent = false; return IntArray(0) }
        if (type != 2) {
            var out = IntArray(8); var n = 0
            val t = tag; val e = end[depth]
            while (true) {
                if (n == out.size) out = out.copyOf(n * 2)
                out[n++] = varint()
                if (p >= e) break
                val at = p
                if (varint() != t) { p = at; break }
            }
            return out.copyOf(n)
        }
        val len = varint(); val e = to(len)
        var n = 0
        for (i in p until e) if (a[i] >= 0) n++
        val out = IntArray(n)
        for (i in 0 until n) out[i] = varint()
        if (p != e) throw Unreadable("a list that does not end where it should")
        return out
    }

    private fun doubles(): DoubleArray {
        if (absent) { absent = false; return DoubleArray(0) }
        if (type != 2) {
            var out = DoubleArray(8); var n = 0
            val t = tag; val e = end[depth]
            while (true) {
                if (n == out.size) out = out.copyOf(n * 2)
                out[n++] = Double.fromBits(fixed8(p)); p += 8
                if (p >= e) break
                val at = p
                if (varint() != t) { p = at; break }
            }
            return out.copyOf(n)
        }
        val len = varint(); val e = to(len)
        if (len and 7 != 0) throw Unreadable("half a number")
        val out = DoubleArray(len ushr 3)
        for (i in out.indices) { out[i] = Double.fromBits(fixed8(p)); p += 8 }
        p = e
        return out
    }

    /** A packed list of eight-byte numbers in single precision (attributes). */
    fun floats(): FloatArray {
        if (absent) { absent = false; return FloatArray(0) }
        if (type != 2) { val d = doubles(); return FloatArray(d.size) { d[it].toFloat() } }
        val len = varint(); to(len)
        if (len and 7 != 0) throw Unreadable("half a number")
        val out = FloatArray(len ushr 3)
        for (i in out.indices) { out[i] = Double.fromBits(fixed8(p)).toFloat(); p += 8 }
        return out
    }

    /** Goes through a map's entries, whose first tag has been read: [f] reads one, from its first byte to its end. Returns how many there are. */
    private inline fun entries(f: (end: Int) -> Unit) {
        if (absent) { absent = false; return }
        val t = tag; val e = end[depth]
        while (true) {
            val n = varint(); val x = to(n)
            f(x)
            if (p != x) throw Unreadable("an entry that does not end where it should")
            if (p >= e) return
            val at = p
            if (varint() != t) { p = at; return }
        }
    }

    /** How many entries a map has whose first tag has been read (nothing is read yet). */
    fun entryCount(): Int { if (absent) return 0; val at = p; var n = 0; entries { p = it; n++ }; p = at; return n }

    /** Numbers by name (what a player knows of each character). */
    fun numbers(put: (String, Double) -> Unit) = entries { e ->
        var k = ""; var v = 0.0
        while (p < e) when (a[p++].toInt()) {
            0x0A -> { val n = varint(); val x = to(n); k = names.at(a, p, x); p = x }
            0x11 -> { v = Double.fromBits(fixed8(p)); p += 8 }
            else -> throw Unreadable("a table entry")
        }
        put(k, v)
    }

    /** Games and wins by name, as whole numbers (scrims) or as they fade (what a team showed). */
    fun tallies(): Tallies {
        val out = Tallies()
        entries { e ->
            var k = ""; var g = 0f; var w = 0f
            while (p < e) when (a[p++].toInt()) {
                0x0A -> { val n = varint(); val x = to(n); k = names.at(a, p, x); p = x }
                0x12 -> {
                    val n = varint(); val x = to(n)
                    while (p < x) when (a[p++].toInt()) {
                        0x08 -> g = varint().toFloat()
                        0x10 -> w = varint().toFloat()
                        0x0D -> { g = Float.fromBits(fixed4(p)); p += 4 }
                        0x15 -> { w = Float.fromBits(fixed4(p)); p += 4 }
                        else -> throw Unreadable("a tally")
                    }
                }
                else -> throw Unreadable("a table entry")
            }
            out.add(k, g, w)
        }
        out.trim()
        return out
    }

    /** Rows of statistics by player: each one's key, then its row. */
    fun rows(put: (Int, CompStats) -> Unit) = entries { e ->
        var k = 0; var team = 0; var gp = 0; var w = 0; var r = 0.0; var m = 0; var v = NO_NUMBERS
        while (p < e) when (a[p++].toInt()) {
            0x08 -> k = varint()
            0x12 -> {
                val n = varint(); val x = to(n)
                while (p < x) when (a[p++].toInt()) {
                    0x08 -> team = varint()
                    0x10 -> gp = varint()
                    0x18 -> w = varint()
                    0x21 -> { r = Double.fromBits(fixed8(p)); p += 8 }
                    0x28 -> m = varint()
                    0x32 -> { type = 2; v = doubles() }
                    else -> throw Unreadable("a row of statistics")
                }
            }
            else -> throw Unreadable("a table entry")
        }
        put(k, CompStats(team, gp, w, r, m, v))
    }

    /** The names of a save by their bytes: each is made once, then found without making another. For one thread. */
    class Names(private val interner: Interner?) {
        private var hash = IntArray(1024)
        private var text = arrayOfNulls<String>(1024)
        private var n = 0

        internal fun at(a: ByteArray, from: Int, to: Int): String {
            val len = to - from
            if (len == 0) return ""
            if (len > Interner.MAX) return String(a, from, len, Charsets.UTF_8)
            var h = len
            for (i in from until to) h = h * 31 + a[i]
            h = h xor (h ushr 15)
            if (h == 0) h = 1
            var i = h and (hash.size - 1)
            while (hash[i] != 0) { if (hash[i] == h && same(text[i]!!, a, from, len)) return text[i]!!; i = (i + 1) and (hash.size - 1) }
            val made = String(a, from, len, Charsets.UTF_8)
            val s = interner?.intern(made) ?: made
            // (Letters outside ASCII take more than one byte: such a name is made again each time.)
            if (s.length != len) return s
            if (2 * ++n > hash.size) grow()
            i = h and (hash.size - 1)
            while (hash[i] != 0) i = (i + 1) and (hash.size - 1)
            hash[i] = h; text[i] = s
            return s
        }
        private fun same(s: String, a: ByteArray, from: Int, len: Int): Boolean {
            if (s.length != len) return false
            for (i in 0 until len) if (s[i].code != a[from + i].toInt()) return false
            return true
        }
        private fun grow() {
            val h = hash; val t = text
            hash = IntArray(h.size * 2); text = arrayOfNulls(h.size * 2)
            for (k in h.indices) if (h[k] != 0) { var i = h[k] and (hash.size - 1); while (hash[i] != 0) i = (i + 1) and (hash.size - 1); hash[i] = h[k]; text[i] = t[k] }
        }
    }

    companion object {
        private const val EMPTY = 0
        private const val MESSAGE = 1
        private const val LIST = 2
        private const val PACKED = 3
        private const val MAP = 4
        private const val ROOT = 5
        private const val ROOT_MAP = 6
        private val EMPTY_BYTES = ByteArray(0)
        private val NO_NUMBERS = DoubleArray(0)
        private val INTS = IntArraySerializer()
        private val DOUBLES = DoubleArraySerializer()
        private val BYTES = ByteArraySerializer()
        private val shapes = ConcurrentHashMap<SerialDescriptor, Shape>()

        private fun packs(k: SerialKind) = (k is PrimitiveKind && k != PrimitiveKind.STRING) || k == SerialKind.ENUM

        /** Reads a record or a whole list or map of them; [names] shares the short names (one for each thread). */
        fun <T> decode(d: DeserializationStrategy<T>, bytes: ByteArray, names: Names = Names(null)): T {
            val w = Wire(bytes, names)
            val v = w.decodeSerializableValue(d)
            if (w.p != bytes.size) throw Unreadable("bytes left over")
            return v
        }

        /** The same, by the library when this reader cannot: a save is never lost to a mistake here. */
        fun <T> read(d: DeserializationStrategy<T>, bytes: ByteArray, names: Names = Names(null), interner: Interner? = null): T =
            try { decode(d, bytes, names) } catch (e: RuntimeException) { failed = "${d.descriptor.serialName}: $e"; failures.incrementAndGet(); ProtoBuf.decodeFromByteArray(interner?.wrap(d) ?: d, bytes) }

        /** What this reader could not read last, and how often that happened since the app started. */
        @Volatile var failed: String? = null; private set
        val failures = java.util.concurrent.atomic.AtomicInteger()
    }
}
