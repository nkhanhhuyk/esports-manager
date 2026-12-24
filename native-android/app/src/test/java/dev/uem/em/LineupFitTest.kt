package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Missions
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.sim.Composites
import dev.uem.em.sim.LineupFit
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * What a player would change in a lineup (24 Dec 2026, sim.LineupFit): the same numbers the team's page and the matches use, lineups
 * that do have gaps, a better player who never costs synergy for being better, scouts who look for a fit, a coach who starts the
 * substitute who completes the lineup. UEM_FIT=<folder of a save "slot1"> plays a copy on (UEM_FIT_DAYS) and prints how well the
 * clubs' lineups cover their skills, measured with the first day's yardstick.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LineupFitTest {
    private fun world(titles: List<String>): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, "lineup-fit", "F", Dates.day(2026, 11, 21), titles = titles).also { Composites.refresh(it) }
    }

    private fun clubs(w: World, titleId: String) = w.teams.filter { it.titleId == titleId && it.active && it.parentId < 0 && w.leagues.getOrNull(it.leagueId)?.tier == 1 && Lineups.ensure(w, it).all { id -> id >= 0 } }

    /** The change shown is the one the team's page and the matches show once the player is in the lineup. */
    @Test
    fun aChangeIsWhatThePageShowsAfterwards() {
        val w = world(listOf("lol", "cs2"))
        for (titleId in w.titles) {
            val t = Catalogue.get(titleId)
            val teams = clubs(w, titleId)
            var brought = 0; var gaps = 0
            for (team in teams) {
                val fit = LineupFit.of(w, team)!!
                val now = Composites.ofLineup(w, t, team.lineup)!!
                assertEquals((now.second - 1) * 100, fit.synergy, 1e-9)
                assertEquals(now.third.filter { it.stand < -Composites.HOLE }.map { it.skill }.toSet(), fit.gaps.toSet())
                gaps += fit.gaps.size
                val strength = Lineups.strength(w, team)
                for (p in teams.filter { it.id != team.id }.flatMap { it.lineup }.map { w.players[it] }.filterIndexed { i, _ -> i % 7 == team.id % 7 }) {
                    val c = fit.change(p) ?: error("${p.handle} plays a position of the lineup")
                    val slot = team.lineup.indexOf(c.replaces)
                    assertEquals(t.lineup[slot], p.mainRole)
                    val lineup = team.lineup.toMutableList().also { it[slot] = p.id }
                    val after = Composites.ofLineup(w, t, lineup)!!
                    assertEquals("${p.handle} for ${team.name}", (after.second - now.second) * 100, c.synergy, 1e-9)
                    val gain = lineup.mapIndexed { i, id -> Ratings.effectiveness(w.players[id], t, t.lineupRoles[i]) }.average() * after.second - strength * now.second
                    assertEquals("${p.handle}: gain in strength", gain, c.strength, 1e-6)
                    c.covers?.let { name ->
                        brought++
                        val before = now.third.first { it.skill == name }; val then = after.third.first { it.skill == name }
                        assertEquals("${p.handle} brings $name", slot, then.leader)
                        assertTrue("$name was short", before.stand < 0 && then.stand > before.stand)
                    }
                }
                // Nobody changes the lineup they play in, or another game's.
                assertNull(fit.change(w.players[team.lineup[0]]))
                assertNull(fit.change(w.players.first { it.titleId != titleId }))
            }
            assertTrue("$titleId: lineups have gaps ($gaps in ${teams.size})", gaps in teams.size / 3..teams.size * 2)
            assertTrue("$titleId: some would bring what a lineup lacks", brought > 0)
        }
    }

    /**
     * Raising a player at everything is not held against the lineup (until 24 Dec 2026 a better weakest player lowered the synergy):
     * on average it changes nothing, and hardly anybody costs 0.7 points (1.5 % in a match). Measured in four worlds: average −0.05,
     * 5 to 8 of 285 players of League of Legends and at most 4 of 170 of Counter-Strike below −0.7.
     */
    @Test
    fun levelIsNotSynergy() {
        val w = world(listOf("lol"))
        val t = Catalogue.get("lol"); val ref = Composites.ref(w, "lol")!!; val nk = Composites.skills(t).size
        var lower = 0; var n = 0; var sum = 0.0
        for (team in clubs(w, "lol")) {
            val st = Composites.stand(ref, nk, team.lineup.mapIndexed { i, id -> Composites.of(w.players[id], t, t.lineupRoles[i].id) }, IntArray(5) { it })!!
            val base = Composites.score(st, ref.lead)
            for (i in st.indices) {
                n++
                val change = Composites.score(st.copyOf().also { x -> x[i] = DoubleArray(nk) { k -> st[i][k] + 5 } }, ref.lead) - base
                sum += change
                if (change < -0.7) lower++
            }
        }
        assertTrue("$lower of $n players five points better lower the synergy clearly", lower <= n / 25)
        assertTrue("a better player changes nothing on average: ${sum / n}", kotlin.math.abs(sum / n) < 0.1)
    }

    /** Two players of a position: the one who completes the lineup starts, unless the other is clearly better. */
    @Test
    fun theCoachStartsWhoCompletesTheLineup() {
        val w = world(listOf("lol"))
        var changed = 0; var tried = 0
        for (team in clubs(w, "lol")) {
            val fit = LineupFit.of(w, team)!!
            val best = clubs(w, "lol").filter { it.id != team.id && it.region == team.region }.flatMap { it.lineup }.map { w.players[it] }
                .mapNotNull { p -> fit.change(p)?.let { p to it } }.filter { (_, c) -> c.level < 0 && c.strength > 0.15 }.maxByOrNull { it.second.strength } ?: continue
            tried++
            // On the bench of this club for the test.
            val (p, c) = best
            val old = w.teams[p.teamId]
            old.roster.remove(p.id); team.roster.add(p.id); p.teamId = team.id; p.fatigue = 0.0
            val out = w.players[c.replaces]; out.fatigue = 0.0
            val lineup = Lineups.auto(w, team)
            if (p.id in lineup && out.id !in lineup) changed++
            team.roster.remove(p.id); old.roster.add(p.id); p.teamId = old.id
        }
        assertTrue("players tried: $tried", tried >= 3)
        assertTrue("$changed of $tried start ahead of a slightly better player", changed >= tried * 0.7)
    }

    @Test
    fun scoutsLookForAFit() {
        val w = world(listOf("lol"))
        val team = clubs(w, "lol").first { LineupFit.of(w, it)!!.gaps.isNotEmpty() }
        w.userOrg = team.orgId; Career.setupBoard(w)
        w.orgs[w.userOrg].balance = 1_000_000.0
        assertTrue(Missions.send(w, "lol", "", -1, -1, "", 2, fit = true))
        val ids = Missions.search(w, w.missions.last())
        assertTrue("found ${ids.size}", ids.isNotEmpty())
        val fit = LineupFit.of(w, team)!!
        val gains = ids.map { fit.change(w.players[it])!! }
        assertTrue("everyone lifts the synergy without costing strength", gains.all { it.synergy > 0 && it.strength > 0 })
        assertEquals("the best first", gains.map { it.synergy }.sortedDescending(), gains.map { it.synergy })
        assertTrue(ids.none { w.players[it].teamId in w.orgs[w.userOrg].teams })
    }

    /** An older save's reference (without the usual stand-outs) says nothing until the next day works it out. */
    @Test
    fun anOlderReferenceIsWorkedOutAgain() {
        val w = world(listOf("lol"))
        val t = Catalogue.get("lol"); val team = clubs(w, "lol").first(); val ref = Composites.ref(w, "lol")!!
        ref.lead = DoubleArray(0)
        assertNull(LineupFit.of(w, team)); assertNull(Composites.ofLineup(w, t, team.lineup))
        assertEquals(1.0, Composites.factor(w, t, team.lineup.map { DoubleArray(dev.uem.em.titles.Phase.entries.size) { 50.0 } }, DoubleArray(5) { 1.0 }, IntArray(5) { it }), 0.0)
        w.day = Dates.day(2026, 12, 9)
        Composites.refresh(w)
        assertNotNull(LineupFit.of(w, team))
    }

    @Test
    fun clubsOverTheSeasons() {
        val from = File(System.getenv("UEM_FIT") ?: return)
        TestData.init()
        val copy = File("build/fit-save").apply { deleteRecursively(); mkdirs() }
        from.copyRecursively(copy, overwrite = true)
        val store = SaveStore(copy); BoxStore.store = store.pages()
        val w = store.load("slot1")
        Catalogue.applyCustom(w); dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source); dev.uem.em.mgmt.PastPlaces.open(w)
        w.simDetail = "fast"
        val usual = HashMap<String, DoubleArray>()
        fun print() {
            val line = w.titles.joinToString(" · ") { titleId ->
                val t = Catalogue.get(titleId); val ref = Composites.ref(w, titleId) ?: return@joinToString "$titleId —"
                val nk = Composites.skills(t).size
                // (Written out here, so the same measurement runs on older code.)
                fun best(team: Team): DoubleArray? {
                    if (team.lineup.size != t.lineupRoles.size || team.lineup.any { it < 0 }) return null
                    val st = Array(team.lineup.size) { i -> val c = Composites.of(w.players[team.lineup[i]], t, t.lineupRoles[i].id); DoubleArray(nk) { k -> c[k] - ref.peers[i * nk + k] } }
                    val own = st.map { it.average() }; val mid = own.sorted()[own.size / 2]
                    return DoubleArray(nk) { k -> st.indices.maxOf { st[it][k] - maxOf(own[it], mid) } }
                }
                val all = w.teams.filter { it.titleId == titleId && it.active && it.parentId < 0 && w.leagues.getOrNull(it.leagueId)?.tier == 1 && !w.isUserTeam(it.id) }.mapNotNull { best(it) }
                val u = usual.getOrPut(titleId) { DoubleArray(nk) { k -> all.sumOf { it[k] } / all.size } }
                val scores = all.map { b -> (0 until nk).sumOf { k -> (b[k] - u[k]).let { if (it >= 0) minOf(it, 6.0) else 1.5 * it } } / nk }
                "$titleId %.2f gaps %.2f".format(scores.average(), all.sumOf { b -> (0 until nk).count { b[it] - u[it] < -1.0 } }.toDouble() / all.size)
            }
            println("FIT ${Dates.format(w.day)} $line")
        }
        print()
        val end = w.day + (System.getenv("UEM_FIT_DAYS")?.toInt() ?: 400)
        var month = Dates.month(w.day)
        while (w.day < end) { Advance.day(w); if (Dates.month(w.day) != month) { month = Dates.month(w.day); print() } }
        val seen = w.news.filter { it.day > end - 400 && it.body.contains(", which nobody in the lineup covered.") }
        println("FIT news ${seen.size}: ${seen.takeLast(3).map { it.body }}")
    }
}
