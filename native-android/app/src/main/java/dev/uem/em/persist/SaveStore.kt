package dev.uem.em.persist

import dev.uem.em.game.BoxStore
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.World
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Native saves: the world as compact binary (protobuf), gzip-compressed (its CRC is checked on every
 * load), written to `<slot>.tmp`, flushed to the storage device, then moved into place; the save it
 * replaces is moved to `<slot>.bak` (atomic renames, nothing large is copied). A crash or a full disk at
 * any point leaves at least one complete save: loading tries the save, then an unfinished save that was
 * fully written, then the backup, and reports which one it used ([lastLoad]). Box-score pages live in
 * `<slot>.pages/`.
 */
@OptIn(ExperimentalSerializationApi::class)
class SaveStore(private val root: File) {
    /**
     * History pages (model.HistoryBatch) are unlinked as soon as they are created, so their space goes with the last
     * mapping; only a crash in the moment between creating and unlinking one can leave a file behind. Such leftovers
     * hold nothing a save needs: remove those older than ten minutes when a career loads.
     */
    private fun cleanStaleHistory() {
        val before = System.currentTimeMillis() - 10 * 60_000L
        root.listFiles { f -> f.isFile && f.name.startsWith("uem-history-") && f.name.endsWith(".cache") && f.lastModified() < before }
            ?.forEach { runCatching { it.delete() } }
    }

    companion object {
        const val FORMAT = "esports-manager-native-save"
        /**
         * 2: the world file is in the chunked format (ChunkedSave); format-1 exports still import. 3: box-score pages
         * are written record by record ([PAGE_MAGIC]) and the pages folder can hold sub-folders (season archives). 4: the world file keeps the plain
         * tables of players and competitions as they lie in memory (ChunkedSave version 3).
         */
        const val FORMAT_VERSION = 4
        /** Start of a box-score page written record by record (after gzip); older pages are one protobuf list. */
        val PAGE_MAGIC = "UEMPAGE2".toByteArray()
        /** Series in a part of a page that one thread writes. */
        private const val PAGE_PART = 48
        /** Which career a box-score folder belongs to (its world seed). */
        const val OWNER = "owner.txt"
        /** Free memory a save may use on all its threads; below it, see saveThreads. */
        const val SAVE_ROOM = 128L shl 20
    }

    @Serializable
    class SaveFile(val world: World, val records: List<MatchRecord>)

    /** A save file as listed: its label (renameable), career, club, date in the game and on the phone. */
    class Meta(val slot: String, val name: String, val day: Int, val season: Int, val modified: Long, val bytes: Long, val career: String = "", val club: String = "", val pagesKey: String = "")

    init {
        root.mkdirs()
    }

    private fun file(slot: String) = File(root, "$slot.uem")
    fun pagesDir(name: String) = File(root, "${name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pages").also { it.mkdirs() }

    /** How the last load went: which copy was opened, what could not be read, and integrity problems found (nothing is changed). */
    class LoadReport(val slot: String, val source: String, val failed: List<String>, @Volatile var problems: List<String> = emptyList()) {
        val recovered get() = source != "save"
    }
    @Volatile var lastLoad: LoadReport? = null

    /** Write a file and flush it to the storage device before it is renamed into place. */
    private fun writeDurably(f: File, write: (java.io.OutputStream) -> Unit) {
        java.io.FileOutputStream(f).use { fos ->
            val buf = java.io.BufferedOutputStream(fos, 1 shl 16)
            write(buf)
            buf.flush()
            fos.fd.sync()
        }
    }

    private fun move(from: File, to: File) {
        try {
            java.nio.file.Files.move(from.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
        } catch (e: Exception) {
            // All moves are on the same volume. A copy with overwrite could destroy a good destination.
            if (!from.renameTo(to)) throw java.io.IOException("Could not rename ${from.name} to ${to.name}", e)
        }
    }

    /** Page store for box scores (attach with BoxStore.store = saveStore.pages()). */
    fun pages() = object : BoxStore.PageStore {
        override fun write(saveName: String, page: Int, records: List<MatchRecord>) {
            // Written to a temporary file and renamed, so a page is never half-written. Record by record: encoding a
            // whole week of box scores into one array first ran a late-career phone out of memory. A busy week is
            // cut in parts that the simulation threads encode and compress side by side; one after the other in the
            // file they are one gzip stream, as before.
            val dir = pagesDir(saveName)
            val f = File(dir, "$page.bin")
            val tmp = File(dir, "$page.tmp")
            val parts = records.chunked(maxOf(PAGE_PART, records.size / 8 + 1))
            val packed = if (parts.size < 2) null else dev.uem.em.game.Advance.parallel(parts.mapIndexed { i, part ->
                java.util.concurrent.Callable { java.io.ByteArrayOutputStream(1 shl 16).also { o -> writePart(o, if (i == 0) records.size else -1, part) } } })
            writeDurably(tmp) { out -> if (packed == null) writePart(out, records.size, records) else for (p in packed) p.writeTo(out) }
            move(tmp, f)
        }

        override fun edit(saveName: String, page: Int, keep: (MatchRecord) -> Boolean, change: (MatchRecord) -> Int): BoxStore.Edited? {
            val dir = pagesDir(saveName)
            val file = File(dir, "$page.bin")
            if (!file.exists()) return null
            // One record in memory at a time, so twice through the page: does anything change (mostly not), then the new one.
            var left = 0; var removed = 0; var games = 0
            eachRecord(file) { r -> if (keep(r)) { left++; games += change(r) } else removed++ }
            if (removed == 0 && games == 0) return BoxStore.Edited(left, 0, 0)
            if (left == 0) delete(saveName, page) else {
                val tmp = File(dir, "$page.tmp")
                writeDurably(tmp) { out ->
                    val gz = GZIPOutputStream(out, 1 shl 16); val dos = java.io.DataOutputStream(gz)
                    dos.write(PAGE_MAGIC); dos.writeInt(left)
                    eachRecord(file) { r -> if (keep(r)) { change(r); writeRecord(dos, r) } }
                    dos.flush(); gz.finish()
                }
                move(tmp, file)
            }
            return BoxStore.Edited(left, removed, games)
        }

        override fun read(saveName: String, page: Int): List<MatchRecord>? {
            val f = File(pagesDir(saveName), "$page.bin")
            if (!f.exists()) return null
            return readPage(f)
        }

        override fun visit(saveName: String, page: Int, ids: Set<Int>, take: (MatchRecord) -> Unit) {
            val f = File(pagesDir(saveName), "$page.bin")
            if (f.isFile) eachRecord(f, ids) { if (it.fixtureId in ids) take(it) }
        }

        override fun delete(saveName: String, page: Int) { File(pagesDir(saveName), "$page.bin").delete() }

        override fun bytes(saveName: String): Long = pagesDir(saveName).walkTopDown().filter { it.isFile }.sumOf { it.length() }

        override fun putFile(saveName: String, name: String, bytes: ByteArray): Boolean {
            val f = File(pagesDir(saveName), name)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, "${f.name}.tmp")
            writeDurably(tmp) { out -> GZIPOutputStream(out, 1 shl 16).run { write(bytes); finish() } }
            move(tmp, f)
            return true
        }

        override fun file(saveName: String, name: String): ByteArray? =
            File(pagesDir(saveName), name).takeIf { it.isFile }?.let { f -> runCatching { java.util.zip.GZIPInputStream(f.inputStream(), 1 shl 16).use { it.readBytes() } }.getOrNull() }

        override fun hasFile(saveName: String, name: String): Boolean = File(pagesDir(saveName), name).isFile
    }

    private fun writeRecord(dos: java.io.DataOutputStream, r: MatchRecord) {
        val b = ProtoBuf.encodeToByteArray(MatchRecord.serializer(), r)
        dos.writeInt(b.size); dos.write(b)
    }

    /** Part of a page as a gzip member of its own; the first one starts with the page's number of records ([count], else -1). */
    private fun writePart(out: java.io.OutputStream, count: Int, records: List<MatchRecord>) {
        val gz = GZIPOutputStream(out, 1 shl 16)
        val dos = java.io.DataOutputStream(gz)
        if (count >= 0) { dos.write(PAGE_MAGIC); dos.writeInt(count) }
        for (r in records) writeRecord(dos, r)
        dos.flush(); gz.finish()
    }

    /** A box-score page: record by record (since format 3) or, written by older versions, one protobuf list. */
    private fun readPage(f: File): List<MatchRecord> = ArrayList<MatchRecord>().also { out -> eachRecord(f) { out.add(it) } }

    // Format 3 writes fixtureId first (protobuf field 1, positive int32). For any other layout fall back
    // to the normal decoder. The full record and its teams are still validated before a report uses it.
    private fun firstId(dis: java.io.DataInputStream, len: Int): Int? {
        if (len < 2 || dis.readUnsignedByte() != 8) return null
        var id = 0
        for (i in 0 until minOf(5, len - 1)) {
            val b = dis.readUnsignedByte()
            if (i == 4 && b > 7) return null
            id = id or ((b and 127) shl (7 * i))
            if (b < 128) return id
        }
        return null
    }

    private fun eachRecord(f: File, ids: Set<Int>? = null, take: (MatchRecord) -> Unit): Unit = java.io.BufferedInputStream(GZIPInputStream(f.inputStream().buffered(1 shl 16), 1 shl 16), 1 shl 16).use { inp ->
        inp.mark(PAGE_MAGIC.size + 1)
        val head = ByteArray(PAGE_MAGIC.size)
        var n = 0
        while (n < head.size) { val k = inp.read(head, n, head.size - n); if (k <= 0) break; n += k }
        if (n == head.size && head.contentEquals(PAGE_MAGIC)) {
            val dis = java.io.DataInputStream(inp)
            val count = dis.readInt()
            if (count < 0 || count > 1_000_000) throw java.io.IOException("damaged box-score page ${f.name}")
            val names = Wire.Names(null)
            repeat(count) {
                val len = dis.readInt()
                if (len < 0 || len > (1 shl 28)) throw java.io.IOException("damaged box-score page ${f.name}")
                if (ids != null) {
                    dis.mark(8)
                    val id = firstId(dis, len)
                    dis.reset()
                    if (id != null && id !in ids) {
                        if (dis.skipBytes(len) != len) throw java.io.EOFException("truncated box-score page ${f.name}")
                        return@repeat
                    }
                }
                val b = ByteArray(len); dis.readFully(b)
                take(Wire.read(MatchRecord.serializer(), b, names))
            }
        } else {
            inp.reset()
            for (r in Wire.read(ListSerializer(MatchRecord.serializer()), inp.readBytes())) take(r)
        }
    }

    private fun ownerFile(dir: File) = File(dir, OWNER)

    /**
     * A box-score folder for a new career (or a new file of one): a name no folder has yet. Folders used to be named
     * after the career, so two careers both called "Career" wrote their pages into one folder and could show each
     * other's box scores. The folder notes which career it belongs to (the world's seed).
     */
    fun newPagesKey(slot: String, w: World): String {
        val base = slot.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "save" }
        val rnd = java.security.SecureRandom()
        repeat(32) {
            val key = "$base-" + Integer.toHexString(0x100000 + rnd.nextInt(0xF00000))
            val dir = File(root, "$key.pages")
            if (dir.mkdir()) {
                try {
                    ownerFile(dir).writeText(w.seed)
                    return key
                } catch (e: java.io.IOException) {
                    ownerFile(dir).delete()
                    dir.delete()
                    throw e
                }
            }
            if (!dir.exists()) throw java.io.IOException("Could not create a career folder. Check free storage.")
        }
        throw java.io.IOException("Could not reserve a unique career folder")
    }

    /**
     * Saves from before every career had a folder of its own (no folder name stored: the career's name) shared it
     * with every other career of that name. The first career opened claims the folder; another one gets a folder of
     * its own with links to the pages there (no space used). A page another career overwrote is recognised when a
     * report opens (BoxStore checks each record against its fixture) and not shown as this career's.
     */
    private fun claimPages(slot: String, w: World) {
        val dir = pagesDir(w.pagesName())
        val owner = ownerFile(dir)
        val mine = runCatching { owner.takeIf { it.exists() }?.readText()?.trim() }.getOrNull()
        if (mine == null) { runCatching { owner.writeText(w.seed) }; return }
        if (mine == w.seed) return
        val key = newPagesKey(slot, w)
        linkTree(dir, pagesDir(key))
        w.pagesKey = key
        runCatching { writeMeta(slot, w, readMeta(slot)?.get("label") ?: slot) }
    }

    /** Hard-link (or, where links are not supported, copy) every file of a pages folder into another, sub-folders too. */
    private fun linkTree(from: File, to: File) {
        for (f in from.listFiles().orEmpty()) {
            val dst = File(to, f.name)
            if (f.isDirectory) { dst.mkdirs(); linkTree(f, dst); continue }
            if (f.name == OWNER || f.name.endsWith(".tmp") || dst.exists()) continue
            try { java.nio.file.Files.createLink(dst.toPath(), f.toPath()) } catch (e: Exception) { f.copyTo(dst, overwrite = true) }
        }
    }

    private fun metaFile(slot: String) = File(root, "$slot.meta.json")

    fun save(slot: String, w: World, label: String? = null) {
        saveWorld(slot, w)
        writeMeta(slot, w, label ?: readMeta(slot)?.get("label") ?: slot)
    }

    private fun saveWorld(slot: String, w: World) {
        // An interrupted first save can be the only valid copy. Keep it until its replacement is durable.
        val pending = File(root, "$slot.tmp")
        val tmp = if (pending.isFile) File(root, "$slot.writing") else pending
        // Format 2: the world in independently compressed chunks, streamed to the file (see ChunkedSave); no byte array
        // of the whole world is ever built (the old format's OutOfMemoryError in long careers).
        fun write(threads: Int) = writeDurably(tmp) { out -> ChunkedSave.write(w, BoxStore.unpaged(), out, threads) }
        try {
            try {
                dev.uem.em.model.HistoryBatch(root).world(w)
                write(saveThreads(w))
            } catch (e: OutOfMemoryError) {
                // Once more with the speed caches dropped and one thread: the least memory a save can do with.
                runCatching { tmp.delete() }
                dev.uem.em.game.Caches.trim(w)
                write(1)
            }
        } catch (e: Exception) {
            // A full disk or a write error: the existing save and its backup are untouched.
            runCatching { tmp.delete() }
            throw java.io.IOException("Could not write the save (${e.message ?: e.javaClass.simpleName}); your previous save is unchanged", e)
        } catch (e: OutOfMemoryError) {
            // Not even that: the game keeps running and the previous save (and its backup) stay as they were.
            runCatching { tmp.delete() }
            throw java.io.IOException("Not enough memory to save right now; your previous save is unchanged. Close other apps and save again.")
        }
        if (tmp != pending) move(tmp, pending)
        val target = file(slot)
        if (target.exists()) {
            // The new save is closed and durable before rotating the three previous generations.
            for (i in 2 downTo 1) {
                val old=backup(slot,i)
                if (old.exists()) move(old,backup(slot,i+1))
            }
            move(target,backup(slot,1))
        }
        move(pending, target)
    }

    /**
     * Threads for a save. Each one holds a block being encoded, about 10 MB with its buffers; with less than
     * [SAVE_ROOM] free (a long career at a season's end on a phone) the speed caches go first and one thread writes.
     */
    private fun saveThreads(w: World): Int {
        val rt = Runtime.getRuntime()
        fun room() = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory())
        if (room() >= SAVE_ROOM) return ChunkedSave.threads()
        // What is in use may be mostly garbage waiting for collection: measured again after one.
        rt.gc()
        if (room() >= SAVE_ROOM) return ChunkedSave.threads()
        dev.uem.em.game.Caches.trim(w)
        return 1
    }

    private fun writeMeta(slot: String, w: World, label: String) =
        writeMeta(slot, label, w.name, w.orgs.getOrNull(w.userOrg)?.name ?: if (w.spectator) "Spectator" else "", w.season, w.day, w.pagesName())

    private fun writeMeta(slot: String, label: String, career: String, club: String, season: Int, day: Int, pages: String) {
        val j = kotlinx.serialization.json.buildJsonObject {
            put("label", kotlinx.serialization.json.JsonPrimitive(label))
            put("career", kotlinx.serialization.json.JsonPrimitive(career))
            put("club", kotlinx.serialization.json.JsonPrimitive(club))
            put("season", kotlinx.serialization.json.JsonPrimitive(season))
            put("day", kotlinx.serialization.json.JsonPrimitive(day))
            put("pages", kotlinx.serialization.json.JsonPrimitive(pages))
        }
        val tmp = File(root, "$slot.meta.tmp")
        tmp.writeText(j.toString())
        move(tmp, metaFile(slot))
    }

    private fun readMeta(slot: String): Map<String, String>? = runCatching {
        (kotlinx.serialization.json.Json.parseToJsonElement(metaFile(slot).readText()) as kotlinx.serialization.json.JsonObject).mapValues { (it.value as kotlinx.serialization.json.JsonPrimitive).content }
    }.getOrNull()

    /** A file name nobody uses yet, from a label. */
    fun freeSlot(label: String): String {
        val base = label.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "save" }
        var slot = base; var k = 2
        while (file(slot).exists() || metaFile(slot).exists() || history(slot).isNotEmpty() || File(root,"$slot.tmp").exists()) slot = "${base}_${k++}"
        return slot
    }

    /**
     * Save the world as a new file (the current one is kept). The new file gets its own box-score
     * folder: the pages are hard-linked (no extra space; a page rewritten later is replaced in one
     * folder only), or copied where links are not supported.
     */
    fun saveAs(label: String, w: World): String {
        val slot = freeSlot(label)
        val oldDir = pagesDir(w.pagesName())
        val key = newPagesKey(slot, w)
        val newDir = pagesDir(key)
        val old = w.pagesKey
        try {
            linkTree(oldDir, newDir)
            w.pagesKey = key
            writeMeta(slot, w, label)
            saveWorld(slot, w)
            return slot
        } catch (e: Exception) {
            w.pagesKey = old
            if (!file(slot).exists() && !File(root, "$slot.tmp").isFile) {
                metaFile(slot).delete()
                newDir.deleteRecursively()
            }
            throw e
        }
    }

    fun rename(slot: String, label: String) {
        val m = readMeta(slot)?.toMutableMap() ?: mutableMapOf()
        m["label"] = label
        metaFile(slot).writeText(kotlinx.serialization.json.JsonObject(m.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }).toString())
    }

    private fun backup(slot:String,generation:Int):File {
        require(generation in 1..3)
        return File(root,if (generation==1) "$slot.bak" else "$slot.bak$generation")
    }
    fun history(slot:String):List<Pair<Int,Long>> = (1..3).mapNotNull { i ->
        backup(slot,i).takeIf { it.isFile }?.let { i to it.lastModified() }
    }

    /** Called instead of loading a slot. The source stays intact and does not become the autosave target. */
    fun recoverCopy(slot:String,generation:Int):Pair<String,World> {
        val w=open(slot,generation)
        val label=(readMeta(slot)?.get("label") ?: slot)+" recovered "+w.day
        return saveAs(label,w) to w
    }

    fun load(slot: String): World = open(slot,0).also { check(it) }

    /** The same without the integrity check, which reads the whole career once more: the caller runs [check] beside its own last step. */
    fun loadUnchecked(slot: String): World = open(slot,0)

    /** Looks for impossible states in the career just opened, for the report on the title screen (nothing is changed). */
    fun check(w: World) {
        val problems = runCatching { dev.uem.em.comp.Invariants.world(w).violations.toList() }.getOrElse { listOf("integrity check failed: ${it.message}") }
        lastLoad?.problems = problems
        LoadClock.mark("check")
    }

    private fun open(slot:String,generation:Int):World {
        // The save; else a save that was completely written but not yet moved into place (a crash between the two
        // renames); else the backup (the save before). Each is checked whole (gzip CRC, decoding) before use.
        val failed = ArrayList<String>()
        var sf: SaveFile? = null
        var source = ""
        // The previous world's unpacked event details are dropped before the next world is read.
        dev.uem.em.model.CompPacking.clear()
        dev.uem.em.model.NewsArchive.clear(); dev.uem.em.model.SoloArchive.clear(); dev.uem.em.model.SquadArchive.clear()
        val candidates=if (generation!=0) listOf("backup $generation" to backup(slot,generation))
            else listOf("save" to file(slot), "unfinished save" to File(root, "$slot.tmp"),
                "backup" to backup(slot,1),"backup 2" to backup(slot,2),"backup 3" to backup(slot,3))
        for ((name, f) in candidates) {
            if (!f.exists()) continue
            try { sf = read(f); source = name; break } catch (e: Throwable) { failed.add("$name (${f.name}): ${e.message ?: e.javaClass.simpleName}") }
        }
        if (sf == null) throw java.io.IOException("No readable copy of $slot" + (if (failed.isEmpty()) " (no file)" else ": " + failed.joinToString("; ")) + ". The files are kept as they are.")
        val w = sf.world
        LoadClock.mark("read")
        claimPages(slot, w)
        LoadClock.mark("folder")
        fixUp(w)
        LoadClock.mark("fix up")
        cleanStaleHistory()
        dev.uem.em.model.HistoryBatch(root).world(w)
        LoadClock.mark("history")
        w.rebuildSchedule()
        BoxStore.clear()
        BoxStore.restore(sf.records)
        LoadClock.mark("schedule")
        lastLoad = LoadReport(slot, source, failed)
        if (generation==0 && source != "save") w.inbox.add(dev.uem.em.model.Message(w.day, "Save files", "Save recovered",
            "The latest save of this career could not be read (${failed.joinToString("; ").ifEmpty { "missing" }}). The game opened the $source instead (${dev.uem.em.core.Dates.format(w.day)}). Nothing was reset; save again to replace the damaged file."))
        return w
    }

    /** Older saves: Nations Cup events not started yet take the Nations Cup draft rule (they used the mid-season event's). */
    private fun fixUp(w: World) {
        for (c in w.comps) if (c.status == 0 && dev.uem.em.comp.Fearless.scopeOf(c) == "nations") dev.uem.em.comp.Fearless.assign(w, dev.uem.em.titles.Catalogue.get(c.titleId), c)
        // (Event MVPs used to be chosen again here at every load, by the rule of the time. No longer: the events'
        // MVPs are now position-fair for events that end from now on, and the ones already awarded stay as they were.)
        // Finished events' player stats and players' lines of finished seasons packed (the same numbers in a fraction
        // of the memory; most were packed while reading).
        for (c in w.comps) if (c.status == 2) c.packStats()
        dev.uem.em.model.SeasonLines.packAll(w)
        // Events from two or more seasons ago keep their stages, registrations and ledger packed (older saves: now,
        // most of them already while reading); those packed while reading get their end day now.
        dev.uem.em.model.CompPacking.packOld(w)
        dev.uem.em.model.CompPacking.endDays(w)
        // News, solo queue weeks and national squads from two or more seasons ago, packed the same way.
        dev.uem.em.model.NewsArchive.packOld(w)
        dev.uem.em.model.SoloArchive.packOld(w)
        dev.uem.em.model.SquadArchive.packOld(w)
        dev.uem.em.mgmt.Ambitions.ensure(w)
        // Saves made before empty stages completed on their own: a running event stuck on a stage with nothing to play
        // (an amateur championship of two clubs in two groups) moves on now; no result is changed.
        for (c in w.comps.toList()) if (c.status == 1) dev.uem.em.comp.Progress.settle(w, c, c.current)
    }

    /** Either format: format 2 (chunked, see ChunkedSave) or the original gzip-compressed protobuf. */
    private fun read(f: File): SaveFile = f.inputStream().buffered(1 shl 16).use { readStream(it) }

    private fun readStream(input: java.io.InputStream): SaveFile {
        val inp = if (input.markSupported()) input else java.io.BufferedInputStream(input)
        inp.mark(16)
        val head = ByteArray(ChunkedSave.MAGIC.size)
        var n = 0
        while (n < head.size) { val k = inp.read(head, n, head.size - n); if (k <= 0) break; n += k }
        inp.reset()
        if (n == head.size && ChunkedSave.isFormat2(head)) { val (w, recs) = ChunkedSave.read(inp, root); return SaveFile(w, recs) }
        val interner = Interner()
        return GZIPInputStream(inp, 1 shl 16).use { Wire.read(SaveFile.serializer(), it.readBytes(), Wire.Names(interner), interner) }.also { f -> interner.players(f.world); for (c in f.world.comps) c.settleStats() }
    }

    /** Every save, including one whose latest file is missing but whose backup survives (it opens from the backup). */
    fun list(): List<Meta> = root.listFiles { f ->
        f.isFile && (f.extension in setOf("uem","bak","bak2","bak3") ||
            (f.extension == "tmp" && !f.name.endsWith(".meta.tmp")))
    }
        .orEmpty().map { it.nameWithoutExtension }.distinct().mapNotNull { slot ->
        val f = file(slot).takeIf { it.isFile } ?: File(root, "$slot.tmp").takeIf { it.isFile }
            ?: (1..3).map { backup(slot,it) }.firstOrNull { it.isFile } ?: return@mapNotNull null
        val m = readMeta(slot)
        Meta(slot, m?.get("label") ?: slot, m?.get("day")?.toIntOrNull() ?: 0, m?.get("season")?.toIntOrNull() ?: 0, f.lastModified(), f.length(), m?.get("career") ?: "", m?.get("club") ?: "", m?.get("pages") ?: "")
    }.sortedByDescending { it.modified }

    // ------------------------------------------------------------------ export / import

    class ImportResult(val slot: String, val name: String, val renamed: Boolean)

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    /** The world's name, season, day... without reading the whole save (its first block; older saves are read whole). */
    private fun head(f: File): World = f.inputStream().buffered(1 shl 16).use { inp ->
        inp.mark(16)
        val h = ByteArray(ChunkedSave.MAGIC.size)
        var n = 0
        while (n < h.size) { val k = inp.read(h, n, h.size - n); if (k <= 0) break; n += k }
        inp.reset()
        if (n == h.size && ChunkedSave.isFormat2(h)) ChunkedSave.readCore(inp) else readStream(inp).world
    }

    /** Every file of a pages folder (archives in sub-folders too) with its path inside the folder. */
    private fun pageFiles(dir: File): List<Pair<String, File>> =
        dir.walkTopDown().filter { it.isFile && it.name != OWNER && !it.name.endsWith(".tmp") }
            .map { it.relativeTo(dir).invariantSeparatorsPath to it }.sortedBy { it.first }.toList()

    /**
     * Export a save as a zip: the world (world.uem), its box-score pages and season archives (pages/...), and
     * manifest.json (format, versions, every file's size and SHA-256), written last. Files are streamed into the
     * archive with their checksums worked out on the way: nothing is held in memory (a long career's box scores used
     * to be read into memory whole). Import checks all of it first.
     */
    fun export(slot: String, out: java.io.OutputStream) {
        val f = file(slot).takeIf { it.exists() } ?: throw IllegalStateException("No save called $slot")
        val world = head(f)
        val files = ArrayList<Pair<String, File>>()
        files.add("world.uem" to f)
        for ((rel, pf) in pageFiles(pagesDir(world.pagesName()))) files.add("pages/$rel" to pf)
        val listed = ArrayList<kotlinx.serialization.json.JsonObject>()
        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(out, 1 shl 16)).use { zip ->
            val buf = ByteArray(1 shl 16)
            for ((n, file) in files) {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                var size = 0L
                zip.putNextEntry(java.util.zip.ZipEntry(n))
                file.inputStream().use { inp ->
                    while (true) { val k = inp.read(buf); if (k < 0) break; md.update(buf, 0, k); zip.write(buf, 0, k); size += k }
                }
                zip.closeEntry()
                listed.add(kotlinx.serialization.json.buildJsonObject {
                    put("name", kotlinx.serialization.json.JsonPrimitive(n)); put("size", kotlinx.serialization.json.JsonPrimitive(size)); put("sha256", kotlinx.serialization.json.JsonPrimitive(hex(md.digest())))
                })
            }
            val manifest = kotlinx.serialization.json.buildJsonObject {
                put("format", kotlinx.serialization.json.JsonPrimitive(FORMAT))
                put("formatVersion", kotlinx.serialization.json.JsonPrimitive(FORMAT_VERSION))
                put("worldVersion", kotlinx.serialization.json.JsonPrimitive(world.version))
                put("name", kotlinx.serialization.json.JsonPrimitive(world.name))
                put("club", kotlinx.serialization.json.JsonPrimitive(readMeta(slot)?.get("club") ?: ""))
                put("season", kotlinx.serialization.json.JsonPrimitive(world.season))
                put("day", kotlinx.serialization.json.JsonPrimitive(world.day))
                put("exported", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
                put("files", kotlinx.serialization.json.JsonArray(listed))
            }
            zip.putNextEntry(java.util.zip.ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray()); zip.closeEntry()
        }
    }

    /**
     * Import an exported save into a new file (never overwriting one). The archive is unpacked into a staging folder
     * one file at a time (each file's checksum worked out as it is written), every file is checked against the
     * manifest, and only then is anything moved into place; a damaged archive leaves nothing behind. The world is
     * not decoded whole: its first block (name, folder) is rewritten and every other block copied with its checksum
     * checked. When another save already uses the same career name, the imported career is renamed.
     */
    fun import(input: java.io.InputStream): ImportResult {
        val stage = File(root, "import-${System.nanoTime()}.staging").apply { deleteRecursively(); mkdirs() }
        var pagesMade: File? = null
        var tmpMade: File? = null
        try {
            val sums = HashMap<String, Pair<Long, String>>()
            java.util.zip.ZipInputStream(java.io.BufferedInputStream(input, 1 shl 16)).use { zip ->
                var total = 0L
                val buf = ByteArray(1 shl 16)
                var e = zip.nextEntry
                while (e != null) {
                    val name = e.name
                    if (name.contains("..") || name.startsWith("/") || name.contains('\\') || name.contains(':')) throw IllegalArgumentException("Bad file name in the archive: $name")
                    if (!e.isDirectory) {
                        require(name !in sums && name.split('/').none { it.isEmpty() || it == "." }) { "Duplicate or invalid file $name" }
                        val dst = File(stage, name).also { it.parentFile?.mkdirs() }
                        val md = java.security.MessageDigest.getInstance("SHA-256")
                        var size = 0L
                        java.io.FileOutputStream(dst).use { fo ->
                            val o = java.io.BufferedOutputStream(fo, 1 shl 16)
                            while (true) {
                                val k = zip.read(buf); if (k < 0) break
                                size += k; total += k
                                if (total > 4_000_000_000L) throw IllegalArgumentException("Archive too large")
                                md.update(buf, 0, k); o.write(buf, 0, k)
                            }
                            o.flush()
                        }
                        sums[name] = size to hex(md.digest())
                    }
                    e = zip.nextEntry
                }
            }
            val mf = File(stage, "manifest.json").takeIf { it.isFile } ?: throw IllegalArgumentException("Not an Esports Manager save (no manifest)")
            val manifest = kotlinx.serialization.json.Json.parseToJsonElement(mf.readText()) as kotlinx.serialization.json.JsonObject
            fun str(k: String) = (manifest[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (str("format") != FORMAT) throw IllegalArgumentException("Not an Esports Manager save")
            if ((str("formatVersion")?.toIntOrNull() ?: 0) > FORMAT_VERSION) throw IllegalArgumentException("This save comes from a newer version of the game")
            val listed = (manifest["files"] as kotlinx.serialization.json.JsonArray).map { it as kotlinx.serialization.json.JsonObject }
            val remaining = sums.keys.toMutableSet().apply { remove("manifest.json") }
            for (fe in listed) {
                val n = (fe["name"] as kotlinx.serialization.json.JsonPrimitive).content
                val got = sums[n] ?: throw IllegalArgumentException("Missing file $n")
                require(remaining.remove(n)) { "Duplicate or invalid listing for $n" }
                fe["size"]?.let {
                    require((it as kotlinx.serialization.json.JsonPrimitive).content.toLongOrNull() == got.first) { "Wrong size for $n" }
                }
                if (got.second != (fe["sha256"] as kotlinx.serialization.json.JsonPrimitive).content) throw IllegalArgumentException("Checksum mismatch in $n: the file is damaged")
            }
            require(remaining.isEmpty()) { "Unverified file ${remaining.first()}" }
            val worldFile = File(stage, "world.uem").takeIf { it.isFile && "world.uem" in sums } ?: throw IllegalArgumentException("Missing world")
            val h = head(worldFile)
            // A career name and a file name nobody else uses (the save list's names: no save is read).
            val usedNames = list().map { it.career.ifBlank { it.slot } }.toSet()
            var name = h.name
            var renamed = false
            if (name in usedNames) {
                var k = 1
                while ("$name (imported $k)" in usedNames) k++
                name = "$name (imported $k)"
                renamed = true
            }
            val slot = freeSlot(name)
            h.name = name
            val key = newPagesKey(slot, h)
            val dir = pagesDir(key).also { pagesMade = it }
            // Pages (and archives) first, then the world (written, then renamed into place).
            val pagesRoot = File(stage, "pages")
            for ((rel, pf) in pageFiles(pagesRoot)) {
                val dst = File(dir, rel).also { it.parentFile?.mkdirs() }
                move(pf, dst)
            }
            val tmp = File(root, "$slot.tmp").also { tmpMade = it }
            val isFormat2 = worldFile.inputStream().use { i -> val b = ByteArray(ChunkedSave.MAGIC.size); i.read(b) == b.size && ChunkedSave.isFormat2(b) }
            if (isFormat2) {
                writeDurably(tmp) { out -> worldFile.inputStream().buffered(1 shl 16).use { inp -> ChunkedSave.rewriteCore(inp, out) { cw -> cw.name = name; cw.pagesKey = key } } }
            } else {
                // A save from the first native versions: read whole and written in the current format.
                val sf = worldFile.inputStream().buffered(1 shl 16).use { readStream(it) }
                sf.world.name = name; sf.world.pagesKey = key
                writeDurably(tmp) { out -> ChunkedSave.write(sf.world, sf.records, out) }
            }
            writeMeta(slot, name, name, str("club") ?: "", h.season, h.day, key)
            try {
                move(tmp, file(slot))
            } catch (e: java.io.IOException) {
                metaFile(slot).delete()
                throw e
            }
            tmpMade = null
            pagesMade = null
            return ImportResult(slot, name, renamed)
        } finally {
            stage.deleteRecursively()
            // A failed import leaves nothing behind.
            tmpMade?.delete()
            pagesMade?.deleteRecursively()
        }
    }

    /** Delete a save file and its own box-score folder (other saves of the same career keep theirs). */
    fun delete(slot: String) {
        val key = readMeta(slot)?.get("pages")
        file(slot).delete()
        for (i in 1..3) backup(slot,i).delete()
        File(root, "$slot.tmp").delete()
        File(root, "$slot.writing").delete()
        metaFile(slot).delete()
        val inUse = list().map { it.pagesKey.ifBlank { it.slot } }.toSet()
        if (key != null && key !in inUse) pagesDir(key).deleteRecursively()
        if (slot !in inUse) File(root, "$slot.pages").takeIf { it.exists() && (key == null || key == slot) }?.deleteRecursively()
    }
}
