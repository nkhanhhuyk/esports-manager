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
class StrDoubleMap(capacity: Int = 0) : AbstractMutableMap<String, Double>() {
    // Every player has all five maps, including weapons in MOBAs. The first insertion
    // always allocates private storage before it writes to an empty map.
    private var ks = if (capacity == 0) NO_KEYS else arrayOfNulls<String>(capacity)
    private var hs = if (capacity == 0) EMPTY_INTS else IntArray(capacity)
    private var vs = if (capacity == 0) NO_VALUES else DoubleArray(capacity)
    // Only full key arrays can be shared. An insertion always grows them before writing.
    private var sharedKeys = false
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
            sharedKeys = false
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
    private fun ownKeys() {
        if (!sharedKeys) return
        ks = ks.copyOf()
        hs = hs.copyOf()
        sharedKeys = false
    }

    private fun removeAt(i: Int) {
        ownKeys()
        System.arraycopy(ks, i + 1, ks, i, n - i - 1); System.arraycopy(hs, i + 1, hs, i, n - i - 1); System.arraycopy(vs, i + 1, vs, i, n - i - 1)
        n--; ks[n] = null
    }
    override fun clear() {
        if (sharedKeys) {
            ks = NO_KEYS
            hs = EMPTY_INTS
            vs = NO_VALUES
            sharedKeys = false
        } else {
            for (i in 0 until n) ks[i] = null
        }
        n = 0
    }

    /** Share only identical key sequences within one packing pass. Scores stay private.
     * Bound the temporary index for modded databases with many distinct sequences. */
    internal fun shareKeys(pool: MutableMap<Int, StrDoubleMap>) {
        if (n == 0 || n != ks.size) return
        val hash = hs.contentHashCode()
        val first = pool[hash]
        if (first == null) {
            if (pool.size < 256) pool[hash] = this
        } else if (first !== this && ks.contentEquals(first.ks)) {
            ks = first.ks
            hs = first.hs
            sharedKeys = true
            first.sharedKeys = true
        }
    }

    /** The keys replaced by shared instances (after loading a save). */
    fun internKeys(intern: (String) -> String) {
        ownKeys()
        for (i in 0 until n) ks[i] = intern(ks[i]!!)
    }
    /** Drop spare capacity. */
    fun trim() {
        if (ks.size <= n) return
        if (n == 0) { ks = NO_KEYS; hs = EMPTY_INTS; vs = NO_VALUES }
        else { ks = ks.copyOf(n); hs = hs.copyOf(n); vs = vs.copyOf(n) }
    }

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
        private val NO_KEYS = arrayOfNulls<String>(0)
        private val NO_VALUES = DoubleArray(0)
        fun of(m: Map<String, Double>): StrDoubleMap = if (m is StrDoubleMap) m else StrDoubleMap(m.size).also { c -> for ((k, v) in m) c.put(k, v) }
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
    private var a = EMPTY_INTS
    private var n = 0
    private var other: ArrayList<String>? = null
    @Volatile private var page: HistorySlice? = null

    internal fun archive(batch: HistoryBatch) {
        if (n < 2 || other != null || page != null || batch.unavailable != null) return
        val data = java.nio.ByteBuffer.allocate(n * W * 4)
        data.asIntBuffer().put(a, 0, n * W)
        batch.offer(data.array()) {
            page = it
            a = EMPTY_INTS
        }
    }

    private fun editable() {
        val old = page ?: return
        a = IntArray(n * W) { old.int(4 * it) }
        page = null
    }

    override val size: Int get() = other?.size ?: n

    override fun get(index: Int): String {
        other?.let { return it[index] }
        if (index !in 0 until n) throw IndexOutOfBoundsException("$index of $n")
        val sb = StringBuilder(40)
        val values = a
        val cold = page
        for (j in 0 until W) {
            if (j > 0) sb.append('|')
            val pos = index * W + j
            sb.append(cold?.int(4 * pos) ?: values[pos])
        }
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

    private fun strings(): ArrayList<String> = other ?: ArrayList<String>(n + 4).also { l -> for (i in 0 until n) l.add(get(i)); other = l; a = EMPTY_INTS; page = null; n = 0 }

    override fun set(index: Int, element: String): String {
        val o = get(index)
        val r = if (other == null) parse(element) else null
        if (r == null) { strings()[index] = element; return o }
        editable()
        System.arraycopy(r, 0, a, index * W, W)
        return o
    }

    override fun add(index: Int, element: String) {
        val r = if (other == null) parse(element) else null
        if (r == null) { strings().add(index, element); modCount++; return }
        if (index !in 0..n) throw IndexOutOfBoundsException("$index of $n")
        editable()
        if ((n + 1) * W > a.size) a = a.copyOf(maxOf(W * 4, (n + (n shr 1) + 1) * W))
        System.arraycopy(a, index * W, a, (index + 1) * W, (n - index) * W)
        System.arraycopy(r, 0, a, index * W, W)
        n++; modCount++
    }

    override fun removeAt(index: Int): String {
        other?.let { modCount++; return it.removeAt(index) }
        val o = get(index)
        editable()
        System.arraycopy(a, (index + 1) * W, a, index * W, (n - index - 1) * W)
        n--; modCount++
        return o
    }

    override fun clear() { other = null; a = EMPTY_INTS; page = null; n = 0; modCount++ }
    fun trim() { if (other == null && a.size > n * W) a = a.copyOf(n * W) }

    companion object {
        private const val W = 8
        fun of(c: Collection<String>): SoloHistory = SoloHistory().also { l -> l.addAll(c); l.trim() }
    }
}

/**
 * Whole numbers in a byte array, a few bits at a time (zigzag, so small negatives stay short too): a player's kills in
 * a season take one byte, a season's gold three. With exact eight-byte doubles for anything that is not a whole number.
 */
class VarOut(capacity: Int = 64) {
    var a = ByteArray(capacity); private set
    var n = 0; private set
    private fun room(k: Int) { if (n + k > a.size) a = a.copyOf(maxOf(a.size * 2, n + k)) }
    fun long(v: Long) {
        room(10)
        var x = (v shl 1) xor (v shr 63)
        while (x and 0x7FL.inv() != 0L) { a[n++] = ((x and 0x7F) or 0x80).toByte(); x = x ushr 7 }
        a[n++] = x.toByte()
    }
    fun int(v: Int) = long(v.toLong())
    fun double(v: Double) { room(8); val b = java.lang.Double.doubleToRawLongBits(v); for (i in 0 until 8) a[n++] = (b ushr (8 * i)).toByte() }
    /**
     * Stat totals: as whole numbers when every one is a whole number (all of them in practice), otherwise as doubles,
     * so packing never changes a number. The count and the way they are written come first.
     */
    fun stats(v: DoubleArray) {
        val whole = v.all { wholeNumber(it) }
        int(v.size * 2 + if (whole) 0 else 1)
        if (whole) for (x in v) long(x.toLong()) else for (x in v) double(x)
    }
    /** Bytes written before, to go on after them. */
    fun append(b: ByteArray) { room(b.size); System.arraycopy(b, 0, a, n, b.size); n += b.size }
    fun bytes(): ByteArray = a.copyOf(n)

    companion object {
        /** A whole number a long holds exactly (and not minus zero, which would come back as zero). */
        fun wholeNumber(x: Double) = x == Math.rint(x) && Math.abs(x) < 1e15 && !(x == 0.0 && 1 / x < 0)
    }
}

/** Reads what [VarOut] wrote, from [p] on. */
class VarIn(@JvmField val a: ByteArray, @JvmField var p: Int) {
    private var page: HistorySlice? = null
    internal constructor(page: HistorySlice, pos: Int) : this(EMPTY_BYTES, pos) { this.page = page }
    private fun nextByte(): Byte = page?.byte(p++) ?: a[p++]
    fun long(): Long {
        var x = 0L; var s = 0
        while (true) { val b = nextByte().toInt(); x = x or ((b and 0x7F).toLong() shl s); if (b and 0x80 == 0) break; s += 7 }
        return (x ushr 1) xor -(x and 1)
    }
    fun int(): Int = long().toInt()
    fun double(): Double { var b = 0L; for (i in 0 until 8) b = b or ((nextByte().toLong() and 0xFF) shl (8 * i)); return java.lang.Double.longBitsToDouble(b) }
    fun skip() { while (nextByte().toInt() and 0x80 != 0) { } }
    fun stats(): DoubleArray {
        val h = int(); val n = h shr 1
        return if (h and 1 == 0) DoubleArray(n) { long().toDouble() } else DoubleArray(n) { double() }
    }
}

/**
 * Player stats of one competition (or its stages): an ordinary hash map while the event runs; once it is over,
 * [freeze] packs the rows (sorted keys and, in one byte array, each row's team, games, wins, MVPs, exact rating sum and
 * stat totals as variable-length whole numbers: about half the memory of floats in arrays). Reading a packed row
 * builds a fresh [CompStats]; any change unpacks the map first, so nothing is ever lost.
 */
class StatMap : AbstractMutableMap<Int, CompStats>() {
    private var live: HashMap<Int, CompStats>? = HashMap()
    @Volatile private var rows = FrozenRows.EMPTY
    @PublishedApi internal fun snapshot() = rows
    internal fun archive(batch: HistoryBatch) {
        val old = rows
        old.archive(batch) { if (rows === old) rows = it }
    }
    internal val mapped get() = rows.mapped

    val packed: Boolean get() = live == null

    /** Pack the rows (the competition is over). */
    fun freeze() {
        val m = live ?: return
        val keys = m.keys.toIntArray().also { it.sort() }
        val o = IntArray(keys.size)
        val out = VarOut(keys.size * 32 + 16)
        for ((i, key) in keys.withIndex()) {
            val s = m[key]!!
            o[i] = out.n
            out.int(s.teamId); out.int(s.gp); out.int(s.w); out.int(s.m); out.double(s.r); out.stats(s.v)
        }
        rows = FrozenRows(o, out.bytes(), keys)
        live = null
    }

    private fun row(i: Int): CompStats {
        val table = rows
        val r = table.reader(table.offset(i))
        val team = r.int(); val gp = r.int(); val wins = r.int(); val m = r.int(); val rs = r.double()
        return CompStats(team, gp, wins, rs, m, r.stats())
    }

    /** Back to a hash map (a change to a finished event). */
    fun thaw(): HashMap<Int, CompStats> {
        live?.let { return it }
        val m = HashMap<Int, CompStats>(rows.size * 4 / 3 + 1)
        for (i in 0 until rows.size) m[rows.key(i)] = row(i)
        drop()
        live = m
        return m
    }

    private fun drop() { rows = FrozenRows.EMPTY }

    /** Each row's key, team and games, without building the rows (a scan over a finished event's stats). */
    inline fun forEachHead(f: (key: Int, teamId: Int, gp: Int) -> Unit) {
        val m = liveRows()
        if (m != null) { for ((k, s) in m) f(k, s.teamId, s.gp); return }
        val table = snapshot()
        val r = table.reader()
        for (i in 0 until table.size) { r.p = table.offset(i); val team = r.int(); f(table.key(i), team, r.int()) }
    }

    @PublishedApi internal fun liveRows(): HashMap<Int, CompStats>? = live
    override val size: Int get() = live?.size ?: rows.size
    override fun isEmpty(): Boolean = size == 0
    override fun get(key: Int): CompStats? { live?.let { return it[key] }; val i = rows.find(key); return if (i >= 0) row(i) else null }
    override fun containsKey(key: Int): Boolean = live?.containsKey(key) ?: (rows.find(key) >= 0)
    override fun put(key: Int, value: CompStats): CompStats? = thaw().put(key, value)
    override fun remove(key: Int): CompStats? = thaw().remove(key)
    override fun clear() { live = HashMap(); drop() }

    override val entries: MutableSet<MutableMap.MutableEntry<Int, CompStats>>
        get() = live?.entries ?: object : AbstractMutableSet<MutableMap.MutableEntry<Int, CompStats>>() {
            override val size: Int get() = rows.size
            override fun add(element: MutableMap.MutableEntry<Int, CompStats>): Boolean = thaw().put(element.key, element.value) == null
            override fun iterator(): MutableIterator<MutableMap.MutableEntry<Int, CompStats>> = object : MutableIterator<MutableMap.MutableEntry<Int, CompStats>> {
                var i = 0
                override fun hasNext() = i < rows.size
                override fun next(): MutableMap.MutableEntry<Int, CompStats> {
                    if (i >= rows.size) throw NoSuchElementException()
                    val at = i++
                    return java.util.AbstractMap.SimpleEntry(rows.key(at), row(at))
                }
                override fun remove() = throw UnsupportedOperationException("a finished competition's stats are read-only")
            }
        }
}

@PublishedApi internal val EMPTY_INTS = IntArray(0)
@PublishedApi internal val EMPTY_BYTES = ByteArray(0)

/**
 * A player's season lines (games, wins, losses, rating sum, MVPs and stat totals for each season, game and team).
 * This season's lines stay ordinary objects (each match day adds to them); the lines of finished seasons are packed
 * into one byte array ([pack], at each new season and when a save is read): whole numbers as variable-length bytes,
 * the rating sum as its exact double, so about a quarter of the memory and the same numbers. Reading a packed line
 * builds a fresh [SeasonLine]. A change to a finished season's line (none is made: only this season's lines change)
 * unpacks the list first, so nothing is lost. Saved as an ordinary list (see [SeasonLinesSerializer]).
 */
class SeasonLines : AbstractMutableList<SeasonLine>(), RandomAccess {
    @Volatile private var rows = FrozenRows.EMPTY
    @PublishedApi internal fun snapshot() = rows
    internal fun archive(batch: HistoryBatch) {
        val old = rows
        old.archive(batch) { if (rows === old) rows = it }
    }
    internal val mapped get() = rows.mapped
    private var n = 0
    private var live: ArrayList<SeasonLine>? = null
    // Every packed line is of a season before this one.
    private var below = Int.MIN_VALUE

    override val size: Int get() = n + (live?.size ?: 0)
    /** Lines packed (the first ones); the rest are objects. */
    val packedCount: Int get() = n
    /** Every packed line is of a season before this (lines of this season or later are never packed). */
    val packedBelow: Int get() = below

    override fun get(index: Int): SeasonLine {
        if (index < 0 || index >= size) throw IndexOutOfBoundsException("$index of $size")
        return if (index < n) decode(index) else live!![index - n]
    }

    override fun set(index: Int, element: SeasonLine): SeasonLine {
        if (index < 0 || index >= size) throw IndexOutOfBoundsException("$index of $size")
        if (index < n) thaw()
        return live!!.set(index - n, element)
    }

    override fun add(index: Int, element: SeasonLine) {
        if (index < 0 || index > size) throw IndexOutOfBoundsException("$index of $size")
        if (index < n) thaw()
        (live ?: ArrayList<SeasonLine>(2).also { live = it }).add(index - n, element)
        modCount++
    }

    override fun removeAt(index: Int): SeasonLine {
        if (index < 0 || index >= size) throw IndexOutOfBoundsException("$index of $size")
        if (index < n) thaw()
        val l = live!!
        val o = l.removeAt(index - n)
        if (l.isEmpty()) live = null
        modCount++
        return o
    }

    override fun clear() { rows = FrozenRows.EMPTY; n = 0; live = null; below = Int.MIN_VALUE; modCount++ }

    /**
     * Pack the lines of seasons before [season] (finished seasons): the leading ones, so the order never changes.
     * Called with the current season when it begins and after a save is read (no screen reads the world then).
     */
    fun pack(season: Int) {
        val l = live ?: return
        var k = 0
        while (k < l.size && l[k].season < season) k++
        if (k == 0) return
        val data = rows.payload()
        val out = VarOut(data.size + k * 40)
        out.append(data)
        val o = rows.extend(n + k)
        for (i in 0 until k) {
            val s = l[i]
            o[n + i] = out.n
            out.int(s.season - 2000); out.int(titleIndex(s.titleId)); out.int(s.teamId)
            out.int(s.gp); out.int(s.w); out.int(s.l); out.int(s.mvps); out.double(s.ratingSum); out.stats(s.s)
        }
        rows = FrozenRows(o, out.bytes()); n += k; below = maxOf(below, season)
        if (k == l.size) live = null else { l.subList(0, k).clear(); l.trimToSize() }
        modCount++
    }

    /** Every line back to an object (a change to a finished season's line). */
    private fun thaw() {
        if (n == 0) { if (live == null) live = ArrayList(2); return }
        val l = ArrayList<SeasonLine>(size + 2)
        for (i in 0 until n) l.add(decode(i))
        live?.let { l.addAll(it) }
        live = l; rows = FrozenRows.EMPTY; n = 0; below = Int.MIN_VALUE
    }

    private fun decode(i: Int): SeasonLine {
        val table = rows
        val r = table.reader(table.offset(i))
        val season = r.int() + 2000; val title = titleAt(r.int()); val team = r.int()
        val gp = r.int(); val wins = r.int(); val losses = r.int(); val mvps = r.int(); val rs = r.double()
        return SeasonLine(season, title, team, gp, wins, losses, rs, mvps, r.stats())
    }

    /**
     * Season, game, team and games of every line in order; packed lines are read in place (one reader for the scan,
     * nothing built). [f] returns false to stop.
     */
    inline fun scanHeads(f: (i: Int, season: Int, titleId: String, teamId: Int, gp: Int) -> Boolean) {
        val table = snapshot(); val r = table.reader(); val k = packedCount
        for (i in 0 until size) {
            if (i < k) {
                r.p = table.offset(i)
                val season = r.int() + 2000; val title = titleAt(r.int()); val team = r.int()
                if (!f(i, season, title, team, r.int())) return
            } else {
                val l = liveAt(i)
                if (!f(i, l.season, l.titleId, l.teamId, l.gp)) return
            }
        }
    }
    @PublishedApi internal fun liveAt(i: Int): SeasonLine = live!![i - n]
    /** The lines not packed (this season's), oldest first. */
    fun openLines(): List<SeasonLine> = live ?: emptyList()

    companion object {
        // Game ids by a small number (the same few strings in every line; numbered while the game runs, never saved).
        @Volatile private var titles: Array<String> = emptyArray()
        @Synchronized private fun add(id: String): Int { titles.indexOf(id).let { if (it >= 0) return it }; titles = titles + id; return titles.size - 1 }
        fun titleIndex(id: String): Int { val t = titles; for (i in t.indices) if (t[i] == id) return i; return add(id) }
        @PublishedApi internal fun titleAt(i: Int): String = titles[i]

        fun of(c: Collection<SeasonLine>): SeasonLines = SeasonLines().also { l -> if (c.isNotEmpty()) l.live = ArrayList(c) }

        /** Every player's lines of finished seasons packed (a new season, a save read). */
        fun packAll(w: World, indices: IntRange = w.players.indices) {
            // Roles, titles, maps and weapon classes usually have one order per game.
            // Character pools differ per player. Never retain an index across careers.
            val keys = HashMap<Int, StrDoubleMap>()
            for (i in indices) {
                val p = w.players[i]
                // New intakes and role changes leave spare map capacity. Keep every entry.
                (p.profChar as? StrDoubleMap)?.trim()
                (p.profRole as? StrDoubleMap)?.apply { trim(); shareKeys(keys) }
                (p.profTitle as? StrDoubleMap)?.apply { trim(); shareKeys(keys) }
                (p.profMap as? StrDoubleMap)?.apply { trim(); shareKeys(keys) }
                (p.profWeapon as? StrDoubleMap)?.apply { trim(); shareKeys(keys) }
                if (p.retired) {
                    p.ratingCache = null
                    p.prefCache = null
                    p.milestoneTotals = null
                    (p.caHistory as? FloatList)?.trim()
                    (p.soloHistory as? SoloHistory)?.trim()
                }
                val s = p.stats
                if (s is SeasonLines) s.pack(w.season) else if (s.isNotEmpty()) p.stats = of(s).also { it.pack(w.season) }
            }
        }
    }
}

/** Season, game, team and games of each line (packed lines read in place, without building them). */
inline fun MutableList<SeasonLine>.forEachHead(f: (season: Int, titleId: String, teamId: Int, gp: Int) -> Unit) {
    if (this is SeasonLines) scanHeads { _, s, ti, te, gp -> f(s, ti, te, gp); true } else for (l in this) f(l.season, l.titleId, l.teamId, l.gp)
}

/** The lines whose season, game and team pass [keep]; only those are built from the packed form. */
inline fun MutableList<SeasonLine>.linesWhere(keep: (season: Int, titleId: String, teamId: Int) -> Boolean): List<SeasonLine> {
    if (this !is SeasonLines) return filter { keep(it.season, it.titleId, it.teamId) }
    var out: ArrayList<SeasonLine>? = null
    scanHeads { i, s, ti, te, _ -> if (keep(s, ti, te)) (out ?: ArrayList<SeasonLine>(4).also { out = it }).add(get(i)); true }
    return out ?: emptyList()
}

/** The lines of one season (this season's are never packed: read without a scan of the finished ones). */
fun MutableList<SeasonLine>.ofSeason(season: Int): List<SeasonLine> =
    if (this is SeasonLines && season >= packedBelow) openLines().filter { it.season == season } else linesWhere { s, _, _ -> s == season }

/** Games played over all lines (packed lines read in place). */
fun MutableList<SeasonLine>.totalGames(): Int { var g = 0; forEachHead { _, _, _, gp -> g += gp }; return g }

/** Games played in the lines whose season, game and team pass [keep] (packed lines read in place). */
inline fun MutableList<SeasonLine>.gamesWhere(keep: (season: Int, titleId: String, teamId: Int) -> Boolean): Int {
    var g = 0; forEachHead { s, ti, te, gp -> if (keep(s, ti, te)) g += gp }; return g
}

/** Whether any line's season, game and team pass [keep] (packed lines read in place). */
inline fun MutableList<SeasonLine>.anyLine(keep: (season: Int, titleId: String, teamId: Int) -> Boolean): Boolean {
    if (this !is SeasonLines) return any { keep(it.season, it.titleId, it.teamId) }
    var found = false
    scanHeads { _, s, ti, te, _ -> if (keep(s, ti, te)) { found = true; false } else true }
    return found
}

/** The last line whose season, game and team pass [keep], to read (packed lines read in place; only the match is built). */
inline fun MutableList<SeasonLine>.lastLine(keep: (season: Int, titleId: String, teamId: Int) -> Boolean): SeasonLine? {
    if (this !is SeasonLines) return lastOrNull { keep(it.season, it.titleId, it.teamId) }
    var at = -1
    scanHeads { i, s, ti, te, _ -> if (keep(s, ti, te)) at = i; true }
    return if (at >= 0) get(at) else null
}

/**
 * This season's line for a game (and team; -2: any team) to add a match to. Only lines not packed can be of the
 * current season (finished seasons are packed), so only those are searched, and the line found is the one kept.
 */
fun MutableList<SeasonLine>.openLine(season: Int, titleId: String, teamId: Int = -2): SeasonLine? {
    val from = (this as? SeasonLines)?.packedCount ?: 0
    for (i in size - 1 downTo from) { val l = this[i]; if (l.season == season && l.titleId == titleId && (teamId == -2 || l.teamId == teamId)) return l }
    return null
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

/** Saves [SeasonLines] as an ordinary list of season lines (the same bytes as before) and reads them back as one. */
object SeasonLinesSerializer : KSerializer<MutableList<SeasonLine>> {
    private val inner = ListSerializer(SeasonLine.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<SeasonLine>) = encoder.encodeSerializableValue(inner, value)
    override fun deserialize(decoder: Decoder): MutableList<SeasonLine> = SeasonLines.of(decoder.decodeSerializableValue(inner))
}

/** The first season with a line (packed lines read in place), or null when there is none. */
fun MutableList<SeasonLine>.firstSeason(): Int? { var m = Int.MAX_VALUE; forEachHead { s, _, _, _ -> if (s < m) m = s }; return if (m == Int.MAX_VALUE) null else m }

/** The lines whose season, game, team and games pass [keep]; only those are built from the packed form. */
inline fun MutableList<SeasonLine>.linesWhereGp(keep: (season: Int, titleId: String, teamId: Int, gp: Int) -> Boolean): List<SeasonLine> {
    if (this !is SeasonLines) return filter { keep(it.season, it.titleId, it.teamId, it.gp) }
    var out: ArrayList<SeasonLine>? = null
    scanHeads { i, s, ti, te, gp -> if (keep(s, ti, te, gp)) (out ?: ArrayList<SeasonLine>(4).also { out = it }).add(get(i)); true }
    return out ?: emptyList()
}
