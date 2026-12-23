package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every club of every game has a second team; MOBA top leagues' second teams play academy leagues, the others are development squads. */
class AcademiesTest {
    @Test
    fun promotionsWaitForTheFreezeThenCheckEveryWeek() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "promotion", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val p = w.players.first {
            val a = w.teams.getOrNull(it.teamId) ?: return@first false
            val parent = w.teams.getOrNull(a.parentId) ?: return@first false
            a.active && parent.active && parent.kind.isEmpty() && it.loanFrom < 0 && !it.retired &&
                dev.uem.em.mgmt.Imports.fitter(w, parent)(it) &&
                parent.lineup.any { id -> w.players.getOrNull(id)?.mainRole == it.mainRole }
        }
        val a = w.teams[p.teamId]
        val senior = w.teams[a.parentId]
        p.birth = Dates.day(2008, 1, 1)
        p.injuryUntil = 0
        p.visaUntil = 0
        p.ca = senior.roster.map { w.players[it] }.maxOf { it.ca } + 3.5
        assertTrue(dev.uem.em.mgmt.Market.frozen(w))
        assertTrue(!Academies.aiMoveUp(w, senior, margin = 3.0, midSeason = true))
        assertEquals(a.id, p.teamId)
        w.season++
        w.day = Dates.day(w.season, 3, 1)
        repeat(7) {
            if (p.teamId == a.id) dev.uem.em.mgmt.Market.daily(w)
            w.day++
        }
        assertEquals(senior.id, p.teamId)
        assertTrue(p.id in senior.roster && p.id !in a.roster)
    }

    @Test
    fun everyClubHasAnAcademy() {
        TestData.init()
        val t0 = System.currentTimeMillis()
        val w = WorldGen.create(TestData.source, "acads", "A", Dates.day(2026, 11, 21))
        val ms = System.currentTimeMillis() - t0
        val clubs = w.teams.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() && it.kind.isEmpty() && it.leagueId >= 0 }
        val without = clubs.filter { Academies.of(w, it) == null }
        println("clubs ${clubs.size}, academies ${w.teams.count { it.parentId >= 0 }}, without ${without.size}; players ${w.players.size}, teams ${w.teams.size}; world built in $ms ms")
        for (id in w.titles) println("  $id: ${clubs.count { it.titleId == id }} clubs, ${w.teams.count { it.titleId == id && it.parentId >= 0 && it.leagueId >= 0 }} academies in a league")
        assertTrue("clubs without an academy: ${without.take(5).map { it.name }}", without.isEmpty())
        // A second-division club's second team plays no league; no academy plays in its parent's league.
        for (a in w.teams.filter { it.parentId >= 0 }) {
            val parent = w.teams[a.parentId]
            assertTrue("${a.name} in its parent's league", a.leagueId < 0 || a.leagueId != parent.leagueId)
            if (w.leagues.getOrNull(parent.leagueId)?.tier != 1) assertTrue("${a.name}: a second-division club's second team plays no league", a.leagueId < 0)
            // Academies the game creates start with no players: they sign young players off the solo queue ladders
            // (academiesScoutTheLadder). Real academy teams of the data keep their real rosters.
            if (!a.real) assertTrue("${a.name} starts with no players", a.roster.isEmpty())
        }
        // LoL, MLBB, HoK and Wild Rift: every top-league club's second team plays (an academy league or a Challengers division).
        for (a in w.teams.filter { it.parentId >= 0 && it.titleId in dev.uem.em.mgmt.Academies.LEAGUE_TITLES }) {
            if (w.leagues.getOrNull(w.teams[a.parentId].leagueId)?.tier == 1) assertTrue("${a.name} plays a league", a.leagueId >= 0)
        }
    }

    /**
     * Academies start empty and fill from the solo queue ladders with young players (21 or younger, or ladder amateurs
     * up to 23), position by position; free agents whose contracts ended (season end, AI refill) never join one.
     */
    @Test
    fun academiesScoutTheLadder() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "acadlad", "A", Dates.day(2026, 11, 21))
        val start = w.day
        val acads = w.teams.filter { it.active && it.parentId >= 0 && it.kind.isEmpty() && !it.real }
        assertTrue("generated academies start empty", acads.all { it.roster.isEmpty() })
        dev.uem.em.game.Advance.run(w, 21)
        fun joinedSince(a: dev.uem.em.model.Team, day: Int) = a.roster.map { w.players[it] }.filter { p -> p.career.lastOrNull { it.teamId == a.id }?.day ?: -1 >= day }
        val sb = StringBuilder()
        var full = 0; var old = 0; var older = 0; var found = 0; var fromPool = 0
        for (a in acads) {
            val t = dev.uem.em.titles.Catalogue.get(a.titleId)
            val ps = a.roster.map { w.players[it] }
            if (t.lineup.all { r -> ps.any { it.mainRole == r } }) full++
            for (p in ps) {
                // Age when signed (a player signed at 21 may have turned 22 since); ladder amateurs may be up to 23.
                val e = p.career.lastOrNull { it.teamId == a.id }
                val age = Dates.ageAt(p.birth, e?.day ?: w.day)
                if (age > 23) { old++; if (sb.length < 900) sb.append("${p.handle} (signed at $age, ${e?.type}) in ${a.name}; ") }
                if (age > 21) older++
                if (p.career.any { it.type == "amateur" && it.day >= start }) found++ else fromPool++
            }
        }
        println("academies ${acads.size}: ${full} cover every position after 21 days; signed ${found} new ladder finds and ${fromPool} unsigned young players; signed at 22-23 (ladder amateurs) $older; too old $old: $sb")
        assertTrue("academies cover every position after three weeks: $full of ${acads.size}", full >= acads.size * 0.9)
        assertTrue("only young players: $sb", old == 0)
        assertTrue("mostly 21 or younger: $older of ${found + fromPool} signed at 22-23", older <= (found + fromPool) / 20)
        // A season's end: contracts end and AI clubs refill from the free agents; academies take none of them.
        val before = w.day
        val seniors = w.players.filter { !it.retired && it.teamId < 0 && Dates.ageAt(it.birth, w.day) >= 24 }.map { it.id }.toSet()
        dev.uem.em.game.Advance.fillRosters(w)
        dev.uem.em.mgmt.Market.daily(w)
        val took = acads.flatMap { a -> joinedSince(a, before).filter { it.id in seniors }.map { "${it.handle} -> ${a.name}" } }
        assertTrue("senior free agents signed by academies: $took", took.isEmpty())
    }

    /** A club relegated into the lower league its academy plays in (as the Challengers division): the academy leaves it. */
    /** Academies judge a prospect's potential through their scouts: a club with better scouts misreads it less. */
    @Test
    fun scoutsJudgePotential() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "acadscout", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val orgs = w.orgs.filter { o -> o.teams.any { Academies.isAcademy(w.teams[it]) } }
        val best = orgs.maxBy { dev.uem.em.mgmt.Staffing.scouting(w, it.id) }
        val worst = orgs.minBy { dev.uem.em.mgmt.Staffing.scouting(w, it.id) }
        val young = w.players.filter { it.titleId == "lol" && !it.retired && Academies.canSign(w, it) }.take(400)
        fun err(orgId: Int) = young.map { kotlin.math.abs(Academies.seenPa(w, orgId, it) - it.pa) }.average()
        val (eb, ew) = err(best.id) to err(worst.id)
        println("scouting ${dev.uem.em.mgmt.Staffing.scouting(w, best.id).toInt()} misreads potential by %.1f; scouting ${dev.uem.em.mgmt.Staffing.scouting(w, worst.id).toInt()} by %.1f".format(eb, ew))
        assertTrue(young.size >= 100)
        // The same club always reads the same player the same way.
        assertTrue(young.all { Academies.seenPa(w, worst.id, it) == Academies.seenPa(w, worst.id, it) })
        if (dev.uem.em.mgmt.Staffing.scouting(w, best.id) - dev.uem.em.mgmt.Staffing.scouting(w, worst.id) >= 15) assertTrue("better scouts misread less: $eb vs $ew", eb < ew)
        assertTrue(ew <= 8.0)
    }

    @Test
    fun parentRelegatedIntoItsAcademysDivision() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "acadrel", "A", Dates.day(2026, 11, 21))
        val lower = w.leagues.first { it.titleId == "lol" && it.tier == 2 && !it.academy && it.upperId >= 0 && it.teamIds.isNotEmpty() }
        val upper = w.leagues[lower.upperId]
        val parent = upper.teamIds.map { w.teams[it] }.first { Academies.of(w, it) != null }
        val acad = Academies.of(w, parent)!!
        // The academy plays the lower league as its parent's Challengers division.
        w.leagues.getOrNull(acad.leagueId)?.teamIds?.remove(acad.id)
        acad.leagueId = lower.id; lower.teamIds.add(acad.id)
        Academies.ensureLeagues(w)
        assertTrue("an academy may play its parent's Challengers division", acad.leagueId == lower.id)
        // The parent is relegated into that league.
        dev.uem.em.comp.Season.moveTeam(w, parent, lower)
        Academies.ensureLeagues(w)
        assertTrue("${acad.name} still in ${lower.short} with its parent", acad.leagueId != lower.id && acad.id !in lower.teamIds)
        val bad = dev.uem.em.comp.Invariants.world(w).violations.filter { "parent's league" in it }
        assertTrue(bad.toString(), bad.isEmpty())
    }

    /**
     * Real academy teams (academies.json): a real club's academy takes its real academy's name and players; a club with
     * several real academies has one academy with all of their players; nobody is on two rosters; a fictional world
     * has none.
     */
    @Test
    fun realAcademies() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "realacad", "R", Dates.day(2026, 11, 21))
        val data = Json.parseToJsonElement(TestData.source.read("academies.json")).jsonObject["academies"]!!.jsonArray.map { it.jsonObject }
        fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        var applied = 0
        val sb = StringBuilder()
        for (e in data) {
            val title = e["title_id"]!!.jsonPrimitive.content
            val parent = w.teams.firstOrNull { it.titleId == title && it.parentId < 0 && it.active && it.real && it.name.equals(e["parent"]!!.jsonPrimitive.content, true) } ?: continue
            val a = Academies.of(w, parent) ?: continue
            // (Since 22 Dec 2026 many real second teams play the real national leagues: a team of the snapshot, not of this file.)
            if (a.dataNote.startsWith("Real team, roster snapshot")) { applied++; continue }
            if (!a.dataNote.startsWith("Real academy")) { sb.append("${parent.name}: ${a.name} (${a.dataNote.take(40)}); "); continue }
            applied++
            assertEquals(e["name"]!!.jsonPrimitive.content, a.name)
            assertTrue(a.name, a.real && a.roster.size >= 3)
            val listed = e["roster"]!!.jsonArray.map { norm(it.jsonObject["handle"]!!.jsonPrimitive.content) }.toSet()
            for (pid in a.roster) {
                val p = w.players[pid]
                assertTrue("${p.handle} in ${a.name}", norm(p.handle) in listed && p.real && p.teamId == a.id)
            }
            val merged = e["merged_from"]!!.jsonArray.map { it.jsonPrimitive.content }
            if (merged.size > 1) assertTrue(a.dataNote, merged.all { it in a.dataNote } && "merged" in a.dataNote)
        }
        println("real academies: $applied of ${data.size} entries; not applied: $sb")
        assertTrue("most real academies applied: $applied of ${data.size}", applied >= data.size * 0.8)
        // T1's academy, two academies of one club as one (MERGED), and Karmine Corp's second team of the French league.
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" && it.parentId < 0 && it.active }
        assertEquals("T1 Esports Academy", Academies.of(w, t1)!!.name)
        val kc = w.teams.first { it.titleId == "lol" && it.name == "Karmine Corp" && it.parentId < 0 && it.active }
        assertEquals("Karmine Corp Blue", Academies.of(w, kc)!!.name)
        // Nobody twice: one active player per title and handle among the real players.
        val dup = w.players.filter { it.real && !it.retired }.groupBy { "${it.titleId}|${norm(it.handle)}" }.filter { (_, v) -> v.count { it.teamId >= 0 } > 1 }
        assertTrue("on two rosters: ${dup.keys.take(8)}", dup.isEmpty())
        val fw = WorldGen.create(TestData.source, "realacadf", "F", Dates.day(2026, 11, 21), fictional = true)
        assertTrue("no real academies in a fictional world", fw.teams.none { it.dataNote.startsWith("Real academy") })
    }
}
