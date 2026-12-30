package dev.uem.em.model

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Immutable, absolute reads only. Slices share a read-only mapping, never its mutable cursor.
 * Keeping a slice alive keeps its file alive even across slot changes and concurrent reads.
 */
internal class HistorySlice(private val page: ByteBuffer, private val start: Int, val length: Int) {
    fun byte(i: Int): Byte = page.get(start + i)
    fun int(i: Int): Int = page.getInt(start + i)
    fun bytes(from: Int = 0): ByteArray {
        val src = page.duplicate()
        src.position(start + from)
        return ByteArray(length - from).also { src.get(it) }
    }
}

/**
 * Scratch space only. Never reopen it by filename, put it in a backup, or make a save depend on it.
 * Unlink our own newly created file while open, before writing anything. On Android/Linux the kernel
 * releases the space with the last mapping, including on a crash. On filesystems without that
 * facility, or with little free space, leave the original arrays in place.
 *
 * Single writer on the load/save thread. Publish a whole batch only after the mapping succeeds.
 * A failed optional cache write must never intercept a real save error.
 */
internal class HistoryBatch(private val directory: File, private val reserve: Long = 128L shl 20) {
    private class Item(val bytes: ByteArray, val install: (HistorySlice) -> Unit)
    private val items = ArrayList<Item>()
    private var size = 0
    var mappedBytes = 0L
        private set
    var unavailable: String? = null
        private set

    fun offer(bytes: ByteArray, install: (HistorySlice) -> Unit) {
        if (bytes.isEmpty() || unavailable != null) return
        if (size > 0 && bytes.size > LIMIT - size) flush()
        if (unavailable != null) return
        items.add(Item(bytes, install))
        size += bytes.size
        if (size >= LIMIT) flush()
    }

    fun flush() {
        if (size == 0) return
        try {
            val page = try {
                mapPage()
            } catch (e: IOException) {
                unavailable = e.toString()
                return
            } catch (e: SecurityException) {
                unavailable = e.toString()
                return
            } catch (e: UnsupportedOperationException) {
                unavailable = e.toString()
                return
            }
            var offset = 0
            for (item in items) {
                item.install(HistorySlice(page, offset, item.bytes.size))
                offset += item.bytes.size
            }
            mappedBytes += size
        } finally {
            items.clear()
            size = 0
        }
    }

    private fun mapPage(): ByteBuffer {
        if (directory.usableSpace - size < reserve) throw IOException("Low storage for optional history cache")
        val tmp = File.createTempFile("uem-history-", ".cache", directory)
        val file = try { RandomAccessFile(tmp, "rw") } catch (e: IOException) { tmp.delete(); throw e }
        return file.use {
            if (!tmp.delete()) throw IOException("Cannot unlink history cache")
            // Batch the small player records into a single sequential stream.
            val buffer = ByteArray(64 * 1024)
            var used = 0
            for (item in items) {
                if (item.bytes.size > buffer.size - used) {
                    it.write(buffer, 0, used)
                    used = 0
                }
                if (item.bytes.size > buffer.size) it.write(item.bytes)
                else {
                    item.bytes.copyInto(buffer, used)
                    used += item.bytes.size
                }
            }
            it.write(buffer, 0, used)
            it.channel.map(FileChannel.MapMode.READ_ONLY, 0, size.toLong())
        }
    }

    fun competition(c: Competition) {
        if (c.status != 2 || unavailable != null) return
        (c.pstats as? StatMap)?.archive(this)
        (c.stageStats as? StatMap)?.archive(this)
    }

    fun world(w: World) {
        for (c in w.comps) competition(c)
        flush()
        Fixture.archive(w, this)
        flush()
        // Keep retired players apart so yearly updates can release pages of active players.
        for (retired in listOf(false, true)) {
            if (unavailable != null) return
            for (p in w.players) if (p.retired == retired) {
                (p.stats as? SeasonLines)?.archive(this)
                (p.soloHistory as? SoloHistory)?.archive(this)
                if (retired) {
                    // What they could do when they stopped: only their own page still reads it.
                    p.attrs.archive(this)
                    (p.profChar as? StrDoubleMap)?.archive(this); (p.profMap as? StrDoubleMap)?.archive(this); (p.profWeapon as? StrDoubleMap)?.archive(this)
                }
            }
            flush()
        }
        (w.transfers as? TransferLog)?.archive(this)
        flush()
    }

    private companion object { const val LIMIT = 1 shl 20 }
}

/** A packed table. The same row bytes and optional key index work on heap and on disk. */
@PublishedApi internal class FrozenRows(
    private val offsets: IntArray, private val data: ByteArray, private val keys: IntArray = EMPTY_INTS,
    val size: Int = offsets.size, private val page: HistorySlice? = null
) {
    val mapped get() = page != null
    fun key(i: Int): Int = page?.int(4 * (size + i)) ?: keys[i]
    fun offset(i: Int): Int = page?.int(4 * i) ?: offsets[i]
    fun reader(i: Int = 0): VarIn = if (page == null) VarIn(data, i) else VarIn(page, i)
    fun find(k: Int): Int {
        if (page == null) return keys.binarySearch(k)
        var lo = 0
        var hi = size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val key = key(mid)
            when {
                key < k -> lo = mid + 1
                key > k -> hi = mid - 1
                else -> return mid
            }
        }
        return -1
    }

    // Only season lines append to an existing table, once at the turn of a season.
    fun payload(): ByteArray = page?.bytes(size * 4) ?: data
    fun extend(n: Int): IntArray {
        if (page == null) return offsets.copyOf(n)
        return IntArray(n) { if (it < size) offset(it) - size * 4 else 0 }
    }

    fun archive(batch: HistoryBatch, install: (FrozenRows) -> Unit) {
        if (size == 0 || mapped || batch.unavailable != null) return
        val header = 4 * (size + keys.size)
        val bytes = ByteBuffer.allocate(header + data.size)
        for (offset in offsets) bytes.putInt(offset + header)
        for (key in keys) bytes.putInt(key)
        bytes.put(data)
        batch.offer(bytes.array()) { install(FrozenRows(EMPTY_INTS, EMPTY_BYTES, size = size, page = it)) }
    }

    /** The table as a save keeps it: how many rows, their keys (as steps), how long each is, the rows. */
    fun write(out: VarOut, withKeys: Boolean) {
        out.int(size)
        val head = if (page == null) 0 else 4 * (size + if (withKeys) size else 0)
        val body = if (page == null) data else page.bytes(head)
        if (withKeys) { var last = 0; for (i in 0 until size) { val k = key(i); out.int(k - last); last = k } }
        for (i in 0 until size) out.int((if (i + 1 < size) offset(i + 1) - head else body.size) - (offset(i) - head))
        out.append(body)
    }

    companion object {
        val EMPTY = FrozenRows(EMPTY_INTS, EMPTY_BYTES)
        /** What [write] wrote; null when there is no table (the count is -1). */
        fun read(r: VarIn, withKeys: Boolean): FrozenRows? {
            val n = r.int()
            if (n < 0) return null
            if (n > r.a.size - r.p) throw IOException("damaged table of a save")
            if (n == 0) return EMPTY
            val keys = if (withKeys) IntArray(n) else EMPTY_INTS
            if (withKeys) { var last = 0; for (i in 0 until n) { last += r.int(); keys[i] = last } }
            val offsets = IntArray(n)
            var at = 0
            for (i in 0 until n) { offsets[i] = at; val len = r.int(); if (len < 0) throw IOException("damaged table of a save"); at += len }
            return FrozenRows(offsets, r.raw(at), keys)
        }
    }
}
