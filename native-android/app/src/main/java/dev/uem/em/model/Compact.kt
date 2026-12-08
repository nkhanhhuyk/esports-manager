package dev.uem.em.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/*
 * Compact containers for the parts of a long career that fill the phone's memory (see HeapProbeTest): a 2046 world of
 * seven games held 460 MB, of which per-competition player stats were 100+ MB, the players' proficiency maps 60 MB and
 * id lists tens of MB, mostly in per-entry objects (map nodes, boxed numbers). These keep the same contents and the same
 * save format (their serializers hand the encoder an ordinary map or list), with a fraction of the objects.
 */

/**
 * A small string → number map in two parallel arrays (keys with their hashes, values), in insertion order. Proficiency
 * maps hold a few dozen entries each; a lookup compares hashes first. About a quarter of a HashMap's memory.
 */
class StrDoubleMap(capacity: Int = 4) : AbstractMutableMap<String, Double>() {
    private var ks = arrayOfNulls<String>(capacity)
    private var hs = IntArray(capacity)
    private var vs = DoubleArray(capacity)
    private var n = 0

    override val size: Int get() = n

    private fun indexOf(key: String): Int {
        val h = key.hashCode()
        for (i in 0 until n) if (hs[i] == h) { val k = ks[i]; if (k === key || k == key) return i }
        return -1
    }

    override fun get(key: String): Double? { val i = indexOf(key); return if (i < 0) null else vs[i] }
    override fun containsKey(key: String): Boolean = indexOf(key) >= 0
    override fun put(key: String, value: Double): Double? {
        val i = indexOf(key)
        if (i >= 0) { val old = vs[i]; vs[i] = value; return old }
        if (n == ks.size) {
            val cap = maxOf(4, n + (n shr 1) + 1)
            ks = ks.copyOf(cap); hs = hs.copyOf(cap); vs = vs.copyOf(cap)
        }
        ks[n] = key; hs[n] = key.hashCode(); vs[n] = value; n++
        return null
    }
    override fun remove(key: String): Double? {
        val i = indexOf(key)
        if (i < 0) return null
        val old = vs[i]
        removeAt(i)
        return old
    }
    private fun removeAt(i: Int) {
        System.arraycopy(ks, i + 1, ks, i, n - i - 1); System.arraycopy(hs, i + 1, hs, i, n - i - 1); System.arraycopy(vs, i + 1, vs, i, n - i - 1)
        n--; ks[n] = null
    }
    override fun clear() { for (i in 0 until n) ks[i] = null; n = 0 }

    /** The keys replaced by shared instances (after loading a save). */
    fun internKeys(intern: (String) -> String) { for (i in 0 until n) ks[i] = intern(ks[i]!!) }
    /** Drop spare capacity. */
    fun trim() { if (ks.size > n) { ks = ks.copyOf(n); hs = hs.copyOf(n); vs = vs.copyOf(n) } }

    override val entries: MutableSet<MutableMap.MutableEntry<String, Double>>
        get() = object : AbstractMutableSet<MutableMap.MutableEntry<String, Double>>() {
            override val size: Int get() = n
            override fun add(element: MutableMap.MutableEntry<String, Double>): Boolean = put(element.key, element.value) == null
            override fun iterator(): MutableIterator<MutableMap.MutableEntry<String, Double>> = object : MutableIterator<MutableMap.MutableEntry<String, Double>> {
                var i = 0
                var last = -1
                override fun hasNext() = i < n
                override fun next(): MutableMap.MutableEntry<String, Double> {
                    if (i >= n) throw NoSuchElementException()
                    val at = i++; last = at
                    return object : MutableMap.MutableEntry<String, Double> {
                        override val key: String get() = ks[at]!!
                        override val value: Double get() = vs[at]
                        override fun setValue(newValue: Double): Double { val o = vs[at]; vs[at] = newValue; return o }
                        override fun equals(other: Any?) = other is Map.Entry<*, *> && other.key == key && other.value == value
                        override fun hashCode() = key.hashCode() xor value.hashCode()
                        override fun toString() = "$key=$value"
                    }
                }
                override fun remove() { check(last >= 0); removeAt(last); i = last; last = -1 }
            }
        }

    companion object {
        fun of(m: Map<String, Double>): StrDoubleMap = if (m is StrDoubleMap) m else StrDoubleMap(maxOf(1, m.size)).also { c -> for ((k, v) in m) c.put(k, v) }
    }
}

/** A list of ints in one array (ids of players, teams, fixtures): no boxed number per entry. */
class IntList(capacity: Int = 4) : AbstractMutableList<Int>(), RandomAccess {
    private var a = IntArray(capacity)
    private var n = 0

    override val size: Int get() = n
    override fun get(index: Int): Int { if (index !in 0 until n) throw IndexOutOfBoundsException("$index of $n"); return a[index] }
    override fun set(index: Int, element: Int): Int { val o = get(index); a[index] = element; return o }
    override fun add(index: Int, element: Int) {
        if (index !in 0..n) throw IndexOutOfBoundsException("$index of $n")
        if (n == a.size) a = a.copyOf(maxOf(4, n + (n shr 1) + 1))
        System.arraycopy(a, index, a, index + 1, n - index)
        a[index] = element; n++; modCount++
    }
    override fun removeAt(index: Int): Int {
        val o = get(index)
        System.arraycopy(a, index + 1, a, index, n - index - 1)
        n--; modCount++
        return o
    }
    override fun clear() { n = 0; modCount++ }
    override fun indexOf(element: Int): Int { for (i in 0 until n) if (a[i] == element) return i; return -1 }
    override fun contains(element: Int): Boolean = indexOf(element) >= 0
    fun trim() { if (a.size > n) a = a.copyOf(n) }

    companion object {
        fun of(c: Collection<Int>): IntList = IntList(maxOf(1, c.size)).also { l -> for (x in c) l.add(x) }
    }
}

/** A list of floats in one array (a player's rating at each season's end): no boxed number per entry. */
class FloatList(capacity: Int = 4) : AbstractMutableList<Float>(), RandomAccess {
    private var a = FloatArray(capacity)
    private var n = 0

    override val size: Int get() = n
    override fun get(index: Int): Float { if (index !in 0 until n) throw IndexOutOfBoundsException("$index of $n"); return a[index] }
    override fun set(index: Int, element: Float): Float { val o = get(index); a[index] = element; return o }
    override fun add(index: Int, element: Float) {
        if (index !in 0..n) throw IndexOutOfBoundsException("$index of $n")
        if (n == a.size) a = a.copyOf(maxOf(4, n + (n shr 1) + 1))
        System.arraycopy(a, index, a, index + 1, n - index)
        a[index] = element; n++; modCount++
    }
    override fun removeAt(index: Int): Float {
        val o = get(index)
        System.arraycopy(a, index + 1, a, index, n - index - 1)
        n--; modCount++
        return o
    }
    override fun clear() { n = 0; modCount++ }
    fun trim() { if (a.size > n) a = a.copyOf(n) }

    companion object {
        fun of(c: Collection<Float>): FloatList = FloatList(maxOf(1, c.size)).also { l -> for (x in c) l.add(x) }
    }
}

/**
 * A player's solo queue seasons ("season|mmr|games|wins|peak|k|d|a", whole numbers): eight ints per season in one
 * array instead of a string each. Reads give the same strings back; an entry of any other shape (none are written)
 * turns the list into an ordinary list of strings, so nothing is ever changed.
 */
class SoloHistory : AbstractMutableList<String>(), RandomAccess {
    private var a = IntArray(0)
    private var n = 0
    private var other: ArrayList<String>? = null

    override val size: Int get() = other?.size ?: n

    override fun get(index: Int): String {
        other?.let { return it[index] }
        if (index !in 0 until n) throw IndexOutOfBoundsException("$index of $n")
        val sb = StringBuilder(40)
        for (j in 0 until W) { if (j > 0) sb.append('|'); sb.append(a[index * W + j]) }
        return sb.toString()
    }

    /** The entry's eight numbers, or null if it is not exactly eight whole numbers written as such. */
    private fun parse(s: String): IntArray? {
        val parts = s.split('|')
        if (parts.size != W) return null
        val r = IntArray(W)
        for (j in 0 until W) { val v = parts[j].toIntOrNull() ?: return null; if (v.toString() != parts[j]) return null; r[j] = v }
        return r
    }

    private fun strings(): ArrayList<String> = other ?: ArrayList<String>(n + 4).also { l -> for (i in 0 until n) l.add(get(i)); other = l; a = IntArray(0); n = 0 }

    override fun set(index: Int, element: String): String {
        val o = get(index)
        val r = if (other == null) parse(element) else null
        if (r == null) { strings()[index] = element; return o }
        System.arraycopy(r, 0, a, index * W, W)
        return o
    }

    override fun add(index: Int, element: String) {
        val r = if (other == null) parse(element) else null
        if (r == null) { strings().add(index, element); modCount++; return }
        if (index !in 0..n) throw IndexOutOfBoundsException("$index of $n")
        if ((n + 1) * W > a.size) a = a.copyOf(maxOf(W * 4, (n + (n shr 1) + 1) * W))
        System.arraycopy(a, index * W, a, (index + 1) * W, (n - index) * W)
        System.arraycopy(r, 0, a, index * W, W)
        n++; modCount++
    }

    override fun removeAt(index: Int): String {
        other?.let { modCount++; return it.removeAt(index) }
        val o = get(index)
        System.arraycopy(a, (index + 1) * W, a, index * W, (n - index - 1) * W)
        n--; modCount++
        return o
    }

    override fun clear() { other = null; a = IntArray(0); n = 0; modCount++ }
    fun trim() { if (other == null && a.size > n * W) a = a.copyOf(n * W) }

    companion object {
        private const val W = 8
        fun of(c: Collection<String>): SoloHistory = SoloHistory().also { l -> l.addAll(c); l.trim() }
    }
}

/**
 * Player stats of one competition (or its stages): an ordinary hash map while the event runs; once it is over,
 * [freeze] packs the rows into arrays (sorted keys; team, games, wins, MVPs; rating sum; the stat totals as floats).
 * Reading a packed row builds a fresh [CompStats]; any change unpacks the map first, so nothing is ever lost.
 */
class StatMap : AbstractMutableMap<Int, CompStats>() {
    private var live: HashMap<Int, CompStats>? = HashMap()
    private var ks = IntArray(0)
    private var ints = IntArray(0)
    private var rs = DoubleArray(0)
    // The stat totals: as floats when every one of them is exactly a float (whole numbers and halves, nearly always),
    // otherwise as doubles, so packing never changes a number.
    private var vf: FloatArray? = null
    private var vd: DoubleArray? = null
    private var width = 0

    val packed: Boolean get() = live == null

    /** Pack the rows (the competition is over). Rows of different widths (very old saves) stay as they are. */
    fun freeze() {
        val m = live ?: return
        val wd = m.values.firstOrNull()?.v?.size ?: 0
        if (m.values.any { it.v.size != wd }) return
        val keys = m.keys.toIntArray().also { it.sort() }
        val k = keys.size
        val ii = IntArray(k * 4); val rr = DoubleArray(k)
        val exact = m.values.all { s -> s.v.all { it.toFloat().toDouble() == it } }
        val ff = if (exact) FloatArray(k * wd) else null
        val dd = if (exact) null else DoubleArray(k * wd)
        for ((i, key) in keys.withIndex()) {
            val s = m[key]!!
            ii[i * 4] = s.teamId; ii[i * 4 + 1] = s.gp; ii[i * 4 + 2] = s.w; ii[i * 4 + 3] = s.m
            rr[i] = s.r
            if (ff != null) for (j in 0 until wd) ff[i * wd + j] = s.v[j].toFloat() else for (j in 0 until wd) dd!![i * wd + j] = s.v[j]
        }
        ks = keys; ints = ii; rs = rr; vf = ff; vd = dd; width = wd
        live = null
    }

    private fun stat(i: Int, j: Int): Double = vf?.let { it[i * width + j].toDouble() } ?: vd!![i * width + j]
    private fun row(i: Int) = CompStats(ints[i * 4], ints[i * 4 + 1], ints[i * 4 + 2], rs[i], ints[i * 4 + 3], DoubleArray(width) { stat(i, it) })

    /** Back to a hash map (a change to a finished event). */
    fun thaw(): HashMap<Int, CompStats> {
        live?.let { return it }
        val m = HashMap<Int, CompStats>(ks.size * 4 / 3 + 1)
        for (i in ks.indices) m[ks[i]] = row(i)
        drop()
        live = m
        return m
    }

    private fun drop() { ks = IntArray(0); ints = IntArray(0); rs = DoubleArray(0); vf = null; vd = null; width = 0 }

    /** Each row's key, team and games, without building the rows (a scan over a finished event's stats). */
    inline fun forEachHead(f: (key: Int, teamId: Int, gp: Int) -> Unit) {
        val m = liveRows()
        if (m != null) { for ((k, s) in m) f(k, s.teamId, s.gp); return }
        val k = keyArray(); val ii = intArray()
        for (i in k.indices) f(k[i], ii[i * 4], ii[i * 4 + 1])
    }
    @PublishedApi internal fun liveRows(): HashMap<Int, CompStats>? = live
    @PublishedApi internal fun keyArray(): IntArray = ks
    @PublishedApi internal fun intArray(): IntArray = ints

    override val size: Int get() = live?.size ?: ks.size
    override fun isEmpty(): Boolean = size == 0
    override fun get(key: Int): CompStats? { live?.let { return it[key] }; val i = ks.binarySearch(key); return if (i >= 0) row(i) else null }
    override fun containsKey(key: Int): Boolean = live?.containsKey(key) ?: (ks.binarySearch(key) >= 0)
    override fun put(key: Int, value: CompStats): CompStats? = thaw().put(key, value)
    override fun remove(key: Int): CompStats? = thaw().remove(key)
    override fun clear() { live = HashMap(); drop() }

    override val entries: MutableSet<MutableMap.MutableEntry<Int, CompStats>>
        get() = live?.entries ?: object : AbstractMutableSet<MutableMap.MutableEntry<Int, CompStats>>() {
            override val size: Int get() = ks.size
            override fun add(element: MutableMap.MutableEntry<Int, CompStats>): Boolean = thaw().put(element.key, element.value) == null
            override fun iterator(): MutableIterator<MutableMap.MutableEntry<Int, CompStats>> = object : MutableIterator<MutableMap.MutableEntry<Int, CompStats>> {
                var i = 0
                override fun hasNext() = i < ks.size
                override fun next(): MutableMap.MutableEntry<Int, CompStats> {
                    if (i >= ks.size) throw NoSuchElementException()
                    val at = i++
                    return java.util.AbstractMap.SimpleEntry(ks[at], row(at))
                }
                override fun remove() = throw UnsupportedOperationException("a finished competition's stats are read-only")
            }
        }
}

/** Each stats row's key, team and games (packed stats are read in place, without building rows). */
inline fun MutableMap<Int, CompStats>.forEachHead(f: (key: Int, teamId: Int, gp: Int) -> Unit) {
    if (this is StatMap) forEachHead(f) else for ((k, s) in this) f(k, s.teamId, s.gp)
}

/** Saves a [StrDoubleMap] as an ordinary map (the same bytes as before) and reads it back compact. */
object StrDoubleMapSerializer : KSerializer<MutableMap<String, Double>> {
    private val inner = MapSerializer(String.serializer(), Double.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableMap<String, Double>) = encoder.encodeSerializableValue(inner, value)
    override fun deserialize(decoder: Decoder): MutableMap<String, Double> = StrDoubleMap.of(decoder.decodeSerializableValue(inner)).also { it.trim() }
}

/** Saves an [IntList] as an ordinary list of ints. */
object IntListSerializer : KSerializer<MutableList<Int>> {
    private val inner = ListSerializer(Int.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<Int>) = encoder.encodeSerializableValue(inner, value)
    override fun deserialize(decoder: Decoder): MutableList<Int> = IntList.of(decoder.decodeSerializableValue(inner)).also { it.trim() }
}

/** Saves a [FloatList] as an ordinary list of floats (packed on the wire where the property says so, as before). */
object FloatListSerializer : KSerializer<MutableList<Float>> {
    private val inner = ListSerializer(Float.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<Float>) = encoder.encodeSerializableValue(inner, value)
    override fun deserialize(decoder: Decoder): MutableList<Float> = FloatList.of(decoder.decodeSerializableValue(inner)).also { it.trim() }
}

/** A serializer whose strings are all different (not shared through the save reader's string pool). */
interface UniqueStrings

/** Saves a [SoloHistory] as an ordinary list of strings (the same bytes as before). */
object SoloHistorySerializer : KSerializer<MutableList<String>>, UniqueStrings {
    private val inner = ListSerializer(String.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<String>) = encoder.encodeSerializableValue(inner, value)
    override fun deserialize(decoder: Decoder): MutableList<String> = SoloHistory.of(decoder.decodeSerializableValue(inner))
}

/** Saves a [StatMap] as an ordinary map of rows; reads it back as a hash map (packed for finished events on load). */
object StatMapSerializer : KSerializer<MutableMap<Int, CompStats>> {
    private val inner = MapSerializer(Int.serializer(), CompStats.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableMap<Int, CompStats>) = encoder.encodeSerializableValue(inner, value)
    override fun deserialize(decoder: Decoder): MutableMap<Int, CompStats> = StatMap().also { it.putAll(decoder.decodeSerializableValue(inner)) }
}
