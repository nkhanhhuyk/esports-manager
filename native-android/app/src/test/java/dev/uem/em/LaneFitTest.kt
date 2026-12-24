package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.PatchState
import dev.uem.em.mgmt.Patches
import dev.uem.em.mgmt.TierList
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.sim.DraftSession
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Patch
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.LaneFit
import dev.uem.em.titles.RoleMeta
import dev.uem.em.titles.TitleDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The soft lane lock (titles.LaneFit): every hero is in every position's tier list, most of them "Unplayable"; patches
 * and role metas make some playable for a while; drafts, matches and saves follow.
 */
class LaneFitTest {
    private fun world(seed: String): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, seed, "L", Dates.day(2026, 11, 21))
    }

    private fun heroes(t: TitleDef) = t.characters.isNotEmpty()

    /** Runs [n] patches of every kind on one game, a day apart. */
    private fun patches(w: World, t: TitleDef, n: Int, each: (Int) -> Unit = {}) {
        val rng = Rng.of("lane-patches|${t.id}")
        repeat(n) { i ->
            w.day++
            Patches.make(w, t, when { i % 12 == 11 -> "major"; i % 4 == 3 -> "medium"; else -> "minor" }, rng)
            each(i)
        }
    }

    @Test
    fun everyHeroIsInEveryPositionsTierList() {
        val w = world("lane-lists")
        val out = StringBuilder()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (!heroes(t)) continue
            patches(w, t, 6)
            for (role in t.lineupRoles.distinctBy { it.id }) {
                val rows = TierList.characters(w, t, role)
                val all = rows.flatMap { it.second }
                assertEquals("$id ${role.name}: every hero once", t.characters.size, all.map { it.id }.distinct().size)
                assertEquals("$id ${role.name}: nobody twice", t.characters.size, all.size)
                assertEquals("$id ${role.name}: the usual tiers first", listOf(TierList.OP) + TierList.TIERS, rows.map { it.first }.take(6))
                val out0 = rows.firstOrNull { it.first == TierList.UNPLAYABLE }?.second.orEmpty()
                assertEquals("$id ${role.name}: a tier for the rest", role.id != "flex", rows.size == 7)
                assertTrue("$id ${role.name}: heroes at home are playable", out0.none { t.charIndex.getValue(it.id).fits(role) })
                val away = rows.take(6).flatMap { it.second }.filter { it.away }
                assertTrue("$id ${role.name}: guests are marked", rows.take(6).flatMap { it.second }.all { it.away == !t.charIndex.getValue(it.id).fits(role) })
                out.appendLine("$id ${role.name}: ${all.size - out0.size} playable (${away.size} off-role: ${away.joinToString { "${it.name} ${rows.first { r -> it in r.second }.first}" }}), ${out0.size} unplayable")
            }
            // By class and overall: as before, without the new tier.
            assertEquals(6, TierList.characters(w, t, null).size)
        }
        println(out); File("build/lane-lists.txt").writeText(out.toString())
    }

    @Test
    fun patchesOpenAndClosePositions() {
        val w = world("lane-patches")
        val out = StringBuilder()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (!heroes(t)) continue
            var opened = 0; var closed = 0; val open = ArrayList<Int>()
            val then = ArrayList<Pair<dev.uem.em.model.PatchRec, Map<String, List<String>>>>()
            patches(w, t, 48) {
                val rec = w.patches.last()
                val ups = rec.laneDelta.filter { it.value > 0 }; val downs = rec.laneDelta.filter { it.value < 0 }
                opened += ups.size; closed += downs.size
                val state = PatchState.lanesAt(w, t)
                open.add(state.size)
                for ((key, _) in ups) {
                    val c = t.charIndex.getValue(key.substringBefore('@')); val role = t.role(key.substringAfter('@'))
                    assertFalse("$id: ${c.name} is at home as ${role.name}", c.fits(role))
                    assertTrue("$id: ${c.name} playable as ${role.name} now", LaneFit.now(w, t).plays(c, role))
                    assertTrue("$id: the notes say so: ${rec.notes}", rec.notes.any { it.startsWith("${c.name}: now playable") })
                }
                for (key in downs.keys) assertTrue("$id: $key closed", key !in state)
                then.add(rec to t.lineupRoles.distinctBy { it.id }.associate { r -> r.id to LaneFit.now(w, t).guests(r).map { it.id } })
            }
            assertTrue("$id: positions open ($opened)", opened >= 15)
            assertTrue("$id: and close again ($closed of $opened)", closed >= opened / 4)
            assertTrue("$id: never too many at once ($open)", open.max() <= 5 * t.lineupRoles.size)
            // A finished patch's list shows the positions as they were.
            for ((rec, guests) in then.dropLast(1)) {
                val lanes = TierList.lanes(w, t, TierList.view(w, t, rec))
                for (r in t.lineupRoles.distinctBy { it.id }) assertEquals("$id ${rec.version} ${r.name}", guests[r.id], lanes.guests(r).map { it.id })
            }
            out.appendLine("$id: $opened opened, $closed closed over 48 patches; open at a time ${open.average().toInt()} on average, at most ${open.max()}; e.g. ${w.patches.filter { it.titleId == id }.flatMap { it.notes }.filter { "playable" in it || "no longer played" in it }.take(6)}")
        }
        println(out); File("build/lane-patches.txt").writeText(out.toString())
        // The same after saving and loading.
        val dir = File("build/lane-save").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        store.save("career", w)
        val w2 = store.load("career")
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (!heroes(t)) continue
            assertEquals("$id: open positions after loading", PatchState.lanesAt(w, t), PatchState.lanesAt(w2, t))
            for (r in t.lineupRoles.distinctBy { it.id }) assertEquals("$id ${r.name}", LaneFit.now(w, t).guests(r).map { it.id }, LaneFit.now(w2, t).guests(r).map { it.id })
        }
        dir.deleteRecursively()
    }

    /** Computer teams draft playable heroes only, now and then one away from home, and more of them when it is strong. */
    @Test
    fun draftsStayPlayable() {
        val w = world("lane-drafts")
        val out = StringBuilder()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (!heroes(t)) continue
            patches(w, t, 8)
            val teams = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 && it.parentId < 0 && it.lineup.count { p -> p >= 0 } >= t.teamSize }.sortedByDescending { it.elo }.take(24)
            val patch = Patch.of(w, t); val metas = RoleMeta.drafting(w, id); val bot = RoleMeta.bot(w, id)
            var slots = 0; var away = 0; val who = HashMap<String, Int>()
            for ((i, a) in teams.withIndex()) for (rep in 1..4) {
                val b = teams[(i + rep * 5) % teams.size]
                if (a === b) continue
                val lu = arrayOf(Lineups.ensure(w, a).map { w.players[it] }, Lineups.ensure(w, b).map { w.players[it] })
                val d = DraftSession(t, patch, lu, arrayOf(a.style, b.style), rep % 2, arrayOf(emptySet(), emptySet()), Rng.of("lane|$id|$i|$rep"), botMeta = bot, topLane = metas, mapId = t.maps[rep % t.maps.size].id)
                val r = d.runAll()
                for (side in 0..1) lu[side].forEachIndexed { k, p ->
                    val c = r.assign[side][p.id]?.let { t.charIndex[it] } ?: return@forEachIndexed
                    val role = t.lineupRoles[k]
                    if (role.id == "flex") return@forEachIndexed
                    slots++
                    assertTrue("$id: ${c.name} as ${role.name} is unplayable (${"%.2f".format(d.fit(k, c))})", d.fit(k, c) >= LaneFit.PLAYABLE)
                    if (d.fit(k, c) < 1.0) { away++; who.merge("${c.name} ${role.short}", 1, Int::plus) }
                }
            }
            val share = 100.0 * away / slots
            out.appendLine("$id: $away of $slots picks off-role (${"%.1f".format(share)} %): ${who.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" }}")
            assertTrue("$id: most picks are at home (${"%.1f".format(share)} % off-role)", share <= 20.0)
        }
        println(out); File("build/lane-drafts.txt").writeText(out.toString())
    }

    /** Whoever plays a hero with no business in the position plays worse; at home nothing changes. */
    @Test
    fun anUnplayableHeroCostsStrength() {
        val w = world("lane-strength")
        assertEquals(1.0, LaneFit.factor(1.0), 1e-9); assertEquals(1.0, LaneFit.factor(0.9), 1e-9)
        assertTrue(LaneFit.factor(0.7) in 0.95..0.98); assertTrue(LaneFit.factor(0.1) in 0.84..0.87)
        val t = Catalogue.get("lol")
        val team = w.teams.filter { it.titleId == "lol" && it.active && it.leagueId >= 0 && it.parentId < 0 }.maxBy { it.elo }
        val lineup = Lineups.auto(w, team)
        val lanes = LaneFit.now(w, t)
        val top = t.lineupRoles.first(); val pid = lineup[0]; val p = w.players[pid]
        val home = t.characters.filter { it.fits(top) }.minBy { it.id }
        val out = t.characters.filter { !lanes.plays(it, top) }.minBy { lanes.of(it, top) }
        for (c in listOf(home, out)) p.profChar[c.id] = 80.0
        fun rating(id: String) = TeamContexts.build(w, team, lineup, 0, mapOf(pid to id), null, 0.0, null).players.first { it.p.id == pid }.phase.average()
        val a = rating(home.id); val b = rating(out.id)
        println("${p.handle}: ${home.name} %.1f, ${out.name} %.1f as a top laner".format(a, b))
        assertTrue("${out.name} costs top laner strength: $a → $b", b < a * 0.90 && b > a * 0.80)
        // MLBB: a lineup the coach calls (a second support in mid) is played as if at home.
        val m = Catalogue.get("mlbb"); val mid = m.role("mid"); val healer = m.characters.first { it.healClass && !it.fits(mid) }
        assertTrue(LaneFit.called(m, mapOf("shape" to "Double support"), mid, healer))
        assertFalse(LaneFit.called(m, emptyMap(), mid, healer))
    }
}
