package dev.uem.em.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.protobuf.ProtoBuf
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/*
 * Finished competitions from two or more seasons ago keep their stages, registrations and qualification ledger packed:
 * protobuf-encoded and deflated inside the competition itself ([Competition.packed]), so the save stays one
 * self-contained file and the old events stay complete. A 2047 world of seven games held 35 MB of these details,
 * nearly all of them for events nobody opens again; packed they take about a tenth of that.
 *
 * Reading goes through views ([PackedStages], [PackedRegistrations], [PackedEntries]) that unpack the details on first
 * use into a small cache of recently used events ([CompPacking]). A change made to an unpacked event (a field of one of
 * its stages, a registration) is written back into the packed bytes when the event leaves the cache and before every
 * save, so nothing is lost.
 */

/** A collection whose contents are packed in its owner: saved as empty (the owner saves the packed bytes). */
interface PackedView

/** What a packed competition keeps in its [Competition.packed] bytes. */
@Serializable
class CompDetail(
    val stages: MutableList<Stage> = ArrayList(),
    val registrations: MutableMap<Int, Registration> = LinkedHashMap(),
    val entries: MutableList<QualEntry> = ArrayList(),
)

/** A competition's stages: an ordinary list on the wire (empty while the competition is packed). */
object StagesSerializer : KSerializer<MutableList<Stage>> {
    private val inner = ListSerializer(Stage.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<Stage>) = encoder.encodeSerializableValue(inner, if (value is PackedView) emptyList() else value)
    override fun deserialize(decoder: Decoder): MutableList<Stage> = decoder.decodeSerializableValue(inner).let { it as? ArrayList<Stage> ?: ArrayList(it) }
}

/** A competition's registrations: an ordinary map on the wire (empty while the competition is packed). */
object RegistrationsSerializer : KSerializer<MutableMap<Int, Registration>> {
    private val inner = MapSerializer(Int.serializer(), Registration.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableMap<Int, Registration>) = encoder.encodeSerializableValue(inner, if (value is PackedView) emptyMap() else value)
    override fun deserialize(decoder: Decoder): MutableMap<Int, Registration> = decoder.decodeSerializableValue(inner).let { it as? LinkedHashMap<Int, Registration> ?: LinkedHashMap(it) }
}

/** A competition's qualification ledger: an ordinary list on the wire (empty while the competition is packed). */
object EntriesSerializer : KSerializer<MutableList<QualEntry>> {
    private val inner = ListSerializer(QualEntry.serializer())
    override val descriptor: SerialDescriptor get() = inner.descriptor
    override fun serialize(encoder: Encoder, value: MutableList<QualEntry>) = encoder.encodeSerializableValue(inner, if (value is PackedView) emptyList() else value)
    override fun deserialize(decoder: Decoder): MutableList<QualEntry> = decoder.decodeSerializableValue(inner).let { it as? ArrayList<QualEntry> ?: ArrayList(it) }
}

/**
 * A packed competition's stages. Reads and changes go to its unpacked details (see [CompPacking.detail]); once the
 * competition is unpacked for good, to its own list. Equal only to itself, so saving never unpacks it to compare.
 */
class PackedStages(private val c: Competition) : AbstractMutableList<Stage>(), RandomAccess, PackedView {
    private fun real(): MutableList<Stage> = c.stages.let { if (it === this) CompPacking.detail(c).stages else it }
    override val size: Int get() = real().size
    override fun get(index: Int): Stage = real()[index]
    override fun set(index: Int, element: Stage): Stage = real().set(index, element)
    override fun add(index: Int, element: Stage) = real().add(index, element)
    override fun removeAt(index: Int): Stage = real().removeAt(index)
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/** A packed competition's qualification ledger (see [PackedStages]). */
class PackedEntries(private val c: Competition) : AbstractMutableList<QualEntry>(), RandomAccess, PackedView {
    private fun real(): MutableList<QualEntry> = c.entries.let { if (it === this) CompPacking.detail(c).entries else it }
    override val size: Int get() = real().size
    override fun get(index: Int): QualEntry = real()[index]
    override fun set(index: Int, element: QualEntry): QualEntry = real().set(index, element)
    override fun add(index: Int, element: QualEntry) = real().add(index, element)
    override fun removeAt(index: Int): QualEntry = real().removeAt(index)
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/** A packed competition's registrations (see [PackedStages]). */
class PackedRegistrations(private val c: Competition) : AbstractMutableMap<Int, Registration>(), PackedView {
    private fun real(): MutableMap<Int, Registration> = c.registrations.let { if (it === this) CompPacking.detail(c).registrations else it }
    override val size: Int get() = real().size
    override fun isEmpty(): Boolean = real().isEmpty()
    override fun get(key: Int): Registration? = real()[key]
    override fun containsKey(key: Int): Boolean = real().containsKey(key)
    override fun put(key: Int, value: Registration): Registration? = real().put(key, value)
    override fun remove(key: Int): Registration? = real().remove(key)
    override fun clear() = real().clear()
    override val entries: MutableSet<MutableMap.MutableEntry<Int, Registration>> get() = real().entries
    override val keys: MutableSet<Int> get() = real().keys
    override val values: MutableCollection<Registration> get() = real().values
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/**
 * Packing and unpacking of finished competitions' details (see the top of this file): the protobuf of a
 * [CompDetail], packed by [Blob].
 */
@OptIn(ExperimentalSerializationApi::class)
object CompPacking {
    /** Unpacked details kept at once (most recently used first). */
    private const val KEEP = 48

    private class Slot(val detail: CompDetail, var crc: Long, val broken: Boolean = false)

    private val cache = object : LinkedHashMap<Competition, Slot>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Competition, Slot>): Boolean {
            if (size <= KEEP) return false
            writeBack(eldest.key, eldest.value)
            return true
        }
    }

    /** The competition's details become views over its packed bytes (a packed competition just decoded). */
    fun attach(c: Competition) {
        c.stages = PackedStages(c)
        c.registrations = PackedRegistrations(c)
        c.entries = PackedEntries(c)
    }

    fun isPacked(c: Competition) = c.packed.isNotEmpty()

    /** Day of a competition's last series (its start when nothing was played). */
    fun endDayOf(w: World, c: Competition): Int {
        var d = c.startDay
        // A packed event's stages are read without keeping them (a pass over every old event once).
        val stages = if (c.packed.isNotEmpty()) synchronized(cache) { cache[c]?.detail?.stages } ?: decodeOrNull(c.packed)?.stages.orEmpty() else c.stages
        for (s in stages) for (fid in s.fixtureIds) w.fixtures.getOrNull(fid)?.let { if (it.day > d) d = it.day }
        return d
    }

    /** Events packed while the save was read (before the fixtures were there) get their end day once it is loaded. */
    fun endDays(w: World) {
        for (c in w.comps) if (c.packed.isNotEmpty() && c.endDay <= 0) c.endDay = endDayOf(w, c)
    }

    /**
     * Packs a finished competition's details, keeping its end day first (without the world, while a save is read:
     * see [endDays]). False if it is not finished or already packed.
     */
    fun pack(w: World?, c: Competition): Boolean {
        if (c.status != 2 || c.packed.isNotEmpty()) return false
        if (c.endDay <= 0 && w != null) c.endDay = endDayOf(w, c)
        val raw = ProtoBuf.encodeToByteArray(CompDetail.serializer(), CompDetail(c.stages, c.registrations, c.entries))
        c.packed = compress(raw)
        attach(c)
        return true
    }

    /** Packs every finished competition from two or more seasons ago (on loading a save and at each season's end). */
    fun packOld(w: World): Int {
        var n = 0
        for (c in w.comps) if (c.status == 2 && c.season <= w.season - 2 && c.packed.isEmpty() && pack(w, c)) n++
        return n
    }

    /** A packed competition's details, unpacked (kept among the recently used ones). */
    fun detail(c: Competition): CompDetail = slot(c).detail

    private fun slot(c: Competition): Slot {
        synchronized(cache) { cache[c]?.let { return it } }
        val bytes = c.packed
        // Unpacked for good meanwhile: its own collections.
        if (bytes.isEmpty()) return Slot(CompDetail(c.stages, c.registrations, c.entries), 0, broken = true)
        val s = try {
            val raw = decompress(bytes)
            Slot(ProtoBuf.decodeFromByteArray(CompDetail.serializer(), raw), crc(raw))
        } catch (e: Exception) {
            // Damaged bytes (never expected: the save checks every block): shown empty, and the bytes are kept as
            // they are (never written back), so nothing more is lost.
            Slot(CompDetail(), 0, broken = true)
        }
        synchronized(cache) {
            cache[c]?.let { return it }
            cache[c] = s
        }
        return s
    }

    /** The competition's details back in its own collections (for good, until it is packed again). */
    fun unpack(c: Competition) {
        if (c.packed.isEmpty()) return
        val s = slot(c)
        if (s.broken) return
        synchronized(cache) { cache.remove(c) }
        c.stages = s.detail.stages
        c.registrations = s.detail.registrations
        c.entries = s.detail.entries
        c.packed = ByteArray(0)
    }

    /** Changes made to unpacked details go into the packed bytes (before saving). */
    fun flush() {
        synchronized(cache) { for ((c, s) in cache) writeBack(c, s) }
    }

    /** Forgets every unpacked detail (changes written back first): another world was loaded. */
    fun clear() {
        synchronized(cache) {
            for ((c, s) in cache) writeBack(c, s)
            cache.clear()
        }
    }

    private fun writeBack(c: Competition, s: Slot) {
        if (s.broken || c.packed.isEmpty()) return
        val raw = ProtoBuf.encodeToByteArray(CompDetail.serializer(), s.detail)
        val k = crc(raw)
        if (k != s.crc) {
            c.packed = compress(raw)
            s.crc = k
        }
    }

    private fun crc(raw: ByteArray) = Blob.crc(raw)
    private fun compress(raw: ByteArray) = Blob.compress(raw)
    private fun decompress(b: ByteArray) = Blob.decompress(b)

    private fun decodeOrNull(bytes: ByteArray): CompDetail? =
        try { ProtoBuf.decodeFromByteArray(CompDetail.serializer(), decompress(bytes)) } catch (e: Exception) { null }
}

/**
 * Packed bytes (old events' details, old news and solo queue weeks): a version byte (1), the raw length and the CRC-32
 * of the raw bytes (4 bytes each, big-endian), then the raw bytes deflated.
 */
object Blob {
    private const val VERSION: Byte = 1
    private const val HEAD = 9

    fun crc(raw: ByteArray) = CRC32().apply { update(raw) }.value

    fun compress(raw: ByteArray): ByteArray {
        val d = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        try {
            d.setInput(raw); d.finish()
            val out = java.io.ByteArrayOutputStream(HEAD + maxOf(64, raw.size / 4))
            val k = crc(raw).toInt()
            out.write(VERSION.toInt())
            for (v in intArrayOf(raw.size, k)) for (sh in intArrayOf(24, 16, 8, 0)) out.write(v ushr sh and 0xff)
            val buf = ByteArray(8192)
            while (!d.finished()) { val n = d.deflate(buf); out.write(buf, 0, n) }
            return out.toByteArray()
        } finally { d.end() }
    }

    private fun readInt(b: ByteArray, at: Int) = (b[at].toInt() and 0xff shl 24) or (b[at + 1].toInt() and 0xff shl 16) or (b[at + 2].toInt() and 0xff shl 8) or (b[at + 3].toInt() and 0xff)

    fun decompress(b: ByteArray): ByteArray {
        if (b.size < HEAD || b[0] != VERSION) throw java.io.IOException("packed data: unknown format")
        val n = readInt(b, 1)
        if (n < 0 || n > (1 shl 28)) throw java.io.IOException("packed data: bad length $n")
        val raw = ByteArray(n)
        val inf = Inflater(true)
        try {
            inf.setInput(b, HEAD, b.size - HEAD)
            var off = 0
            while (off < n) {
                val k = inf.inflate(raw, off, n - off)
                if (k == 0 && (inf.finished() || inf.needsInput())) break
                off += k
            }
            if (off != n) throw java.io.IOException("packed data: $off of $n bytes")
        } finally { inf.end() }
        if (crc(raw).toInt() != readInt(b, 5)) throw java.io.IOException("packed data: checksum mismatch")
        return raw
    }
}
