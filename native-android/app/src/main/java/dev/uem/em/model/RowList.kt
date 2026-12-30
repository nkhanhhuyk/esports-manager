package dev.uem.em.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/*
 * The short lists every player carries through a career (signed contracts, club moves), packed: in a career of seven seasons they were 13 MB of small
 * objects and grew with every season, for rows that are read when somebody opens a player's page. A row is an object only while it is being looked at.
 */

/** Words that stand in thousands of rows ("signed", "contract ended"), each kept once. Numbers of this run only: a save holds the words themselves. */
internal object Words {
    private val numbers = java.util.concurrent.ConcurrentHashMap<String, Int>()
    @Volatile private var words = arrayOfNulls<String>(128)
    private var n = 0
    fun of(s: String): Int = numbers[s] ?: synchronized(this) {
        numbers[s] ?: run {
            val a = if (n == words.size) words.copyOf(n * 2) else words
            a[n] = s; words = a
            numbers[s] = n
            n++
        }
    }
    fun at(i: Int): String = words[i]!!
}

/**
 * A list whose rows stand one after another in a byte array (their number first). Reading makes the row anew, so a change to a row is written with [set];
 * every change makes a new array, so a page reading on another thread sees the list before or after it, never in between.
 */
abstract class RowList<T : Any> : AbstractMutableList<T>(), RandomAccess {
    private var data = EMPTY_BYTES

    protected abstract fun write(out: VarOut, row: T)
    protected abstract fun read(from: VarIn): T
    protected abstract fun skip(from: VarIn)

    override val size: Int get() = count(data)
    /** Bytes the rows take. */
    internal val bytes: Int get() = data.size

    private fun count(d: ByteArray) = if (d.isEmpty()) 0 else (d[0].toInt() and 0xFF) or ((d[1].toInt() and 0xFF) shl 8)
    private fun start(d: ByteArray, index: Int): Int { val r = VarIn(d, HEAD); repeat(index) { skip(r) }; return r.p }
    private fun bytesOf(row: T): ByteArray = VarOut(32).also { write(it, row) }.bytes()
    private fun check(index: Int, last: Int) { if (index !in 0..last) throw IndexOutOfBoundsException("$index of $size") }

    /** The array with [row] in place of what stood between two rows' starts. */
    private fun splice(from: Int, to: Int, row: ByteArray, n: Int) {
        if (n == 0) { data = EMPTY_BYTES; return }
        check(n < LIMIT) { "too many rows" }
        val d = data
        val rest = if (d.isEmpty()) 0 else d.size - to
        val out = ByteArray(from + row.size + rest)
        if (d.isNotEmpty()) System.arraycopy(d, 0, out, 0, from)
        System.arraycopy(row, 0, out, from, row.size)
        if (rest > 0) System.arraycopy(d, to, out, from + row.size, rest)
        out[0] = n.toByte(); out[1] = (n shr 8).toByte()
        data = out
    }

    override fun get(index: Int): T {
        val d = data
        val n = count(d)
        if (index !in 0 until n) throw IndexOutOfBoundsException("$index of $n")
        return read(VarIn(d, start(d, index)))
    }

    override fun add(index: Int, element: T) {
        val n = size
        check(index, n)
        val at = if (n == 0) HEAD else if (index == n) data.size else start(data, index)
        splice(at, at, bytesOf(element), n + 1)
        modCount++
    }

    override fun addAll(elements: Collection<T>): Boolean {
        if (elements.isEmpty()) return false
        val out = VarOut(elements.size * 16 + 16)
        for (x in elements) write(out, x)
        val n = size
        val at = if (n == 0) HEAD else data.size
        splice(at, at, out.bytes(), n + elements.size)
        modCount++
        return true
    }

    override fun set(index: Int, element: T): T {
        val old = get(index)
        val from = start(data, index)
        splice(from, start(data, index + 1), bytesOf(element), size)
        return old
    }

    override fun removeAt(index: Int): T {
        val old = get(index)
        splice(start(data, index), start(data, index + 1), EMPTY_BYTES, size - 1)
        modCount++
        return old
    }

    override fun clear() { data = EMPTY_BYTES; modCount++ }

    /** From the first row to the last in one go. */
    override fun iterator(): MutableIterator<T> = object : MutableIterator<T> {
        private var d = data
        private var r = VarIn(d, HEAD)
        private var i = 0
        private var taken = false
        override fun hasNext() = i < count(d)
        override fun next(): T { if (!hasNext()) throw NoSuchElementException(); i++; taken = true; return read(r) }
        override fun remove() { check(taken); taken = false; removeAt(--i); d = data; r = VarIn(d, start(d, i)) }
    }

    private companion object { const val HEAD = 2; const val LIMIT = 65_536 }
}

/** A player's club moves ([CareerEntry]), oldest first: seven to nine bytes each. */
class CareerLog : RowList<CareerEntry>() {
    override fun write(out: VarOut, row: CareerEntry) { out.int(row.season); out.int(row.day); out.int(row.teamId); out.int(Words.of(row.type)); out.int(row.intakePotential) }
    override fun read(from: VarIn) = CareerEntry(from.int(), from.int(), from.int(), Words.at(from.int()), from.int())
    override fun skip(from: VarIn) { repeat(5) { from.skip() } }
}

/** A player's contracts and departures ([ContractRec]), oldest first: a dozen bytes each. */
class ContractLog : RowList<ContractRec>() {
    /** Amounts of money: nothing, whole numbers or exact ones, told by two bits each. */
    override fun write(out: VarOut, row: ContractRec) {
        out.int(row.day); out.int(row.season); out.int(row.teamId); out.int(row.until); out.int(Words.of(row.type))
        var kinds = 0
        for (i in 0 until 4) kinds = kinds or (kind(money(row, i)) shl (2 * i))
        out.int(kinds)
        for (i in 0 until 4) { val v = money(row, i); when (kind(v)) { 1 -> out.long(v.toLong()); 2 -> out.double(v) } }
    }
    private fun money(r: ContractRec, i: Int) = when (i) { 0 -> r.salary; 1 -> r.signing; 2 -> r.buyout; else -> r.perf }
    private fun kind(v: Double) = if (!VarOut.wholeNumber(v)) 2 else if (v == 0.0) 0 else 1
    private fun money(from: VarIn, kind: Int) = when (kind) { 0 -> 0.0; 1 -> from.long().toDouble(); else -> from.double() }
    override fun read(from: VarIn): ContractRec {
        val day = from.int(); val season = from.int(); val team = from.int(); val until = from.int(); val type = Words.at(from.int()); val kinds = from.int()
        val salary = money(from, kinds and 3); val signing = money(from, (kinds shr 2) and 3); val buyout = money(from, (kinds shr 4) and 3); val perf = money(from, (kinds shr 6) and 3)
        return ContractRec(day, season, team, salary, until, type, signing, buyout, perf)
    }
    override fun skip(from: VarIn) {
        repeat(5) { from.skip() }
        val kinds = from.int()
        for (i in 0 until 4) when ((kinds shr (2 * i)) and 3) { 1 -> from.skip(); 2 -> from.double() }
    }
}

/** Saved as the ordinary list of moves it always was. */
object CareerLogSerializer : KSerializer<MutableList<CareerEntry>> {
    private val plain = ListSerializer(CareerEntry.serializer())
    override val descriptor: SerialDescriptor get() = plain.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<CareerEntry>) = encoder.encodeSerializableValue(plain, value)
    override fun deserialize(decoder: Decoder): MutableList<CareerEntry> = CareerLog().apply { addAll(decoder.decodeSerializableValue(plain)) }
}

/** Saved as the ordinary list of contracts it always was. */
object ContractLogSerializer : KSerializer<MutableList<ContractRec>> {
    private val plain = ListSerializer(ContractRec.serializer())
    override val descriptor: SerialDescriptor get() = plain.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<ContractRec>) = encoder.encodeSerializableValue(plain, value)
    override fun deserialize(decoder: Decoder): MutableList<ContractRec> = ContractLog().apply { addAll(decoder.decodeSerializableValue(plain)) }
}
