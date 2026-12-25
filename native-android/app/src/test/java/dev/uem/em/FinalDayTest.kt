package dev.uem.em

import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.FinalDay
import dev.uem.em.model.Standing
import dev.uem.em.model.World
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Final-day scenarios (see mgmt.FinalDay): what is called certain comes true, level teams stay open, and nothing is written to the world. */
@OptIn(ExperimentalSerializationApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FinalDayTest {
    /** Every table of a season's first months, on every day of its last rounds, against what happened. */
    @Test fun whatIsCertainComesTrue() {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("final-day"), "F", Dates.day(2026, 11, 21), titles = listOf("lol", "cs2"))
        w.simDetail = "fast"
        class Claim(val comp: Int, val stage: Int, val team: Int, val prize: String, val fate: FinalDay.Fate, val chance: Double, val day: Int)
        val claims = ArrayList<Claim>(); val first = HashMap<Pair<Int, Int>, FinalDay.Desk>()
        var checked = false
        while (w.day < Dates.day(2027, 4, 20)) {
            for (c in w.comps) if (c.status == 1) {
                val d = FinalDay.read(w, c) ?: continue
                if (!checked) {
                    val before = ProtoBuf.encodeToByteArray(World.serializer(), w)
                    val left = d.groups.flatMap { it.left }
                    FinalDay.outlook(w, d, left.take(2).associate { it.id to FinalDay.likely(w, it) }).tables
                    assertArrayEquals("nothing changes", before, ProtoBuf.encodeToByteArray(World.serializer(), w)); checked = true
                }
                first.getOrPut(c.id to d.stage) { d }
                val o = FinalDay.outlook(w, d, emptyMap())
                for (t in o.tables) for (r in t) for ((k, p) in d.prizes.withIndex()) claims.add(Claim(c.id, d.stage, r.team, p.label, r.fates[k], r.chances[k], w.day))
                for (f in d.groups.flatMap { it.left }) for (k in d.prizes.indices) if (d.prizes[k].good) {
                    val (x, y) = o.swing(f.id, f.a, k)!!; assertTrue("a win never hurts: $x $y", x >= y)
                }
            }
            Advance.day(w)
        }
        assertTrue("tables: ${first.size}", first.size >= 8)
        var sure = 0; var brier = 0.0; var n = 0; var sum = 0.0; var hits = 0
        for ((key, d) in first) {
            val st = w.comps[key.first].stages[key.second]
            if (st.status != 2) continue
            // The real scores entered: the real table, but for the teams that are level.
            val given = d.groups.flatMap { it.left }.associate { f -> w.fixtures[f.id].let { it.id to (it.scoreA to it.scoreB) } }
            val o = FinalDay.outlook(w, d, given)
            for ((g, t) in d.groups.zip(o.tables)) {
                val real = Stages.sortStandings(w, if (d.groups.size > 1) st.standings.filter { it.group == g.index } else st.standings).map { it.teamId }
                for (r in t) { val at = real.indexOf(r.team) + 1; assertTrue("${w.teams[r.team].name}: $at in ${r.from}..${r.to}", at in r.from..r.to); if (r.level.isEmpty()) assertTrue(r.fates.none { it == FinalDay.Fate.LEVEL || it == FinalDay.Fate.OPEN }) }
            }
            for (x in claims.filter { it.comp == key.first && it.stage == key.second }) {
                val p = d.prizes.first { it.label == x.prize }
                val got = d.groups.any { g -> val real = Stages.sortStandings(w, if (d.groups.size > 1) st.standings.filter { it.group == g.index } else st.standings).map { it.teamId }; x.team in p.pick(real) }
                if (x.fate == FinalDay.Fate.IN) { assertTrue("${w.comps[x.comp].name}: ${w.teams[x.team].name} certain of ${x.prize} on ${Dates.format(x.day)}", got); sure++ }
                if (x.fate == FinalDay.Fate.OUT) { assertTrue("${w.comps[x.comp].name}: ${w.teams[x.team].name} out of ${x.prize} on ${Dates.format(x.day)}", !got); sure++ }
                if (x.fate == FinalDay.Fate.OPEN) { brier += (x.chance - (if (got) 1 else 0)).let { it * it }; n++; sum += x.chance; if (got) hits++ }
            }
        }
        println("FINALDAY tables ${first.size}, certain $sure, open $n: said ${"%.2f".format(sum / n)} came ${"%.2f".format(hits.toDouble() / n)}, Brier ${"%.3f".format(brier / n)}")
        println("FINALDAY prizes " + first.values.flatMap { it.prizes }.groupingBy { (if (it.good) "+" else "-") + it.label }.eachCount())
        assertTrue(sure > 100 && n > 30)
        assertTrue("chances mean something: ${brier / n}", brier / n < 0.22)
    }

    /** The last split: who is said to go down is who plays for the place in the autumn. */
    @Test fun lastPlacesOfALeague() {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("final-down"), "F", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        class Said(val comp: Int, val prize: Int, val team: Int, val fate: FinalDay.Fate)
        val desks = LinkedHashMap<Int, FinalDay.Desk>(); val said = ArrayList<Said>()
        while (w.day < Dates.day(2027, 11, 20)) {
            for (c in w.comps) if (c.status == 1 && c.leagueId >= 0) {
                val d = FinalDay.read(w, c) ?: continue
                if (d.prizes.all { it.good }) continue
                desks.putIfAbsent(c.id, d)
                for (r in FinalDay.outlook(w, d, emptyMap()).tables.flatten()) for ((k, p) in d.prizes.withIndex()) if (!p.good) said.add(Said(c.id, k, r.team, r.fates[k]))
            }
            Advance.day(w)
        }
        assertTrue("leagues with places down: ${desks.size}", desks.size >= 3)
        var sure = 0
        for ((id, d) in desks) for ((k, p) in d.prizes.withIndex()) if (!p.good) {
            val down = p.pick(Stages.sortStandings(w, w.comps[id].stages[d.stage].standings).map { it.teamId })
            println("FINALDAY down from ${w.comps[id].short}: ${p.label} ${down.map { w.teams[it].short }}")
            if (p.comp >= 0) assertTrue("${w.comps[p.comp].name}: ${down.map { w.teams[it].name }} in ${w.comps[p.comp].teamIds.map { w.teams[it].name }}", w.comps[p.comp].teamIds.containsAll(down))
            for (x in said) if (x.comp == id && x.prize == k && (x.fate == FinalDay.Fate.IN || x.fate == FinalDay.Fate.OUT)) { assertEquals("${w.teams[x.team].name}, ${p.label}", x.fate == FinalDay.Fate.IN, x.team in down); sure++ }
        }
        println("FINALDAY down: ${desks.size} leagues, certain $sure of ${said.size}"); assertTrue(sure > 20)
    }

    /** Two teams level on everything: neither is called in or out, and both know with whom they are level. */
    @Test fun levelTeamsStayOpen() {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("final-level"), "F", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        fun table() = w.comps.firstOrNull { it.status == 1 && it.leagueId >= 0 && FinalDay.read(w, it)?.prizes?.any { p -> p.top > 1 } == true }
        while (table() == null) { Advance.day(w); assertTrue(w.day < Dates.day(2027, 6, 1)) }
        val c = table()!!
        val d = FinalDay.read(w, c)!!
        val g = d.groups[0]; val cut = c.stages[d.stage].advance
        assertTrue(cut > 0 && cut < g.rows.size)
        // A made-up table: a clear order, but the last team that goes through and the first that does not are level.
        val rows = g.rows.mapIndexed { i, r -> val k = if (i == cut) cut - 1 else i; Standing(r.teamId, 20 - k, k, 40 - k, 10 + k, r.group) }
        val o = FinalDay.outlook(w, FinalDay.Desk(d.comp, d.stage, listOf(FinalDay.Group(0, rows, emptyList())), d.prizes), emptyMap())
        val t = o.tables[0]; val pair = setOf(rows[cut - 1].teamId, rows[cut].teamId)
        for (r in t) {
            val k = d.prizes.indexOfFirst { it.good }
            if (r.team in pair) { assertEquals(FinalDay.Fate.LEVEL, r.fates[k]); assertEquals(cut to cut + 1, r.from to r.to); assertEquals((pair - r.team).toList(), r.level) }
            else assertEquals(if (r.from <= cut) FinalDay.Fate.IN else FinalDay.Fate.OUT, r.fates[k])
        }
        assertEquals(listOf(2 to 0, 2 to 1, 1 to 2, 0 to 2), FinalDay.scores(3)); assertEquals(listOf(1 to 0, 0 to 1), FinalDay.scores(1)); assertEquals(6, FinalDay.scores(5).size)
        assertNotNull(FinalDay.real(w, rows)); assertNull("a table that is final has no last day", w.comps.firstOrNull { it.done }?.let { FinalDay.read(w, it, 0) })
    }
}
