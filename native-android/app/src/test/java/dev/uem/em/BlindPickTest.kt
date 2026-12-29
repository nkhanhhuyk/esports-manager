package dev.uem.em

import dev.uem.em.comp.CustomComps
import dev.uem.em.comp.Fearless
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.CustomComp
import dev.uem.em.model.Fixture
import dev.uem.em.model.Tallies
import dev.uem.em.model.World
import dev.uem.em.sim.Draft
import dev.uem.em.sim.DraftSession
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.LiveSeries
import dev.uem.em.sim.Patch
import dev.uem.em.sim.SeriesIntel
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
        val l = w.leagues[league(w, id).leagueId].teamIds.filter { w.teams[it].active }
        return series(w, id, mode, l[k % l.size], l[(k + 1 + k / l.size) % l.size], k)
    }

    private fun league(w: World, id: String) = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }

    private fun series(w: World, id: String, mode: String, a: Int, b: Int, n: Int): LiveSeries {
        val c = league(w, id)
        c.fearlessMode = mode; c.fearless = Fearless.locksPicks(mode)
        val f = Fixture(100_000 + n, c.id, 0, id, w.day, a, b, 3)
        return LiveSeries(w, f, arrayOf(Lineups.auto(w, w.teams[a]), Lineups.auto(w, w.teams[b])))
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

    /** In a 2029 career one team brought Medusa to 51 of its 51 games of a split, and most teams three such heroes. */
    @Test fun teamsDoNotBringTheSameHeroesToEveryGame() {
        val w = world(mobas)
        for (id in mobas) {
            val teams = 6
            val games = HashMap<Int, Int>(); val used = HashMap<Int, HashMap<String, Int>>()
            fun season(expected: Double): List<List<Double>> {
                val was = Draft.EXPECTED; Draft.EXPECTED = expected
                games.clear(); used.clear()
                try {
                    val l = w.leagues[league(w, id).leagueId].teamIds.filter { w.teams[it].active }.take(teams)
                    for (x in l) w.teams[x].shown = Tallies()
                    var k = 0
                    for (round in 0 until 3) for (a in l.indices) for (b in l.indices) if (a < b) {
                        val s = series(w, id, Fearless.BLIND, l[a], l[b], 1000 + k++).also { it.quick = true }
                        while (!s.done) {
                            val st = s.setup(); val g = s.play(st, s.draftSession(st).runAll())
                            for (side in 0..1) { val tm = l[if (side == 0) a else b]; games.merge(tm, 1, Int::plus)
                                for (x in g.lines) if (x.team == side) used.getOrPut(tm) { HashMap() }.merge(x.charId, 1, Int::plus) }
                        }
                        // As after every official match: what both sides have shown.
                        for (side in 0..1) SeriesIntel.remember(w.teams[l[if (side == 0) a else b]].shown, s.games, side)
                    }
                } finally { Draft.EXPECTED = was }
                return used.map { (tm, m) -> m.values.map { it.toDouble() / games.getValue(tm) }.sortedDescending() }
            }
            val before = season(0.0); val now = season(Draft.EXPECTED)
            fun top(x: List<List<Double>>) = x.map { it[0] }.sorted()[x.size / 2]
            println("BLIND $id: a team's most used hero in %.0f%% of its games, %.0f heroes a team (nobody expecting it: %.0f%%, %.0f)".format(100 * top(now), now.map { it.size }.average(), 100 * top(before), before.map { it.size }.average()))
            assertTrue("$id: the same hero in nearly every game: ${top(now)}", top(now) < 0.85)
            assertTrue("$id: still has favourites: ${top(now)}", top(now) > 0.35)
            assertTrue("$id: no team brings the same three heroes to every match", now.none { x -> x.count { it >= 0.85 } >= 3 })
            assertTrue("$id: more variety than when nobody expects anything", top(now) < top(before))
        }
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
