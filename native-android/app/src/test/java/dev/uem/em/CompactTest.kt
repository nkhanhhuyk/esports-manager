package dev.uem.em

import dev.uem.em.model.CompPacking
import dev.uem.em.model.Player
import dev.uem.em.model.ScrimStat
import dev.uem.em.model.ShownStat
import dev.uem.em.model.Tallies
import dev.uem.em.model.Team
import dev.uem.em.persist.Interner
import dev.uem.em.model.SeasonLine
import dev.uem.em.model.SeasonLines
import dev.uem.em.model.World
import dev.uem.em.model.CompStats
import dev.uem.em.model.IntList
import dev.uem.em.model.PackedView
import dev.uem.em.model.IntListSerializer
import dev.uem.em.model.StatMap
import dev.uem.em.model.StatMapSerializer
import dev.uem.em.model.StrDoubleMap
import dev.uem.em.model.StrDoubleMapSerializer
import dev.uem.em.model.forEachHead
import dev.uem.em.model.linesWhere
import dev.uem.em.model.linesWhereGp
import dev.uem.em.model.totalGames
import dev.uem.em.model.gamesWhere
import dev.uem.em.model.anyLine
import dev.uem.em.model.lastLine
import dev.uem.em.model.firstSeason
import dev.uem.em.model.ofSeason
import dev.uem.em.model.openLine
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The compact containers that keep a long career inside the phone's memory: they behave like the maps and lists they
 * replace, and they write exactly the same save bytes (old saves load, new saves load in older builds' format).
 */
@OptIn(ExperimentalSerializationApi::class)
class CompactTest {
    @Test
    fun packingInBatchesPreservesHistoryAndLeavesCurrentSeasonWritable() {
        val w = World("pack", "pack", 1, 2028, listOf("lol"))
        repeat(5) { id ->
            val p = Player(id, "A", "B", "p$id", 0, "KR", "lol", listOf("mid"), dev.uem.em.model.Skills(86), DoubleArray(3))
            p.stats.add(SeasonLine(2027, "lol", id, gp = 10 + id, ratingSum = 63.125))
            p.stats.add(SeasonLine(2028, "lol", id, gp = 3))
            w.players.add(p)
        }
        fun bytes() = ProtoBuf.encodeToByteArray(ListSerializer(SeasonLine.serializer()), w.players.flatMap { it.stats })
        val original = bytes()
        SeasonLines.packAll(w, 0..1)
        fun packed() = w.players.map { (it.stats as? SeasonLines)?.packedCount ?: 0 }
        assertEquals(listOf(1, 1, 0, 0, 0), packed())
        SeasonLines.packAll(w, 2..4)
        assertEquals(List(5) { 1 }, packed())
        assertArrayEquals(original, bytes())
        SeasonLines.packAll(w)
        assertArrayEquals(original, bytes())
        w.players.last().stats.last().gp++
        assertEquals(4, w.players.last().stats.last().gp)
    }

    @Test
    fun teamIntelSharesNamesButKeepsResultsAndSaveBytes() {
        val w = World("keys", "keys", 1, 2028, listOf("lol"))
        repeat(2) { i ->
            val t = Team(i, i, "lol", "Club $i", "C$i", "KR")
            t.scrimStats.add(String("mid".toCharArray()), i + 1f, i.toFloat())
            t.scrimStats.add("style:balanced", 0f, 0f)
            t.shown.add(String("mid".toCharArray()), 1.25f, 0.5f)
            w.teams.add(t)
        }
        fun bytes() = ProtoBuf.encodeToByteArray(ListSerializer(Team.serializer()), w.teams)
        val before = bytes()
        val (a, b) = w.teams
        Interner().players(w)
        assertArrayEquals(before, bytes())
        assertTrue(a.scrimStats.keyAt(0) === b.shown.keyAt(0))
        a.scrimStats.add("mid", 99f, 0f)
        a.shown.clear()
        assertEquals(2f, b.scrimStats.games("mid"))
        assertEquals(1, b.shown.size)
    }

    /** The scrim record of a team as it was before (a map of records) and as it is now: the same bytes both ways, and the same sums. */
    @Test
    fun talliesAreSavedAsTheMapsTheyWere() {
        @kotlinx.serialization.Serializable class Was(val a: Int = 1, val scrims: Map<String, ScrimStat> = emptyMap(), val shown: Map<String, ShownStat> = emptyMap(), val z: Int = 2)
        @kotlinx.serialization.Serializable class Now(val a: Int = 1, @kotlinx.serialization.Serializable(with = dev.uem.em.model.ScrimTallies::class) val scrims: Tallies = Tallies(),
            @kotlinx.serialization.Serializable(with = dev.uem.em.model.ShownTallies::class) val shown: Tallies = Tallies(), val z: Int = 2)
        val rng = dev.uem.em.core.Rng.of("tallies")
        val scrims = LinkedHashMap<String, ScrimStat>(); val shown = LinkedHashMap<String, ShownStat>()
        val now = Now(7, z = 9)
        repeat(4000) {
            val key = "lol-hero${rng.int(0, 60)}"; val won = rng.chance(0.5)
            scrims.getOrPut(key) { ScrimStat() }.let { s -> s.g++; if (won) s.w++ }
            now.scrims.add(key, 1f, if (won) 1f else 0f)
            shown.getOrPut(key) { ShownStat() }.let { s -> s.g += 1f; if (won) s.w += 1f }
            now.shown.add(key, 1f, if (won) 1f else 0f)
            if (it % 400 == 399) {
                val a = scrims.entries.iterator(); while (a.hasNext()) { val e = a.next(); e.value.g /= 2; e.value.w /= 2; if (e.value.g < 4) a.remove() }
                now.scrims.fade(4f) { v -> (v.toInt() / 2).toFloat() }
                val b = shown.entries.iterator(); while (b.hasNext()) { val e = b.next(); e.value.g *= 0.7f; e.value.w *= 0.7f; if (e.value.g < 6f) b.remove() }
                now.shown.fade(6f) { v -> v * 0.7f }
                if (shown.size > 12) shown.entries.sortedWith(compareBy({ it.value.g }, { it.key })).take(shown.size - 12).map { it.key }.forEach { shown.remove(it) }
                now.shown.keep(12)
            }
        }
        val old = ProtoBuf.encodeToByteArray(Was.serializer(), Was(7, scrims, shown, 9))
        assertTrue(scrims.isNotEmpty() && shown.isNotEmpty())
        assertArrayEquals(old, ProtoBuf.encodeToByteArray(Now.serializer(), now))
        val back = ProtoBuf.decodeFromByteArray(Now.serializer(), old)
        assertEquals(now.scrims, back.scrims); assertEquals(now.shown, back.shown); assertEquals(9, back.z)
        assertArrayEquals(old, ProtoBuf.encodeToByteArray(Now.serializer(), back))
        val json = kotlinx.serialization.json.Json.encodeToString(Now.serializer(), now)
        assertEquals(kotlinx.serialization.json.Json.encodeToString(Was.serializer(), Was(7, scrims, shown, 9)), json)
        assertEquals(now.shown, kotlinx.serialization.json.Json.decodeFromString(Now.serializer(), json).shown)
        assertTrue(ProtoBuf.encodeToByteArray(Now.serializer(), Now()).contentEquals(ProtoBuf.encodeToByteArray(Was.serializer(), Was())))
    }

    @Test
    fun matchedKeyArraysShareStorageButNeverMutations() {
        val pool = HashMap<Int, StrDoubleMap>()
        fun profile(first: String = "Aa", score: Double = 60.0) = StrDoubleMap(2).apply {
            this[first] = score
            this["jungle"] = 80.0
            shareKeys(pool)
        }
        val a = profile()
        val b = profile(score = 55.0)
        val c = profile()
        val names = StrDoubleMap::class.java.getDeclaredField("ks").apply { isAccessible = true }
        assertTrue(names.get(a) === names.get(b))
        // Two equal hash codes must never merge different role names.
        val collision = profile("BB")
        assertEquals(listOf("BB", "jungle"), collision.keys.toList())
        assertNull(collision["Aa"])
        a["Aa"] = 42.0
        assertEquals(55.0, b["Aa"])
        a.entries.iterator().run { next(); remove() }
        a["mid"] = 21.0
        b["support"] = 99.0
        pool.clear()
        val d = profile()
        val e = profile()
        d.clear()
        d["new"] = 5.0
        assertEquals(listOf("jungle", "mid"), a.keys.toList())
        assertEquals(listOf("Aa", "jungle", "support"), b.keys.toList())
        assertEquals(mapOf("Aa" to 60.0, "jungle" to 80.0), c)
        assertEquals(c, e)
        assertEquals(mapOf("new" to 5.0), d)
    }

    @Test
    fun emptyMapsGrowIndependentlyAfterCompaction() {
        val a = StrDoubleMap()
        val b = StrDoubleMap(12)
        b.trim()
        a["one"] = 1.5
        b["one"] = 3.0
        a.clear()
        a.trim()
        a["two"] = 2.0
        assertEquals(mapOf("two" to 2.0), a)
        assertEquals(mapOf("one" to 3.0), b)
    }

    @Test
    fun strDoubleMapActsLikeAMap() {
        val m = StrDoubleMap()
        val ref = LinkedHashMap<String, Double>()
        val keys = (0 until 40).map { "lol-char-$it" }
        for ((i, k) in keys.withIndex()) { m[k] = i * 1.5; ref[k] = i * 1.5 }
        m["lol-char-3"] = 99.0; ref["lol-char-3"] = 99.0
        m.remove("lol-char-7"); ref.remove("lol-char-7")
        assertEquals(ref, m)
        assertEquals(ref.size, m.size)
        assertNull(m["missing"])
        // Iteration with removal and setValue.
        val it = m.entries.iterator()
        while (it.hasNext()) { val e = it.next(); if (e.key.endsWith("1")) it.remove() else e.setValue(e.value + 1) }
        ref.entries.removeIf { it.key.endsWith("1") }; ref.replaceAll { _, v -> v + 1 }
        assertEquals(ref, m)
        assertEquals(ref.keys.toList(), m.keys.toList())
    }

    @Test
    fun intListActsLikeAList() {
        val l = IntList(); val ref = ArrayList<Int>()
        for (i in 0 until 50) { l.add(i * 3); ref.add(i * 3) }
        l.add(5, -1); ref.add(5, -1)
        l.removeAt(10); ref.removeAt(10)
        l.remove(Integer.valueOf(42)); ref.remove(Integer.valueOf(42))
        l[0] = 7; ref[0] = 7
        assertEquals(ref, l)
        assertEquals(ref.indexOf(9), l.indexOf(9))
        l.sortDescending(); ref.sortDescending()
        assertEquals(ref, l)
        l.removeAll { it % 2 == 0 }; ref.removeAll { it % 2 == 0 }
        assertEquals(ref, l)
    }

    @Test
    fun statMapPacksAndUnpacksWithoutLosingAnything() {
        val m = StatMap()
        for (pid in listOf(5, 900, 12, 77_000)) m[pid] = CompStats(pid % 7, gp = pid % 11 + 1, w = 1, r = pid * 0.37, m = pid % 2, v = doubleArrayOf(pid.toDouble(), 2.5, 0.1 * pid, 1e9 + 0.5))
        val before = m.entries.associate { it.key to snapshot(it.value) }
        m.freeze()
        assertTrue(m.packed)
        assertEquals(before.keys, m.keys)
        for ((k, v) in before) assertEquals(v, snapshot(m[k]!!))
        assertEquals(before, m.entries.associate { it.key to snapshot(it.value) })
        // A change unpacks it: nothing lost, the change kept.
        m[3] = CompStats(1, 1, 1, 7.0, 0, DoubleArray(4))
        assertTrue(!m.packed)
        for ((k, v) in before) assertEquals(v, snapshot(m[k]!!))
        m[3]!!.gp++
        assertEquals(2, m[3]!!.gp)
    }

    @Test
    fun sameBytesAsTheOrdinaryCollections() {
        val pb = ProtoBuf
        val plain = linkedMapOf("lol:top" to 71.0, "lol:mid" to 44.0, "lol-ahri" to 90.5)
        val compact = StrDoubleMap.of(plain)
        assertArrayEquals(pb.encodeToByteArray(MapSerializer(String.serializer(), Double.serializer()), plain), pb.encodeToByteArray(StrDoubleMapSerializer, compact))
        assertEquals(plain, pb.decodeFromByteArray(StrDoubleMapSerializer, pb.encodeToByteArray(MapSerializer(String.serializer(), Double.serializer()), plain)))

        // A player's attributes: single precision in memory, the same list of doubles in the save.
        val points = DoubleArray(86) { 1.0 + it }
        val doubles = kotlinx.serialization.builtins.DoubleArraySerializer()
        val skills = dev.uem.em.model.Skills(points)
        assertArrayEquals(pb.encodeToByteArray(doubles, points), pb.encodeToByteArray(dev.uem.em.model.SkillsSerializer, skills))
        assertArrayEquals(points, pb.decodeFromByteArray(dev.uem.em.model.SkillsSerializer, pb.encodeToByteArray(doubles, points)).toDoubles(), 0.0)
        assertEquals(points.toList(), skills.toList())
        val older = Player(7, "A", "B", "p7", 0, "KR", "lol", listOf("mid"), dev.uem.em.model.Skills(DoubleArray(86) { 40.0 + it / 3.0 }), DoubleArray(3))
        val saved = pb.encodeToByteArray(Player.serializer(), older)
        val loaded = pb.decodeFromByteArray(Player.serializer(), saved)
        assertTrue(older.attrs.contentEquals(loaded.attrs))
        assertEquals(40.0 + 85 / 3.0, loaded.attrs[85], 1e-5)
        assertArrayEquals("saving again changes nothing", saved, pb.encodeToByteArray(Player.serializer(), loaded))

        val ints = arrayListOf(3, 1, 4, 1, 5, 9, 2, 6)
        assertArrayEquals(pb.encodeToByteArray(ListSerializer(Int.serializer()), ints), pb.encodeToByteArray(IntListSerializer, IntList.of(ints)))
        assertEquals(ints, pb.decodeFromByteArray(IntListSerializer, pb.encodeToByteArray(ListSerializer(Int.serializer()), ints)))

        val rows = linkedMapOf(4 to CompStats(2, 3, 2, 21.5, 1, doubleArrayOf(10.0, 3.0, 12.0)), 1 to CompStats(2, 3, 2, 19.0, 0, doubleArrayOf(2.0, 5.0, 9.0)))
        val sm = StatMap().also { it.putAll(rows) }
        val plainBytes = pb.encodeToByteArray(MapSerializer(Int.serializer(), CompStats.serializer()), rows)
        val back = pb.decodeFromByteArray(StatMapSerializer, plainBytes)
        assertEquals(rows.mapValues { snapshot(it.value) }, back.mapValues { snapshot(it.value) })
        // Packed, it still writes every row (in key order; a map's order is not part of its meaning).
        sm.freeze()
        val again = pb.decodeFromByteArray(MapSerializer(Int.serializer(), CompStats.serializer()), pb.encodeToByteArray(StatMapSerializer, sm))
        assertEquals(rows.mapValues { snapshot(it.value) }, again.mapValues { snapshot(it.value) })
    }

    private fun snapshot(s: CompStats) = listOf(s.teamId, s.gp, s.w, s.r, s.m) + s.v.toList()

    /** Event stats packed as variable-length whole numbers: every kind of number comes back exactly. */
    @Test
    fun statMapKeepsEveryNumberExactly() {
        val m = StatMap()
        val awkward = doubleArrayOf(0.0, -0.0, 1.0, -1.0, 127.0, 128.0, -129.0, 3.0e14, -3.0e14, 2.5, 1.0 / 3, Double.MAX_VALUE, Double.MIN_VALUE, Double.NaN, Double.POSITIVE_INFINITY)
        m[1] = CompStats(-1, 0, 0, 0.0, 0, DoubleArray(0))
        m[2] = CompStats(3_000, 40, 31, 41.987654321, 7, doubleArrayOf(212.0, 95.0, 301.0, 412_345.0, 1_234_567.0))
        m[3] = CompStats(17, 5, 2, -0.0, 1, awkward)
        m[Int.MAX_VALUE] = CompStats(Int.MIN_VALUE, Int.MAX_VALUE, 1, Double.NaN, Int.MIN_VALUE, doubleArrayOf(1.0, 2.0))
        fun bits(s: CompStats) = listOf<Any>(s.teamId, s.gp, s.w, java.lang.Double.doubleToRawLongBits(s.r), s.m) + s.v.map { java.lang.Double.doubleToRawLongBits(it) }
        val before = m.entries.associate { it.key to bits(it.value) }
        m.freeze()
        assertTrue(m.packed)
        for ((k, v) in before) assertEquals("row $k", v, bits(m[k]!!))
        val heads = ArrayList<Triple<Int, Int, Int>>()
        m.forEachHead { k, team, gp -> heads.add(Triple(k, team, gp)) }
        assertEquals(before.keys.sorted().map { k -> Triple(k, m[k]!!.teamId, m[k]!!.gp) }, heads)
        assertNull(m[99])
        m.thaw()
        for ((k, v) in before) assertEquals("row $k after unpacking", v, bits(m[k]!!))
    }

    private fun line(season: Int, title: String, team: Int, gp: Int, s: DoubleArray, rating: Double = gp * 1.0137) =
        dev.uem.em.model.SeasonLine(season, title, team, gp, gp / 2, gp - gp / 2, rating, gp % 3, s)

    private fun lineBits(l: dev.uem.em.model.SeasonLine) =
        listOf<Any>(l.season, l.titleId, l.teamId, l.gp, l.w, l.l, java.lang.Double.doubleToRawLongBits(l.ratingSum), l.mvps) + l.s.map { java.lang.Double.doubleToRawLongBits(it) }

    /**
     * Players' season lines: finished seasons packed, this season's kept as objects. They read the same in every way
     * the game reads them, this season's line is the object the match days add to, and a change to an old line
     * unpacks the list first.
     */
    @Test
    fun seasonLinesPackWithoutLosingAnything() {
        val l = dev.uem.em.model.SeasonLines()
        val ref = ArrayList<dev.uem.em.model.SeasonLine>()
        var team = 4
        for (season in 2031..2040) for (title in listOf("lol", "valorant")) {
            team = (team * 31 + season) % 3_000
            val x = line(season, title, team, (season * 7) % 60 + 1, DoubleArray(12) { i -> ((season * (i + 3)) % 997).toDouble() * (if (i == 5) 1_000.0 else 1.0) })
            l.add(x); ref.add(x)
        }
        // A line with numbers that are not whole (kept as exact doubles) and one with nothing played.
        l.add(line(2038, "lol", 9, 3, doubleArrayOf(1.5, -0.0, 1.0 / 3, 7.0))); ref.add(l.last())
        l.add(line(2039, "cs2", 12, 0, DoubleArray(0), 0.0)); ref.add(l.last())
        val bits = ref.map { lineBits(it) }
        l.pack(2040)
        assertEquals(ref.size, l.size)
        // Only the leading lines of finished seasons are packed: the order never changes.
        assertEquals(ref.indexOfFirst { it.season >= 2040 }, l.packedCount)
        assertEquals(bits, l.map { lineBits(it) })
        assertEquals(bits.reversed(), l.asReversed().map { lineBits(it) })
        // Reads of the heads, without building lines.
        val heads = ArrayList<List<Any>>(); l.forEachHead { s, ti, te, gp -> heads.add(listOf(s, ti, te, gp)) }
        assertEquals(ref.map { listOf(it.season, it.titleId, it.teamId, it.gp) }, heads)
        assertEquals(ref.filter { it.titleId == "lol" && it.season >= 2035 }.map { lineBits(it) }, l.linesWhere { s, ti, _ -> ti == "lol" && s >= 2035 }.map { lineBits(it) })
        assertEquals(ref.filter { it.gp >= 30 }.map { lineBits(it) }, l.linesWhereGp { _, _, _, gp -> gp >= 30 }.map { lineBits(it) })
        assertEquals(ref.sumOf { it.gp }, l.totalGames())
        assertEquals(ref.filter { it.titleId == "valorant" }.sumOf { it.gp }, l.gamesWhere { _, ti, _ -> ti == "valorant" })
        assertTrue(l.anyLine { _, ti, _ -> ti == "cs2" }); assertTrue(!l.anyLine { _, ti, _ -> ti == "dota2" })
        assertEquals(lineBits(ref.last { it.titleId == "lol" && it.season < 2040 }), lineBits(l.lastLine { s, ti, _ -> ti == "lol" && s < 2040 }!!))
        assertEquals(2031, l.firstSeason())
        for (s in listOf(2033, 2040, 2041)) assertEquals("season $s", ref.filter { it.season == s }.map { lineBits(it) }, l.ofSeason(s).map { lineBits(it) })
        // This season's line is the object itself: a match day's additions stay.
        val open = l.openLine(2040, "lol")!!
        assertTrue(open === ref.last { it.season == 2040 && it.titleId == "lol" })
        open.gp++; open.s[0] += 2.0
        assertEquals(open.gp, l.ofSeason(2040).first { it.titleId == "lol" }.gp)
        assertNull("finished seasons are never handed out to add to", l.openLine(2039, "lol"))
        // A new season: last season's lines are packed too, numbers unchanged.
        val now = l.map { lineBits(it) }
        l.add(line(2041, "lol", 7, 1, DoubleArray(12))); l.pack(2041)
        assertEquals(l.size - 1, l.packedCount)
        assertEquals(now, l.take(l.size - 1).map { lineBits(it) })
        // A change to an old line unpacks the list (nothing lost, the change kept).
        val replaced = line(2032, "lol", 1, 9, DoubleArray(12) { 1.0 })
        val all = l.map { lineBits(it) }.toMutableList()
        l[2] = replaced; all[2] = lineBits(replaced)
        assertEquals(0, l.packedCount)
        assertEquals(all, l.map { lineBits(it) })
        l.removeAt(0); all.removeAt(0)
        l.add(1, replaced); all.add(1, lineBits(replaced))
        assertEquals(all, l.map { lineBits(it) })
        l.clear(); assertEquals(0, l.size); assertNull(l.firstSeason())
    }

    @kotlinx.serialization.Serializable
    class OldLines(val stats: MutableList<dev.uem.em.model.SeasonLine> = ArrayList())

    @kotlinx.serialization.Serializable
    class NewLines(@kotlinx.serialization.Serializable(with = dev.uem.em.model.SeasonLinesSerializer::class) val stats: MutableList<dev.uem.em.model.SeasonLine> = dev.uem.em.model.SeasonLines())

    /** Season lines write the same save bytes packed or not, and older saves' lines read back into the compact list. */
    @Test
    fun seasonLinesKeepTheirBytes() {
        val lines = arrayListOf(line(2033, "lol", 5, 20, DoubleArray(11) { it * 3.0 }), line(2034, "lol", 8, 31, DoubleArray(11) { it * 7.0 + 0.5 }), line(2035, "mlbb", 8, 2, DoubleArray(13) { 1.0 }))
        val old = ProtoBuf.encodeToByteArray(OldLines.serializer(), OldLines(lines))
        val packed = dev.uem.em.model.SeasonLines.of(lines).also { it.pack(2035) }
        assertEquals(2, packed.packedCount)
        assertArrayEquals("the same bytes as before", old, ProtoBuf.encodeToByteArray(NewLines.serializer(), NewLines(packed)))
        val back = ProtoBuf.decodeFromByteArray(NewLines.serializer(), old)
        assertTrue(back.stats is dev.uem.em.model.SeasonLines)
        assertEquals(lines.map { lineBits(it) }, back.stats.map { lineBits(it) })
        assertEquals(0, ProtoBuf.encodeToByteArray(NewLines.serializer(), NewLines()).size)
    }

    @kotlinx.serialization.Serializable
    class OldLists(@kotlinx.serialization.protobuf.ProtoPacked val ca: MutableList<Float> = ArrayList(), val solo: MutableList<String> = ArrayList())

    @kotlinx.serialization.Serializable
    class NewLists(
        @kotlinx.serialization.protobuf.ProtoPacked @kotlinx.serialization.Serializable(with = dev.uem.em.model.FloatListSerializer::class) val ca: MutableList<Float> = dev.uem.em.model.FloatList(),
        @kotlinx.serialization.Serializable(with = dev.uem.em.model.SoloHistorySerializer::class) val solo: MutableList<String> = dev.uem.em.model.SoloHistory(),
    )

    /** Ratings by season and solo queue seasons: compact in memory, the same save bytes as the lists they replace. */
    @Test
    fun historyListsKeepTheirBytes() {
        val ca = arrayListOf(61.5f, 63.25f, 70f, 68.125f)
        val solo = arrayListOf("2031|1840|212|119|1902|6|3|7", "2032|2011|240|141|2044|7|3|8")
        val old = ProtoBuf.encodeToByteArray(OldLists.serializer(), OldLists(ca, solo))
        val now = NewLists(dev.uem.em.model.FloatList.of(ca), dev.uem.em.model.SoloHistory.of(solo))
        assertArrayEquals("the same bytes as before", old, ProtoBuf.encodeToByteArray(NewLists.serializer(), now))
        val back = ProtoBuf.decodeFromByteArray(NewLists.serializer(), old)
        assertTrue(back.ca is dev.uem.em.model.FloatList && back.solo is dev.uem.em.model.SoloHistory)
        assertEquals(ca, back.ca.toList()); assertEquals(solo, back.solo.toList())
        assertEquals(0, ProtoBuf.encodeToByteArray(NewLists.serializer(), NewLists()).size)

        // The solo list behaves like a list (the game adds one season a year and keeps the last twelve).
        val h = dev.uem.em.model.SoloHistory()
        val ref = ArrayList<String>()
        for (s in 2030..2045) {
            val e = "$s|${1500 + s % 7 * 31}|${s % 300}|${s % 150}|${1600 + s % 5}|-1|0|${s % 9}"
            h.add(e); ref.add(e)
            if (h.size > 12) { h.removeAt(0); ref.removeAt(0) }
            assertEquals(ref, h.toList())
        }
        h[3] = "2033|1|2|3|4|5|6|7"; ref[3] = "2033|1|2|3|4|5|6|7"
        assertEquals(ref, h.toList())
        // Anything not shaped like the game's entries is kept as written.
        h.add("2046|1500.5|10|5|1600"); ref.add("2046|1500.5|10|5|1600")
        h.add(0, "007|1|2|3|4|5|6|7"); ref.add(0, "007|1|2|3|4|5|6|7")
        assertEquals(ref, h.toList())
        assertEquals(ref.takeLast(5), h.takeLast(5))

        val f = dev.uem.em.model.FloatList()
        val fr = ArrayList<Float>()
        for (i in 0 until 30) { f.add(i * 1.5f); fr.add(i * 1.5f) }
        f.removeAt(4); fr.removeAt(4); f.add(2, -3f); fr.add(2, -3f); f[0] = 9f; fr[0] = 9f
        assertEquals(fr, f.toList()); assertEquals(fr.maxOrNull(), f.maxOrNull()); assertEquals(fr.last(), f.last())
    }

    private val json = kotlinx.serialization.json.Json { allowSpecialFloatingPointValues = true }

    /** Everything a competition keeps in its packed bytes, as text. */
    private fun detail(c: dev.uem.em.model.Competition) =
        json.encodeToString(ListSerializer(dev.uem.em.model.Stage.serializer()), c.stages.toList()) + "|" +
            json.encodeToString(MapSerializer(Int.serializer(), dev.uem.em.model.Registration.serializer()), c.registrations.toMap()) + "|" +
            json.encodeToString(ListSerializer(dev.uem.em.model.QualEntry.serializer()), c.entries.toList())

    private fun saveAndRead(w: dev.uem.em.model.World): dev.uem.em.model.World {
        val out = java.io.ByteArrayOutputStream()
        dev.uem.em.persist.ChunkedSave.write(w, emptyList(), out)
        return dev.uem.em.persist.ChunkedSave.read(java.io.ByteArrayInputStream(out.toByteArray())).first
    }

    /**
     * Finished events from two seasons ago keep their stages, registrations and ledger packed: they read the same
     * through the views, save and load the same, and changes made to them (directly or to a stage inside) survive the
     * cache, saving and loading.
     */
    @Test
    fun oldCompetitionsPackWithoutLosingAnything() {
        TestData.init(); dev.uem.em.game.BoxStore.clear(); CompPacking.clear()
        val w = dev.uem.em.gen.WorldGen.create(TestData.source, "pack", "P", dev.uem.em.core.Dates.day(2026, 11, 21))
        // Registrations to carry (a new world registers its squads when each event starts).
        w.comps.take(60).forEachIndexed { i, c -> for (k in 0..2) c.registrations[1000 + 10 * i + k] = dev.uem.em.model.Registration(IntList.of(listOf(i, k, i + k)), k) }
        assertTrue("events with stages to pack", w.comps.count { it.stages.isNotEmpty() } > 100)
        // Every event over, two seasons ago.
        for (c in w.comps) c.status = 2
        w.season += 2
        val before = w.comps.map { detail(it) }
        val rawSize = w.comps.sumOf { ProtoBuf.encodeToByteArray(dev.uem.em.model.Competition.serializer(), it).size }

        assertEquals(w.comps.size, CompPacking.packOld(w))
        assertTrue(w.comps.all { CompPacking.isPacked(it) && it.stages is PackedView && it.registrations is PackedView && it.entries is PackedView })
        assertTrue("every packed event keeps its end day", w.comps.all { it.endDay >= it.startDay && it.endDay > 0 })
        assertEquals("read through the views: the same details", before, w.comps.map { detail(it) })
        val packedSize = w.comps.sumOf { ProtoBuf.encodeToByteArray(dev.uem.em.model.Competition.serializer(), it).size }
        // A new world's events hold little (no standings, brackets or results yet), so the packed bytes are about the
        // size of their protobuf; the memory saved is the objects (an old event's details: ~8 KB of protobuf, ~1/4 packed).
        println("competitions: $rawSize bytes unpacked, $packedSize packed")
        assertTrue("packed events stay about as small on the wire ($packedSize vs $rawSize)", packedSize < rawSize * 3 / 2)
        assertEquals("packing again does nothing", 0, CompPacking.packOld(w))

        // Saved and read back: still packed, the same details.
        val w2 = saveAndRead(w)
        assertTrue(w2.comps.all { CompPacking.isPacked(it) && it.stages is PackedView })
        assertEquals("a save keeps every packed detail", before, w2.comps.map { detail(it) })

        // Changes: a registration, an entry, and a field of a stage inside (an object handed out by the view).
        val c0 = w2.comps.first { it.stages.isNotEmpty() }
        c0.registrations[99_999] = dev.uem.em.model.Registration(IntList.of(listOf(7, 8, 9)), 2)
        c0.entries.add(dev.uem.em.model.QualEntry(5, "invite"))
        c0.stages[0].swissRound = 7
        // Sixty other events read: c0's details leave the cache (and are written back into its bytes).
        for (c in w2.comps.filter { it !== c0 }.take(60)) c.stages.size
        assertEquals(7, c0.stages[0].swissRound)
        assertEquals(listOf(7, 8, 9), c0.registrations[99_999]!!.players.toList())
        assertEquals(5, c0.entries.last().teamId)
        // A change still in the cache when the game saves.
        val c1 = w2.comps.last { it.stages.isNotEmpty() && it !== c0 }
        c1.stages[0].swissRound = 5
        val w3 = saveAndRead(w2)
        val d0 = w3.comps[c0.id]; val d1 = w3.comps[c1.id]
        assertEquals(7, d0.stages[0].swissRound)
        assertEquals(listOf(7, 8, 9), d0.registrations[99_999]!!.players.toList())
        assertEquals("invite", d0.entries.last().route)
        assertEquals(5, d1.stages[0].swissRound)
        // The other events are untouched.
        assertEquals(before.filterIndexed { i, _ -> i != c0.id && i != c1.id }, w3.comps.filter { it.id != c0.id && it.id != c1.id }.map { detail(it) })

        // Unpacked for good: its own collections again, the same details.
        val keep = detail(d0)
        CompPacking.unpack(d0)
        assertTrue(!CompPacking.isPacked(d0) && d0.stages !is PackedView && d0.registrations !is PackedView)
        assertEquals(keep, detail(d0))
        assertEquals(keep, detail(saveAndRead(w3).comps[d0.id]))
    }

    /**
     * News and solo queue weeks from two or more seasons ago are packed: every news item keeps its number and reads
     * the same, every season's weeks read the same (seasons before the last: each week's top 30), through a save too.
     */
    @Test
    fun oldNewsAndSoloWeeksPack() {
        TestData.init(); dev.uem.em.game.BoxStore.clear()
        dev.uem.em.model.NewsArchive.clear(); dev.uem.em.model.SoloArchive.clear()
        val w = dev.uem.em.gen.WorldGen.create(TestData.source, "arch", "A", dev.uem.em.core.Dates.day(2026, 11, 21))
        w.news.clear(); w.soloWeeks.clear()
        val s0 = w.season
        // Six seasons of news (1,300 a season) and of weekly ladders (two games, 52 weeks, 80 on each ladder).
        for (s in s0 until s0 + 6) {
            val d0 = dev.uem.em.comp.Season.endDay(s - 1) + 1
            for (k in 0 until 1300) w.news.add(dev.uem.em.model.News(d0 + k * 360 / 1300, "Story $s-$k", "Body of $s-$k: " + "x".repeat(k % 200), listOf(k % 7, k % 11)))
            for (t in listOf("lol", "valorant")) for (wk in 1..52) {
                val n = 80
                w.soloWeeks.add(dev.uem.em.model.SoloWeek(t, s, wk, d0 + wk * 7, IntArray(n) { it + wk }, IntArray(n) { 3000 - it * 7 }, IntArray(n) { 100 + it }, IntArray(n) { 50 + it },
                    IntArray(n) { it % 9 - 4 }, IntArray(n) { -1 }, emptyList(), listOf("KR", "EUW", "NA"), IntArray(n) { it % 3 }))
            }
        }
        w.season = s0 + 5
        val news = w.news.map { Triple(it.day, it.title, it.body + it.teamIds) }
        fun weekKey(x: dev.uem.em.model.SoloWeek) = listOf(x.titleId, x.season, x.week, x.day, x.ids.toList(), x.mmr.toList(), x.games.toList(), x.wins.toList(), x.delta.toList(), x.teams.toList(), (x.ids.indices).map { x.server(it) })
        val all = ArrayList(w.soloWeeks)
        // What each season's weeks read as: seasons two or more back keep each week's top 30.
        fun expected(season: Int) = all.groupBy { it.titleId to it.season }.mapValues { (k, v) -> v.map { if (k.second <= season - 2) weekKey(dev.uem.em.model.SoloArchive.top(it, 30)) else weekKey(it) } }

        assertEquals(1300 * 4, dev.uem.em.model.NewsArchive.packOld(w))
        assertEquals("two seasons of news stay in the live list", 1300 * 2, w.news.size)
        assertEquals(2 * 52 * 4, dev.uem.em.model.SoloArchive.packOld(w))
        assertEquals(2 * 52 * 2, w.soloWeeks.size)
        fun check(x: dev.uem.em.model.World) {
            assertEquals(news.size, dev.uem.em.model.NewsArchive.count(x))
            for (i in news.indices) { val n = dev.uem.em.model.NewsArchive.at(x, i)!!; assertEquals("news $i", news[i], Triple(n.day, n.title, n.body + n.teamIds)) }
            assertNull(dev.uem.em.model.NewsArchive.at(x, news.size))
            for ((k, v) in expected(x.season)) assertEquals("weeks $k", v, dev.uem.em.model.SoloArchive.weeks(x, k.first, k.second).map { weekKey(it) })
            assertEquals((s0 until s0 + 6).toSet(), dev.uem.em.model.SoloArchive.seasons(x, "lol"))
        }
        check(w)
        assertEquals("packing again does nothing", 0, dev.uem.em.model.NewsArchive.packOld(w) + dev.uem.em.model.SoloArchive.packOld(w))
        dev.uem.em.model.NewsArchive.clear(); dev.uem.em.model.SoloArchive.clear()
        check(saveAndRead(w))
        // The next season: one more season of each packed, every number unchanged.
        w.season++
        assertEquals(1300, dev.uem.em.model.NewsArchive.packOld(w))
        dev.uem.em.model.SoloArchive.packOld(w)
        check(w)
    }

    /** An older save (nothing packed) is packed when it loads, and the save it writes next loads the same. */
    @Test
    fun olderSavesPackOnLoad() {
        TestData.init(); dev.uem.em.game.BoxStore.clear(); CompPacking.clear()
        val w = dev.uem.em.gen.WorldGen.create(TestData.source, "pack2", "P", dev.uem.em.core.Dates.day(2026, 11, 21))
        for (c in w.comps) c.status = 2
        w.season += 2
        val before = w.comps.map { detail(it) }
        val dir = java.io.File("build/packsave").apply { deleteRecursively(); mkdirs() }
        val store = dev.uem.em.persist.SaveStore(dir)
        dev.uem.em.game.BoxStore.store = store.pages()
        store.save("slot1", w)
        val a = store.load("slot1")
        assertTrue("loading packs the old events", a.comps.all { CompPacking.isPacked(it) })
        assertEquals(before, a.comps.map { detail(it) })
        store.save("slot1", a)
        val b = store.load("slot1")
        assertEquals(before, b.comps.map { detail(it) })
        dev.uem.em.game.BoxStore.store = null
    }
}
