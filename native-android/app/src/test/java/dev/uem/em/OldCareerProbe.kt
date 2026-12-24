package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.AmScene
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in: a career saved by an older version, in this one (the owner moves careers over with Export and Import).
 *
 * 1. In a checkout of the older commit, `UEM_OLD_MAKE=<folder>` makes a T1 career with every game and saves it after each
 *    of `UEM_OLD_MAKE_DAYS` (200,287,380: June, September, and December, between the season's end and New Year) as `<folder>/d<day>`,
 *    with a `facts.txt` beside it. (Commits before this file existed: copy it there and leave out step 2's method.)
 * 2. Here, `UEM_OLD_SAVE=<folder>/d<day>` (a save called slot1) is copied, loaded as the app does, compared with its facts,
 *    played on for `UEM_OLD_DAYS` (400) days, saved and loaded again. Nothing recorded before the move may change, every
 *    event ends, nobody plays twice on a day.
 */
class OldCareerProbe {
    private class Results(w: World) {
        val fixtures = w.fixtures.filter { it.done }.associate { it.id to "${it.a}-${it.b} ${it.scoreA}:${it.scoreB} ${it.winner}" }
        val events = w.comps.filter { it.done }.associate { it.id to "${it.name} ${it.placements} mvp ${it.mvp}" }
        val awards = w.awards.map { "${it.season} ${it.titleId} ${it.name} ${it.playerId} ${it.teamId} ${it.compId} ${it.staffId}" }
        val trophies = w.teams.map { t -> t.trophies.map { "${it.season} ${it.compId} ${it.name}" } }
        // (Not their game: a few players switch to another one every season.)
        val people = w.players.map { "${it.id} ${it.nat} ${it.birth}" }
    }

    /** What an earlier state recorded and a later one no longer says (the first few). */
    private fun lost(a: Results, b: Results): List<String> = buildList {
        for ((id, r) in a.fixtures) if (b.fixtures[id] != r) add("fixture $id: $r → ${b.fixtures[id]}")
        for ((id, r) in a.events) if (b.events[id] != r) add("event $id: $r → ${b.events[id]}")
        val left = b.awards.groupingBy { it }.eachCount().toMutableMap()
        for (x in a.awards) { val n = left[x] ?: 0; if (n == 0) add("award gone: $x") else left[x] = n - 1 }
        for ((i, l) in a.trophies.withIndex()) if (!b.trophies[i].containsAll(l)) add("trophies of team $i: $l → ${b.trophies[i]}")
        for ((i, p) in a.people.withIndex()) if (b.people[i] != p) add("player: $p → ${b.people[i]}")
    }

    private fun levels(w: World) = w.titles.joinToString(" · ") { id ->
        val l = w.players.filter { it.titleId == id && !it.retired && it.teamId >= 0 }.map { it.ca }.sortedDescending()
        "$id %.1f (90+: ${l.count { dev.uem.em.sim.Scale.show(it) >= 90 }} of ${l.size})".format(l.take(100).average())
    }

    @Test
    fun makeCareer() {
        val to = System.getenv("UEM_OLD_MAKE"); Assume.assumeTrue(to != null)
        TestData.init(); BoxStore.clear()
        val out = File(to!!); val work = File(out, "work").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(work); BoxStore.store = store.pages()
        try {
            val w = WorldGen.create(TestData.source, System.getenv("UEM_OLD_SEED") ?: "oldcareer", "Old career", Dates.day(2026, 11, 21))
            w.userOrg = w.teams.first { it.name == "T1" && it.titleId == "lol" }.orgId
            dev.uem.em.mgmt.Career.setupBoard(w)
            w.simDetail = "fast"
            val points = (System.getenv("UEM_OLD_MAKE_DAYS") ?: "200,287,380").split(',').map { it.toInt() }
            for (d in 1..points.max()) {
                Advance.run(w, 1)
                if (d !in points) continue
                store.save("slot1", w, "Old career")
                val copy = File(out, "d$d").apply { deleteRecursively() }
                work.copyRecursively(copy)
                File(copy, "facts.txt").writeText("day=${w.day}\nseason=${w.season}\nplayers=${w.players.size}\nteams=${w.teams.size}\ncomps=${w.comps.size}\n" +
                    "done=${w.fixtures.count { it.done }}\ntrophies=${w.teams.sumOf { it.trophies.size }}\n")
                println("$copy: ${Dates.format(w.day)}, season ${w.season}, ${w.players.size} players, ${w.fixtures.count { it.done }} series")
            }
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    @Test
    fun olderCareerPlaysOn() {
        val src = System.getenv("UEM_OLD_SAVE"); Assume.assumeTrue(src != null)
        TestData.init(); BoxStore.clear()
        val dir = File("build/old-career-${System.getenv("UEM_OLD_NAME") ?: "save"}").apply { deleteRecursively(); mkdirs() }
        File(src!!).copyRecursively(dir, overwrite = true)
        val store = SaveStore(dir); BoxStore.store = store.pages()
        try {
            val w = store.load("slot1")
            assertEquals("the save itself was read", "save", store.lastLoad?.source)
            // As it was saved: opening a career can add to it (the teams of the past, 23 Dec 2026).
            val facts = File(src, "facts.txt").takeIf { it.exists() }?.readLines().orEmpty().filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=").toInt() }
            fun fact(k: String, v: Int) { facts[k]?.let { assertEquals(k, it, v) } }
            fact("day", w.day); fact("season", w.season); fact("players", w.players.size); fact("teams", w.teams.size); fact("comps", w.comps.size)
            fact("done", w.fixtures.count { it.done }); fact("trophies", w.teams.sumOf { it.trophies.size })
            Catalogue.applyCustom(w); dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source)
            val first = w.fixtures.first { it.done }; val last = w.fixtures.last { it.done }
            assertNotNull("the oldest box score", BoxStore.get(w, first.id)); assertNotNull("the latest box score", BoxStore.get(w, last.id))
            val before = Results(w)
            val faults = store.lastLoad!!.problems
            println("${Dates.format(w.day)}, season ${w.season}: ${facts.size} facts agree; ${w.players.size} players, ${w.teams.size} teams, ${before.fixtures.size} series, ${before.awards.size} awards; integrity ${faults.size} ${faults.take(5)}")
            println("  levels ${levels(w)}")
            w.simDetail = "fast"
            var twice = 0; val examples = ArrayList<String>()
            val days = System.getenv("UEM_OLD_DAYS")?.toIntOrNull() ?: 400
            for (n in 1..days) {
                val d = w.day; val s = w.season
                Advance.run(w, 1)
                val seen = HashSet<Int>()
                for (id in w.schedule[d].orEmpty()) w.fixtures[id].let { f -> if (f.done) for (t in listOf(f.a, f.b)) if (!seen.add(t)) { twice++; examples.add("${Dates.format(d)} ${w.teams[t].name}") } }
                if (w.season != s || n == days || n == 1) println("  ${Dates.format(w.day)} season ${w.season}: ${w.comps.count { it.season == w.season }} events this season, ${w.amScenes.size} amateur scenes " +
                    "(${w.amScenes.count { it.status == AmScene.PRO }} professional), levels ${levels(w)}")
            }
            val after = Results(w)
            val gone = lost(before, after)
            val stuck = w.comps.filter { it.season < w.season && !it.done }.map { "${it.name} ${it.season} status ${it.status}" }
            val broken = Invariants.world(w).violations.toList()
            println("after $days days: ${after.fixtures.size - before.fixtures.size} more series, ${after.awards.size - before.awards.size} more awards; changed records ${gone.size} ${gone.take(5)}; " +
                "unfinished events of past seasons ${stuck.size} ${stuck.take(5)}; twice on a day $twice ${examples.take(5)}; integrity ${broken.size} ${broken.take(5)}")
            for (id in w.titles) println("  $id: " + w.comps.filter { it.titleId == id && it.done && it.tier.name in setOf("WORLDS", "INTERNATIONAL") && it.circuit.isBlank() && it.id !in before.events }
                .joinToString(" · ") { c -> "${c.name} ${c.season}: ${c.placements.firstOrNull()?.let { w.teams[it].name }} of ${c.teamIds.size}" })
            store.save("slot1", w, "Old career")
            val again = Results(store.load("slot1"))
            assertEquals("after saving and loading", emptyList<String>(), lost(after, again))
            assertEquals("records changed", emptyList<String>(), gone.take(10))
            assertEquals("unfinished events", emptyList<String>(), stuck.take(10))
            assertEquals("twice on a day", emptyList<String>(), examples.take(10))
            assertEquals("integrity", emptyList<String>(), broken.map { it.toString() }.take(10))
            assertTrue("amateur scenes", w.amScenes.isNotEmpty())
        } finally { BoxStore.store = null; BoxStore.clear() }
    }
}
