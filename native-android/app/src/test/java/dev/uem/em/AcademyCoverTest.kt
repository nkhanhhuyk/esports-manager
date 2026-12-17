package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.model.Team
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Academy (second) teams and their empty seats (17 Dec 2026: BayMaxxx stood in 36 games for Fnatic Academy without
 * joining it). A seat nobody on the roster can take for weeks goes to a young player the academy signs; a short absence
 * keeps the day's unsigned stand-in; a player too young for the game's competitions never starts (a 15-year-old once
 * did) — whoever can take the seat does.
 */
class AcademyCoverTest {
    @Test
    fun longGapsSignedShortOnesStoodIn() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "acadcover", "AC", Dates.day(2026, 11, 21), titles = listOf("lol"))
        Academies.fillAll(w)
        val t = Catalogue.get("lol")
        val slot = t.lineupRoles.indexOfFirst { it.id == "bot" }
        fun ready(team: Team) = team.parentId >= 0 && team.active && !w.isUserTeam(team.id) && team.kind.isEmpty() &&
            Lineups.ensure(w, team).let { l -> l.size == t.teamSize && l.all { it >= 0 && Lineups.available(w, w.players[it]) && Dates.ageAt(w.players[it].birth, w.day) >= t.minAge } }
        // Academies whose players at a position all have it as their main one (nobody else on the roster can move there).
        fun only(team: Team, role: String) = team.roster.map { w.players[it] }.filter { Subs.plays(it, role) }.let { ps -> ps.isNotEmpty() && ps.all { it.roles[0] == role } }
        val academies = w.teams.filter { ready(it) && only(it, "bot") }
        assertTrue("academies with a full line-up: ${academies.size}", academies.size >= 2)

        // 1. Every bot laner of the academy out for six weeks: it signs a young bot laner (not a day's stand-in).
        val a = academies[0]
        val bots = a.roster.map { w.players[it] }.filter { Subs.plays(it, "bot") }
        bots.forEach { it.injuryUntil = w.day + 42; it.injury = "Wrist strain" }
        a.lineupSig = 0
        val before = a.roster.size
        val (lu, notes) = Subs.standIns(w, null, a, Lineups.ensure(w, a), emptySet(), 0)
        println("long absence at ${a.name}: $notes")
        assertTrue("signed: $notes", notes.single().endsWith("|signed"))
        val cover = w.players[lu[slot]]
        assertEquals(a.id, cover.teamId); assertTrue(cover.id in a.roster); assertEquals(before + 1, a.roster.size)
        assertTrue("plays bot: ${cover.roles}", Subs.plays(cover, "bot"))
        val age = Dates.ageAt(cover.birth, w.day)
        assertTrue("old enough to play, young enough for an academy: $age", age >= t.minAge && (age <= Academies.MAX_AGE || (cover.amateur && age <= 23)))
        assertTrue("under the senior bar: ${cover.ca}", cover.ca < Academies.seniorBar(w, a))
        assertTrue("news of the signing", w.news.any { it.title == "${a.name} sign ${cover.handle}" })

        // 2. Out for ten days: a day's stand-in, nobody signed.
        val b = academies[1]
        b.roster.map { w.players[it] }.filter { Subs.plays(it, "bot") }.forEach { it.injuryUntil = w.day + 10; it.injury = "Back spasm" }
        b.lineupSig = 0
        val size = b.roster.size
        val (lu2, notes2) = Subs.standIns(w, null, b, Lineups.ensure(w, b), emptySet(), 0)
        println("short absence at ${b.name}: $notes2")
        assertTrue("stand-in: $notes2", notes2.single().endsWith("|stand-in"))
        assertEquals(size, b.roster.size)
        assertTrue(w.players[lu2[slot]].teamId != b.id)

        // 3. The academy's support players all 15: none of them starts; the seat goes to someone who may play.
        val c = w.teams.first { ready(it) && only(it, "support") && it.id != a.id && it.id != b.id }
        val sup = t.lineupRoles.indexOfFirst { it.id == "support" }
        val young = c.roster.map { w.players[it] }.filter { Subs.plays(it, "support") }
        young.forEach { it.birth = w.day - (15 * 365.25).toInt() - 100 }
        c.lineupSig = 0
        val (lu3, notes3) = Subs.standIns(w, null, c, Lineups.ensure(w, c), emptySet(), 0)
        println("15-year-old support at ${c.name}: $notes3")
        val starter = w.players[lu3[sup]]
        assertFalse("a 15-year-old started", starter.id in young.map { it.id })
        assertTrue("old enough: ${Dates.ageAt(starter.birth, w.day)}", Dates.ageAt(starter.birth, w.day) >= t.minAge)
        assertTrue("plays support", Subs.plays(starter, "support"))
        // Nobody old enough plays it there for weeks: the academy signs a player for it.
        assertTrue("signed: $notes3", notes3.any { it.endsWith("|signed") })
        assertEquals(c.id, starter.teamId)
    }
}
