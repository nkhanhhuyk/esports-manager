package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.runAll
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Extras
import dev.uem.em.model.LiveState
import dev.uem.em.sim.LiveSeries
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Substitutes play their own positions: lineups, registration swaps and stand-ins never put a player out
 * of position while someone who plays it is free; coaches substitute between games; your substitutions
 * in a live series go into the next game and survive a resumed series.
 */
class SubsTest {
    @Test
    fun substitutesPlayTheirPositions() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "subs", "SD", Dates.day(2026, 11, 21))
        Advance.run(w, 90)
        var lines = 0; var oop = 0; var series = 0; var withSub = 0; var standIns = 0
        val reasons = HashMap<String, Int>()
        val oopEx = ArrayList<String>()
        val standEx = ArrayList<String>()
        for (r in BoxStore.unpaged()) {
            val f = w.fixtures[r.fixtureId]
            val t = Catalogue.get(f.titleId)
            series++
            if (r.games.any { g -> g.subs.any { Subs.parse(it)?.reason !in Subs.BEFORE } }) withSub++
            for (g in r.games) {
                for (n in g.subs.mapNotNull { Subs.parse(it) }) {
                    reasons[n.reason] = (reasons[n.reason] ?: 0) + 1
                    if (n.reason in Subs.BEFORE) {
                        standIns++
                        val tm = w.teams[if (n.side == 0) f.a else f.b]
                        if (standEx.size < 15) standEx.add("${n.reason} ${f.titleId} ${tm.name} (${w.comps[f.compId].short}, academy ${Academies.of(w, tm)?.name ?: "none"}): ${Subs.describe(w, t, n)}")
                    }
                    val role = t.lineupRoles[n.slot].id
                    assertTrue("${w.players[n.inPid].handle} subbed in at $role (${w.players[n.inPid].roles})", Subs.plays(w.players[n.inPid], role))
                    // The substitute played that game in that position.
                    assertTrue("sub in the box score", g.lines.any { it.playerId == n.inPid && it.team == n.side && it.roleId == role })
                }
                for (l in g.lines) {
                    lines++
                    val p = w.players[l.playerId]
                    if (Subs.plays(p, l.roleId)) continue
                    oop++
                    if (oopEx.size < 12) oopEx.add("${f.titleId} ${w.teams[if (l.team == 0) f.a else f.b].name}: ${p.handle} (${p.roles.joinToString("/")}) at ${l.roleId}")
                }
            }
        }
        println("series $series, with a substitution between games $withSub (${"%.1f".format(100.0 * withSub / series)}%), before the series (academy / stand-in) $standIns, reasons $reasons")
        println("player-games $lines, out of position $oop"); oopEx.forEach { println("  $it") }
        standEx.forEach { println("  $it") }
        assertTrue("coaches substitute between games", withSub > 0)
        assertTrue("substitutions stay occasional: $withSub of $series", withSub < series * 0.15)
        // Out of position only when nobody free plays the position at all (none expected in practice).
        assertTrue("out of position: $oop of $lines", oop <= lines / 5000)
    }

    @Test
    fun yourSubstitutionPlaysTheNextGame() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "subs2", "S2", Dates.day(2026, 11, 21), titles = listOf("lol"))
        var guard = 0
        while (w.fixtures.none { !it.done && it.titleId == "lol" && it.a >= 0 && it.b >= 0 && it.bestOf >= 3 } && guard++ < 120) Advance.run(w, 1)
        val f = w.fixtures.first { !it.done && it.titleId == "lol" && it.a >= 0 && it.b >= 0 && it.bestOf >= 3 }
        val t = Catalogue.get("lol")
        val a = w.teams[f.a]
        // Give side 0 a substitute for the jungle (a free agent jungler joins the roster; the line-up is the one from before).
        val lu = arrayOf(Lineups.auto(w, a).toList(), Lineups.auto(w, w.teams[f.b]).toList())
        val fa = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.roles[0] == "jungle" && Lineups.available(w, it) && Dates.ageAt(it.birth, w.day) >= t.minAge }.maxBy { it.ca }
        fa.teamId = a.id; a.roster.add(fa.id)
        val notJungle = w.players.first { it.titleId == "lol" && it.teamId < 0 && !it.retired && "jungle" !in it.roles.take(2) && Lineups.available(w, it) && Dates.ageAt(it.birth, w.day) >= t.minAge }
        notJungle.teamId = a.id; a.roster.add(notJungle.id)
        w.comps[f.compId].registrations[a.id]?.players?.addAll(listOf(fa.id, notJungle.id))
        val s = LiveSeries(w, f, lu)
        s.aiSides[0] = false
        assertTrue("bench has the jungler", fa.id in s.bench[0])
        val st = s.setup()
        s.play(st, s.draftSession(st).runAll())
        val slot = t.lineupRoles.indexOfFirst { it.id == "jungle" }
        val starter = s.lineups[0][slot]
        // Someone who does not play the jungle cannot be brought in there.
        assertFalse(s.substitute(0, slot, notJungle.id, "coach"))
        assertTrue(s.substitute(0, slot, fa.id, "coach"))
        assertEquals(fa.id, s.lineups[0][slot])
        assertTrue("the starter goes to the bench", starter in s.bench[0])
        // A saved series keeps the change.
        val saved: LiveState = s.liveState(false)
        val resumed = LiveSeries(w, f, lu)
        resumed.aiSides[0] = false
        resumed.restore(saved)
        assertEquals(fa.id, resumed.lineups[0][slot])
        assertEquals(1, resumed.pending().size)
        // Game 2 is played with the substitute, and the record says so.
        val st2 = resumed.setup()
        val g2 = resumed.play(st2, resumed.draftSession(st2).runAll())
        assertTrue("substitute played game 2", g2.lines.any { it.playerId == fa.id && it.team == 0 && it.roleId == "jungle" })
        assertTrue("starter sat out game 2", g2.lines.none { it.playerId == starter })
        assertEquals(1, g2.subs.size)
        val n = Subs.parse(g2.subs[0])!!
        assertEquals(starter, n.out); assertEquals(fa.id, n.inPid); assertEquals("coach", n.reason)
        assertTrue(resumed.pending().isEmpty())
        // Swapping straight back before a game cancels the change (only while the series is still on: a 2-0 ends it).
        if (!resumed.done) {
            assertTrue(resumed.substitute(0, slot, starter, "coach"))
            assertTrue(resumed.pending().size == 1)
            assertTrue(resumed.substitute(0, slot, fa.id, "coach"))
            assertTrue(resumed.pending().isEmpty())
        } else assertFalse("no substitutions once the series is over", resumed.substitute(0, slot, starter, "coach"))
        println("sub: " + Subs.describe(w, t, n))
    }

    /** A club's page shows whom its coach would field today: the lineup follows the roster at the end of the day, not at the next match. */
    @Test
    fun lineupsFollowTheRoster() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "fresh", "FR", Dates.day(2026, 11, 21), titles = listOf("lol"))
        Advance.run(w, 4)
        assertEquals("lineups out of date", emptyList<String>(), w.teams.filter { it.active && !it.manualLineup && it.nationalOf.isEmpty() && it.roster.isNotEmpty() && it.lineupSig == 0 }.map { it.name })
        val t = Catalogue.get("lol")
        val team = w.teams.first { it.active && it.parentId < 0 && it.nationalOf.isEmpty() && it.roster.size > t.teamSize && Lineups.auto(w, it).let { l -> l == it.lineup && l.all { p -> p >= 0 } } }
        val right = team.lineup.toList()
        // The roster changed: somebody else had the place.
        team.lineup = right.toMutableList().also { it[2] = team.roster.first { p -> p !in right } }; team.lineupSig = 0
        Extras.lineupParts(w).runAll()
        assertEquals(right, team.lineup.toList())
        // Fit again today: back in the lineup today.
        val hurt = w.players[right[2]]
        hurt.injuryUntil = w.day + 3; Lineups.ensure(w, team)
        assertFalse("injured", hurt.id in team.lineup)
        w.day += 3; Extras.lineupParts(w).runAll()
        assertEquals(right, team.lineup.toList())
        // A roster that changed without anybody saying so (a loan, a trade, an amateur club's new player) is noticed the same day, once.
        assertFalse("nothing has changed", Extras.lineupToday(w, team))
        team.roster.remove(hurt.id)
        assertTrue("a player less", Extras.lineupToday(w, team))
        assertFalse("gone", hurt.id in team.lineup); assertTrue("somebody plays there", team.lineup.all { it in team.roster })
        team.roster.add(hurt.id)
        assertTrue("a player more", Extras.lineupToday(w, team))
        assertEquals(right, team.lineup.toList())
        // Your own choice stays.
        team.manualLineup = true; team.roster.remove(hurt.id)
        assertFalse("chosen by hand", Extras.lineupToday(w, team))
    }

    @Test
    fun shortAbsenceAcademyLongAbsenceSigning() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "acad", "AC", Dates.day(2026, 11, 21), titles = listOf("lol"))
        // Academies start empty: they sign young players off the solo queue ladders.
        Academies.fillAll(w)
        val t = Catalogue.get("lol")
        fun ready(pid: Int) = w.players[pid].let { it.roles[0] == "jungle" && Lineups.available(w, it) && Dates.ageAt(it.birth, w.day) >= t.minAge }
        // A club whose starting line-up is otherwise complete (every starter available and old enough), with two academy junglers.
        fun fit(pid: Int) = pid >= 0 && w.players[pid].let { Lineups.available(w, it) && Dates.ageAt(it.birth, w.day) >= t.minAge }
        val team = w.teams.first { it.active && it.parentId < 0 && it.nationalOf.isEmpty() && !w.isUserTeam(it.id) && it.titleId == "lol" &&
            Lineups.ensure(w, it).let { l -> l.size == t.teamSize && l.all { pid -> fit(pid) } &&
                // nobody else in the line-up also plays jungle (they would be out too)
                l.withIndex().none { (k, pid) -> t.lineupRoles[k].id != "jungle" && Subs.plays(w.players[pid], "jungle") } } &&
            (Academies.of(w, it)?.roster?.count { ready(it) } ?: 0) >= 1 }
        val academy = Academies.of(w, team)!!
        // A second academy jungler (for the call-up at the end), signed off the ladder like the academies do.
        while (academy.roster.count { ready(it) } < 2) {
            val p = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.roles.firstOrNull() == "jungle" && Lineups.available(w, it) &&
                Dates.ageAt(it.birth, w.day) in t.minAge..Academies.MAX_AGE }.maxBy { it.ca }
            dev.uem.em.mgmt.Market.signYouth(w, p, academy, 2)
        }
        val slot = t.lineupRoles.indexOfFirst { it.id == "jungle" }
        // Every jungler of the main team is out for ten days.
        val junglers = team.roster.map { w.players[it] }.filter { Subs.plays(it, "jungle") }
        junglers.forEach { it.injuryUntil = w.day + 10; it.injury = "Wrist strain" }
        val (lu, notes) = Subs.standIns(w, null, team, Lineups.ensure(w, team), emptySet(), 0)
        val kid = w.players[lu[slot]]
        println("call-up: " + Subs.describe(w, t, Subs.parse(notes.single())!!))
        assertTrue("from the academy: ${notes}", notes.single().endsWith("|call-up"))
        assertEquals(academy.id, kid.callUpFrom)
        assertTrue(kid.id in team.roster && kid.id !in academy.roster && kid.teamId == team.id)
        assertTrue("covers an injured jungler", kid.callUpFor in junglers.map { it.id })
        // Still out the next day: the call-up stays.
        Academies.callUpsDaily(w)
        assertEquals(team.id, kid.teamId)
        // The regular is back: the AI club keeps the player (played well, close to the regular) or sends them back.
        junglers.forEach { it.injuryUntil = w.day }
        Academies.callUpsDaily(w)
        assertEquals(-1, kid.callUpFrom)
        val kept = kid.teamId == team.id
        println("regular back: ${kid.handle} ${if (kept) "kept" else "back to the academy"}")
        if (!kept) assertTrue(kid.teamId == academy.id && kid.id in academy.roster && kid.id !in team.roster)
        // Out for six weeks: an AI club promotes its prospect or signs a free agent who plays the position.
        junglers.forEach { it.injuryUntil = w.day + 42 }
        team.lineupSig = 0
        val (lu2, notes2) = Subs.standIns(w, null, team, Lineups.ensure(w, team), emptySet(), 0)
        val cover = w.players[lu2[slot]]
        println("long absence: " + Subs.describe(w, t, Subs.parse(notes2.single())!!))
        assertTrue("promoted or signed: $notes2", notes2.single().endsWith("|signed") || notes2.single().endsWith("|call-up"))
        assertEquals(team.id, cover.teamId); assertTrue(cover.id in team.roster)
        assertTrue(Subs.plays(cover, "jungle"))
        if (notes2.single().endsWith("|signed")) { assertEquals(w.season, cover.contractEnd); assertTrue(w.news.any { it.title == "${team.name} sign ${cover.handle}" }) }
        else assertTrue("promoted while the regular is out", cover.callUpFrom >= 0 && cover.callUpFor in junglers.map { it.id })
        // Nobody plays the position any more (the junglers leave): the club promotes its prospect or signs one.
        for (p in junglers + cover) { team.roster.remove(p.id); p.teamId = -1; p.callUpFrom = -1; p.callUpFor = -1 }
        team.lineupSig = 0
        val (lu4, notes4) = Subs.standIns(w, null, team, Lineups.ensure(w, team), emptySet(), 0)
        val filled = w.players[lu4[slot]]
        println("empty position: " + Subs.describe(w, t, Subs.parse(notes4.single())!!))
        assertTrue("promoted or signed: $notes4", notes4.single().endsWith("|promoted") || notes4.single().endsWith("|signed"))
        assertEquals(team.id, filled.teamId); assertEquals(-1, filled.callUpFrom)
        // Your club: a call-up whatever the absence, with free agents to sign suggested for a long one; you decide.
        w.userOrg = team.orgId
        filled.injuryUntil = w.day + 42
        team.lineupSig = 0
        val (lu3, notes3) = Subs.standIns(w, null, team, Lineups.ensure(w, team), emptySet(), 0)
        val mine = w.players[lu3[slot]]
        assertTrue("your club calls up: $notes3", notes3.single().endsWith("|call-up"))
        val msg = w.inbox.last { it.subject.startsWith("Called up: ${mine.handle}") }
        assertTrue("free agents suggested: ${msg.body}", msg.body.contains("sign a free agent"))
        // The regular is back: nothing changes on its own, you are asked.
        val covers = mine.callUpFor == filled.id
        filled.injuryUntil = w.day
        Academies.callUpsDaily(w)
        assertEquals("still in the main team", team.id, mine.teamId)
        assertTrue(mine.callUpFrom >= 0)
        if (covers) {
            assertTrue(w.inbox.any { it.subject == "${filled.handle} is back: keep ${mine.handle}?" })
            // Nobody decides: back in the academy two weeks later, unless the coach has them in the lineup.
            val asked = w.day; val academy = mine.callUpFrom
            team.lineup = Lineups.auto(w, team)
            val starts = mine.id in team.lineup
            w.day = asked + 13; Academies.callUpsDaily(w)
            assertEquals("two weeks to decide", team.id, mine.teamId)
            w.day = asked + 14; Academies.callUpsDaily(w)
            assertEquals("after two weeks (a starter: $starts)", if (starts) team.id else academy, mine.teamId)
            w.day = asked
            if (mine.callUpFrom < 0) assertTrue(Academies.callUp(w, mine, team, -1, false).ok)
        }
        assertTrue(Academies.keep(w, mine).ok)
        assertEquals(-1, mine.callUpFrom)
        Academies.callUpsDaily(w)
        assertEquals("kept full-time", team.id, mine.teamId)
    }
}
