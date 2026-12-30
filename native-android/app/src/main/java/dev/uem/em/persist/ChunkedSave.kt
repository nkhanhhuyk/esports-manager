package dev.uem.em.persist

import dev.uem.em.model.Beside
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.Tables
import dev.uem.em.model.VarIn
import dev.uem.em.model.VarOut
import dev.uem.em.model.World
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.CompositeEncoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.protobuf.ProtoBuf
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The save format since December 2026 (format 2). The old format encoded the whole world (and the box scores not
 * yet paged out) into one protobuf byte array before compressing it: a long career needed one array of well over
 * 64 MB, and growing it to 128 MB ran a phone out of memory (OutOfMemoryError in ProtoBuf.encodeToByteArray).
 *
 * Format 2 is a sequence of independent blocks: the world without its large collections ("core"), then each large
 * collection (players, fixtures, competitions, news...) in chunks of a few megabytes, then the unpaged box scores.
 * Every block is protobuf-encoded and deflated on its own, several at a time on the phone's cores, with a CRC per
 * block; reading decodes the blocks in parallel and appends each chunk to its collection in order. No buffer larger
 * than one chunk exists at any time, and the same world reads back exactly (SaveFormatTest).
 *
 * File: "UEMSAVE2" (8 bytes), int format version, then blocks: int section (-1 core, -2 box scores, >= 0 the
 * world's element index), int part, int raw length, int compressed length, int CRC-32 of the raw bytes, the
 * compressed bytes; a block with section -9 ends the file. Old saves (gzip) still load (SaveStore.read).
 *
 * Version 3 (30 December 2026): the chunks of players and competitions keep their plain tables (attributes, knowledge of characters,
 * finished seasons, statistics of finished events) as they lie in memory, behind the records (model/Tables.kt); the section number of
 * such a block has [TABLES] added, and it starts with the length of its records. A career of nine seasons unpacks to less than half,
 * and opens and saves that much sooner. Version 2 is read as before.
 */
@OptIn(ExperimentalSerializationApi::class)
object ChunkedSave {
    val MAGIC = "UEMSAVE2".toByteArray()
    const val VERSION = 3
    /** Added to the section number of a chunk whose tables follow its records. */
    const val TABLES = 1 shl 16
    const val CORE = -1
    const val RECORDS = -2
    const val END = -9
    /** Collections with fewer elements than this stay in the core block. */
    private const val MIN_SPLIT = 400
    /** Target raw size of a chunk (estimated from the collection's first elements). */
    private const val CHUNK_BYTES = 3 shl 20

    private val proto = ProtoBuf
    private val protoAll = ProtoBuf { encodeDefaults = true }

    /** A large collection of the world: its element index and name, the live object and its serializer. */
    class Part(val index: Int, val name: String, val value: Any, val serializer: KSerializer<Any?>) {
        val size get() = when (value) { is Collection<*> -> value.size; is Map<*, *> -> value.size; else -> 0 }
    }

    // ------------------------------------------------------------------ splitting the world

    /**
     * Encodes the world through a wrapper that, for the chosen top-level elements, hands the real encoder an empty
     * collection instead and remembers the real one (with the serializer the generated code passes for it).
     * A [survey] only wants to know the collections: it passes nothing else on. Protobuf cannot write a null when every element
     * is asked for, and one lies in places a survey has no business in: a save with an unfinished live series (whose games
     * have no replay any more once it is left) could be written but not opened again until 30 December 2026.
     */
    private class Splitter(val survey: Boolean = false, val pick: (Int, Any?) -> Boolean) {
        val parts = ArrayList<Part>()
        fun strategy(): SerializationStrategy<World> = object : SerializationStrategy<World> {
            override val descriptor: SerialDescriptor = World.serializer().descriptor
            override fun serialize(encoder: Encoder, value: World) = World.serializer().serialize(Enc(encoder), value)
        }
        private inner class Enc(val d: Encoder) : Encoder by d {
            override fun beginStructure(descriptor: SerialDescriptor): CompositeEncoder = Comp(d.beginStructure(descriptor))
        }
        private inner class Comp(val c: CompositeEncoder) : CompositeEncoder by c {
            @Suppress("UNCHECKED_CAST")
            override fun <T> encodeSerializableElement(descriptor: SerialDescriptor, index: Int, serializer: SerializationStrategy<T>, value: T) {
                if (pick(index, value) && serializer is KSerializer<*>) {
                    val empty: Any = when (value) { is Map<*, *> -> LinkedHashMap<Any?, Any?>(); else -> ArrayList<Any?>() }
                    parts.add(Part(index, descriptor.getElementName(index), value as Any, serializer as KSerializer<Any?>))
                    if (!survey) c.encodeSerializableElement(descriptor, index, serializer, empty as T)
                } else if (!survey) c.encodeSerializableElement(descriptor, index, serializer, value)
            }
            override fun <T : Any> encodeNullableSerializableElement(descriptor: SerialDescriptor, index: Int, serializer: SerializationStrategy<T>, value: T?) {
                if (survey) return
                c.encodeNullableSerializableElement(descriptor, index, serializer, value)
            }
        }
    }

    private fun splittable(v: Any?) = (v is dev.uem.em.model.TransferLog && v.size >= MIN_SPLIT) || (v is java.util.ArrayList<*> && v.size >= MIN_SPLIT) || ((v is java.util.HashMap<*, *>) && v.size >= MIN_SPLIT)

    /** The world's large collections (live objects), for writing and for the size report. */
    fun parts(w: World): Pair<ByteArray, List<Part>> {
        val s = Splitter { _, v -> splittable(v) }
        val core = proto.encodeToByteArray(s.strategy(), w)
        return core to s.parts
    }

    /** Every top-level collection of a (decoded) world, empty or not, by element index (the live objects to fill). */
    private fun allCollections(w: World): Map<Int, Part> {
        val s = Splitter(survey = true) { _, v -> v is dev.uem.em.model.TransferLog || v is java.util.ArrayList<*> || v is java.util.HashMap<*, *> }
        protoAll.encodeToByteArray(s.strategy(), w)
        return s.parts.associateBy { it.index }
    }

    // ------------------------------------------------------------------ chunks

    /** A collection cut into chunks of about [CHUNK_BYTES] (the size of its first elements tells how many per chunk). */
    private fun slices(p: Part): List<Any> {
        val v = p.value
        val n = p.size
        if (n == 0) return emptyList()
        val sample = minOf(n, 64)
        val sampleBytes = when (v) {
            is List<*> -> encode(p, ArrayList(v.subList(0, sample)), true).size
            is Map<*, *> -> proto.encodeToByteArray(p.serializer, LinkedHashMap(v.entries.take(sample).associate { it.key to it.value })).size
            else -> 0
        }
        val per = (CHUNK_BYTES.toLong() * sample / maxOf(1, sampleBytes)).toInt().coerceIn(16, 50_000)
        return when (v) {
            // Immutable transfer rows are read by the encoder on demand, like other list slices.
            is dev.uem.em.model.TransferLog -> (0 until n step per).map { v.subList(it,minOf(n,it+per)) }
            is List<*> -> (0 until n step per).map { ArrayList(v.subList(it, minOf(n, it + per))) }
            is Map<*, *> -> v.entries.chunked(per).map { ch -> LinkedHashMap<Any?, Any?>().also { m -> for (e in ch) m[e.key] = e.value } }
            else -> emptyList()
        }
    }

    private class Block(val section: Int, val part: Int, val raw: Int, val crc: Long, val data: ByteArray)

    /** A chunk of a collection as bytes; with [tables] and for the collections that have some: the length of the records, the records, their tables. */
    private fun encode(p: Part, chunk: Any, tables: Boolean): ByteArray {
        if (!tables || chunk !is List<*> || !Tables.has(p.name)) return proto.encodeToByteArray(p.serializer, chunk)
        val records = Beside.tables { proto.encodeToByteArray(p.serializer, chunk) }
        val out = VarOut(records.size * 2 + 64)
        val n = records.size
        out.append(byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte()))
        out.append(records)
        Tables.write(p.name, chunk, out)
        return out.bytes()
    }

    /** A chunk back from its bytes. */
    private fun decode(p: Part, tables: Boolean, raw: ByteArray, names: Wire.Names, interner: Interner): Any? {
        if (!tables) return Wire.read(p.serializer, raw, names, interner)
        if (raw.size < 4) throw java.io.IOException("damaged save block")
        val n = java.nio.ByteBuffer.wrap(raw).int
        if (n < 0 || n > raw.size - 4) throw java.io.IOException("damaged save block")
        val v = Wire.read(p.serializer, raw.copyOfRange(4, 4 + n), names, interner)
        Tables.read(p.name, v as List<*>, VarIn(raw, 4 + n)) { interner.intern(it) }
        return v
    }

    private fun pack(section: Int, part: Int, raw: ByteArray): Block {
        val crc = CRC32().apply { update(raw) }.value
        val d = Deflater(Deflater.BEST_SPEED, true)
        d.setInput(raw); d.finish()
        val out = java.io.ByteArrayOutputStream(maxOf(64, raw.size / 3))
        val buf = ByteArray(1 shl 16)
        while (!d.finished()) { val k = d.deflate(buf); out.write(buf, 0, k) }
        d.end()
        return Block(section, part, raw.size, crc, out.toByteArray())
    }

    private fun unpack(b: Block): ByteArray {
        val raw = ByteArray(b.raw)
        val inf = Inflater(true)
        inf.setInput(b.data)
        var off = 0
        while (off < raw.size) { val k = inf.inflate(raw, off, raw.size - off); if (k == 0 && (inf.finished() || inf.needsInput())) break; off += k }
        inf.end()
        if (off != raw.size) throw java.io.IOException("save block ${b.section}/${b.part}: ${off} of ${raw.size} bytes")
        if (CRC32().apply { update(raw) }.value != b.crc) throw java.io.IOException("save block ${b.section}/${b.part}: checksum mismatch (damaged file)")
        return raw
    }

    /** Threads a save or load uses when memory allows (each writing thread holds a block of about [CHUNK_BYTES] being encoded). */
    fun threads() = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)

    /** Time spent in each step of the last save / load (milliseconds), for the settings screen and the tests. */
    @Volatile var lastTimings: String = ""

    // ------------------------------------------------------------------ writing

    /** ([tables] false writes version 2, for the tests: what the game wrote until December 2026.) */
    fun write(w: World, records: List<MatchRecord>, out: OutputStream, threads: Int = threads(), tables: Boolean = true) {
        val t0 = System.nanoTime()
        // Changes to unpacked details of packed events go into their packed bytes first.
        dev.uem.em.model.CompPacking.flush()
        val (core, parts) = parts(w)
        val t1 = System.nanoTime()
        val dos = DataOutputStream(out)
        dos.write(MAGIC); dos.writeInt(if (tables) VERSION else 2)
        val pool = Executors.newFixedThreadPool(threads)
        try {
            // Jobs in file order; at most a few blocks in memory at once.
            val jobs = ArrayList<Callable<Block>>()
            jobs.add(Callable { pack(CORE, 0, core) })
            for (p in parts) slices(p).forEachIndexed { k, sl -> jobs.add(Callable { pack(if (tables && Tables.has(p.name)) p.index + TABLES else p.index, k, encode(p, sl, tables)) }) }
            if (records.isNotEmpty()) records.chunked(500).forEachIndexed { k, ch -> jobs.add(Callable { pack(RECORDS, k, proto.encodeToByteArray(ListSerializer(MatchRecord.serializer()), ch)) }) }
            val window = threads * 2
            val pending = ArrayDeque<Future<Block>>()
            var next = 0
            while (next < jobs.size || pending.isNotEmpty()) {
                while (next < jobs.size && pending.size < window) pending.addLast(pool.submit(jobs[next++]))
                val b = pending.removeFirst().get()
                dos.writeInt(b.section); dos.writeInt(b.part); dos.writeInt(b.raw); dos.writeInt(b.data.size); dos.writeLong(b.crc); dos.write(b.data)
            }
            dos.writeInt(END); dos.writeInt(0); dos.writeInt(0); dos.writeInt(0); dos.writeLong(0)
            dos.flush()
        } catch (e: java.util.concurrent.ExecutionException) {
            throw (e.cause ?: e)
        } finally { pool.shutdownNow() }
        lastTimings = "split ${(t1 - t0) / 1_000_000} ms, encode + compress + write ${(System.nanoTime() - t1) / 1_000_000} ms (${parts.size} collections in chunks, $threads thread${if (threads == 1) "" else "s"})"
    }

    // ------------------------------------------------------------------ reading

    /** Whether a stream starts with the format-2 header (it is left positioned after the header if so). */
    fun isFormat2(head: ByteArray) = head.size >= MAGIC.size && MAGIC.indices.all { head[it] == MAGIC[it] }

    fun read(input: InputStream, scratch: java.io.File? = null): Pair<World, List<MatchRecord>> {
        val history = scratch?.let { dev.uem.em.model.HistoryBatch(it) }
        val t0 = System.nanoTime()
        val dis = DataInputStream(input)
        val head = ByteArray(MAGIC.size); dis.readFully(head)
        if (!isFormat2(head)) throw java.io.IOException("not a format-2 save")
        val ver = dis.readInt()
        if (ver > VERSION) throw java.io.IOException("This save comes from a newer version of the game (format $ver)")
        // Reading blocks is mostly I/O on the calling thread. On dual-core devices both cores can decode.
        val readers = Runtime.getRuntime().availableProcessors().coerceIn(1, 6)
        val pool = Executors.newFixedThreadPool(readers)
        val interner = Interner()
        val failures = Wire.failures.get()
        try {
            var world: World? = null
            var targets: Map<Int, Part> = emptyMap()
            val records = ArrayList<MatchRecord>()
            val window = readers + 1
            // (block, its decoded value) in file order; appended in order as they complete.
            val pending = ArrayDeque<Pair<Block, Future<Any?>>>()
            fun apply(b: Block, v: Any?) {
                when (b.section) {
                    CORE -> {}
                    RECORDS -> @Suppress("UNCHECKED_CAST") records.addAll(v as List<MatchRecord>)
                    else -> {
                        val t = targets[b.section and TABLES - 1] ?: throw java.io.IOException("save block for an unknown collection ${b.section}")
                        // Release frozen tables as chunks arrive, before the entire save is resident.
                        if (history != null && t.name == "comps" && v is List<*>) {
                            for (c in v) history.competition(c as dev.uem.em.model.Competition)
                        }
                        @Suppress("UNCHECKED_CAST")
                        when (val live = t.value) {
                            is MutableList<*> -> (live as MutableList<Any?>).addAll(v as List<Any?>)
                            is MutableMap<*, *> -> (live as MutableMap<Any?, Any?>).putAll(v as Map<Any?, Any?>)
                        }
                    }
                }
            }
            while (true) {
                val section = dis.readInt(); val part = dis.readInt(); val raw = dis.readInt(); val comp = dis.readInt(); val crc = dis.readLong()
                if (section == END) break
                if (raw < 0 || comp < 0 || raw > (1 shl 30)) throw java.io.IOException("damaged save block header")
                val data = ByteArray(comp); dis.readFully(data)
                val b = Block(section, part, raw, crc, data)
                if (section == CORE) {
                    // The core first (everything else is appended to it).
                    while (pending.isNotEmpty()) { val (pb, f) = pending.removeFirst(); apply(pb, f.get()) }
                    world = Wire.read(World.serializer(), unpack(b), Wire.Names(interner), interner).also { w -> settle(w.players, w.season); settle(w.comps, w.season) }
                    targets = allCollections(world)
                    continue
                }
                val season = world?.season ?: 0
                if (section == RECORDS) pending.addLast(b to pool.submit(Callable { Wire.read(ListSerializer(MatchRecord.serializer()), unpack(b), Wire.Names(interner), interner) }))
                else {
                    val p = targets[section and TABLES - 1] ?: throw java.io.IOException("save block before the world (section $section)")
                    pending.addLast(b to pool.submit(Callable { settle(decode(p, section >= TABLES, unpack(b), Wire.Names(interner), interner), season) }))
                }
                while (pending.size >= window) { val (pb, f) = pending.removeFirst(); apply(pb, f.get()) }
            }
            while (pending.isNotEmpty()) { val (pb, f) = pending.removeFirst(); apply(pb, f.get()) }
            history?.flush()
            // (Names are shared as they are read, except in a block that only the library could read.)
            if (Wire.failures.get() != failures) world?.let { interner.players(it) }
            lastTimings = "read + decode ${(System.nanoTime() - t0) / 1_000_000} ms"
            return (world ?: throw java.io.IOException("save without a world")) to records
        } catch (e: java.util.concurrent.ExecutionException) {
            throw (e.cause ?: e)
        } finally { pool.shutdownNow() }
    }

    /**
     * A decoded chunk made compact at once, on its worker, as loading does afterwards anyway: finished competitions'
     * player stats packed, and the details of those from two or more seasons ago (a save written before they were
     * packed; their end days are found once the fixtures are in, see SaveStore.fixUp). Decoded, these are full hash
     * maps and lists; packing each chunk as it arrives keeps the reading of a long career from holding every season's
     * at the same time (a 2047 career ran out of memory there).
     */
    private fun settle(v: Any?, season: Int): Any? {
        if (v is List<*>) for (x in v) {
            if (x is dev.uem.em.model.Competition) {
                x.settleStats()
                if (x.status == 2 && season > 0 && x.season <= season - 2) dev.uem.em.model.CompPacking.pack(null, x)
            }
            // Players' lines of finished seasons, packed the same way.
            if (x is dev.uem.em.model.Player) {
                x.roles = dev.uem.em.model.RoleLists.of(x.roles)
                if (season > 0) (x.stats as? dev.uem.em.model.SeasonLines)?.pack(season)
            }
        }
        return v
    }

    // ------------------------------------------------------------------ the core block alone

    private fun readHeader(dis: DataInputStream): Int {
        val head = ByteArray(MAGIC.size); dis.readFully(head)
        if (!isFormat2(head)) throw java.io.IOException("not a format-2 save")
        val ver = dis.readInt()
        if (ver > VERSION) throw java.io.IOException("This save comes from a newer version of the game (format $ver)")
        return ver
    }

    private fun readBlock(dis: DataInputStream): Block? {
        val section = dis.readInt(); val part = dis.readInt(); val raw = dis.readInt(); val comp = dis.readInt(); val crc = dis.readLong()
        if (section == END) return null
        if (raw < 0 || comp < 0 || raw > (1 shl 30)) throw java.io.IOException("damaged save block header")
        val data = ByteArray(comp); dis.readFully(data)
        return Block(section, part, raw, crc, data)
    }

    private fun writeBlock(dos: DataOutputStream, b: Block) {
        dos.writeInt(b.section); dos.writeInt(b.part); dos.writeInt(b.raw); dos.writeInt(b.data.size); dos.writeLong(b.crc); dos.write(b.data)
    }

    /**
     * The world's first block only: its name, seed, season, day and everything small, with the large collections
     * (players, fixtures, competitions...) empty. For the save list, export and import, without reading the rest.
     */
    fun readCore(input: InputStream): World {
        val dis = DataInputStream(input)
        readHeader(dis)
        val b = readBlock(dis) ?: throw java.io.IOException("save without a world")
        if (b.section != CORE) throw java.io.IOException("save without a world")
        return Wire.read(World.serializer(), unpack(b))
    }

    /**
     * Copy a save, changing only its first block (the world's name, its box-score folder): every other block is
     * copied as it is, its checksum checked on the way. One block at a time is in memory, never the world.
     */
    fun rewriteCore(input: InputStream, out: OutputStream, change: (World) -> Unit): World {
        val dis = DataInputStream(input)
        val ver = readHeader(dis)
        val dos = DataOutputStream(out)
        dos.write(MAGIC); dos.writeInt(ver)
        var core: World? = null
        while (true) {
            val b = readBlock(dis) ?: break
            if (b.section == CORE) {
                val w = proto.decodeFromByteArray(World.serializer(), unpack(b))
                change(w)
                // The core's large collections are empty (they follow in their own blocks), so it is encoded whole.
                writeBlock(dos, pack(CORE, 0, proto.encodeToByteArray(World.serializer(), w)))
                core = w
            } else {
                if (core == null) throw java.io.IOException("save block before the world (section ${b.section})")
                unpack(b)
                writeBlock(dos, b)
            }
        }
        dos.writeInt(END); dos.writeInt(0); dos.writeInt(0); dos.writeInt(0); dos.writeLong(0)
        dos.flush()
        return core ?: throw java.io.IOException("save without a world")
    }

    // ------------------------------------------------------------------ size report

    /** Raw (protobuf) bytes of the core and of each large collection, largest first: what makes a save big. */
    fun sizes(w: World): List<Pair<String, Long>> {
        val (core, parts) = parts(w)
        val out = ArrayList<Pair<String, Long>>()
        out.add("core (everything else)" to core.size.toLong())
        for (p in parts) out.add("${p.name} (${p.size})" to slices(p).sumOf { encode(p, it, true).size.toLong() })
        return out.sortedByDescending { it.second }
    }
}
