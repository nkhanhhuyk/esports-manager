package dev.uem.em.model

/*
 * The plain tables of a career as a save keeps them since 30 December 2026: attributes, knowledge of roles, characters, maps and weapons,
 * finished seasons, ranked seasons and the statistics of finished competitions. They used to be saved as records with a name and an
 * eight-byte number for each entry: 280 of the 380 MB a career of nine seasons unpacks to, and three quarters of the time a phone needed
 * to open it. Now they are written as they lie in memory, a chunk's tables behind its records (persist/ChunkedSave), and nothing is lost:
 * the numbers are the ones the game holds. The records of the same chunk leave them out ([Beside]).
 */

/** While a thread writes a chunk whose tables follow it, the tables' own serializers write nothing (or only what is not in a table). */
internal object Beside {
    private val on = ThreadLocal<Boolean>()
    val active: Boolean get() = on.get() == true
    fun <T> tables(f: () -> T): T { on.set(true); try { return f() } finally { on.remove() } }
}

/** Writes name → number maps: a name once for the whole chunk, an order of names once, then only the numbers. */
internal class MapsOut(private val out: VarOut) {
    private val words = HashMap<String, Int>()
    private class Order(val number: Int, val keys: Array<String?>)
    private val orders = HashMap<Int, ArrayList<Order>>()
    private var count = 0

    fun put(map: Map<String, Double>) {
        val m = StrDoubleMap.of(map)
        val n = m.size
        if (n == 0) { out.int(0); return }
        val hash = m.orderHash()
        val list = orders.getOrPut(hash) { ArrayList(1) }
        val old = list.firstOrNull { m.inOrder(it.keys) }
        if (old != null) out.int(old.number + 1) else {
            val keys = m.names()
            list.add(Order(count, keys))
            out.int(++count)
            out.int(n)
            for (k in keys) {
                val w = words[k!!]
                if (w != null) out.int(w) else { out.int(words.size); words[k] = words.size; out.text(k) }
            }
        }
        for (i in 0 until n) out.float(m.numberAt(i))
    }
}

/** Reads what [MapsOut] wrote; maps with the same names in the same order share them. */
internal class MapsIn(private val r: VarIn, private val share: (String) -> String) {
    private val words = ArrayList<String>()
    private class Order(val keys: Array<String?>, val hashes: IntArray)
    private val orders = ArrayList<Order>()

    fun next(): StrDoubleMap {
        val k = r.int()
        if (k == 0) return StrDoubleMap()
        if (k - 1 > orders.size || k < 0) throw java.io.IOException("damaged table of a save")
        val o = if (k - 1 < orders.size) orders[k - 1] else {
            val n = r.int()
            val keys = arrayOfNulls<String>(n); val hashes = IntArray(n)
            for (i in 0 until n) {
                val w = r.int()
                if (w == words.size) words.add(share(r.text()))
                keys[i] = words[w]; hashes[i] = words[w].hashCode()
            }
            Order(keys, hashes).also { orders.add(it) }
        }
        return StrDoubleMap.ready(o.keys, o.hashes, r.floats(o.keys.size))
    }
}

/** What is written behind the records of a chunk of players or competitions, and how it finds back to them. */
internal object Tables {
    private const val VERSION = 1

    fun has(collection: String) = collection == "players" || collection == "comps"

    fun write(collection: String, chunk: List<*>, out: VarOut) {
        out.int(VERSION)
        when (collection) {
            "players" -> players(chunk, out)
            "comps" -> for (c in chunk) { c as Competition; rows(c.pstats, out); rows(c.stageStats, out) }
            else -> error("no tables for $collection")
        }
    }

    fun read(collection: String, chunk: List<*>, from: VarIn, share: (String) -> String) {
        if (from.int() != VERSION) throw java.io.IOException("This save comes from a newer version of the game (tables)")
        when (collection) {
            "players" -> players(chunk, from, share)
            "comps" -> for (c in chunk) { c as Competition; rows(c.pstats, from); rows(c.stageStats, from) }
            else -> throw java.io.IOException("a save with unknown tables ($collection)")
        }
    }

    // ------------------------------------------------------------------ competitions

    private fun rows(m: MutableMap<Int, CompStats>, out: VarOut) {
        // (Of one that is still running the rows are in the records, as ever.)
        if (m is StatMap && m.packed) m.snapshot().write(out, true) else out.int(-1)
    }

    private fun rows(m: MutableMap<Int, CompStats>, r: VarIn) {
        val rows = FrozenRows.read(r, true) ?: return
        (m as StatMap).install(rows)
    }

    // ------------------------------------------------------------------ players

    private fun players(chunk: List<*>, out: VarOut) {
        val maps = MapsOut(out)
        val titles = SeasonLines.titles()
        out.int(titles.size); for (t in titles) out.text(t)
        for (p in chunk) {
            p as Player
            out.int(p.attrs.size)
            for (i in 0 until p.attrs.size) out.float(p.attrs.at(i))
            maps.put(p.profTitle); maps.put(p.profRole); maps.put(p.profChar); maps.put(p.profMap); maps.put(p.profWeapon)
            val s = p.stats as? SeasonLines
            if (s == null || s.packedCount == 0) out.int(-1) else { s.snapshot().write(out, false); out.int(s.packedBelow) }
            val solo = (p.soloHistory as? SoloHistory)?.numbers()
            if (solo == null) out.int(-1) else { out.int(solo.size); for (x in solo) out.int(x) }
        }
    }

    private fun players(chunk: List<*>, r: VarIn, share: (String) -> String) {
        val maps = MapsIn(r, share)
        val titles = Array(r.int()) { share(r.text()) }
        val number = IntArray(titles.size) { SeasonLines.titleIndex(titles[it]) }
        val same = number.indices.all { number[it] == it }
        for (p in chunk) {
            p as Player
            val n = r.int()
            if (n > 0) p.attrs = Skills(r.floats(n))
            p.profTitle = maps.next(); p.profRole = maps.next(); p.profChar = maps.next(); p.profMap = maps.next(); p.profWeapon = maps.next()
            FrozenRows.read(r, false)?.let { rows ->
                val below = r.int()
                // (Lines that are not in the table yet come after it: this season's.)
                val open = ArrayList(p.stats)
                val lines = SeasonLines()
                if (same) lines.install(rows, below) else lines.install(rows, below, number)
                lines.addAll(open)
                p.stats = lines
            }
            val k = r.int()
            if (k >= 0) p.soloHistory = SoloHistory.of(IntArray(k) { r.int() })
        }
    }
}
