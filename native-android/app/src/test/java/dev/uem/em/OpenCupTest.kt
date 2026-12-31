package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.OpenCups
import dev.uem.em.model.CupEdition
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * National open cups (24 Dec 2026, see mgmt.OpenCups): every country with professional and amateur clubs in a game has one in
 * December; the bracket is complete and consistent, the money is paid, amateurs win now and then, and the cup of your own club
 * is a competition with the same bracket. UEM_CUPS=1 prints every game's cups of a new career.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OpenCupTest {
    companion object {
        /** One career for the whole class: T1's, League of Legends and Mobile Legends, played to the day after the final. */
        private var kept: World? = null
        private val drawn = HashMap<String, Double>()
        fun world(): World = kept ?: run {
            TestData.init(); BoxStore.clear()
            val w = WorldGen.create(TestData.source, "open-cup", "C", Dates.day(2026, 11, 21), titles = listOf("lol", "mlbb"))
            w.simDetail = "fast"
            w.userOrg = w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId; w.spectator = false
            Career.setupBoard(w)
            while (w.day < OpenCups.drawDay(2026) - 1) Advance.day(w)
            for ((si, s) in w.amScenes.withIndex()) drawn["$si"] = s.prestige
            while (w.day <= OpenCups.finalDay(2026) + 1) Advance.day(w)
            w.also { kept = it }
        }
    }

    private fun cups(w: World) = w.amScenes.flatMap { s -> s.cups.map { s to it } }

    @Test
    fun aCupHasRoomForBoth() {
        // (professional clubs, amateur clubs) → (professional, amateur) in the draw
        assertEquals(10 to 6, OpenCups.shape(10, 144)); assertEquals(18 to 14, OpenCups.shape(18, 159)); assertEquals(24 to 8, OpenCups.shape(30, 60))
        assertEquals(1 to 7, OpenCups.shape(1, 9)); assertEquals(1 to 5, OpenCups.shape(1, 5)); assertEquals(12 to 4, OpenCups.shape(13, 9))
        assertNull(OpenCups.shape(0, 20)); assertNull(OpenCups.shape(5, 1)); assertNull(OpenCups.shape(1, 3))
        for (p in 0..40) for (a in 0..60) OpenCups.shape(p, a)?.let { (x, y) ->
            val size = listOf(8, 16, 32).first { it >= x + y }
            assertTrue("$p professional and $a amateur clubs: $x + $y of $size", x in 1..p && y in 2..a && x <= size * 3 / 4 && x + y > size / 2)
        }
    }

    @Test
    fun aBracketIsPlayedOut() {
        for (n in 5..32) {
            val e = CupEdition(2027, IntArray(n) { if (it < n / 2) it + 100 else -1 - it }, IntArray(32))
            val size = OpenCups.size(e)
            assertEquals(size, OpenCups.matches(e).size)
            assertFalse(OpenCups.over(e))
            var k = 0
            // Every match decided for the first club: the better seed always gets through.
            while (!OpenCups.over(e) || !OpenCups.matches(e).last().played) {
                val all = OpenCups.matches(e)
                val i = all.indexOfFirst { !it.played && !it.bye && it.a != null && it.b != null }
                assertTrue("$n clubs: a match can always be played", i >= 0)
                val m = all[i]; val best = (m.bestOf + 1) / 2
                val first = e.seeds.indexOf(m.a!!) < e.seeds.indexOf(m.b!!)
                e.scores[i] = if (first) best * 8 else best
                assertTrue(k++ < 64)
            }
            assertEquals("$n clubs: the best four seeds finish first", e.seeds.take(4), OpenCups.placings(e).take(4))
            assertEquals(e.seeds.toSet(), OpenCups.placings(e).toSet())
            assertEquals("$n clubs: matches played", n - 1 + 1, OpenCups.matches(e).count { it.played })
            assertEquals(5, OpenCups.matches(e)[size - 2].bestOf); assertEquals(1, OpenCups.matches(e)[0].bestOf)
        }
    }

    @Test
    fun everyCountryWithBothHasACup() {
        val w = world()
        assertTrue("cups: ${cups(w).size}", cups(w).size >= 40)
        val pros = w.teams.filter { it.active && it.kind.isEmpty() && it.parentId < 0 && it.nationalOf.isEmpty() && it.leagueId >= 0 }.map { it.titleId to Amateur.home(w, it) }.toSet()
        for ((titleId, country) in pros) {
            val s = w.amScenes[Amateur.scene(w, titleId, country)]
            assertEquals("${OpenCups.name(w, s)} of ${s.clubs.size} amateur clubs", 1, s.cups.size)
        }
        for ((s, e) in cups(w)) {
            val name = OpenCups.name(w, s)
            assertEquals("$name: everyone once", e.seeds.size, e.seeds.toSet().size)
            assertTrue("$name: over", OpenCups.over(e))
            assertEquals(OpenCups.placings(e).toSet(), e.seeds.toSet())
            for (m in OpenCups.matches(e)) if (!m.bye) { assertTrue("$name: every match is played", m.played); assertEquals("$name: best of ${m.bestOf}", (m.bestOf + 1) / 2, maxOf(m.wonA, m.wonB)) }
            // Professional clubs of the country, clubs of its amateur league.
            for (x in e.seeds) if (x >= 0) assertEquals(s.country, Amateur.home(w, w.teams[x])) else assertTrue(-1 - x in s.clubs.indices)
            assertEquals("$name: the winner's line-up", 5, e.five.count { it != 0L })
            assertEquals(5, Amateur.five(w, s, e.five).size)
        }
    }

    @Test
    fun amateursWinNowAndThen() {
        val w = world()
        val met = cups(w).flatMap { (_, e) -> OpenCups.matches(e) }.filter { it.played && (it.a!! < 0) != (it.b!! < 0) }
        val upsets = met.count { it.upset }
        println("CUPS upsets $upsets of ${met.size}")
        assertTrue("amateurs beat professionals $upsets times in ${met.size} matches", upsets in maxOf(1, met.size / 50)..met.size / 3)
        // Each win helps the country's scene, on the way to a professional league.
        for ((si, s) in w.amScenes.withIndex()) for (e in s.cups) if (OpenCups.matches(e).any { it.upset }) assertTrue("${OpenCups.name(w, s)}: prestige", s.prestige > drawn.getValue("$si"))
        assertTrue("the upsets are in the news", w.news.any { it.title.startsWith("Cup upset: ") && it.teamIds.size == 2 })
        assertTrue("a story names the winners", w.news.any { it.title == "The LoL open cups have their winners" })
    }

    @Test
    fun theCupYouPlayIn() {
        val w = world()
        val s = w.amScenes[Amateur.scene(w, "lol", "KR")]
        val e = s.cups.single()
        assertEquals("KeSPA Cup", OpenCups.name(w, s))
        val c = w.comps[e.comp]
        assertEquals("KeSPA Cup 2026", c.name); assertTrue(c.done); assertEquals(16, c.teamIds.size)
        assertTrue("T1 play in it", c.teamIds.any { w.isUserTeam(it) })
        assertTrue("you hear of the draw", w.inbox.any { it.subject == "KeSPA Cup: the draw" })
        // The same results on both pages.
        val nodes = c.stages.single().bracket
        val all = OpenCups.matches(e)
        assertEquals(all.size, nodes.size)
        fun team(x: Int) = OpenCups.team(w, s, x)!!.id
        for (nd in nodes) {
            val f = w.fixtures[nd.fixtureId]
            val m = all.single { it.a != null && it.b != null && setOf(team(it.a!!), team(it.b!!)) == setOf(f.a, f.b) && it.third == (nd.id == "third") }
            assertEquals(nd.id, f.winner, team(m.winner!!)); assertEquals(f.day, m.day); assertEquals(nd.bestOf, m.bestOf)
            assertEquals(maxOf(f.scoreA, f.scoreB), maxOf(m.wonA, m.wonB)); assertEquals(minOf(f.scoreA, f.scoreB), minOf(m.wonA, m.wonB))
        }
        assertEquals(c.placements.first(), team(OpenCups.winner(e)!!))
        assertEquals(w.teams[c.placements.first()].trophies.count { it.compId == c.id }, 1)
        // Every other cup is a bracket only: nobody else's amateur clubs become full teams for it.
        assertEquals(1, cups(w).count { it.second.comp >= 0 })
    }

    @Test
    fun aCupIsRemembered() {
        val w = world()
        val (s, e) = cups(w).filter { (_, e) -> e.comp < 0 && OpenCups.winner(e)!! >= 0 }.maxByOrNull { it.second.prize }!!
        val champ = w.teams[OpenCups.winner(e)!!]
        val tr = champ.trophies.single { it.compId < 0 }
        assertEquals("${OpenCups.name(w, s)} 2026", tr.name)
        assertEquals(s, OpenCups.sceneOf(w, tr))
        // Everybody has a share of the money.
        val paid = e.seeds.filter { it >= 0 }.sumOf { id -> w.orgs[w.teams[id].orgId].ledger.filter { it.kind == "prize" && it.note.startsWith("${tr.name}: ") }.sumOf { it.amount } } // ("…: 2nd place (T1)")
        assertTrue("${tr.name}: $paid of ${e.prize} to the professional clubs", paid > e.prize * 0.5 && paid <= e.prize + 5)
        val r = Invariants.world(w).also { x -> Invariants.season(w, w.season, r = x) }
        assertTrue("${r.violations.take(3)}", r.violations.isEmpty())
        // The cup is played once: the next one waits for the next December.
        assertEquals(1, s.cups.size); assertNotNull(OpenCups.now(w, s))
    }

    @Test
    fun print() {
        if (System.getenv("UEM_CUPS") == null) return
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "cups", "C", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        val slow = ArrayList<String>()
        while (w.day <= OpenCups.finalDay(2026)) {
            val from = System.nanoTime(); OpenCups.daily(w); val ms = (System.nanoTime() - from) / 1_000_000
            if (ms > 5) slow.add("${Dates.short(w.day)} $ms ms")
            Advance.day(w)
        }
        println("CUPS days $slow")
        for (id in w.titles) {
            val mine = cups(w).filter { it.first.titleId == id }
            val met = mine.flatMap { (_, e) -> OpenCups.matches(e) }.filter { it.played && (it.a!! < 0) != (it.b!! < 0) }
            println("CUPS $id: ${mine.size} cups, ${met.count { it.upset }} upsets in ${met.size}, won by amateurs ${mine.count { OpenCups.winner(it.second)!! < 0 }}, prize ${mine.minOf { it.second.prize }.toInt()}–${mine.maxOf { it.second.prize }.toInt()}")
        }
        for (n in w.news.filter { it.title.startsWith("Cup upset") || "open cups" in it.title || " win the " in it.title }.take(40)) println("CUPS ${Dates.short(n.day)} ${n.title}: ${n.body}")
    }
}
