package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.persist.SaveStore
import dev.uem.em.sim.Composites
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Lineup synergy (22 Dec 2026): specialists who cover every composite skill score above clones with the same strengths
 * and above flat lineups; the score ignores the lineup's overall level; the match factor is centred on the game's league
 * lineups and stays within ±3 %; the monthly reference is deterministic and kept in the save.
 */
class SynergyTest {
    private fun shift(a: Array<DoubleArray>, by: Double) = Array(a.size) { i -> DoubleArray(a[i].size) { k -> a[i][k] + by } }

    @Test
    fun coverBeatsClonesAndIgnoresLevel() {
        val nk = 6
        // Each player stands out at a different skill (the last one at two): every skill covered.
        val cover = Array(5) { i -> DoubleArray(nk) { k -> if (k == i || (i == 4 && k == 5)) 6.0 else 0.0 } }
        // Five players with the same two strengths: four skills nobody covers.
        val clones = Array(5) { DoubleArray(nk) { k -> if (k < 2) 6.0 else 0.0 } }
        // Nobody stands out at anything.
        val flat = Array(5) { DoubleArray(nk) { 1.2 } }
        val sc = Composites.score(cover); val sk = Composites.score(clones); val sf = Composites.score(flat)
        assertTrue("cover $sc beats flat $sf", sc > sf + 3)
        assertTrue("flat $sf beats clones $sk", sf > sk)
        assertEquals("flat lineups score zero", 0.0, sf, 1e-9)
        // Stars: the same shapes ten points higher everywhere score the same.
        assertEquals(sc, Composites.score(shift(cover, 10.0)), 1e-9)
        assertEquals(sk, Composites.score(shift(clones, 10.0)), 1e-9)
    }

    @Test
    fun referenceIsCentredDeterministicAndSaved() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "synergy-test", "S", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant"))
        Composites.refresh(w)
        for (titleId in w.titles) {
            val t = Catalogue.get(titleId)
            val ref = Composites.ref(w, titleId)
            assertNotNull("$titleId has a reference", ref)
            ref!!
            assertEquals("$titleId: peers for every position and skill", t.lineupRoles.size * Composites.skills(t).size, ref.peers.size)
            assertTrue("$titleId: peers are composite levels", ref.peers.all { it in 1.0..99.0 })
            // The league teams' factors average out at 1 and stay within the cap.
            val factors = w.teams.filter { it.titleId == titleId && it.nationalOf.isEmpty() && it.leagueId >= 0 && it.roster.isNotEmpty() }.mapNotNull { team ->
                val ids = team.lineup.takeIf { it.size == t.lineupRoles.size && it.all { id -> id >= 0 } } ?: Lineups.auto(w, team)
                Composites.ofLineup(w, t, ids)?.second
            }
            assertTrue("$titleId: league lineups measured (${factors.size})", factors.size >= 8)
            val mean = factors.average()
            assertTrue("$titleId: mean factor $mean is centred", kotlin.math.abs(mean - 1) < 0.004)
            assertTrue("$titleId: within ±3 %", factors.all { it in 0.97 - 1e-9..1.03 + 1e-9 })
            assertTrue("$titleId: lineups differ (${factors.min()}..${factors.max()})", factors.max() - factors.min() > 0.005)
            val (_, _, cover) = Composites.ofLineup(w, t, Lineups.auto(w, w.teams.first { it.titleId == titleId && it.leagueId >= 0 && it.nationalOf.isEmpty() }))!!
            assertEquals("$titleId: a cover line per skill", Composites.skills(t).size, cover.size)
        }
        // The same world state gives the same reference; outside the first of the month nothing is redone.
        val before = w.synergy.map { it.titleId to (it.avg to it.peers.copyOf()) }
        Composites.refresh(w, force = true)
        for ((id, v) in before) {
            val r = Composites.ref(w, id)!!
            assertEquals("$id: average repeats", v.first, r.avg, 1e-12)
            assertArrayEquals("$id: peers repeat", v.second, r.peers, 1e-12)
        }
        val day0 = w.synergy.first().day
        w.day = Dates.day(2026, 12, 2)
        Composites.refresh(w)
        assertEquals("no refresh on the 2nd", day0, w.synergy.first().day)
        w.day = Dates.day(2027, 1, 1)
        Composites.refresh(w)
        assertEquals("refreshed on the 1st", w.day, w.synergy.first().day)
        // Kept in the save.
        val dir = File("build/synergy-save").apply { deleteRecursively(); mkdirs() }
        SaveStore(dir).save("s", w)
        val back = SaveStore(dir).load("s")
        assertEquals(w.synergy.size, back.synergy.size)
        for (r in w.synergy) {
            val b = back.synergy.first { it.titleId == r.titleId }
            assertEquals(r.day, b.day); assertEquals(r.avg, b.avg, 1e-12); assertArrayEquals(r.peers, b.peers, 1e-12)
        }
    }
}
