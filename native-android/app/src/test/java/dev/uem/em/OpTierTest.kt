package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Overpowered
import dev.uem.em.mgmt.Patches
import dev.uem.em.mgmt.PatchState
import dev.uem.em.mgmt.TierList
import dev.uem.em.model.PatchRec
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import dev.uem.em.titles.TitleDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The tier above S (the owner, 24 Dec 2026: "on top of S can u add an op tier. and in that tier shld have very few heroes only like legit
 * very few maybe sometimes 0 op heroes. op are usually those ban or pick kinda heroes … ofc maybe once in awhile there can be many op
 * heroes or sometimes no op heroes or sometimes just a few. then op heroes will usually get nerfed whether big or small in a bigger patch.
 * and usually the op heroes could form the meta").
 */
class OpTierTest {
    private fun world(seed: String, titles: List<String> = Catalogue.IDS): World {
        TestData.init()
        return WorldGen.create(TestData.source, TestData.seed(seed), "OP", Dates.day(2026, 11, 21), titles = titles)
    }

    private fun title(w: World, id: String): TitleDef = Catalogue.get(id).also { check(it.characters.isNotEmpty() && id in w.titles) }

    /** A year of patches has a major one, some medium ones and mostly small ones. */
    private fun kind(i: Int) = when { i % 15 == 14 -> "major"; i % 15 in setOf(2, 6, 9, 12) -> "medium"; else -> "minor" }

    @Test
    fun aFewOverpoweredHeroesOftenNone() {
        val w = world("op-count")
        val out = StringBuilder()
        val all = ArrayList<Int>()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (t.characters.isEmpty()) continue
            val rng = Rng.of("op-count|$id")
            val counts = ArrayList<Int>()
            var hit = 0; var kept = 0; var small = 0; var metas = 0; var patchesWithStars = 0
            repeat(90) { i ->
                val before = Overpowered.of(w, t).mapValues { it.value.strength }
                val was = RoleMeta.current(w, id)
                w.day += 24
                if (i % 15 == 0 && i > 0) w.season++
                val notes = w.news.size
                Patches.make(w, t, kind(i), rng)
                val rec = w.patches.last()
                val now = Overpowered.of(w, t)
                val meta = PatchState.metaOf(w, t)
                counts.add(now.size)
                // Nobody else is as strong, nobody got there without a word in the notes.
                for (c in t.characters) if (c.id !in now) assertTrue("$id ${rec.version}: ${c.name} is over the line without being overpowered: ${meta[c.id]}", (meta[c.id] ?: 0.0) < Overpowered.LINE)
                for ((h, x) in now) if (h !in before) {
                    assertTrue("$id ${rec.version}: the notes name ${t.charIndex.getValue(h).name} (${x.strength}): ${rec.notes}", rec.notes.any { it.startsWith("${t.charIndex.getValue(h).name}: buffed") || it.startsWith("New ") && t.charIndex.getValue(h).name in it })
                    assertTrue("strong, not absurd: ${x.strength}", x.strength in 6.0..8.8)
                }
                val fresh = now.keys - before.keys
                assertEquals("$id ${rec.version}: a line in the news for new ones", fresh.isNotEmpty(), w.news.drop(notes).any { "overpowered" in it.title })
                if (kind(i) != "minor") for ((h, x) in before) {
                    val y = meta[h] ?: 0.0
                    if (rec.charDelta.getOrDefault(h, 0.0) < 0) { hit++; if (x - y < 2.9) small++; assertTrue("$id: the note of the nerf: ${rec.notes}", rec.notes.any { it.startsWith("${t.charIndex.getValue(h).name}: nerfed") && "overpowered" in it }) } else kept++
                }
                if (t.isMoba && fresh.isNotEmpty()) { patchesWithStars++; if (RoleMeta.current(w, id) != was && rec.notes.any { "built around" in it }) metas++ }
            }
            val none = counts.count { it == 0 } * 100 / counts.size; val many = counts.count { it >= 4 } * 100 / counts.size
            out.appendLine("$id: overpowered heroes on ${counts.size} patches: ${counts.groupingBy { it }.eachCount().toSortedMap()}, none on $none%, four or more on $many%, ${"%.2f".format(counts.average())} on average; " +
                "bigger patches nerfed $hit of ${hit + kept} ($small of them a little)" + if (t.isMoba) "; the meta was built around new ones on $metas of $patchesWithStars patches" else "")
            all.addAll(counts)
            assertTrue("$id: mostly none to two: $counts", counts.count { it <= 2 } >= counts.size * 0.75)
            assertTrue("$id: sometimes none ($none%)", none in 18..65)
            assertTrue("$id: bigger patches usually nerf them ($hit of ${hit + kept})", hit >= (hit + kept) * 0.72)
            assertTrue("$id: some nerfs are small ($small of $hit)", small in 1 until hit)
        }
        println(out); File("build/op-tier.txt").writeText(out.toString())
        assertTrue("once in a while there are many", all.any { it >= 4 })
        assertTrue("very few on average: ${all.average()}", all.average() in 0.6..1.7)
    }

    @Test
    fun theTierStandsAboveS() {
        val w = world("op-lists", listOf("lol", "valorant", "mlbb"))
        for (id in w.titles) {
            val t = title(w, id)
            val rng = Rng.of("op-lists|$id")
            var seen = 0; var i = 0
            while (seen < 6 && i < 60) {
                w.day += 24; Patches.make(w, t, kind(i++), rng)
                val op = Overpowered.of(w, t)
                val overall = TierList.characters(w, t, null)
                assertEquals("$id: OP comes first", listOf(TierList.OP) + TierList.TIERS, overall.map { it.first })
                assertEquals("$id: exactly the overpowered ones", op.keys, overall[0].second.map { it.id }.toSet())
                assertEquals("$id: nobody twice", t.characters.size, overall.sumOf { it.second.size })
                for (role in t.lineupRoles.distinctBy { it.id }) {
                    val rows = TierList.characters(w, t, role)
                    assertEquals("$id ${role.name}: OP comes first", TierList.OP, rows[0].first)
                    // (No match has been played on the patch: where a hero belongs decides.)
                    assertEquals("$id ${role.name}: those that play there", op.keys.filter { role.id == "flex" || t.charIndex.getValue(it).fits(role) }.toSet(), rows[0].second.map { it.id }.toSet())
                    assertEquals("$id ${role.name}: every hero once", rows.sumOf { it.second.size }, rows.flatMap { it.second }.map { it.id }.distinct().size)
                }
                if (op.isNotEmpty()) seen++
            }
            assertEquals("$id: overpowered heroes came", 6, seen)
            // A patch of the past keeps its list.
            val recs = w.patches.filter { it.titleId == id }
            val rec = recs[recs.size - 4]
            val at = TierList.view(w, t, rec)!!
            assertEquals("$id: the strengths of patch ${rec.version}", PatchState.metaAt(w, t, recs.size - 3), at.patch.charMeta.filterKeys { it in t.charIndex })
        }
        // The guns of a shooter have the tier too, mostly empty.
        val v = title(w, "valorant")
        val guns = TierList.weapons(w, v)
        assertEquals(listOf(TierList.OP) + TierList.TIERS, guns.map { it.first })
        assertEquals("the guns over the line", Overpowered.guns(w, v), guns[0].second.map { it.id }.toSet())
    }

    /** Once a patch is played, the drafts have a say: a strong hero nobody picks or bans is not overpowered, one that is always gone is. */
    @Test
    fun theDraftsDecide() {
        val w = world("op-drafts", listOf("lol"))
        val t = title(w, "lol")
        val rng = Rng.of("op-drafts")
        var i = 0
        do { w.day += 24; Patches.make(w, t, kind(i++), rng) } while (Overpowered.of(w, t).size !in 1..3)
        val star = Overpowered.of(w, t).keys.first()
        val meta = PatchState.metaOf(w, t)
        val near = t.characters.filter { (meta[it.id] ?: 0.0) in 4.85..5.4 }.map { it.id }
        fun count(id: String, picks: Int, bans: Int) { w.patchRun["lol|$id"] = intArrayOf(picks, picks / 2, bans) }
        // 100 games: ten picks each.
        t.characters.take(100).forEach { count(it.id, 10, 0) }
        count(star, 30, 60)
        assertTrue("picked or banned in 90 of 100 games", star in Overpowered.of(w, t))
        assertEquals("picked or banned in 90% of games, banned in 60%", Overpowered.of(w, t).getValue(star).text().replace(Regex("8[5-9]%|9\\d%"), "90%").replace(Regex("5[5-9]%|6\\d%"), "60%"))
        count(star, 3, 2)
        assertTrue("nobody wants it", star !in Overpowered.of(w, t))
        near.firstOrNull()?.let { count(it, 30, 69); assertTrue("nearly as strong, and always gone", it in Overpowered.of(w, t)) }
        // The patch that ends keeps the number of its games, and the list of the past patch is the one that was seen.
        count(star, 30, 60)
        val seen = Overpowered.of(w, t).keys
        val rec = w.patches.last { it.titleId == "lol" }
        w.day += 24; Patches.make(w, t, "minor", rng)
        assertTrue("games: ${rec.games}", rec.games in 95..110)
        assertEquals("the past patch's overpowered heroes", seen, Overpowered.of(w, t, TierList.view(w, t, rec)).keys)
    }

    /** Professionals take up a new release and an overpowered hero of their position. */
    @Test
    fun playersLearnThem() {
        val w = world("op-learn", listOf("lol"))
        val t = title(w, "lol")
        val rng = Rng.of("op-learn")
        fun knows(id: String): Pair<Int, Int> {
            val pros = w.teams.filter { it.active && it.titleId == "lol" }.flatMap { it.roster }.map { w.players[it] }.filter { t.charIndex.getValue(id).fits(t.role(it.mainRole)) }
            return pros.count { (it.profChar[id] ?: 0.0) >= 45 } to pros.size
        }
        val had = w.customChars.size
        var stars = 0
        repeat(30) { i ->
            val before = Overpowered.of(w, t).keys
            w.day += 24; Patches.make(w, t, kind(i), rng)
            for (h in Overpowered.of(w, t).keys - before) { val (n, of) = knows(h); stars++; assertTrue("${t.charIndex.getValue(h).name}: $n of $of players of its positions can play it", n >= of * 0.12) }
        }
        assertTrue("overpowered heroes came: $stars", stars >= 5)
        assertTrue("releases came", w.customChars.size > had)
        for (c in w.customChars.drop(had)) { val (n, of) = knows(c.id); assertTrue("${c.name}: $n of $of players of its positions can play it", n >= of * 0.08) }
    }

    /** A career from before keeps the strengths its past patches had, and its next patches bring the characters together step by step. */
    @Test
    fun olderCareersKeepTheirPatches() {
        val w = world("op-old", listOf("lol"))
        w.metaRule = 0
        val t = title(w, "lol")
        val rng = Rng.of("op-old")
        val base = run { val r = Rng.derive(w.seed, "meta", "lol"); t.characters.associate { it.id to r.normal(0.0, 2.6).coerceIn(-10.0, 10.0) } }
        val m = HashMap(base)
        fun old(n: Int): Map<String, Double> { val s = 0.55 + 0.9 * Rng.derive(w.seed, "spread", "lol", n).next(); return m.mapValues { (it.value * s).coerceIn(-10.0, 10.0) } }
        assertEquals("before the first patch", old(0), PatchState.metaOf(w, t))
        for (n in 1..5) {
            val d = rng.sample(t.characters, 12).associate { it.id to rng.float(-3.0, 3.0) }
            w.day += 24
            w.patches.add(PatchRec("lol", "LoL 27.$n", w.day, "minor", emptyList(), d))
            for ((k, v) in d) m[k] = ((m[k] ?: 0.0) * 0.97 + v).coerceIn(-10.0, 10.0)
            assertEquals("patch $n", old(n), PatchState.metaOf(w, t))
        }
        val last = old(5)
        var spread = PatchState.spread(w, t)
        repeat(6) { i ->
            w.day += 24; Patches.make(w, t, kind(i), rng)
            val now = PatchState.spread(w, t)
            assertTrue("a small step: $spread to $now", kotlin.math.abs(now - spread) <= 0.2001)
            spread = now
        }
        assertTrue("where new careers are: $spread", spread in 0.8..1.15)
        assertEquals("patch 5 is what it was", last, PatchState.metaAt(w, t, 5))
        assertTrue("few overpowered heroes now", Overpowered.of(w, t).size <= 6)
    }
}
