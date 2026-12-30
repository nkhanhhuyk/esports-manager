package dev.uem.em

import dev.uem.em.model.*
import dev.uem.em.persist.ChunkedSave
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.Random

/** The tables of players and finished competitions in a save (model/Tables.kt, save version 3): a career read from it is the one that was saved, to the last bit. */
@OptIn(ExperimentalSerializationApi::class)
class TablesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val titles = listOf("lol", "valorant", "cs2", "dota2", "mlbb", "hok", "wildrift")

    /** Players and events with everything the tables hold: more than one chunk's names, odd numbers, empty and unfinished ones. */
    private fun world(seed: Long, players: Int = 900, events: Int = 500): World {
        val r = Random(seed)
        val w = World("x", "test", 4000, 2031, titles)
        fun number() = when (r.nextInt(12)) { 0 -> 0.0; 1 -> -0.0; 2 -> r.nextDouble() * 100; 3 -> 1e14 + r.nextInt(1000); 4 -> -3.0; else -> r.nextInt(5000).toDouble() }
        repeat(players) { id ->
            val t = titles[r.nextInt(7)]
            val p = Player(id, "A", "B", "P$id", 0, "KR", t, listOf("mid"), Skills(DoubleArray(if (id % 97 == 0) 0 else 86) { r.nextDouble() * 99 }), DoubleArray(3), retiredSeason = if (id % 5 == 0) 2029 else 0)
            p.profTitle = StrDoubleMap().also { it[t] = 80.0 + r.nextDouble() }
            p.profRole = StrDoubleMap().also { m -> for (x in listOf("top", "jungle", "mid", "bot", "support")) m[x] = r.nextDouble() * 100 }
            val pool = (0 until 60).shuffled(r).take(r.nextInt(45))
            // (One in ten carries an ordinary map, as a database editor could leave it.)
            p.profChar = (if (id % 10 == 3) LinkedHashMap() else StrDoubleMap()).also { m -> for (x in pool) m["$t-hero-$x${if (x == 7) "é漢" else ""}"] = r.nextDouble() * 100 }
            if (t == "cs2" || t == "valorant") { p.profMap = StrDoubleMap().also { m -> for (x in 0 until 9) m["map$x"] = r.nextInt(100).toDouble() }; p.profWeapon = StrDoubleMap().also { m -> for (x in 0 until 4) m["w$x"] = 50.5 } }
            val lines = SeasonLines()
            for (s in 2026..2031) if (r.nextInt(3) > 0) repeat(1 + r.nextInt(2)) { lines.add(SeasonLine(s, titles[r.nextInt(7)], r.nextInt(400) - 1, r.nextInt(90), r.nextInt(40), r.nextInt(40), r.nextDouble() * 80, r.nextInt(9), DoubleArray(14) { number() })) }
            lines.pack(2031)
            p.stats = lines
            repeat(r.nextInt(5)) { p.soloHistory.add("${2026 + it}|${r.nextInt(3000)}|${r.nextInt(500)}|${r.nextInt(300)}|3000|1|2|3") }
            if (id % 111 == 5) p.soloHistory.add("2030|not a number")
            w.players.add(p)
        }
        repeat(events) { id ->
            val c = Competition(id, "Cup $id", "C$id", titles[id % 7], 2026 + id % 6, CompTier.CUSTOM, entrants = emptyList(), stages = ArrayList(), status = if (id % 6 == 5) 1 else 2)
            for (k in (0 until 4000).shuffled(r).take(r.nextInt(60))) {
                c.pstats[k] = CompStats(r.nextInt(300) - 1, 1 + r.nextInt(30), r.nextInt(20), r.nextDouble() * 40, r.nextInt(5), DoubleArray(14) { number() })
                c.stageStats[STAGE_KEY + k] = CompStats(r.nextInt(300) - 1, 1 + r.nextInt(30), r.nextInt(20), r.nextDouble() * 40, r.nextInt(5), DoubleArray(14) { r.nextInt(300).toDouble() })
            }
            if (c.status == 2) c.packStats()
            w.comps.add(c)
        }
        return w
    }

    private fun save(w: World, tables: Boolean, threads: Int = 2) = ByteArrayOutputStream().also { ChunkedSave.write(w, emptyList(), it, threads, tables) }.toByteArray()
    private fun open(b: ByteArray, folder: Boolean = false) = ChunkedSave.read(b.inputStream(), if (folder) tmp.root else null).first
    private fun bytes(w: World): ByteArray { for (c in w.comps) c.packStats(); return ProtoBuf.encodeToByteArray(World.serializer(), w) }

    @Test fun readsBackTheSame() {
        for (seed in longArrayOf(1, 2, 3)) {
            val w = world(seed)
            val old = save(w, false); val new = save(w, true)
            val a = open(old); val b = open(new)
            println("save ${old.size / 1024} KB as records, ${new.size / 1024} KB with tables")
            // (Made-up numbers hardly shrink; a real career's save is a third smaller.)
            assertTrue("no smaller", new.size < old.size * 9 / 10)
            assertEquals(w.players.size, b.players.size); assertEquals(w.comps.size, b.comps.size)
            // Running events stay open to change, finished ones packed.
            for (c in b.comps) assertEquals(c.status == 2, (c.pstats as StatMap).packed)
            for ((x, y) in a.players.zip(b.players)) {
                assertEquals(x.stats.size, y.stats.size); assertEquals((x.stats as SeasonLines).packedCount, (y.stats as SeasonLines).packedCount)
                assertEquals(x.profChar.keys.toList(), y.profChar.keys.toList())
                assertEquals(x.soloHistory.toList(), y.soloHistory.toList())
            }
            assertArrayEquals("the same career", bytes(a), bytes(b))
            // Once more from the second one, whose numbers lie in the history file, and on one thread.
            val c = open(new, folder = true)
            HistoryBatch(tmp.root, 0).world(c)
            assertTrue(c.players.any { it.attrs.mapped } && c.comps.any { (it.stageStats as StatMap).mapped })
            assertArrayEquals("the same career, saved from the history file", bytes(a), bytes(open(save(c, true, 1))))
        }
    }

    /** Maps read from a save share their names; a change to one player leaves the others alone. */
    @Test fun sharedNamesStayApart() {
        val w = open(save(world(4), true))
        val with = w.players.filter { it.profRole.size == 5 }
        val before = with.map { it.profRole.toMap() }
        with[0].profRole.remove("jungle"); with[1].profRole["coach"] = 12.0; with[2].profRole["mid"] = 1.0; with[3].profRole.clear()
        assertEquals(before[0] - "jungle", with[0].profRole.toMap())
        assertEquals(before[1] + ("coach" to 12.0), with[1].profRole.toMap())
        assertEquals(before[2] + ("mid" to 1.0), with[2].profRole.toMap())
        assertTrue(with[3].profRole.isEmpty())
        for (i in 4 until with.size) assertEquals(before[i], with[i].profRole.toMap())
    }

    /** The games of finished seasons are numbered; a save whose numbers mean other games is read by their names. */
    @Test fun gamesByName() {
        val out = VarOut()
        val lines = SeasonLines().also { l -> repeat(20) { l.add(SeasonLine(2026 + it % 4, titles[it % 7], it, it, 1, 2, it * 0.1, 3, DoubleArray(3) { k -> k + it * 1.0 })) }; l.pack(2031) }
        lines.snapshot().write(out, false)
        // In that save number 0 was Honor of Kings, 1 Dota 2 and so on.
        val names = titles.reversed()
        val back = SeasonLines().also { it.install(FrozenRows.read(VarIn(out.bytes(), 0), false)!!, 2031, IntArray(7) { i -> SeasonLines.titleIndex(names[i]) }) }
        assertEquals(lines.size, back.size)
        for (i in lines.indices) {
            val a = lines[i]; val b = back[i]
            assertEquals(names[titles.indexOf(a.titleId)], b.titleId)
            assertEquals(listOf(a.season, a.teamId, a.gp, a.w, a.l, a.mvps), listOf(b.season, b.teamId, b.gp, b.w, b.l, b.mvps))
            assertEquals(a.ratingSum, b.ratingSum, 0.0); assertArrayEquals(a.s, b.s, 0.0)
        }
    }

    /** A damaged file is noticed and never read as a career. */
    @Test fun damageIsNoticed() {
        val good = save(world(5, 450, 420), true)
        val r = Random(11)
        var noticed = 0
        repeat(40) {
            val bad = good.copyOf(); val at = 12 + r.nextInt(bad.size - 12); bad[at] = (bad[at].toInt() xor (1 shl r.nextInt(8))).toByte()
            try { open(bad); fail("a flipped bit at $at was not noticed") } catch (e: AssertionError) { throw e } catch (e: Exception) { noticed++ }
        }
        assertEquals(40, noticed)
        for (cut in listOf(good.size / 3, good.size / 2, good.size - 1)) try { open(good.copyOf(cut)); fail("a cut file was not noticed") } catch (e: AssertionError) { throw e } catch (e: Exception) { }
    }
}
