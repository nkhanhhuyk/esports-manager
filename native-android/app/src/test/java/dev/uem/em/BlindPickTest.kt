package dev.uem.em

import dev.uem.em.comp.CustomComps
import dev.uem.em.comp.Fearless
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.CustomComp
import dev.uem.em.model.Fixture
import dev.uem.em.model.World
import dev.uem.em.sim.DraftSession
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.LiveSeries
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Blind pick (the owner, 23 Dec 2026): "both teams can pick the same heroes and there are no bans". */
class BlindPickTest {
    private val mobas = listOf("lol", "mlbb", "hok", "wildrift", "dota2")

    private fun world(titles: List<String>) = TestData.init().let { WorldGen.create(TestData.source, "blind", "B", Dates.day(2026, 11, 21), titles = titles) }

    /** Two teams of a game's top league in a league event with this draft rule. */
    private fun series(w: World, id: String, mode: String, k: Int): LiveSeries {
        val c = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }
        c.fearlessMode = mode; c.fearless = Fearless.locksPicks(mode)
        val l = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }
        val f = Fixture(100_000 + k, c.id, 0, id, w.day, l[k % l.size], l[(k + 1 + k / l.size) % l.size], 3)
        return LiveSeries(w, f, arrayOf(Lineups.auto(w, w.teams[f.a]), Lineups.auto(w, w.teams[f.b])))
    }

    @Test fun bothTeamsCanPlayTheSameChampionAndNobodyBans() {
        val w = world(mobas)
        for (id in mobas) {
            val t = Catalogue.get(id)
            assertTrue("$id can be played with blind pick", Fearless.allows(t, Fearless.BLIND) && Fearless.BLIND in Fearless.modesFor(t))
            var games = 0; var mirrors = 0
            for (k in 0 until 14) for (fast in listOf(false, true)) {
                if (!fast && k >= 2) continue
                val s = series(w, id, Fearless.BLIND, k)
                s.quick = fast
                assertEquals(Fearless.BLIND, s.fearlessMode)
                while (!s.done) {
                    val st = s.setup()
                    val g = s.play(st, s.draftSession(st).runAll())
                    games++
                    assertTrue("$id: bans in a blind pick", g.bans.isEmpty() && g.draftOrder.none { it.startsWith("b|") })
                    assertEquals("$id: marked as blind", LiveSeries.BLIND_PICK, g.sel[1])
                    assertEquals(2 * t.teamSize, g.lines.size)
                    val sides = (0..1).map { side -> g.lines.filter { it.team == side }.map { it.charId } }
                    for (x in sides) { assertEquals(t.teamSize, x.size); assertEquals("$id: a team has a champion twice: $x", x.size, x.toSet().size); assertTrue(x.all { it in t.charIndex }) }
                    if (sides[0].any { it in sides[1] }) mirrors++
                }
            }
            println("BLIND $id: the same champion on both sides in $mirrors of $games games")
            assertTrue("$id: never the same champion on both sides in $games games", mirrors > 0)
        }
    }

    @Test fun neitherTeamUsesWhatTheOtherPicked() {
        val w = world(listOf("lol"))
        val t = Catalogue.get("lol")
        val s = series(w, "lol", Fearless.BLIND, 0)
        fun session() = DraftSession(t, Patch.of(w, t), s.players, arrayOf(s.styleOf(0), s.styleOf(1)), 0, arrayOf(emptySet(), emptySet()), Rng.of("blind"), blind = true)
        // You are the first team: whatever you pick, the other side picks the same five.
        fun theirs(mine: List<String>): List<String> {
            val d = session()
            for (id in mine) { assertEquals(0 to false, d.current()); assertTrue(d.pick(id)) }
            repeat(t.teamSize) { assertEquals(1 to false, d.current()); d.aiStep() }
            assertTrue(d.done)
            return d.picks[1].toList()
        }
        val a = theirs(t.lineupRoles.indices.map { i -> t.characters.first { it.fits(t.lineupRoles[i]) && it.id !in t.lineupRoles.indices.take(i).map { j -> t.characters.first { c -> c.fits(t.lineupRoles[j]) }.id } }.id }.distinct().let { l ->
            l + t.characters.map { it.id }.filter { it !in l }.take(t.teamSize - l.size) })
        assertEquals(a, theirs(t.characters.takeLast(t.teamSize).map { it.id }))
        // Their five picked by you as well: allowed, but not twice in your own team.
        assertEquals(a, theirs(a))
        val d = session()
        assertTrue(d.pick(a[0])); assertFalse("the same champion twice in a team", d.pick(a[0]))
        assertFalse("no bans", d.legal(0, true, a[1]))
    }

    @Test fun theRuleCanBeChosenForLeaguesEventsAndCustomCompetitions() {
        val w = world(listOf("lol", "valorant"))
        val t = Catalogue.get("lol")
        assertFalse("no blind pick without a draft", Fearless.allows(Catalogue.get("valorant"), Fearless.BLIND))
        val league = w.comps.first { it.titleId == "lol" && it.tier == CompTier.LEAGUE && it.status == 0 }
        val running = w.comps.last { it.titleId == "lol" && it.tier == CompTier.LEAGUE && it.status == 0 && it.id != league.id }
        val before = Fearless.modeOf(running)
        running.status = 1
        Fearless.set(w, t, "league", Fearless.BLIND)
        assertEquals(Fearless.BLIND, Fearless.rule(w, t, "league"))
        assertEquals(Fearless.BLIND, Fearless.played(t, league))
        assertFalse(league.fearless)
        assertEquals("an event under way keeps its rule", before, Fearless.modeOf(running))
        val msi = w.comps.first { it.titleId == "lol" && Fearless.scopeOf(it) == "msi" }
        assertNotEquals("only the leagues changed", Fearless.BLIND, Fearless.modeOf(msi))
        assertTrue(Fearless.locks(Fearless.BLIND, setOf("a"), setOf("b"), setOf("c")).all { it.isEmpty() })
        // A custom competition plays its own rule, a normal draft too.
        val teams = w.leagues.first { it.titleId == "lol" && it.tier == 1 }.teamIds.filter { w.teams[it].active }.take(8)
        for (mode in listOf("none", Fearless.BLIND)) {
            val c = CustomComp(w.customComps.size, "Blind Cup $mode", "BC", "lol", "se", teams.toMutableList()).also { it.fearless = mode; w.customComps.add(it) }
            assertEquals("published", null, CustomComps.publish(w, c))
            assertEquals(mode, Fearless.played(t, w.comps[c.editions.last()]))
        }
    }
}
